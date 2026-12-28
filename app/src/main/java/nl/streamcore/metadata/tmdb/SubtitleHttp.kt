package nl.streamcore.metadata.tmdb

import okhttp3.Call
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit

internal class SubtitleReply(val code:Int,val body:ByteArray,val retryAfter:Int?){
    val ok get()=code in 200..299
    fun json()=JSONObject(body.toString(Charsets.UTF_8))
}
/**
 * The only network path for subtitle sources: HTTPS, exact per-source host policy re-checked on each redirect, public
 * addresses only, no cookies. A key or login goes to the host that it was meant for and never along with a redirect.
 */
internal class SubtitleHttp(private val agent:String,private val secure:Boolean=true,dns:Dns?=null){
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).proxy(Proxy.NO_PROXY)
        .connectTimeout(10,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS).callTimeout(25,TimeUnit.SECONDS)
        .dns(dns ?: object:Dns{
            override fun lookup(hostname:String)=Dns.SYSTEM.lookup(hostname).also{found->
                if(found.isEmpty() || !found.all(::publicAddress))throw IOException("Address not allowed")
            }
        }).build()
    @Volatile private var current:Call?=null
    @Volatile private var stopped=false
    fun begin(){stopped=false}
    fun cancel(){stopped=true;current?.cancel()}
    /** With [post] the request is a POST, which is never repeated at another address. */
    fun call(start:HttpUrl,allowed:(String)->Boolean,secrets:Map<String,String> =emptyMap(),post:JSONObject?=null,limit:Long=2L*1024*1024):SubtitleReply{
        var url=start
        repeat(5){
            if(stopped)throw IOException("Cancelled")
            if(secure && (!url.isHttps || url.port!=443) || !allowed(url.host) || url.username.isNotEmpty() || url.password.isNotEmpty())throw IOException("Origin not allowed")
            val request=Request.Builder().url(url).header("User-Agent",agent).header("Accept","*/*").apply{
                if(url.host==start.host && url.port==start.port)secrets.forEach{(k,v)->header(k,v)}
                if(post!=null)post(post.toString().toRequestBody("application/json".toMediaType()))
            }.build()
            client.newCall(request).also{current=it}.execute().use{r->
                if(r.code !in setOf(301,302,303,307,308) || post!=null)
                    return SubtitleReply(r.code,r.body?.let{readBounded(it,limit)} ?: ByteArray(0),r.header("Retry-After")?.trim()?.toIntOrNull()?.takeIf{it in 0..86_400})
                url=r.header("Location")?.let(url::resolve) ?: throw IOException("Invalid redirect")
            }
        }
        throw IOException("Too many redirects")
    }
}

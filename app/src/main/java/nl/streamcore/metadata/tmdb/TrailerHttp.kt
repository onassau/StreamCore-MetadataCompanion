package nl.streamcore.metadata.tmdb

import okhttp3.Call
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Optional SOCKS route (for example a local Tor client). Never falls back to a direct connection. */
internal data class TrailerRoute(val host:String,val port:Int){
    fun valid()=host.matches(Regex("[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?")) && port in 1..65535
}
internal fun publicAddress(a:InetAddress):Boolean{
    if(a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress)return false
    val b=a.address
    return if(b.size==4){
        val first=b[0].toInt() and 255;val second=b[1].toInt() and 255
        !(first==0 || first==100 && second in 64..127 || first>=240)
    }else b[0].toInt() and 0xfe!=0xfc
}
/**
 * The only network path for trailer sources: HTTPS, exact per-source host policy re-checked on each
 * redirect, public addresses only, no cookies, credentials or referrer.
 */
internal class TrailerHttp(route:TrailerRoute?=null,private val secure:Boolean=true,dns:Dns?=null,private val agent:String?=null){
    private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(12,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS)
        .dns(dns ?: object:Dns{
            override fun lookup(hostname:String)=Dns.SYSTEM.lookup(hostname).also{found->
                if(found.isEmpty() || !found.all(::publicAddress))throw IOException("Address not allowed")
            }
        })
        // The proxy receives the unresolved name, so there is no local DNS lookup either.
        .proxy(route?.let{require(it.valid());Proxy(Proxy.Type.SOCKS,InetSocketAddress(it.host,it.port))} ?: Proxy.NO_PROXY)
        .build()
    @Volatile private var current:Call?=null
    /** Also aborts a response body that is still being read. */
    fun cancel(){current?.cancel()}
    /** Caller closes the response. */
    fun open(start:HttpUrl,allowed:(String)->Boolean,from:Long?=null):Response{
        var url=start
        repeat(4){
            if(secure && !url.isHttps || !allowed(url.host) || url.username.isNotEmpty() || url.password.isNotEmpty() ||
                secure && url.port!=443)throw IOException("Origin not allowed")
            val request=Request.Builder().url(url)
                .apply{agent?.let{header("User-Agent",it)};from?.let{header("Accept-Encoding","identity").header("Range","bytes=$it-")}}.build()
            val response=client.newCall(request).also{current=it}.execute()
            if(response.code !in setOf(301,302,303,307,308))return response
            val next=response.use{it.header("Location")?.let(url::resolve)} ?: throw IOException("Invalid redirect")
            url=next
        }
        throw IOException("Too many redirects")
    }
    /** One request with a fixed body; never redirected. */
    fun post(url:HttpUrl,allowed:(String)->Boolean,body:String,agent:String?,limit:Long):JSONObject{
        if(secure && (!url.isHttps || url.port!=443) || !allowed(url.host))throw IOException("Origin not allowed")
        val request=Request.Builder().url(url).post(body.toByteArray().toRequestBody("application/json".toMediaType())).apply{agent?.let{header("User-Agent",it)}}.build()
        return client.newCall(request).also{current=it}.execute().use{r->
            if(!r.isSuccessful)throw IOException("HTTP "+r.code)
            JSONObject(readBounded(r.body ?: throw IOException("Missing response"),limit).toString(Charsets.UTF_8))
        }
    }
    fun json(url:HttpUrl,allowed:(String)->Boolean)=JSONObject(text(url,allowed,8L*1024*1024))
    fun text(url:HttpUrl,allowed:(String)->Boolean,limit:Long):String=open(url,allowed).use{r->
        if(!r.isSuccessful)throw IOException("HTTP "+r.code)
        readBounded(r.body ?: throw IOException("Missing response"),limit).toString(Charsets.UTF_8)
    }
}
internal fun String.asUrl()=toHttpUrl()

package nl.streamcore.metadata.tmdb

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal data class Lookup(val title:String,val kind:String,val year:Int?,val language:String){
    fun valid()=title.isNotBlank() && title.length<=200 && kind in setOf("MOVIE","SERIES") &&
        (year==null || year in 1800..2199) && language.matches(Regex("[a-z]{2}(-[A-Z]{2})?"))
}
internal data class Match(val id:String,val title:String,val kind:String,val year:Int?,val overview:String,val rating:Double?,val votes:Int?,val originalTitle:String?=null,val posterPath:String?=null)
internal sealed interface SearchOutcome {
    data class Results(val matches:List<Match>):SearchOutcome
    data class Backoff(val seconds:Long):SearchOutcome
    data object Rejected:SearchOutcome
    data object Failed:SearchOutcome
}
internal fun searchUrl(q:Lookup,base:HttpUrl="https://api.themoviedb.org/3/".toHttpUrl()):HttpUrl {
    require(q.valid())
    return base.newBuilder().addPathSegment("search").addPathSegment(if(q.kind=="MOVIE")"movie" else "tv")
        .addQueryParameter("query",q.title).addQueryParameter("language",q.language)
        .addQueryParameter("include_adult","false").addQueryParameter("page","1")
        .apply{q.year?.let{addQueryParameter(if(q.kind=="MOVIE")"primary_release_year" else "first_air_date_year",it.toString())}}
        .build()
}
internal fun parseMatches(raw:String,kind:String):List<Match> {
    require(kind in setOf("MOVIE","SERIES"))
    val results=JSONObject(raw).optJSONArray("results") ?: return emptyList()
    return (0 until minOf(results.length(),20)).mapNotNull{index->
        val j=results.optJSONObject(index) ?: return@mapNotNull null
        if(j.optBoolean("adult",false))return@mapNotNull null
        val id=j.optLong("id",0).takeIf{it>0} ?: return@mapNotNull null
        val title=j.optString(if(kind=="MOVIE")"title" else "name","").trim().take(200).takeIf{it.isNotBlank() && it!="null"} ?: return@mapNotNull null
        val year=j.optString(if(kind=="MOVIE")"release_date" else "first_air_date","").take(4).toIntOrNull()?.takeIf{it in 1800..2199}
        val votes=j.optInt("vote_count",-1).takeIf{it>=0}
        val rating=j.optDouble("vote_average",Double.NaN).takeIf{votes!=null && votes>0 && it.isFinite() && it in 0.0..10.0}
        Match(id.toString(),title,kind,year,j.optString("overview","").takeUnless{it=="null"}.orEmpty().take(2000),rating,votes,
            j.optString(if(kind=="MOVIE")"original_title" else "original_name","").trim().take(200).takeIf{it.isNotBlank() && it!="null"},
            imagePath(j.optString("poster_path","")))
    }.distinctBy{it.id}
}
/** All API requests share one bounded, non-redirecting transport and rate-limit gate. */
internal sealed interface ApiOutcome {
    data class Data(val json:JSONObject):ApiOutcome
    data class Backoff(val seconds:Long):ApiOutcome
    data object Rejected:ApiOutcome
    data object Failed:ApiOutcome
}
internal fun tokenValid(token:String)=token.isNotBlank() && token.length<=4096 && token.all{it>' ' && it<='~'}
internal fun detailUrl(match:Match,language:String,base:HttpUrl="https://api.themoviedb.org/3/".toHttpUrl()):HttpUrl{
    require(match.id.matches(Regex("[1-9][0-9]{0,18}")) && match.kind in setOf("MOVIE","SERIES"))
    require(language.matches(Regex("[a-z]{2}(-[A-Z]{2})?")))
    return base.newBuilder().addPathSegment(if(match.kind=="MOVIE")"movie" else "tv").addPathSegment(match.id)
        .addQueryParameter("language",language)
        .addQueryParameter("append_to_response",if(match.kind=="MOVIE")
            "credits,videos,recommendations,external_ids,release_dates" else "credits,videos,recommendations,external_ids,content_ratings")
        .build()
}
internal class TmdbClient(
    private val base:HttpUrl="https://api.themoviedb.org/3/".toHttpUrl(),
    private val http:OkHttpClient=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(8,TimeUnit.SECONDS).readTimeout(10,TimeUnit.SECONDS).callTimeout(15,TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build(),
    private val traffic:ApiTraffic=if(base.host=="api.themoviedb.org")sharedApiTraffic else ApiTraffic(),
    private val demo:(HttpUrl,String)->ApiOutcome? =DemoMode::answer,
    private val clock:()->Long={System.nanoTime()/1_000_000L}
){
    fun snapshot()=traffic.snapshot(clock())
    private val cancellation=java.util.concurrent.atomic.AtomicLong()
    fun configure(interval:Int)=traffic.configure(interval)
    fun restore(interval:Int)=traffic.restore(interval)
    fun cancel(){cancellation.incrementAndGet();http.dispatcher.cancelAll()}
    @Synchronized private fun request(url:HttpUrl,token:String):ApiOutcome{
        if(!tokenValid(token))return ApiOutcome.Rejected
        // Answered on the device: no waiting, no counting and never a request with the stand-in for a token.
        demo(url,token)?.let{return it}
        if(token==DemoMode.TOKEN)return ApiOutcome.Rejected
        val generation=cancellation.get()
        // Short pacing is a wait, not a failed lookup; cancellation remains prompt.
        while(traffic.paceWait(clock())>0 && traffic.snapshot(clock()).cooldown==0L){
            if(cancellation.get()!=generation || Thread.currentThread().isInterrupted)return ApiOutcome.Failed
            try{Thread.sleep(traffic.paceWait(clock()).coerceIn(1L,100L))}catch(_:InterruptedException){Thread.currentThread().interrupt();return ApiOutcome.Failed}
        }
        if(cancellation.get()!=generation)return ApiOutcome.Failed
        val now=clock()
        val wait=traffic.reserve(now)
        if(wait>0)return ApiOutcome.Backoff(wait)
        return try{
            val request=Request.Builder().url(url).header("Authorization","Bearer "+token)
                .header("Accept","application/json").build()
            http.newCall(request).execute().use{response->
                traffic.response(clock(),response.code,response.header("X-RateLimit-Remaining")?.toIntOrNull(),response.header("Retry-After")?.toLongOrNull())
                when{
                    response.code==429->{
                        val seconds=response.header("Retry-After")?.toLongOrNull()?.coerceIn(1,3600) ?: 60L
                        ApiOutcome.Backoff(seconds)
                    }
                    response.code==401 || response.code==403->ApiOutcome.Rejected
                    !response.isSuccessful->ApiOutcome.Failed
                    else->ApiOutcome.Data(JSONObject(readBounded(response.body ?: throw IOException("Missing response"),if(url.pathSegments.last()=="combined_credits")MAX_CREDITS else MAX_ANSWER).toString(Charsets.UTF_8)))
                }
            }
        }catch(_:Exception){ApiOutcome.Failed}
    }
    /** Explicit setup check; no title, account history or content query. */
    fun checkConnection(token:String):ApiOutcome = request(base.newBuilder().addPathSegment("authentication").build(),token)
    fun search(q:Lookup,token:String):SearchOutcome{
        if(!q.valid())return SearchOutcome.Rejected
        return when(val result=request(searchUrl(q,base),token)){
            is ApiOutcome.Data->runCatching{SearchOutcome.Results(parseMatches(result.json.toString(),q.kind))}.getOrElse{SearchOutcome.Failed}
            is ApiOutcome.Backoff->SearchOutcome.Backoff(result.seconds)
            ApiOutcome.Rejected->SearchOutcome.Rejected
            ApiOutcome.Failed->SearchOutcome.Failed
        }
    }
    /** Fixed origin, allowlisted path segments and encoded parameters only. [version] 4 is used for public lists. */
    fun read(version:Int,path:List<String>,query:Map<String,String>,token:String):ApiOutcome=runCatching{
        require(version in 3..4 && path.size in 1..4 && path.all{it.matches(Regex("[a-z0-9_]{1,40}"))})
        val url=base.newBuilder().encodedPath("/$version/").apply{path.forEach(::addPathSegment);query.forEach{(k,v)->addQueryParameter(k,v)}}.build()
        request(url,token)
    }.getOrElse{ApiOutcome.Failed}
    fun details(match:Match,language:String,token:String):ApiOutcome=
        runCatching{request(detailUrl(match,language,base),token)}.getOrElse{ApiOutcome.Failed}
}
private const val MAX_ANSWER=1024L*1024
/** Everything that was ever made from the work of Shakespeare comes as one answer. */
private const val MAX_CREDITS=4L*1024*1024
internal fun readBounded(body:okhttp3.ResponseBody,limit:Long):ByteArray{
    if(body.contentLength()>limit)throw IOException("Response limit")
    val source=body.source()
    val bytes=okio.Buffer()
    while(true){
        val n=source.read(bytes,minOf(8192L,limit-bytes.size+1))
        if(n<0)break
        if(bytes.size>limit)throw IOException("Response limit")
    }
    return bytes.readByteArray()
}

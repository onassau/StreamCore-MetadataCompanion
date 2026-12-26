package nl.streamcore.metadata.tmdb

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** [version] and [count] of the list in use; [newer] when it was fetched and not the one inside this app. */
internal data class SeriesListState(val enabled:Boolean,val version:Int,val count:Int,val newer:Boolean,val checkedAt:Long)
internal enum class SeriesListResult{UPDATED,CURRENT,FAILED}

/** What is remembered between two checks. */
internal interface SeriesMarks{
    fun text(key:String):String?
    fun save(key:String,value:String?)
}
/**
 * The list of film series, kept up to date without an app update. One public text file is fetched at most once a day.
 * Nothing is sent along. A list that is damaged, older or suspiciously short is refused, so the bundled list always
 * remains as a working base. Contents can only change titles of series, notes and orders; never an address or code.
 */
internal class SeriesList(private val file:File,private val marks:SeriesMarks,private val url:String=URL,private val bundled:FilmSeries=FilmSeries.bundled,private val clock:()->Long=System::currentTimeMillis){
    constructor(context:Context):this(File(context.applicationContext.filesDir,"film-series.txt"),object:SeriesMarks{
        private val prefs=context.applicationContext.getSharedPreferences("film_series",Context.MODE_PRIVATE)
        override fun text(key:String)=prefs.getString(key,null)
        override fun save(key:String,value:String?){prefs.edit().putString(key,value).apply()}
    })
    private fun time(key:String)=marks.text(key)?.toLongOrNull() ?: 0L
    var enabled:Boolean
        get()=marks.text("enabled")!="off"
        set(value){marks.save("enabled",if(value)null else "off")}
    /** Turned off means the list of this app version, also when a newer one was fetched before. */
    fun current():FilmSeries{
        if(!enabled || !file.isFile)return bundled
        val stamp=file.path+":"+file.lastModified()+":"+file.length()
        val known=cached?.takeIf{it.first==stamp}?.second ?: runCatching{FilmSeries.checked(file.readText(),bundled)}.getOrDefault(bundled).also{cached=stamp to it}
        return if(known.version>bundled.version)known else bundled
    }
    fun state()=current().let{SeriesListState(enabled,it.version,it.all.size,it!==bundled,time("checked"))}
    /** Never throws. Without [force] it only asks when the last answer is older than a day, or a failure older than an hour. */
    fun refresh(force:Boolean=false):SeriesListResult=synchronized(lock){update(force)}
    private fun update(force:Boolean):SeriesListResult{
        if(!enabled && !force)return SeriesListResult.CURRENT
        val now=clock()
        if(!force && (now-time("checked") in 0L..DAY || now-time("tried") in 0L..HOUR))return SeriesListResult.CURRENT
        marks.save("tried",now.toString())
        return runCatching{
            val before=current().version
            val request=Request.Builder().url(url).header("Accept","text/plain").apply{if(file.isFile)marks.text("etag")?.let{header("If-None-Match",it)}}.build()
            client.newCall(request).execute().use{r->
                if(r.code!=304){
                    if(!r.isSuccessful)throw java.io.IOException("HTTP "+r.code)
                    val text=readBounded(r.body ?: throw java.io.IOException("Missing response"),FilmSeries.MAX_TEXT.toLong()).toString(Charsets.UTF_8)
                    FilmSeries.checked(text,bundled)
                    val next=File(file.path+".tmp");next.writeText(text);check(next.renameTo(file))
                    marks.save("etag",r.header("ETag")?.take(200))
                }
            }
            marks.save("checked",now.toString())
            if(current().version>before)SeriesListResult.UPDATED else SeriesListResult.CURRENT
        }.getOrDefault(SeriesListResult.FAILED)
    }
    companion object{
        /** The reviewed file of the main branch, the same one that is built into the app. */
        const val URL="https://raw.githubusercontent.com/onassau/StreamCore-MetadataCompanion/main/app/src/main/resources/film-series.txt"
        private val lock=Any()
        private const val HOUR=3_600_000L
        private const val DAY=24*HOUR
        @Volatile private var cached:Pair<String,FilmSeries>?=null
        private val client by lazy{OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(6,TimeUnit.SECONDS).readTimeout(8,TimeUnit.SECONDS).callTimeout(15,TimeUnit.SECONDS).build()}
    }
}

package nl.streamcore.metadata.tmdb

import android.content.Context
import android.net.ConnectivityManager
import nl.streamcore.ipc.ExternalScore
import nl.streamcore.ipc.RatingSourceInfo
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPInputStream

/** Scores in one sorted table of eight bytes per title: number, votes and rating. Looking one up reads about twenty rows. */
internal object ScoreTable{
    /** Fewer titles than this is a damaged or changed file. */
    const val MIN_ROWS=100_000
    private const val MAX_ROWS=6_000_000
    private const val VOTE_BITS=26
    private const val RATING_BITS=7
    private const val LOW_BITS=VOTE_BITS+RATING_BITS
    private val title=Regex("tt([0-9]{1,9})")
    fun number(id:String)=title.matchEntire(id)?.groupValues?.get(1)?.toInt()
    /** Reads the daily file of three columns line by line. A line that does not fit the format is left out. */
    fun read(input:InputStream,minimum:Int=MIN_ROWS):LongArray{
        var rows=LongArray(1_800_000);var count=0
        input.bufferedReader(Charsets.UTF_8).use{reader->
            val head=reader.readLine()?.split('\t')
            if(head!=listOf("tconst","averageRating","numVotes"))throw IOException("Unknown format")
            while(true){
                val line=reader.readLine() ?: break
                val a=line.indexOf('\t');val b=line.indexOf('\t',a+1);if(a<3 || b<0 || !line.startsWith("tt") || a>11)continue
                val id=line.substring(2,a).toIntOrNull() ?: continue
                val rating=line.substring(a+1,b).toDoubleOrNull()?.takeIf{it in 0.0..10.0} ?: continue
                val votes=line.substring(b+1).toIntOrNull()?.takeIf{it>=0} ?: continue
                if(id<0)continue
                if(count==MAX_ROWS)throw IOException("Too long")
                if(count==rows.size)rows=rows.copyOf(minOf(MAX_ROWS,rows.size+rows.size/2))
                rows[count++]=id.toLong().shl(LOW_BITS) or votes.coerceAtMost((1 shl VOTE_BITS)-1).toLong().shl(RATING_BITS) or Math.round(rating*10)
            }
        }
        if(count<minimum)throw IOException("Too short")
        return rows.copyOf(count).also{it.sort()}
    }
    fun write(rows:LongArray,file:File){DataOutputStream(file.outputStream().buffered(64*1024)).use{out->rows.forEach(out::writeLong)}}
    fun find(file:File,ids:List<String>):List<ExternalScore> =RandomAccessFile(file,"r").use{f->
        val size=f.length()/8
        ids.distinct().mapNotNull{id->
            val wanted=number(id)?.toLong() ?: return@mapNotNull null
            var low=0L;var high=size-1
            while(low<=high){
                val middle=(low+high) ushr 1;f.seek(middle*8);val row=f.readLong();val at=row ushr LOW_BITS
                if(at<wanted)low=middle+1 else if(at>wanted)high=middle-1
                else return@mapNotNull ExternalScore(id,(row and ((1L shl RATING_BITS)-1))/10.0,((row ushr RATING_BITS) and ((1L shl VOTE_BITS)-1)).toInt())
            }
            null
        }
    }
}

internal data class ImdbState(val enabled:Boolean=false,val count:Int=0,val fetchedAt:Long=0,val busy:Boolean=false,val failed:Boolean=false)
/**
 * IMDb scores from the daily file that IMDb offers for personal use. Off until the user switches it on. The file holds
 * every title, so IMDb never learns which titles somebody has. Switching off deletes the scores.
 */
internal class ImdbRatings(private val file:File,private val marks:SeriesMarks,private val url:String=URL,private val minimum:Int=ScoreTable.MIN_ROWS,
    private val metered:()->Boolean={false},private val http:OkHttpClient?=null,private val clock:()->Long=System::currentTimeMillis){
    constructor(context:Context):this(File(context.applicationContext.noBackupFilesDir,"imdb-ratings.bin"),object:SeriesMarks{
        private val prefs=context.applicationContext.getSharedPreferences("imdb_ratings",Context.MODE_PRIVATE)
        override fun text(key:String)=prefs.getString(key,null)
        override fun save(key:String,value:String?){prefs.edit().putString(key,value).apply()}
    },metered={context.applicationContext.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered!=false})
    private fun time(key:String)=marks.text(key)?.toLongOrNull() ?: 0L
    var enabled:Boolean
        get()=marks.text("enabled")=="on"
        set(value){
            marks.save("enabled",if(value)"on" else null)
            if(!value)synchronized(files){file.delete();for(key in listOf("checked","tried","etag","revision","failed"))marks.save(key,null)}
        }
    /** Empty until there are scores. */
    fun revision()=if(enabled && file.isFile)marks.text("revision").orEmpty() else ""
    fun state()=ImdbState(enabled,(file.length()/8).toInt(),time("checked"),running.get(),marks.text("failed")!=null)
    fun source()=if(!enabled)null else RatingSourceInfo(ID,"IMDb",NOTICE,NAMESPACE,revision())
    fun find(ids:List<String>):List<ExternalScore> =synchronized(files){if(enabled && file.isFile)ScoreTable.find(file,ids) else emptyList()}
    /** Once a day; over mobile data once a week, because the file is several megabytes. A failure is tried again after an hour. */
    fun due():Boolean{
        val now=clock();if(!enabled || now-time("tried") in 0L..HOUR)return false
        val age=now-time("checked")
        return !file.isFile || age !in 0L..DAY && (age !in 0L..7*DAY || !metered())
    }
    /** Outside the request that asks for it, so nobody waits; one download at a time in this app. */
    fun refreshSoon(){
        if(!due() || !running.compareAndSet(false,true))return
        Thread({try{download()}finally{running.set(false)}},"imdb-ratings").apply{isDaemon=true;start()}
    }
    /** Never throws. False when nothing could be fetched; what is there keeps working. */
    fun refresh():Boolean{
        if(!enabled || !running.compareAndSet(false,true))return false
        return try{download()}finally{running.set(false)}
    }
    private fun download():Boolean{
        marks.save("tried",clock().toString())
        val next=File(file.path+".tmp")
        return runCatching{
            val request=Request.Builder().url(url).header("Accept","*/*").apply{if(file.isFile)marks.text("etag")?.let{header("If-None-Match",it)}}.build()
            (http ?: client).newCall(request).execute().use{r->
                if(r.code!=304){
                    if(!r.isSuccessful)throw IOException("HTTP "+r.code)
                    val body=r.body ?: throw IOException("Missing response")
                    ScoreTable.write(ScoreTable.read(Limited(GZIPInputStream(BufferedInputStream(Limited(body.byteStream(),MAX_FILE)),64*1024),MAX_TEXT),minimum),next)
                    synchronized(files){
                        // Switched off while it was on its way.
                        if(!enabled)throw IOException("Off")
                        check(next.renameTo(file))
                        marks.save("etag",r.header("ETag")?.take(200));marks.save("revision",clock().toString())
                    }
                }
            }
            synchronized(files){if(enabled){marks.save("checked",clock().toString());marks.save("failed",null);marks.save("tried",null)}}
            true
        }.getOrElse{next.delete();if(enabled)marks.save("failed","1");false}
    }
    /** Stops a download that is much larger than the real one. */
    private class Limited(private val input:InputStream,private var left:Long):InputStream(){
        private fun took(n:Int)=n.also{if(it>0){left-=it;if(left<0)throw IOException("Too large")}}
        override fun read()=input.read().also{if(it>=0)took(1)}
        override fun read(b:ByteArray,off:Int,len:Int)=took(input.read(b,off,len))
        override fun close()=input.close()
    }
    companion object{
        const val URL="https://datasets.imdbws.com/title.ratings.tsv.gz"
        const val ID="imdb"
        /** The name that the TMDB answer gives to this identifier. */
        const val NAMESPACE="imdb_id"
        const val NOTICE="Information courtesy of IMDb (https://www.imdb.com). Used with permission."
        private const val HOUR=3_600_000L
        private const val DAY=24*HOUR
        private const val MAX_FILE=64L*1024*1024
        private const val MAX_TEXT=400L*1024*1024
        private val files=Any()
        private val running=AtomicBoolean()
        private val client by lazy{OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).connectTimeout(10,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).callTimeout(10,TimeUnit.MINUTES).build()}
    }
}
/** The sources of scores that are on, best first; the user's own order lives in StreamCore. */
internal object RatingSources{
    const val DEMO="demo-audience"
    const val DEMO_NAMESPACE="demo_id"
    fun all(imdb:RatingSourceInfo?,demo:DemoMetadata?,demoOnly:Boolean):List<RatingSourceInfo> =listOfNotNull(
        imdb?.takeUnless{demoOnly},
        demo?.let{RatingSourceInfo(DEMO,"Demo Publiek",it.notice.take(300),DEMO_NAMESPACE,"1")},
        RatingSourceInfo("own",if(demoOnly)"Demo" else "TMDB",if(demoOnly)"" else TMDB_NOTICE))
}
/** The text that TMDB asks for. */
internal const val TMDB_NOTICE="This application uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB."

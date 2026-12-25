package nl.streamcore.metadata.tmdb

import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** [playlist] indexes byte ranges of the same file; without it a fragmented file cannot be seeked. */
internal data class TrailerMedia(val url:HttpUrl,val height:Int?,val playlist:HttpUrl?=null,
    /** Picture and sound in separate files; [url] is the picture then. */
    val tracks:Pair<TrailerTrack,TrailerTrack>?=null)

internal interface TrailerProvider{
    val id:String
    /** A fixed client name that this source expects, never anything about the device. */
    val agent:String? get()=null
    fun allowed(host:String):Boolean
    fun resolve(http:TrailerHttp,entry:TrailerEntry):TrailerMedia
}
/**
 * A source publishes a public list that is downloaded as a whole and searched on the device: the
 * source never receives a title, year or identifier from the user's catalog.
 */
internal interface IndexedProvider:TrailerProvider{
    fun index(http:TrailerHttp,known:List<TrailerEntry>,cancelled:()->Boolean):List<TrailerEntry>
}
/** Too large for a list. The source sees a title only when [known] has no answer. */
internal interface SearchProvider:TrailerProvider{
    fun known(rows:JSONArray):List<TrailerMatch>
    fun search(http:TrailerHttp,q:TrailerQuery,limit:Int):List<TrailerMatch>
}
private const val MAX_INDEX=20_000
internal const val MAX_TRAILER_SECONDS=15*60
internal const val MAX_TRAILER_BYTES=600L*1024*1024

private fun JSONObject.text(key:String,max:Int)=if(isNull(key))null else optString(key,"").trim().replace(Regex("\\p{Cntrl}+")," ").take(max).takeIf{it.isNotBlank()}
private fun JSONArray?.objects()=if(this==null)emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}
private fun date(value:String?):Long?=value?.takeIf{it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}.*"))}?.let{
    runCatching{SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{timeZone=TimeZone.getTimeZone("UTC");isLenient=false}.parse(it.take(10))?.time}.getOrNull()
}
/** 1080p is enough for a preview; larger files only cost data. */
internal fun preferred(files:List<TrailerMedia>):TrailerMedia? =
    files.filter{(it.height ?: 0)<=1080}.maxByOrNull{it.height ?: 0} ?: files.minByOrNull{it.height ?: Int.MAX_VALUE}

/** One fixed channel of one PeerTube instance. No federation, tracker, WebTorrent or P2P. */
internal class PeerTubeProvider(override val id:String,private val base:HttpUrl,private val channel:String):IndexedProvider{
    override fun allowed(host:String)=host==base.host
    override fun index(http:TrailerHttp,known:List<TrailerEntry>,cancelled:()->Boolean):List<TrailerEntry>{
        val seen=known.associateByTo(linkedMapOf()){it.asset}
        var start=0
        while(start<MAX_INDEX){
            if(cancelled())throw IOException("Cancelled")
            val page=http.json(base.newBuilder().addPathSegments("api/v1/video-channels").addPathSegment(channel).addPathSegment("videos")
                .addQueryParameter("start",start.toString()).addQueryParameter("count","100")
                .addQueryParameter("sort","-publishedAt").build(),::allowed)
            val rows=page.optJSONArray("data").objects()
            val parsed=rows.mapNotNull(::entry)
            // Newest first: a page with known items completes an incremental update.
            val complete=parsed.any{it.asset in seen}
            parsed.forEach{seen[it.asset]=it}
            start+=100
            if(rows.isEmpty() || start>=page.optInt("total",0) || known.isNotEmpty() && complete)break
        }
        return seen.values.toList()
    }
    private fun entry(o:JSONObject):TrailerEntry?{
        val uuid=o.text("uuid",36)?.takeIf{it.matches(Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))} ?: return null
        val seconds=o.optInt("duration",0).takeIf{it>0}
        if(o.optBoolean("nsfw",false) || seconds!=null && seconds>MAX_TRAILER_SECONDS)return null
        return TrailerEntry(id,uuid,o.text("name",160) ?: return null,null,
            date(o.text("originallyPublishedAt",40)) ?: date(o.text("publishedAt",40)),seconds,
            o.optJSONObject("language")?.text("id",3)?.takeIf{it.matches(Regex("[a-z]{2,3}")) && it!="zxx"})
    }
    override fun resolve(http:TrailerHttp,entry:TrailerEntry):TrailerMedia{
        val o=http.json(base.newBuilder().addPathSegments("api/v1/videos").addPathSegment(entry.asset).build(),::allowed)
        if(o.optString("uuid")!=entry.asset)throw IOException("Unexpected video")
        val rows=o.optJSONArray("files").objects()+o.optJSONArray("streamingPlaylists").objects().flatMap{it.optJSONArray("files").objects()}
        return preferred(rows.mapNotNull{f->
            // Separate audio and video tracks cannot be played from one file.
            if(!f.optBoolean("hasAudio",true) || !f.optBoolean("hasVideo",true) || f.optLong("size",0)>MAX_TRAILER_BYTES)return@mapNotNull null
            fun link(key:String,suffix:String)=f.text(key,2000)?.let{runCatching{it.asUrl()}.getOrNull()}
                ?.takeIf{it.isHttps && allowed(it.host) && it.encodedPath.endsWith(suffix)}
            TrailerMedia(link("fileUrl",".mp4") ?: return@mapNotNull null,
                f.optJSONObject("resolution")?.optInt("id",0)?.takeIf{it>0},link("playlistUrl",".m3u8"))
        }) ?: throw IOException("No playable file")
    }
}
/** Trailer collections only, limited to items that are named as a trailer. Never searches for a user's title. */
internal class ArchiveProvider(override val id:String,private val collections:List<String>,
    private val base:HttpUrl="https://archive.org/".asUrl()):IndexedProvider{
    override fun allowed(host:String)=host==base.host || host.endsWith(".archive.org")
    override fun index(http:TrailerHttp,known:List<TrailerEntry>,cancelled:()->Boolean):List<TrailerEntry>{
        val all=linkedMapOf<String,TrailerEntry>()
        var cursor:String?=null
        do{
            if(cancelled())throw IOException("Cancelled")
            val page=http.json(base.newBuilder().addPathSegments("services/search/v1/scrape")
                .addQueryParameter("q","mediatype:movies AND title:(trailer OR teaser) AND ("+collections.joinToString(" OR "){"collection:$it"}+")")
                .addQueryParameter("fields","identifier,title,year,language").addQueryParameter("count","10000")
                .apply{cursor?.let{addQueryParameter("cursor",it)}}.build(),::allowed)
            page.optJSONArray("items").objects().mapNotNull(::entry).forEach{all[it.asset]=it}
            cursor=page.text("cursor",2000)
        }while(cursor!=null && all.size<MAX_INDEX)
        return all.values.toList()
    }
    private fun entry(o:JSONObject):TrailerEntry?{
        val asset=o.text("identifier",100)?.takeIf{it.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*"))} ?: return null
        val year=o.text("year",4)?.toIntOrNull()?.takeIf{it in 1880..2199}
        return TrailerEntry(id,asset,o.text("title",160) ?: return null,year,language=trailerLanguage(o.text("language",20)))
    }
    override fun resolve(http:TrailerHttp,entry:TrailerEntry):TrailerMedia{
        val o=http.json(base.newBuilder().addPathSegment("metadata").addPathSegment(entry.asset).build(),::allowed)
        val meta=o.optJSONObject("metadata") ?: throw IOException("Unavailable")
        if(meta.optString("identifier")!=entry.asset || o.optBoolean("is_dark",false) ||
            meta.optString("access-restricted-item")=="true")throw IOException("Unavailable")
        return preferred(o.optJSONArray("files").objects().mapNotNull{f->
            val name=f.text("name",300)?.takeIf{it.endsWith(".mp4",true)} ?: return@mapNotNull null
            if(f.optString("private")=="true" || (f.optString("size").toLongOrNull() ?: 0L)>MAX_TRAILER_BYTES)return@mapNotNull null
            // Collections occasionally hold a complete film; "length" is seconds or h:mm:ss.
            val length=f.optString("length").split(":").mapNotNull{it.toDoubleOrNull()}.fold(0.0){sum,v->sum*60+v}
            if(length<=0 || length>MAX_TRAILER_SECONDS)return@mapNotNull null
            val url=base.newBuilder().addPathSegment("download").addPathSegment(entry.asset).apply{name.split("/").forEach(::addPathSegment)}.build()
            TrailerMedia(url,f.optString("height").toIntOrNull()?.takeIf{it>0})
        }) ?: throw IOException("No playable file")
    }
}

package nl.streamcore.metadata.tmdb

import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar

/**
 * Video data only. There is no YouTube player, web view, script, account, cookie, visitor identifier, advertisement or
 * Google library, and the addresses in a response that report viewing are never read or called. A refusal by
 * the service is a failure of this source: nothing here tries another identity to get around it.
 *
 * The service does see the IP address and the video that is played. When the metadata service already names
 * the trailers of a title, no search is made at all.
 */
internal class YouTubeProvider(override val id:String,private val base:HttpUrl="https://www.youtube.com/".asUrl(),
    private val media:(String)->Boolean={it.endsWith(".googlevideo.com")},private val now:()->Long=System::currentTimeMillis):SearchProvider{
    private companion object{
        val VIDEO=Regex("[A-Za-z0-9_-]{11}")
        const val AGENT="com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
        const val LIMIT=8L*1024*1024
        /** Fixed values, the same on every device. */
        val web=JSONObject().put("clientName","WEB").put("clientVersion","2.20250312.04.00").put("hl","en").put("gl","US")
        val player=JSONObject().put("clientName","ANDROID_VR").put("clientVersion","1.62.27").put("deviceMake","Oculus").put("deviceModel","Quest 3")
            .put("osName","Android").put("osVersion","12L").put("androidSdkVersion",32).put("hl","en").put("gl","US")
    }
    override val agent get()=AGENT
    override fun allowed(host:String)=host==base.host || media(host)
    private fun call(http:TrailerHttp,name:String,client:JSONObject,body:JSONObject,agent:String?)=http.post(
        base.newBuilder().addPathSegments("youtubei/v1").addPathSegment(name).addQueryParameter("prettyPrint","false").build(),{it==base.host},
        body.put("context",JSONObject().put("client",client)).toString(),agent,LIMIT)

    /** Videos that the metadata service lists for exactly this title. */
    override fun known(rows:JSONArray):List<TrailerMatch>{
        val types=mapOf("Trailer" to "trailer","Teaser" to "teaser","Featurette" to "featurette","Clip" to "clip")
        return (0 until minOf(rows.length(),60)).mapNotNull{rows.optJSONObject(it)}.mapNotNull{o->
            val key=o.optString("key").takeIf{VIDEO.matches(it) && o.optString("site")=="YouTube"} ?: return@mapNotNull null
            val name=clean(o.optString("name")) ?: return@mapNotNull null
            o.optBoolean("official",false) to TrailerMatch(TrailerEntry(id,key,name,language=o.optString("iso_639_1").takeIf{it.matches(Regex("[a-z]{2}")) && it!="xx"}),types[o.optString("type")] ?: return@mapNotNull null,null,null)
        }.distinctBy{it.second.entry.asset}.sortedWith(compareBy({types.values.indexOf(it.second.type)},{!it.first})).map{it.second}
    }
    override fun search(http:TrailerHttp,q:TrailerQuery,limit:Int):List<TrailerMatch>{
        // The first title is the one on screen; the last one is usually the original title.
        for(title in listOf(q.titles.first(),q.titles.last()).distinct()){
            val found=videos(call(http,"search",web,JSONObject().put("query",listOfNotNull(title,q.year?.toString(),"official trailer").joinToString(" ")).put("params","EgIQAQ=="),null))
                .mapNotNull{matchUpload(q,it)}.distinctBy{it.entry.asset}
            if(found.isNotEmpty())return found.sortedWith(compareBy({it.year!=q.year},{if(it.type=="trailer")0 else 1})).take(limit)
        }
        return emptyList()
    }
    private fun clean(value:String)=value.replace(Regex("\\p{Cntrl}+")," ").trim().take(160).takeIf{it.isNotBlank()}
    /** Uploads of verified channels only: studios, distributors and well-known trailer channels. */
    private fun videos(o:JSONObject):List<TrailerEntry>{
        val result=mutableListOf<TrailerEntry>()
        fun visit(v:Any?,depth:Int){
            if(depth>40 || result.size>=40)return
            when(v){
                is JSONArray->for(i in 0 until v.length())visit(v.opt(i),depth+1)
                is JSONObject->for(k in v.keys())if(k=="videoRenderer")v.optJSONObject(k)?.let(::entry)?.let(result::add) else visit(v.opt(k),depth+1)
            }
        }
        visit(o.opt("contents"),0);return result
    }
    private fun entry(o:JSONObject):TrailerEntry?{
        val key=o.optString("videoId").takeIf(VIDEO::matches) ?: return null
        val badges=o.optJSONArray("ownerBadges") ?: return null
        if((0 until badges.length()).none{badges.optJSONObject(it)?.optJSONObject("metadataBadgeRenderer")?.optString("style")=="BADGE_STYLE_TYPE_VERIFIED"})return null
        val runs=o.optJSONObject("title")?.optJSONArray("runs") ?: return null
        val name=clean((0 until runs.length()).joinToString(""){runs.optJSONObject(it)?.optString("text").orEmpty()}) ?: return null
        val seconds=o.optJSONObject("lengthText")?.optString("simpleText").orEmpty().split(":").mapNotNull{it.toIntOrNull()}.fold(0){s,v->s*60+v}
        // Live streams have no length; compilations and full films are longer than any trailer.
        if(seconds !in 10..6*60)return null
        val age=Regex("([0-9]+) (year|month|week|day|hour|minute|second)s? ago").find(o.optJSONObject("publishedTimeText")?.optString("simpleText").orEmpty())
        val days=age?.let{it.groupValues[1].toLong()*when(it.groupValues[2]){"year"->365L;"month"->30L;"week"->7L;"day"->1L;else->0L}}
        return TrailerEntry(id,key,name,null,days?.let{now()-it*86_400_000L},seconds)
    }
    override fun resolve(http:TrailerHttp,entry:TrailerEntry):TrailerMedia{
        val o=call(http,"player",player,JSONObject().put("videoId",entry.asset),AGENT)
        if(o.optJSONObject("playabilityStatus")?.optString("status")!="OK")throw IOException("Refused by the source")
        val detail=o.optJSONObject("videoDetails");val length=detail?.optString("lengthSeconds")?.toIntOrNull() ?: 0
        if(detail?.optString("videoId")!=entry.asset || length !in 1..MAX_TRAILER_SECONDS || detail.optBoolean("isLive",false))throw IOException("Unexpected video")
        val data=o.optJSONObject("streamingData") ?: throw IOException("No playable file")
        fun rows(key:String)=data.optJSONArray(key).let{a->if(a==null)emptyList() else (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
        fun link(f:JSONObject)=runCatching{f.getString("url").asUrl()}.getOrNull()?.takeIf{it.isHttps && media(it.host) || !base.isHttps && media(it.host)}
        fun track(f:JSONObject):TrailerTrack?{
            val init=f.optJSONObject("initRange")?.optString("end")?.toIntOrNull() ?: return null;val index=f.optJSONObject("indexRange")?.optString("end")?.toIntOrNull() ?: return null
            val codec=Regex("codecs=\"((?:avc1|mp4a)\\.[A-Za-z0-9.]{1,20})\"").find(f.optString("mimeType"))?.groupValues?.get(1) ?: return null
            if(init !in 1..65_536 || index !in init+1..262_144 || f.optString("contentLength").toLongOrNull()?.let{it>MAX_TRAILER_BYTES}==true)return null
            return TrailerTrack(link(f) ?: return null,init,index,codec,f.optInt("bitrate",0).coerceAtLeast(1),f.optInt("width",0),f.optInt("height",0))
        }
        val tracks=rows("adaptiveFormats")
        val video=tracks.filter{it.optString("mimeType").startsWith("video/mp4")}.mapNotNull(::track).filter{it.height in 1..1080}.maxWithOrNull(compareBy({it.height},{it.bitrate}))
        val audio=tracks.filter{it.optString("mimeType").startsWith("audio/mp4") && it.optJSONObject("audioTrack")?.optBoolean("audioIsDefault",true)!=false}.mapNotNull(::track).maxByOrNull{it.bitrate}
        if(video!=null && audio!=null)return TrailerMedia(video.url,video.height,tracks=video to audio)
        return preferred(rows("formats").filter{it.optString("mimeType").startsWith("video/mp4")}.mapNotNull{f->link(f)?.let{TrailerMedia(it,f.optInt("height",0).takeIf{h->h>0})}}) ?: throw IOException("No playable file")
    }
}
private val parts=Regex("\\s*[|•()\\[\\]]\\s*|\\s+[-–—]\\s+")
private val maker=Regex("^.{0,40}?\\b(?:studios?|pictures)['’]s?\\s+",RegexOption.IGNORE_CASE)
private val sequel=Regex("(?:part|chapter|volume|vol|book|episode)|[0-9]{1,2}|ii|iii|iv|v|vi")
private val unrelated=setOf("reaction","review","breakdown","explained","explain","fan","fanmade","concept","parody","recap","gameplay","game","soundtrack","music","song","theme","edit","analysis","easter","eggs","ending","honest","mashup","compilation","trailers","lego","behind","interview","vs")
/** One complete part of the name must be the title; the rest may only describe it. Without a year in the name, the upload must fall around the release. */
internal fun matchUpload(q:TrailerQuery,entry:TrailerEntry):TrailerMatch?{
    val wantedYear=q.year ?: return null;val all=titleTokens(entry.name);val wanted=q.titles.map(::titleTokens).filter{it.isNotEmpty()}
    if("trailer" !in all && "teaser" !in all)return null
    val segments=entry.name.split(parts).filter{it.isNotBlank()}
    val at=segments.indexOfFirst{s->listOf(s,s.replace(maker,"")).any{f->wanted.any{w->descriptiveAround(titleTokens(f),w)}}};if(at<0)return null
    val own=wanted.flatten().toSet();val other=segments.filterIndexed{i,_->i!=at}.map(::titleTokens)
    if(all.any{it in unrelated && it !in own} || other.any{it.firstOrNull()?.matches(sequel)==true})return null
    val season=all.indexOf("season").takeIf{it>=0}?.let{all.getOrNull(it+1)?.toIntOrNull()?.takeIf{n->n in 0..99}}
    if(q.kind=="MOVIE" && "season" in all && "season" !in own)return null
    val named=all.lastOrNull{it.matches(Regex("(?:19|20)[0-9]{2}")) && it !in own}?.toInt()
    val uploaded=entry.published?.let{Calendar.getInstance().apply{timeInMillis=it}.get(Calendar.YEAR)}
    val fits=if(q.kind=="SERIES")(named ?: uploaded ?: return null)>=wantedYear-1 else if(named!=null)named in wantedYear-1..wantedYear+1 else uploaded!=null && uploaded in wantedYear-2..wantedYear+1
    return if(fits)TrailerMatch(entry,trailerType(all.map{if(it=="trailers")"trailer" else it}),season,named) else null
}

/** A separate picture or sound file. [init] and [index] are the last bytes of its header and of its table of fragments. */
internal data class TrailerTrack(val url:HttpUrl,val init:Int,val index:Int,val codec:String,val bitrate:Int,val width:Int,val height:Int)

/** The table of fragments of one MP4 file as a local playlist; every entry refers to the local stream. */
internal fun fragmentPlaylist(head:ByteArray,init:Int,size:Long,file:String):String?=runCatching{
    val b=java.nio.ByteBuffer.wrap(head);b.position(init+1)
    val start=b.position();val length=b.int;require(b.int==0x73696478 && length in 32..head.size-start)
    val version=b.int ushr 24;b.int;val scale=(b.int.toLong() and 0xffffffffL).also{require(it>0)}
    val first=if(version==0){b.int;b.int.toLong() and 0xffffffffL}else{b.long;b.long}
    b.short;val count=b.short.toInt() and 0xffff;require(count in 1..2000 && first in 0..size)
    var at=start+length+first
    val rows=List(count){
        val bytes=b.int;require(bytes>0);val seconds=(b.int.toLong() and 0xffffffffL)/scale.toDouble();b.int;require(seconds>0 && seconds<=60)
        Triple(seconds,bytes,at).also{at+=bytes;require(at<=size)}
    }
    buildString{
        append("#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-TARGETDURATION:").append(kotlin.math.ceil(rows.maxOf{it.first}).toInt())
        append("\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-MAP:URI=\"$file\",BYTERANGE=\"${init+1}@0\"\n")
        for((seconds,bytes,offset) in rows)append("#EXTINF:").append(String.format(java.util.Locale.ROOT,"%.6f",seconds)).append(",\n#EXT-X-BYTERANGE:$bytes@$offset\n$file\n")
        append("#EXT-X-ENDLIST\n")
    }
}.getOrNull()
/** Joins picture and sound for a player that only knows the local names. */
internal fun trackPlaylist(video:TrailerTrack,audio:TrailerTrack,videoList:String,audioList:String)=buildString{
    append("#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-INDEPENDENT-SEGMENTS\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"a\",NAME=\"a\",DEFAULT=YES,AUTOSELECT=YES,URI=\"$audioList\"\n")
    append("#EXT-X-STREAM-INF:BANDWIDTH=${video.bitrate.toLong()+audio.bitrate},CODECS=\"${video.codec},${audio.codec}\"")
    if(video.width>0)append(",RESOLUTION=${video.width}x${video.height}")
    append(",AUDIO=\"a\"\n$videoList\n")
}

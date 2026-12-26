package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/**
 * Additive, separately authorized extras capability. Identical source in both independent APKs.
 * Results never contain a URL. OPEN returns a temporary content URI owned by the extension, so the
 * host plays bytes streamed by the extension and never connects to a third-party video server.
 * With `link.v1` an extension may also offer videos that open in another app. Only a host that names this
 * feature in STATUS and SEARCH receives them. OPEN then returns an opaque, immutable PendingIntent of the
 * extension instead of a stream: the host can start it, but never receives the address.
 */
object ExtrasWire{
    const val SEARCH=9
    const val OPEN=10
    /** Cancels extras work of this client and withdraws every stream it was granted. */
    const val RELEASE=11
    const val FEATURES="features"
    const val FEATURE_STREAM="stream.v1"
    const val FEATURE_LINK="link.v1"
    const val LINK="link"
    const val MAX_TITLES=4
    const val MAX_VIDEOS=12
    const val MAX_JSON=16*1024
    val TYPES=setOf("trailer","teaser","clip","featurette","spot")
    /** Outcome per source: a failure is never presented as "no result". */
    val OUTCOMES=setOf("ok","none","failed")
}
data class ExtrasVideo(val ref:String,val source:String,val title:String,val type:String,
    val language:String?=null,val season:Int?=null,val seconds:Int?=null,
    /** Opens in another app, outside the host. */
    val external:Boolean=false){
    fun valid()=MetadataWire.validId(ref) && source.matches(Regex("[a-z0-9][a-z0-9._-]{0,63}")) &&
        title.isNotBlank() && title.length<=160 && !title.any{it.isISOControl()} && type in ExtrasWire.TYPES &&
        (language==null || language.matches(Regex("[a-z]{2,3}"))) &&
        (season==null || season in 0..999) && (seconds==null || seconds in 1..3600)
}
data class ExtrasResult(val videos:List<ExtrasVideo>,val outcomes:Map<String,String>)
object ExtrasResultCodec{
    private val fields=setOf("ref","source","title","type","language","season","seconds")
    private fun validate(r:ExtrasResult){
        require(r.videos.size<=ExtrasWire.MAX_VIDEOS && r.videos.all{it.valid()} && r.videos.distinctBy{it.ref}.size==r.videos.size)
        require(r.outcomes.size<=ExtrasProviderCodec.MAX_PROVIDERS && r.outcomes.values.all{it in ExtrasWire.OUTCOMES})
        require(r.videos.all{it.source in r.outcomes})
    }
    fun encode(r:ExtrasResult):String{
        validate(r)
        return JSONObject().put("videos",JSONArray(r.videos.map{v->
            JSONObject().put("ref",v.ref).put("source",v.source).put("title",v.title).put("type",v.type)
                .put("language",v.language ?: JSONObject.NULL).put("season",v.season ?: JSONObject.NULL)
                .put("seconds",v.seconds ?: JSONObject.NULL).apply{if(v.external)put("external",true)}
        })).put("outcomes",JSONObject(r.outcomes)).toString().also{require(it.length<=ExtrasWire.MAX_JSON)}
    }
    fun decode(raw:String):ExtrasResult{
        require(raw.length<=ExtrasWire.MAX_JSON)
        val root=JSONObject(raw)
        val rows=root.getJSONArray("videos")
        require(rows.length()<=ExtrasWire.MAX_VIDEOS)
        val videos=(0 until rows.length()).map{i->
            val o=rows.getJSONObject(i)
            require((o.keys().asSequence().toSet()-"external")==fields)
            ExtrasVideo(o.getString("ref"),o.getString("source"),o.getString("title"),o.getString("type"),
                if(o.isNull("language"))null else o.getString("language"),
                if(o.isNull("season"))null else o.getInt("season"),
                if(o.isNull("seconds"))null else o.getInt("seconds"),
                o.has("external") && o.getBoolean("external"))
        }
        val outcomes=root.getJSONObject("outcomes").let{o->o.keys().asSequence().associateWith{o.getString(it)}}
        return ExtrasResult(videos,outcomes).also(::validate)
    }
}

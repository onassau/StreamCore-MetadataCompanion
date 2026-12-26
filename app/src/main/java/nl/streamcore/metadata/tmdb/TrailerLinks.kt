package nl.streamcore.metadata.tmdb

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * A service whose trailers only open outside StreamCore, in its own app or the browser. This app never
 * contacts the service: the metadata service names the videos and [property] of the public Wikidata
 * catalog says how a link to one is written. No address of the service is part of this app.
 */
internal class LinkSource(val id:String,private val site:String,val property:String,private val key:Regex){
    /** Videos that the metadata service lists for exactly this title. */
    fun known(rows:JSONArray):List<TrailerMatch>{
        val types=mapOf("Trailer" to "trailer","Teaser" to "teaser","Featurette" to "featurette","Clip" to "clip")
        return (0 until minOf(rows.length(),60)).mapNotNull{rows.optJSONObject(it)}.mapNotNull{o->
            val asset=o.optString("key").takeIf{key.matches(it) && o.optString("site")==site} ?: return@mapNotNull null
            val name=o.optString("name").replace(Regex("\\p{Cntrl}+")," ").trim().take(160).ifBlank{return@mapNotNull null}
            val language=o.optString("iso_639_1").takeIf{it.matches(Regex("[a-z]{2}")) && it!="xx"}
            o.optBoolean("official",false) to TrailerMatch(TrailerEntry(id,asset,name,language=language),types[o.optString("type")] ?: return@mapNotNull null,null,null)
        }.distinctBy{it.second.entry.asset}.sortedWith(compareBy({types.values.indexOf(it.second.type)},{!it.first})).map{it.second}
    }
    /**
     * The one preferred format. The catalog is publicly editable, so a format is only accepted when it is
     * plain HTTPS on a domain that carries the name which the metadata service gives to this service.
     */
    fun format(claims:JSONObject):String?{
        val rows=claims.optJSONObject("claims")?.optJSONArray(LinkFormats.FORMATTER) ?: return null
        return (0 until rows.length()).mapNotNull{rows.optJSONObject(it)}.filter{it.optString("rank")=="preferred"}
            .mapNotNull{it.optJSONObject("mainsnak")?.optJSONObject("datavalue")?.opt("value") as? String}
            .singleOrNull()?.takeIf{link(it,null)!=null}
    }
    /** Null [asset] only checks the format. */
    fun link(format:String,asset:String?):HttpUrl?{
        if(format.length>200 || format.split(SLOT).size!=2 || asset!=null && !key.matches(asset))return null
        val url=format.replace(SLOT,asset ?: "x").toHttpUrlOrNull() ?: return null
        val domain=url.host.split(".").let{it.getOrNull(it.size-2)}
        return url.takeIf{it.isHttps && it.port==443 && it.username.isEmpty() && it.password.isEmpty() &&
            format.substringBefore(SLOT).removePrefix("https://").contains("/") && domain==site.lowercase()}
    }
    private companion object{const val SLOT="\$1"}
}
/** Link formats change rarely: fetched on first use and once a month, the last good one is kept. */
internal class LinkFormats(context:Context,private val base:HttpUrl="https://www.wikidata.org/".asUrl()){
    companion object{
        const val FORMATTER="P1630"
        // The catalog refuses clients without a name. The same on every device.
        const val AGENT="MetadataCompanion (Android)"
        private const val MONTH=30*86_400_000L
        private const val RETRY=15*60_000L
        private val failed=java.util.concurrent.ConcurrentHashMap<String,Long>()
        fun retry()=failed.clear()
    }
    private val prefs=context.getSharedPreferences("trailer_link_formats",Context.MODE_PRIVATE)
    fun read(source:LinkSource):String?=prefs.getString("format_"+source.id,null)?.takeIf{source.link(it,null)!=null}
    fun url(source:LinkSource):HttpUrl=base.newBuilder().addPathSegments("w/api.php").addQueryParameter("action","wbgetclaims")
        .addQueryParameter("entity",source.property).addQueryParameter("property",FORMATTER).addQueryParameter("format","json").build()
    fun get(source:LinkSource,http:TrailerHttp,force:Boolean=false):String{
        val now=System.currentTimeMillis();val old=read(source)
        if(!force && old!=null && now-prefs.getLong("fetched_"+source.id,0L) in 0 until MONTH)return old
        if(!force && SystemClock.elapsedRealtime()<(failed[source.id] ?: 0L))return old ?: throw IllegalStateException("Unavailable")
        return try{
            val found=checkNotNull(source.format(http.json(url(source)){it==base.host}))
            prefs.edit().putString("format_"+source.id,found).putLong("fetched_"+source.id,now).apply();failed.remove(source.id)
            found
        }catch(e:Exception){
            failed[source.id]=SystemClock.elapsedRealtime()+RETRY
            if(force)throw e
            old ?: throw e
        }
    }
}
/**
 * Android decides what opens: the service's own app when it handles the link, otherwise the browser. The
 * host can only start it; the address stays in this app and cannot be changed.
 */
internal fun externalView(context:Context,url:HttpUrl):PendingIntent=PendingIntent.getActivity(context,0,
    Intent(Intent.ACTION_VIEW,Uri.parse(url.toString())).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)

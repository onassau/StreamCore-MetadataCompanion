package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/**
 * Additive, versioned capability for subtitles from other sources than the stream itself. Identical source in both
 * independent APKs. The host sends what identifies a title and the wished languages, never the name or address of a
 * stream. It gets a list with opaque references, and for one reference the text of the subtitles: never an address.
 * A source that is switched off in the extension is not mentioned at all.
 */
object SubtitlesWire{
    /** Sources that are on, in the order of the extension. */
    const val STATUS=25
    const val SEARCH=26
    /** The text of one offer. A reference is valid as long as the connection that got it. */
    const val FETCH=27
    const val FEATURES="features"
    const val FEATURE="subtitles.v1"
    const val MAX_SOURCES=8
    const val MAX_LANGUAGES=4
    const val MAX_TITLES=4
    const val MAX_OFFERS=80
    const val MAX_JSON=128*1024
    /** Gzip of UTF-8 text in SRT or WebVTT; both limits hold. */
    const val MAX_PACKED=512*1024
    const val MAX_TEXT=2*1024*1024
    val sourceId=Regex("[a-z0-9][a-z0-9._-]{0,63}")
    /** ISO 639 in small letters, with a country only where it is another translation, such as pt-BR. */
    val language=Regex("[a-z]{2,3}(-[A-Z]{2})?")
    val externalId=Regex("[A-Za-z0-9._-]{1,64}")
    /** Outcome per source: a failure is never presented as "no result". [LIMIT]: used up for now. [ACCOUNT]: refused what was filled in. */
    const val OK="ok"
    const val NONE="none"
    const val FAILED="failed"
    const val LIMIT="limit"
    const val ACCOUNT="account"
    val OUTCOMES=setOf(OK,NONE,FAILED,LIMIT,ACCOUNT)
    fun validText(value:String,max:Int)=value.length<=max && value.none{it.isISOControl()}
}
/** [ready]: false when something still has to be filled in there. [remaining]: what may be fetched today, when known. */
data class SubtitleSourceInfo(val id:String,val label:String,val notice:String,val ready:Boolean,val remaining:Int?=null){
    fun valid()=SubtitlesWire.sourceId.matches(id) && label.isNotBlank() && SubtitlesWire.validText(label,60) && SubtitlesWire.validText(notice,300) &&
        (remaining==null || remaining in 0..1_000_000)
}
/** [externalId] is the identifier that this extension gave the film or series earlier, with its [namespace]. */
data class SubtitleQuery(val titles:List<String>,val kind:String,val year:Int?,val season:Int?,val episode:Int?,val languages:List<String>,
    val namespace:String="",val externalId:String=""){
    fun valid()=titles.size in 1..SubtitlesWire.MAX_TITLES && titles.all{it.isNotBlank() && SubtitlesWire.validText(it,200)} && (year==null || year in 1800..2199) &&
        (kind=="MOVIE" && season==null && episode==null || kind=="EPISODE" && season in 0..999 && episode in 0..9999) &&
        languages.size in 1..SubtitlesWire.MAX_LANGUAGES && languages.all{SubtitlesWire.language.matches(it)} && languages.distinct().size==languages.size &&
        namespace.isEmpty()==externalId.isEmpty() && (namespace.isEmpty() || SubtitlesWire.externalId.matches(namespace) && SubtitlesWire.externalId.matches(externalId))
}
/** [hearing]: with sounds and speakers described. [forced]: only the parts in another language. [machine]: not translated by a person. */
data class SubtitleOffer(val ref:String,val source:String,val language:String,val release:String,val hearing:Boolean=false,val forced:Boolean=false,
    val machine:Boolean=false,val downloads:Int?=null){
    fun valid()=MetadataWire.validId(ref) && SubtitlesWire.sourceId.matches(source) && SubtitlesWire.language.matches(language) &&
        SubtitlesWire.validText(release,200) && (downloads==null || downloads>=0)
}
data class SubtitleOffers(val offers:List<SubtitleOffer>,val outcomes:Map<String,String>)
/** Bounded; an invalid or duplicate value rejects the complete answer. */
object SubtitlesCodec{
    fun sources(rows:List<SubtitleSourceInfo>):String{
        require(rows.size<=SubtitlesWire.MAX_SOURCES && rows.all{it.valid()} && rows.distinctBy{it.id}.size==rows.size)
        return JSONArray(rows.map{s->JSONObject().put("id",s.id).put("label",s.label).put("notice",s.notice).put("ready",s.ready).apply{s.remaining?.let{put("remaining",it)}}}).toString()
    }
    fun sources(raw:String):List<SubtitleSourceInfo>{
        require(raw.length<=SubtitlesWire.MAX_JSON);val a=JSONArray(raw);require(a.length()<=SubtitlesWire.MAX_SOURCES)
        return (0 until a.length()).map{i->a.getJSONObject(i).let{SubtitleSourceInfo(it.getString("id"),it.getString("label"),it.getString("notice"),it.getBoolean("ready"),if(it.has("remaining"))it.getInt("remaining") else null)}}.also{sources(it)}
    }
    fun query(q:SubtitleQuery):String{
        require(q.valid())
        return JSONObject().put("titles",JSONArray(q.titles)).put("kind",q.kind).put("languages",JSONArray(q.languages)).put("namespace",q.namespace).put("externalId",q.externalId).apply{
            q.year?.let{put("year",it)};q.season?.let{put("season",it)};q.episode?.let{put("episode",it)}
        }.toString()
    }
    fun query(raw:String):SubtitleQuery{
        require(raw.length<=8192);val o=JSONObject(raw)
        fun list(key:String)=o.getJSONArray(key).let{a->require(a.length()<=8);(0 until a.length()).map(a::getString)}
        fun number(key:String)=if(o.has(key))o.getInt(key) else null
        return SubtitleQuery(list("titles"),o.getString("kind"),number("year"),number("season"),number("episode"),list("languages"),o.getString("namespace"),o.getString("externalId")).also{require(it.valid())}
    }
    private fun check(r:SubtitleOffers){
        require(r.offers.size<=SubtitlesWire.MAX_OFFERS && r.offers.all{it.valid()} && r.offers.distinctBy{it.ref}.size==r.offers.size)
        require(r.outcomes.size<=SubtitlesWire.MAX_SOURCES && r.outcomes.all{(id,o)->SubtitlesWire.sourceId.matches(id) && o in SubtitlesWire.OUTCOMES} && r.offers.all{it.source in r.outcomes})
    }
    fun offers(r:SubtitleOffers):String{
        check(r)
        return JSONObject().put("offers",JSONArray(r.offers.map{o->
            JSONObject().put("ref",o.ref).put("source",o.source).put("language",o.language).put("release",o.release).apply{
                if(o.hearing)put("hearing",true);if(o.forced)put("forced",true);if(o.machine)put("machine",true);o.downloads?.let{put("downloads",it)}
            }
        })).put("outcomes",JSONObject(r.outcomes)).toString().also{require(it.length<=SubtitlesWire.MAX_JSON)}
    }
    fun offers(raw:String):SubtitleOffers{
        require(raw.length<=SubtitlesWire.MAX_JSON);val root=JSONObject(raw);val a=root.getJSONArray("offers");require(a.length()<=SubtitlesWire.MAX_OFFERS)
        return SubtitleOffers((0 until a.length()).map{i->a.getJSONObject(i).let{
            SubtitleOffer(it.getString("ref"),it.getString("source"),it.getString("language"),it.getString("release"),it.optBoolean("hearing"),it.optBoolean("forced"),it.optBoolean("machine"),if(it.has("downloads"))it.getInt("downloads") else null)
        }},root.getJSONObject("outcomes").let{o->o.keys().asSequence().associateWith{o.getString(it)}}).also(::check)
    }
    fun pack(text:String):ByteArray{
        val raw=text.toByteArray(Charsets.UTF_8);require(raw.size in 1..SubtitlesWire.MAX_TEXT)
        val out=java.io.ByteArrayOutputStream();java.util.zip.GZIPOutputStream(out).use{it.write(raw)}
        return out.toByteArray().also{require(it.size<=SubtitlesWire.MAX_PACKED)}
    }
    fun unpack(packed:ByteArray):String{
        require(packed.size in 1..SubtitlesWire.MAX_PACKED)
        val out=java.io.ByteArrayOutputStream();val part=ByteArray(16*1024)
        java.util.zip.GZIPInputStream(packed.inputStream()).use{while(true){val n=it.read(part);if(n<0)break;out.write(part,0,n);require(out.size()<=SubtitlesWire.MAX_TEXT)}}
        return out.toByteArray().toString(Charsets.UTF_8)
    }
}

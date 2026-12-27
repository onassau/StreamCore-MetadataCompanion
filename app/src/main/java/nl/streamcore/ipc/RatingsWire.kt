package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/**
 * Additive, versioned capability for scores from other sources than the record itself. Identical source in both
 * independent APKs. The host sends only opaque identifiers that this extension gave it earlier with a title.
 * A source that is switched off in the extension is not mentioned at all.
 */
object RatingsWire{
    /** Sources that are on, best first. */
    const val STATUS=22
    /** Scores of one source for up to [MAX_IDS] identifiers. An identifier without a score is left out. */
    const val LOOKUP=23
    const val FEATURES="features"
    const val FEATURE="ratings.v1"
    const val MAX_SOURCES=8
    const val MAX_IDS=200
    const val MAX_JSON=64*1024
    val sourceId=Regex("[a-z0-9][a-z0-9._-]{0,63}")
    val externalId=Regex("[A-Za-z0-9._-]{1,64}")
    fun validText(value:String,max:Int)=value.length<=max && value.none{it.isISOControl()}
}
/**
 * [namespace]: which identifier of a title this source knows; empty when the score inside the title is its own.
 * [revision] changes when the scores do, and is empty as long as there are none to ask for.
 */
data class RatingSourceInfo(val id:String,val label:String,val notice:String,val namespace:String="",val revision:String=""){
    val own get()=namespace.isEmpty()
    fun valid()=RatingsWire.sourceId.matches(id) && label.isNotBlank() && RatingsWire.validText(label,60) && RatingsWire.validText(notice,300) &&
        (namespace.isEmpty() || RatingsWire.externalId.matches(namespace)) && RatingsWire.validText(revision,64)
}
data class ExternalScore(val id:String,val rating:Double,val votes:Int){
    fun valid()=RatingsWire.externalId.matches(id) && rating.isFinite() && rating in 0.0..10.0 && votes>=0
}
/** Bounded; an invalid or duplicate value rejects the complete answer. */
object RatingsCodec{
    private fun <T> rows(raw:String,max:Int,read:(JSONObject)->T):List<T>{
        require(raw.length<=RatingsWire.MAX_JSON);val a=JSONArray(raw);require(a.length()<=max)
        return (0 until a.length()).map{read(a.getJSONObject(it))}
    }
    fun sources(rows:List<RatingSourceInfo>):String{
        require(rows.size<=RatingsWire.MAX_SOURCES && rows.all{it.valid()} && rows.distinctBy{it.id}.size==rows.size)
        return JSONArray(rows.map{JSONObject().put("id",it.id).put("label",it.label).put("notice",it.notice).put("namespace",it.namespace).put("revision",it.revision)}).toString()
    }
    fun sources(raw:String):List<RatingSourceInfo> = rows(raw,RatingsWire.MAX_SOURCES){
        RatingSourceInfo(it.getString("id"),it.getString("label"),it.getString("notice"),it.getString("namespace"),it.getString("revision"))
    }.also{sources(it)}
    fun scores(rows:List<ExternalScore>):String{
        require(rows.size<=RatingsWire.MAX_IDS && rows.all{it.valid()} && rows.distinctBy{it.id}.size==rows.size)
        return JSONArray(rows.map{JSONObject().put("id",it.id).put("rating",it.rating).put("votes",it.votes)}).toString()
    }
    fun scores(raw:String):List<ExternalScore> = rows(raw,RatingsWire.MAX_IDS){ExternalScore(it.getString("id"),it.getDouble("rating"),it.getInt("votes"))}.also{scores(it)}
}

package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/**
 * Additive, versioned capability for the work of one person. Identical source in both independent APKs.
 * With it, a credit inside a title also carries an opaque reference and an artwork key of the person. The host sends
 * back only that reference, and compares the answer with its own catalog itself.
 */
object PeopleWire{
    /** The films and series of one person, each once, best known first. */
    const val WORK=24
    /** Named in the capabilities of STATUS, so the host knows that its stored titles can be completed. */
    const val CAPABILITY="people"
    /** Optional field of an artwork request: small portraits instead of posters. */
    const val PORTRAIT="portrait"
    const val MAX_TITLES=300
    const val MAX_ROLES=6
    const val MAX_JSON=256*1024
    val reference=Regex("[A-Za-z0-9._-]{1,64}")
}
/** [released] is a complete date or null when it is not known; then the title is not out yet, as far as anyone knows. */
data class PersonTitle(val externalId:String,val kind:String,val title:String,val originalTitle:String?=null,val year:Int?=null,
    val released:String?=null,val poster:String?=null,val roles:List<String> = emptyList()){
    fun valid()=PeopleWire.reference.matches(externalId) && kind in setOf("MOVIE","SERIES") && title.isNotBlank() && ListsWire.validText(title,200) &&
        (originalTitle==null || originalTitle.isNotBlank() && ListsWire.validText(originalTitle,200)) && (year==null || year in 1800..2199) &&
        (released==null || released.matches(day)) && (poster==null || ListsWire.validRef(poster) && poster.length<=200) &&
        roles.size<=PeopleWire.MAX_ROLES && roles.all{it.isNotBlank() && ListsWire.validText(it,120)}
    private companion object{val day=Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])")}
}
/** [moreFilms] and [moreSeries]: released titles beyond the limit, so that a total is never too low. */
data class PersonWork(val titles:List<PersonTitle>,val moreFilms:Int=0,val moreSeries:Int=0,val attribution:String=""){
    fun valid()=titles.size<=PeopleWire.MAX_TITLES && titles.all{it.valid()} && titles.distinctBy{it.kind to it.externalId}.size==titles.size &&
        moreFilms in 0..100_000 && moreSeries in 0..100_000 && ListsWire.validText(attribution,300)
}
/** Bounded; an invalid or duplicate value rejects the complete answer. */
object PeopleCodec{
    fun work(w:PersonWork):String{
        require(w.valid())
        return JSONObject().put("titles",JSONArray(w.titles.map{t->
            JSONObject().put("id",t.externalId).put("kind",t.kind).put("title",t.title).apply{
                t.originalTitle?.let{put("originalTitle",it)};t.year?.let{put("year",it)};t.released?.let{put("released",it)}
                t.poster?.let{put("poster",it)};if(t.roles.isNotEmpty())put("roles",JSONArray(t.roles))
            }
        })).put("moreFilms",w.moreFilms).put("moreSeries",w.moreSeries).put("attribution",w.attribution).toString().also{require(it.length<=PeopleWire.MAX_JSON)}
    }
    fun work(raw:String):PersonWork{
        require(raw.length<=PeopleWire.MAX_JSON)
        val o=JSONObject(raw);val rows=o.getJSONArray("titles");require(rows.length()<=PeopleWire.MAX_TITLES)
        return PersonWork((0 until rows.length()).map{i->
            val t=rows.getJSONObject(i);val roles=t.optJSONArray("roles") ?: JSONArray();require(roles.length()<=PeopleWire.MAX_ROLES)
            PersonTitle(t.getString("id"),t.getString("kind"),t.getString("title"),if(t.has("originalTitle"))t.getString("originalTitle") else null,
                if(t.has("year"))t.getInt("year") else null,if(t.has("released"))t.getString("released") else null,
                if(t.has("poster"))t.getString("poster") else null,(0 until roles.length()).map{roles.getString(it)})
        },o.getInt("moreFilms"),o.getInt("moreSeries"),o.getString("attribution")).also{require(it.valid())}
    }
}

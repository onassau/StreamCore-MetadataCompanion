package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/**
 * Additive, versioned capability for externally curated lists. Identical source in both independent APKs.
 * The host sends only a search text, chosen options, a list reference or artwork keys. It never sends a
 * catalog, stream, provider, profile or watch history. Identifiers are namespaced and opaque to the host.
 */
object ListsWire{
    /** Sources and what each one supports (DISCOVER_LIST_SOURCES, GET_LIST_SOURCE_CAPABILITIES). */
    const val STATUS=12
    /** SEARCH_EXTERNAL_LISTS: search text and/or chosen options of one source. */
    const val BROWSE=13
    /** GET_EXTERNAL_LIST: current definition of one known list. */
    const val GET=14
    /** GET_EXTERNAL_LIST_ITEMS and REFRESH_EXTERNAL_LIST: one page of the current contents. */
    const val ITEMS=15
    /** Images that belong to items received earlier. */
    const val ARTWORK=16
    const val CANCEL=17
    /** Streaming services that offer one known title. Information only: it says nothing about the user's own catalog. */
    const val SERVICES=18
    /** Seasons and episodes of one known series, with their release dates. */
    const val EPISODES=19
    const val MAX_SERVICES=20
    const val MAX_SEASONS=60
    const val MAX_EPISODES=2000
    const val FEATURES="features"
    const val FEATURE="lists.v1"
    const val FEATURE_EPISODES="episodes.v1"
    const val MAX_JSON=200*1024
    const val MAX_SOURCES=12
    const val MAX_LISTS=40
    const val MAX_ITEMS=100
    const val MAX_PAGES=50
    const val MAX_ARTWORK=6
    const val MAX_QUERY=300
    const val MAX_REF=400
    val sourceId=Regex("[a-z0-9][a-z0-9._-]{0,63}")
    private val printable=Regex("[!-~]{1,$MAX_REF}")
    fun validRef(value:String?)=value!=null && printable.matches(value)
    fun validText(value:String,max:Int)=value.length<=max && value.none{it.isISOControl()}
}
/** LIST: chosen by people. FRANCHISE: parts that belong together. DYNAMIC: a query whose contents change. TITLES: single titles. */
enum class ListKind{LIST,FRANCHISE,DYNAMIC,TITLES}
data class ListOption(val id:String,val label:String)
data class ListParam(val id:String,val label:String,val options:List<ListOption>)
data class ListSourceInfo(val id:String,val label:String,val kind:ListKind,val search:Boolean,val reference:Boolean,
    val hint:String,val attribution:String,val params:List<ListParam> = emptyList()){
    fun valid()=ListsWire.sourceId.matches(id) && label.isNotBlank() && ListsWire.validText(label,60) && ListsWire.validText(hint,300) &&
        ListsWire.validText(attribution,300) && params.size<=8 && params.distinctBy{it.id}.size==params.size && params.all{p->
            ListsWire.sourceId.matches(p.id) && p.label.isNotBlank() && ListsWire.validText(p.label,60) && p.options.size in 1..80 &&
                p.options.distinctBy{it.id}.size==p.options.size && p.options.all{ListsWire.validRef(it.id) && it.id.length<=64 && it.label.isNotBlank() && ListsWire.validText(it.label,80)}}
}
data class ExternalListInfo(val source:String,val id:String,val title:String,val description:String,val kind:ListKind,
    val items:Int?=null,val creator:String?=null){
    fun valid()=ListsWire.sourceId.matches(source) && ListsWire.validRef(id) && title.isNotBlank() && ListsWire.validText(title,160) &&
        ListsWire.validText(description,600) && (items==null || items in 0..1_000_000) && (creator==null || creator.isNotBlank() && ListsWire.validText(creator,80))
}
data class ExternalListItem(val namespace:String,val externalId:String,val kind:String,val title:String,val originalTitle:String?=null,
    val year:Int?=null,val released:String?=null,val overview:String="",val rating:Double?=null,val votes:Int?=null,
    val genres:List<String> = emptyList(),val poster:String?=null,val backdrop:String?=null){
    fun valid()=namespace.matches(Regex("[A-Za-z0-9._-]{1,64}")) && externalId.matches(Regex("[A-Za-z0-9._-]{1,64}")) && kind in setOf("MOVIE","SERIES") &&
        title.isNotBlank() && ListsWire.validText(title,200) && (originalTitle==null || originalTitle.isNotBlank() && ListsWire.validText(originalTitle,200)) &&
        (year==null || year in 1800..2199) && (released==null || released.matches(Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])"))) &&
        ListsWire.validText(overview,600) && (rating==null || rating.isFinite() && rating in 0.0..10.0) && (votes==null || votes>=0) &&
        genres.size<=8 && genres.all{it.isNotBlank() && ListsWire.validText(it,60)} && listOfNotNull(poster,backdrop).all{ListsWire.validRef(it) && it.length<=200}
}
data class ExternalEpisode(val season:Int,val number:Int,val title:String="",val released:String?=null){
    fun valid()=season in 1..9999 && number in 1..9999 && ListsWire.validText(title,80) && (released==null || released.matches(Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])")))
}
/** [ended]: no further episodes are expected. [complete] is false when the source did not answer for every season. Specials are left out. */
data class ExternalSchedule(val ended:Boolean,val complete:Boolean,val episodes:List<ExternalEpisode>){
    fun valid()=episodes.size<=ListsWire.MAX_EPISODES && episodes.all{it.valid()} && episodes.distinctBy{it.season to it.number}.size==episodes.size &&
        episodes.distinctBy{it.season}.size<=ListsWire.MAX_SEASONS
}
data class ExternalListPage(val items:List<ExternalListItem>,val page:Int,val pages:Int,val total:Int)

/** Strict and bounded: an unknown field, duplicate or oversized value rejects the complete answer. */
object ListsCodec{
    private fun JSONObject.text(key:String)=if(isNull(key))null else getString(key)
    private fun <T> JSONArray.rows(max:Int,read:(JSONObject)->T):List<T>{require(length()<=max);return (0 until length()).map{read(getJSONObject(it))}}
    private fun JSONObject.only(vararg keys:String)=apply{require(this.keys().asSequence().toSet()==keys.toSet())}
    private fun check(raw:String)=raw.also{require(it.length<=ListsWire.MAX_JSON)}
    fun sources(rows:List<ListSourceInfo>):String{
        require(rows.size<=ListsWire.MAX_SOURCES && rows.all{it.valid()} && rows.distinctBy{it.id}.size==rows.size)
        return check(JSONArray(rows.map{s->JSONObject().put("id",s.id).put("label",s.label).put("kind",s.kind.name).put("search",s.search)
            .put("reference",s.reference).put("hint",s.hint).put("attribution",s.attribution).put("params",JSONArray(s.params.map{p->
                JSONObject().put("id",p.id).put("label",p.label).put("options",JSONArray(p.options.map{JSONObject().put("id",it.id).put("label",it.label)}))}))}).toString())
    }
    fun sources(raw:String):List<ListSourceInfo> = JSONArray(check(raw)).rows(ListsWire.MAX_SOURCES){o->
        o.only("id","label","kind","search","reference","hint","attribution","params")
        ListSourceInfo(o.getString("id"),o.getString("label"),ListKind.valueOf(o.getString("kind")),o.getBoolean("search"),o.getBoolean("reference"),
            o.getString("hint"),o.getString("attribution"),o.getJSONArray("params").rows(8){p->ListParam(p.getString("id"),p.getString("label"),
                p.getJSONArray("options").rows(80){ListOption(it.getString("id"),it.getString("label"))})}).also{require(it.valid())}
    }.also{require(it.distinctBy{s->s.id}.size==it.size)}
    fun options(values:Map<String,String>):String{
        require(values.size<=8 && values.all{ListsWire.sourceId.matches(it.key) && ListsWire.validRef(it.value) && it.value.length<=64})
        return JSONObject(values).toString()
    }
    fun options(raw:String):Map<String,String>{
        require(raw.length<=2048);val o=JSONObject(raw)
        return o.keys().asSequence().associateWith{o.getString(it)}.also{options(it)}
    }
    fun names(rows:List<String>):String{
        require(rows.size<=ListsWire.MAX_SERVICES && rows.distinct().size==rows.size && rows.all{it.isNotBlank() && ListsWire.validText(it,80)})
        return JSONArray(rows).toString()
    }
    fun names(raw:String):List<String>{
        val a=JSONArray(check(raw));require(a.length()<=ListsWire.MAX_SERVICES)
        return (0 until a.length()).map{a.getString(it)}.also{names(it)}
    }
    private fun encode(l:ExternalListInfo)=JSONObject().put("source",l.source).put("id",l.id).put("title",l.title).put("description",l.description)
        .put("kind",l.kind.name).put("items",l.items ?: JSONObject.NULL).put("creator",l.creator ?: JSONObject.NULL)
    private fun decodeList(o:JSONObject):ExternalListInfo{
        o.only("source","id","title","description","kind","items","creator")
        return ExternalListInfo(o.getString("source"),o.getString("id"),o.getString("title"),o.getString("description"),ListKind.valueOf(o.getString("kind")),
            if(o.isNull("items"))null else o.getInt("items"),o.text("creator")).also{require(it.valid())}
    }
    fun lists(rows:List<ExternalListInfo>):String{
        require(rows.size<=ListsWire.MAX_LISTS && rows.all{it.valid()} && rows.distinctBy{it.source to it.id}.size==rows.size)
        return check(JSONArray(rows.map(::encode)).toString())
    }
    fun lists(raw:String):List<ExternalListInfo> = JSONArray(check(raw)).rows(ListsWire.MAX_LISTS,::decodeList)
        .also{require(it.distinctBy{l->l.source to l.id}.size==it.size)}
    fun item(i:ExternalListItem):JSONObject{
        require(i.valid())
        return JSONObject().put("namespace",i.namespace).put("externalId",i.externalId).put("kind",i.kind).put("title",i.title)
            .put("originalTitle",i.originalTitle ?: JSONObject.NULL).put("year",i.year ?: JSONObject.NULL).put("released",i.released ?: JSONObject.NULL)
            .put("overview",i.overview).put("rating",i.rating ?: JSONObject.NULL).put("votes",i.votes ?: JSONObject.NULL).put("genres",JSONArray(i.genres))
            .put("poster",i.poster ?: JSONObject.NULL).put("backdrop",i.backdrop ?: JSONObject.NULL)
    }
    fun item(o:JSONObject):ExternalListItem{
        o.only("namespace","externalId","kind","title","originalTitle","year","released","overview","rating","votes","genres","poster","backdrop")
        val genres=o.getJSONArray("genres");require(genres.length()<=8)
        return ExternalListItem(o.getString("namespace"),o.getString("externalId"),o.getString("kind"),o.getString("title"),o.text("originalTitle"),
            if(o.isNull("year"))null else o.getInt("year"),o.text("released"),o.getString("overview"),if(o.isNull("rating"))null else o.getDouble("rating"),
            if(o.isNull("votes"))null else o.getInt("votes"),(0 until genres.length()).map{genres.getString(it)},o.text("poster"),o.text("backdrop")).also{require(it.valid())}
    }
    /** Compact rows per season: number, release date and title. */
    fun schedule(s:ExternalSchedule):String{
        require(s.valid())
        return check(JSONObject().put("ended",s.ended).put("complete",s.complete).put("seasons",JSONArray(s.episodes.groupBy{it.season}.toSortedMap().map{(season,rows)->
            JSONObject().put("season",season).put("episodes",JSONArray(rows.sortedBy{it.number}.map{JSONArray().put(it.number).put(it.released ?: "").put(it.title)}))})).toString())
    }
    fun schedule(raw:String):ExternalSchedule{
        val o=JSONObject(check(raw)).only("ended","complete","seasons")
        val episodes=o.getJSONArray("seasons").rows(ListsWire.MAX_SEASONS){s->
            s.only("season","episodes")
            val rows=s.getJSONArray("episodes");require(rows.length()<=ListsWire.MAX_EPISODES)
            (0 until rows.length()).map{i->val e=rows.getJSONArray(i);require(e.length()==3);ExternalEpisode(s.getInt("season"),e.getInt(0),e.getString(2),e.getString(1).ifBlank{null})}
        }.flatten()
        return ExternalSchedule(o.getBoolean("ended"),o.getBoolean("complete"),episodes).also{require(it.valid())}
    }
    private fun validate(p:ExternalListPage){
        require(p.items.size<=ListsWire.MAX_ITEMS && p.pages in 0..ListsWire.MAX_PAGES && p.page in 1..ListsWire.MAX_PAGES && p.total in 0..1_000_000)
        require(p.items.distinctBy{Triple(it.namespace,it.kind,it.externalId)}.size==p.items.size)
    }
    fun page(p:ExternalListPage):String{
        validate(p)
        return check(JSONObject().put("items",JSONArray(p.items.map(::item))).put("page",p.page).put("pages",p.pages).put("total",p.total).toString())
    }
    fun page(raw:String):ExternalListPage{
        val o=JSONObject(check(raw)).only("items","page","pages","total")
        return ExternalListPage(o.getJSONArray("items").rows(ListsWire.MAX_ITEMS,::item),o.getInt("page"),o.getInt("pages"),o.getInt("total")).also(::validate)
    }
}

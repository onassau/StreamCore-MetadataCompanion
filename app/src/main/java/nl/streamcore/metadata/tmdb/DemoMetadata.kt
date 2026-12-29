package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ExternalScore
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * The bundled demo catalogue as answers of the metadata API. Everything above [TmdbClient] runs its normal code and
 * cannot tell the difference; the numbers of the demo lie in a range of their own, so a demo title is always recognized.
 */
internal class DemoMetadata(raw:String,private val today:()->LocalDate={LocalDate.now()}){
    private val data=JSONObject(raw).also{require(it.getInt("schema")==SCHEMA){"Unsupported demo data"}}
    private fun table(name:String)=data.getJSONArray(name).objects().associateBy{it.getLong("id")}
    private val movies=table("movies");private val series=table("series");private val people=table("people")
    private val collections=table("collections");private val lists=table("lists");private val services=table("services")
    /** A film in two collections belongs to the later one, like the smaller collection that a service names for it. */
    private val collectionOf=collections.values.flatMap{c->c.getJSONArray("story").objects().map{it.getLong("movie") to c}}.toMap()
    val notice:String=data.getJSONObject("notice").getString("nl")
    val trailerFile:String=data.getJSONObject("trailer").getString("file")
    val trailerTitle:String=data.getJSONObject("trailer").getString("title")
    val trailerSeconds:Int=data.getJSONObject("trailer").getInt("seconds")
    /** Story orders, in the same form as the bundled knowledge about real series. An own collection is only found through its films. */
    val filmSeries=collections.values.filter{!it.optBoolean("own")}.map{c->FilmSeries.Series(c.getString("key"),c.getJSONObject("title").getString("nl"),listOf(c.getLong("id").toString()),c.getString("note"),
        c.getJSONArray("story").objects().map{FilmSeries.Film(it.getLong("movie").toString(),movies.getValue(it.getLong("movie")).getString("released").take(4).toInt(),it.optString("label"))})}
    /** People whose work was filmed, in the same form as the bundled writers. */
    val writers=people.values.filter{p->(movies.values+series.values).any{o->o.getJSONArray("crew").objects().any{it.getLong("person")==p.getLong("id") && it.getString("job") in Writers.jobs}}}.map{Writers.Writer(it.getLong("id").toString(),it.getString("name"))}
    private val names:Map<String,Set<Long>> by lazy{HashMap<String,MutableSet<Long>>().also{all->(movies.values+series.values).forEach{o->titles(o).forEach{all.getOrPut(it){HashSet()}+=o.getLong("id")}}}}

    private fun titles(o:JSONObject)=(listOf(o.getJSONObject("title").getString("nl"),o.getJSONObject("title").getString("en"),o.getString("originalTitle"))+
        o.getJSONArray("aliases").let{a->(0 until a.length()).map(a::getString)}).map{titleTokens(it).joinToString(" ")}.distinct()
    /** Invented scores of a second source, so the order of sources has something to show. */
    fun audience(ids:List<String>)=ids.distinct().mapNotNull{id->(movies[id.toLongOrNull()] ?: series[id.toLongOrNull()])?.optJSONObject("audience")?.let{ExternalScore(id,it.getDouble("rating"),it.getInt("votes"))}}
    /** A title that exists here in full; used to keep demo titles away from other sources. */
    fun knows(title:String)=titleTokens(title).joinToString(" ").let{it.isNotEmpty() && it in names}

    /** [complete]: the demo is the only source, so it also answers searches without a result and general lists. */
    fun answer(url:HttpUrl,complete:Boolean):JSONObject?{
        val path=url.pathSegments.drop(1).filter{it.isNotEmpty()};if(path.isEmpty())return null
        val q=Query(url);val number=path.getOrNull(1)?.toLongOrNull()
        if(!complete){
            // Next to a real account only a complete demo title is ours; the service answers everything else.
            if(path[0]=="search"){
                val text=q["query"].orEmpty()
                val ours=if(path[1]=="collection")collectionHits(text).any{titleTokens(it.name(q))==titleTokens(text)} else knows(text)
                return if(ours)search(path[1],q).takeIf{it.getInt("total_results")>0} else null
            }
            if(number==null || !isDemo(number.toString()))return null
        }
        return when(path[0]){
            "authentication"->JSONObject().put("success",true)
            "genre"->JSONObject().put("genres",JSONArray(data.getJSONObject("genres").getJSONArray(path[1]).objects().map{JSONObject().put("id",it.getInt("id")).put("name",it.name(q,"name"))}))
            "watch"->JSONObject().put("results",JSONArray(services.values.mapIndexed{i,s->JSONObject().put("provider_id",s.getLong("id")).put("provider_name",s.getString("name")).put("display_priority",i)}))
            "search"->search(path[1],q)
            "trending"->page(popular(kind(path[1])),q)
            "discover"->page(discover(path[1],q),q)
            "collection"->collections[number]?.let{c->collection(c,q).put("parts",JSONArray(c.getJSONArray("story").objects().map{row(movies.getValue(it.getLong("movie")),q)}))}
            "list"->lists[number]?.let{l->page(l.getJSONArray("items").objects().map{(if(it.getString("type")=="movie")movies else series).getValue(it.getLong("id"))},q)
                .put("name",l.getString("name")).put("description",l.getString("description")).put("item_count",l.getJSONArray("items").length()).put("public",true).put("created_by",JSONObject().put("username",l.getString("by")))}
            "person"->people[number]?.let{p->if(path.size==2)JSONObject().put("id",number).put("name",p.getString("name")) else credits(number!!,q)}
            "movie","tv"->when{
                number!=null->(if(path[0]=="movie")movies else series)[number]?.let{o->title(o,path.drop(2),q)}
                path[1]=="top_rated"->page(kind(path[0]).sortedByDescending{it.optDouble("rating",0.0)},q)
                path[1]=="now_playing"->page(kind(path[0]).filter{date(it).let{d->!d.isAfter(today()) && d.isAfter(today().minusDays(60))}},q)
                path[1] in setOf("on_the_air","airing_today")->page(kind(path[0]).filter{s->weekly(s)?.any{d->if(path[1]=="airing_today")d==today() else !d.isBefore(today()) && d.isBefore(today().plusDays(7))}==true},q)
                else->page(popular(kind(path[0])),q)
            }
            else->null
        }
    }
    private class Query(private val url:HttpUrl){
        operator fun get(name:String)=url.queryParameter(name)
        val language=if(this["language"].orEmpty().startsWith("nl"))"nl" else "en"
    }
    private fun JSONObject.name(q:Query,key:String="title")=getJSONObject(key).getString(q.language)
    private fun movie(o:JSONObject)=o.has("released")
    /** A film with "birthday" keeps its year, but came out on today's date, so there is always an anniversary to show. */
    private fun date(o:JSONObject)=LocalDate.parse(o.getString(if(movie(o))"released" else "firstAired")).let{d->
        if(o.optBoolean("birthday"))today().let{now->now.minusYears((now.year-d.year).toLong())} else d}
    private fun kind(path:String)=(if(path=="movie")movies else series).values
    private fun popularity(o:JSONObject)=o.optInt("votes",0)*o.optDouble("rating",0.0)
    private fun popular(rows:Collection<JSONObject>)=rows.sortedByDescending(::popularity)
    private fun genres(o:JSONObject)=o.getJSONArray("genres").let{a->(0 until a.length()).map(a::getInt)}
    /** An announced film has no length, rating or votes yet. */
    private fun runtime(o:JSONObject)=o.optInt(if(movie(o))"runtime" else "episodeRuntime")

    /** One line of a list or a search result. */
    private fun row(o:JSONObject,q:Query)=JSONObject().put("id",o.getLong("id")).put("media_type",if(movie(o))"movie" else "tv").put("adult",false)
        .put(if(movie(o))"title" else "name",o.name(q)).put(if(movie(o))"original_title" else "original_name",o.getString("originalTitle"))
        .put(if(movie(o))"release_date" else "first_air_date",date(o).toString()).put("overview",o.name(q,"overview")).put("vote_average",o.optDouble("rating",0.0)).put("vote_count",o.optInt("votes",0))
        .put("genre_ids",JSONArray(genres(o))).put("original_language",o.getString("originalLanguage")).put("popularity",popularity(o))
        .put("poster_path",picture(o.optString("poster"))).put("backdrop_path",picture(o.optString("backdrop")))
    private fun picture(name:String):Any=if(name.isEmpty())JSONObject.NULL else "$PICTURE$name.jpg"
    /** Not everybody has one, so the demo also shows what stands in for it. */
    private fun portrait(p:JSONObject):Any=p.optString("photo").let{if(it.isEmpty())JSONObject.NULL else "$PORTRAIT$it.jpg"}
    private fun collection(c:JSONObject,q:Query)=JSONObject().put("id",c.getLong("id")).put("name",c.name(q)).put("overview",c.name(q,"overview")).put("poster_path",picture(c.optString("poster")))
    private fun page(rows:List<JSONObject>,q:Query):JSONObject{
        val page=(q["page"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
        return JSONObject().put("page",page).put("results",JSONArray(rows.drop((page-1)*20).take(20).map{if(it.has("title"))row(it,q) else it})).put("total_pages",(rows.size+19)/20).put("total_results",rows.size)
    }

    private fun match(wanted:List<String>,name:String):Int{
        val have=name.split(' ')
        return when{wanted.isEmpty()->0;have==wanted->3;have.take(wanted.size)==wanted->2;wanted.all{w->have.any{it.startsWith(w)}}->1;else->0}
    }
    private fun collectionHits(text:String)=titleTokens(text).let{w->collections.values.filter{c->listOf("nl","en").any{match(w,titleTokens(c.getJSONObject("title").getString(it)).joinToString(" "))>0}}}
    private fun search(what:String,q:Query):JSONObject{
        val text=q["query"].orEmpty();val wanted=titleTokens(text)
        if(what=="collection")return page(collectionHits(text).map{collection(it,q)},q)
        if(what=="person")return page(writers.filter{match(wanted,titleTokens(it.name).joinToString(" "))>0}.map{JSONObject().put("id",it.id.toLong()).put("name",it.name).put("known_for_department","Writing")},q)
        val year=(q["primary_release_year"] ?: q["first_air_date_year"])?.toIntOrNull()
        val rows=(if(what=="multi")movies.values+series.values else kind(what)).filter{year==null || date(it).year==year}
            .map{o->o to titles(o).maxOf{match(wanted,it)}}.filter{it.second>0}.sortedWith(compareByDescending<Pair<JSONObject,Int>>{it.second}.thenByDescending{popularity(it.first)}).map{it.first}
        val persons=if(what!="multi")emptyList() else people.values.filter{match(wanted,titleTokens(it.getString("name")).joinToString(" "))>0}.map{JSONObject().put("id",it.getLong("id")).put("media_type","person").put("name",it.getString("name"))}
        return page(rows+persons,q)
    }
    private fun discover(kind:String,q:Query):List<JSONObject>{
        val root=if(kind=="movie")listOf("primary_release_date","release_date") else listOf("first_air_date")
        fun numbers(key:String)=q[key]?.split(',','|')?.mapNotNull{it.toLongOrNull()}
        val from=root.firstNotNullOfOrNull{q["$it.gte"]}?.let(LocalDate::parse);val to=root.firstNotNullOfOrNull{q["$it.lte"]}?.let(LocalDate::parse)
        // A demo title has few votes; a minimum that is meant for millions of users would leave nothing.
        val rows=kind(kind).filter{o->
            (from==null || !date(o).isBefore(from)) && (to==null || !date(o).isAfter(to)) && (numbers("with_genres")?.all{it.toInt() in genres(o)} ?: true) &&
                (q["vote_average.gte"]?.toDoubleOrNull()?.let{o.optDouble("rating",0.0)>=it} ?: true) && (q["with_runtime.gte"]?.toIntOrNull()?.let{runtime(o)>=it} ?: true) &&
                (q["with_runtime.lte"]?.toIntOrNull()?.let{runtime(o) in 1..it} ?: true) && (q["with_original_language"]?.let{it==o.getString("originalLanguage")} ?: true) &&
                (numbers("with_watch_providers")?.any{it in offered(o)} ?: true) && (q["with_status"]?.let{o.optBoolean("ended")} ?: true)
        }
        return when(q["sort_by"]){
            "vote_average.desc"->rows.sortedByDescending{it.optDouble("rating",0.0)}
            "primary_release_date.desc","first_air_date.desc"->rows.sortedByDescending(::date)
            else->popular(rows)
        }
    }
    private fun offered(o:JSONObject)=o.getJSONArray("services").let{a->(0 until a.length()).map(a::getLong)}
    /** The same collection first, then the titles that share the most genres, then what is popular. */
    private fun related(o:JSONObject)=kind(if(movie(o))"movie" else "tv").filter{it!==o}.map{r->
        r to genres(r).count{it in genres(o)}+(if(collectionOf[o.getLong("id")]?.let{it===collectionOf[r.getLong("id")]}==true)10 else 0)}
        .sortedWith(compareByDescending<Pair<JSONObject,Int>>{it.second}.thenByDescending{popularity(it.first)}).map{it.first}.take(12)
    private fun credits(person:Long,q:Query):JSONObject{
        fun rows(key:String,role:String)=JSONArray((movies.values+series.values).flatMap{o->o.getJSONArray(key).objects().filter{it.getLong("person")==person}.map{row(o,q).put(role,it.getString(role))}})
        return JSONObject().put("cast",rows("cast","character")).put("crew",rows("crew","job"))
    }

    private fun title(o:JSONObject,part:List<String>,q:Query):JSONObject=when(part.joinToString("/")){
        "recommendations","similar"->page(related(o),q)
        "videos"->videos()
        "lists"->page(lists.values.filter{l->l.getJSONArray("items").objects().any{it.getLong("id")==o.getLong("id")}}.map{
            JSONObject().put("id",it.getLong("id")).put("name",it.getString("name")).put("description",it.getString("description")).put("item_count",it.getJSONArray("items").length()).put("favorite_count",1)},q)
        "watch/providers"->JSONObject().put("results",JSONObject().apply{for(region in listOf("NL","BE","US","GB"))put(region,JSONObject().put("flatrate",JSONArray(offered(o).map{JSONObject().put("provider_name",services.getValue(it).getString("name"))})))})
        else->details(o,q)
    }
    private fun videos()=JSONObject().put("results",JSONArray().put(JSONObject().put("type","Trailer").put("site","Demo").put("name",trailerTitle).put("iso_639_1","en")))
    private fun details(o:JSONObject,q:Query)=row(o,q).apply{
        put("genres",JSONArray(data.getJSONObject("genres").getJSONArray(if(movie(o))"movie" else "tv").objects().filter{it.getInt("id") in genres(o)}.map{JSONObject().put("id",it.getInt("id")).put("name",it.name(q,"name"))}))
        if(o.has("audience"))put("external_ids",JSONObject().put(RatingSources.DEMO_NAMESPACE,o.getLong("id").toString()))
        put("videos",videos());put("recommendations",page(related(o),q))
        put("credits",JSONObject().apply{for((key,role) in listOf("cast" to "character","crew" to "job"))put(key,JSONArray(o.getJSONArray(key).objects().map{val p=people.getValue(it.getLong("person"));JSONObject().put("id",p.getLong("id")).put("name",p.getString("name")).put("profile_path",portrait(p)).put(role,it.getString(role))}))})
        put("production_companies",JSONArray().put(JSONObject().put("name","StreamCore Demo")))
        val ages=o.getJSONObject("certification")
        if(movie(o)){
            put("runtime",o.optInt("runtime"))
            put("release_dates",JSONObject().put("results",JSONArray(ages.keys().asSequence().map{JSONObject().put("iso_3166_1",it).put("release_dates",JSONArray().put(JSONObject().put("certification",ages.getString(it))))}.toList())))
            collectionOf[o.getLong("id")]?.let{put("belongs_to_collection",collection(it,q))}
        }else{
            val seasons=o.getJSONArray("seasons").objects()
            put("episode_run_time",JSONArray().put(o.optInt("episodeRuntime")));put("number_of_seasons",seasons.size);put("status",if(o.getBoolean("ended"))"Ended" else "Returning Series")
            put("content_ratings",JSONObject().put("results",JSONArray(ages.keys().asSequence().map{JSONObject().put("iso_3166_1",it).put("rating",ages.getString(it))}.toList())))
            put("seasons",JSONArray(seasons.map{JSONObject().put("season_number",it.getInt("number")).put("episode_count",it.getJSONArray("episodes").length())}))
            for(part in q["append_to_response"].orEmpty().split(',').filter{it.startsWith("season/")}){
                val season=seasons.firstOrNull{it.getInt("number")==part.removePrefix("season/").toIntOrNull()} ?: continue
                val titles=season.getJSONArray("episodes")
                put(part,JSONObject().put("episodes",JSONArray((0 until titles.length()).map{JSONObject().put("episode_number",it+1).put("name",titles.getString(it)).put("air_date",aired(season,it).toString())})))
            }
        }
    }
    private fun aired(season:JSONObject,index:Int):LocalDate=season.optJSONObject("weekly")?.let{w->weeklyDate(w.getInt("firstWeek"),w.getInt("weekday"),index,today())}
        ?: LocalDate.parse(season.getString("firstAired")).plusDays(index.toLong()*season.getInt("everyDays"))
    private fun weekly(o:JSONObject)=o.getJSONArray("seasons").objects().firstOrNull{it.has("weekly")}?.let{s->(0 until s.getJSONArray("episodes").length()).map{aired(s,it)}}

    companion object{
        const val SCHEMA=1
        const val NAMESPACE="DEMO"
        const val PICTURE="/scdemo-"
        const val PORTRAIT="/scdemo-people-"
        private val demo=Regex("99[0-9]{8}")
        fun isDemo(id:String)=demo.matches(id)
        fun namespaceOf(id:String)=if(isDemo(id))NAMESPACE else ExternalLists.NAMESPACE
        /** The demo provider of Core uses the same rule, so an episode appears there on the day that it is announced here. */
        fun weeklyDate(firstWeek:Int,weekday:Int,index:Int,today:LocalDate):LocalDate=
            today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks((firstWeek+index).toLong()).plusDays(weekday-1L)
        private fun JSONArray.objects()=(0 until length()).map(::getJSONObject)
    }
}

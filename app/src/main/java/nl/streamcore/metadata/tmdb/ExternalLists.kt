package nl.streamcore.metadata.tmdb

import android.content.Context
import nl.streamcore.ipc.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Genre and streaming service names. They change rarely; one refresh per 30 days and language. */
internal interface ListNames{
    fun read(key:String):String?
    fun save(key:String,value:String)
}
internal class StoredListNames(context:Context,private val clock:()->Long=System::currentTimeMillis):ListNames{
    private val prefs=context.applicationContext.getSharedPreferences("list_names",Context.MODE_PRIVATE)
    override fun read(key:String)=prefs.getString(key,null)?.takeIf{clock()-prefs.getLong("$key:at",0L) in 0L..30L*86_400_000L}
    override fun save(key:String,value:String){prefs.edit().putString(key,value).putLong("$key:at",clock()).apply()}
}
internal sealed interface ListOutcome<out T>{
    data class Data<T>(val value:T):ListOutcome<T>
    data class Problem(val outcome:ApiOutcome):ListOutcome<Nothing>
    data object Invalid:ListOutcome<Nothing>
}

/**
 * Translates official TMDB endpoints to the generic list contract. TMDB has no search over all public lists, so
 * lists are opened by ID or address, or found through a title that they contain. No website is read.
 */
internal class ExternalLists(private val api:TmdbClient,private val names:ListNames,private val known:FilmSeries=FilmSeries.bundled,private val dutch:Boolean=true,private val writers:List<Writers.Writer> =Writers.bundled,private val today:()->LocalDate={LocalDate.now()}){
    private fun w(text:String)=ListWords.of(text,dutch)
    private class Stop(val outcome:ApiOutcome):Exception()
    private class Bad:Exception()
    private fun <T> guard(block:()->T):ListOutcome<T> =try{ListOutcome.Data(block())}
        catch(e:Stop){ListOutcome.Problem(e.outcome)}catch(_:Bad){ListOutcome.Invalid}catch(_:Exception){ListOutcome.Problem(ApiOutcome.Failed)}
    private fun call(version:Int,path:String,query:Map<String,String>,token:String):JSONObject=
        when(val r=api.read(version,path.split('/'),query,token)){is ApiOutcome.Data->r.json;else->throw Stop(r)}

    /** Names of the demo and of the service are never mixed. */
    private fun own(token:String)=if(token==DemoMode.TOKEN)"demo:" else ""
    private fun notice(id:String)=if(DemoMetadata.isDemo(id))DemoMode.data?.notice ?: w(DEMO_NOTICE) else w(NOTICE)
    private fun genres(kind:String,language:String,token:String):Map<Int,String>{
        val key=own(token)+"genre:$kind:$language"
        val raw=names.read(key) ?: call(3,if(kind=="MOVIE")"genre/movie/list" else "genre/tv/list",mapOf("language" to language),token).also{require(it.getJSONArray("genres").length()>0)}
            .toString().also{names.save(key,it)}
        return JSONObject(raw).rows("genres",60).mapNotNull{o->clean(o.optString("name"),60)?.let{o.optInt("id") to it}}.filter{it.first>0}.toMap()
    }
    private fun services(kind:String,language:String,token:String):List<Pair<Int,String>>{
        val region=region(language)
        val key=own(token)+"service:$kind:$language"
        val raw=names.read(key) ?: call(3,if(kind=="MOVIE")"watch/providers/movie" else "watch/providers/tv",mapOf("language" to language,"watch_region" to region),token).let{all->
            // The complete answer is large; keep only what the choice shows.
            JSONObject().put("results",JSONArray(all.rows("results",1000).sortedBy{it.optJSONObject("display_priorities")?.optInt(region,9999) ?: it.optInt("display_priority",9999)}
                .take(40).map{JSONObject().put("provider_id",it.optInt("provider_id")).put("provider_name",it.optString("provider_name"))})).toString()
        }.also{names.save(key,it)}
        return JSONObject(raw).rows("results",40).mapNotNull{o->clean(o.optString("provider_name"),60)?.let{o.optInt("provider_id") to it}}.filter{it.first>0}
    }

    fun sources(language:String,token:String):ListOutcome<List<ListSourceInfo>> =guard{
        val movie=genres("MOVIE",language,token);val tv=genres("SERIES",language,token)
        // One choice for both kinds: "movie id.tv id"; 0 means that this kind does not have the genre.
        val genre=(movie.values+tv.values).distinct().sorted().map{label->
            ListOption("${movie.entries.firstOrNull{it.value==label}?.key ?: 0}.${tv.entries.firstOrNull{it.value==label}?.key ?: 0}",label)}.take(80)
        // Streaming services are optional: the other choices keep working without them.
        val service=runCatching{services("MOVIE",language,token)}.getOrDefault(emptyList())
        val params=buildList{
            add(ListParam("kind",w("Soort"),listOf(ListOption("MOVIE",w("Films")),ListOption("SERIES",w("Series")))))
            if(genre.isNotEmpty())add(ListParam("genre","Genre",genre))
            add(ListParam("period",w("Periode"),periods.map{ListOption(it.key,w(it.value))}))
            add(ListParam("sort",w("Volgorde"),sorts.map{ListOption(it.key,w(it.value))}))
            add(ListParam("score",w("Waardering"),scores.map{ListOption(it.key,w(it.value))}))
            add(ListParam("runtime",w("Speelduur"),runtimes.map{ListOption(it.key,w(it.value.first))}))
            add(ListParam("spoken",w("Oorspronkelijke taal"),spoken.map{ListOption(it.key,w(it.value))}))
            if(service.isNotEmpty())add(ListParam("service",w("Te zien bij"),service.distinctBy{it.first}.map{ListOption(it.first.toString(),it.second)}))
        }
        val all=listOf(
            ListSourceInfo(DISCOVER,w("Ontdekken"),ListKind.DYNAMIC,false,false,w("Kies genre, periode of dienst. De inhoud van zo’n lijst verandert vanzelf mee."),if(service.isEmpty())w(NOTICE) else w(NOTICE)+w(" Streamingdiensten: JustWatch."),params),
            ListSourceInfo(BIRTHDAY,w("Vandaag jarig"),ListKind.DYNAMIC,false,false,w("Films die vandaag precies 10, 25 of 50 jaar geleden uitkwamen. Elke dag een andere lijst."),w(NOTICE)),
            ListSourceInfo(BOOKS,w("Van boek naar film"),ListKind.DYNAMIC,true,false,w("Kies een schrijver en zie de verfilmingen, of zoek een andere schrijver op naam."),w(NOTICE)),
            ListSourceInfo(COLLECTIONS,w("Filmreeksen"),ListKind.FRANCHISE,true,false,w("Zoek een filmreeks, bijvoorbeeld op de naam van de held of de eerste film."),w(NOTICE)),
            ListSourceInfo(LISTS,w("Lijsten van gebruikers"),ListKind.LIST,true,true,w("Plak het adres of nummer van een openbare TMDB-lijst, of typ een film of serie om lijsten te vinden waar die in staat. TMDB kan niet op lijstnaam zoeken."),w(NOTICE)),
            ListSourceInfo(RELATED,w("Op basis van titel of persoon"),ListKind.DYNAMIC,true,false,w("Typ een film, serie, acteur of regisseur voor aanbevelingen, vergelijkbare titels of het werk van die persoon."),w(NOTICE)),
            ListSourceInfo(TITLES,w("Titel zoeken"),ListKind.TITLES,true,false,w("Zoek een losse film of serie, ook als die nog niet in je catalogus staat."),w(NOTICE)))
        if(token==DemoMode.TOKEN)all.map{it.copy(hint=neutral(it.hint),attribution=DemoMode.data?.notice ?: w(DEMO_NOTICE))} else all
    }

    fun browse(source:String,query:String,options:Map<String,String>,language:String,token:String):ListOutcome<List<ExternalListInfo>> =guard{
        val q=query.trim()
        when(source){
            DISCOVER->if(options.isEmpty())presets(language,token) else listOf(dynamic(encode(options),language,token))
            BIRTHDAY->(listOf(ALL_YEARS)+anniversaries.map(Int::toString)).map(::birthday)
            BOOKS->{
                if(q.isEmpty())return@guard writers.mapNotNull{adaptations(it.id,it.name)}
                val wanted=titleTokens(q)
                val known=writers.filter{o->titleTokens(o.name).let{name->wanted.isNotEmpty() && wanted.all{t->name.any{it.startsWith(t)}}}}
                val found=call(3,"search/person",mapOf("query" to q,"language" to language,"include_adult" to "false","page" to "1"),token).rows("results",20)
                    .filter{!it.optBoolean("adult") && it.optString("known_for_department")=="Writing"}.mapNotNull{o->id(o)?.let{Writers.Writer(it,o.optString("name"))}}
                (known+found).mapNotNull{adaptations(it.id,it.name)}
            }
            COLLECTIONS->{
                if(q.isEmpty())return@guard emptyList()
                call(3,"search/collection",mapOf("query" to q,"language" to language,"include_adult" to "false","page" to "1"),token).rows("results",20).mapNotNull{o->
                    if(o.optBoolean("adult"))return@mapNotNull null
                    info(COLLECTIONS,id(o) ?: return@mapNotNull null,o.optString("name"),o.optString("overview"),ListKind.FRANCHISE)
                }
            }
            LISTS->{
                listReference(q)?.let{return@guard listOf(list(it,language,token))}
                if(q.isEmpty())return@guard emptyList()
                val hit=call(3,"search/multi",mapOf("query" to q,"language" to language,"include_adult" to "false","page" to "1"),token).rows("results",20)
                    .firstOrNull{it.optString("media_type") in setOf("movie","tv") && !it.optBoolean("adult")} ?: return@guard emptyList()
                val path=if(hit.optString("media_type")=="movie")"movie" else "tv"
                call(3,"$path/${id(hit) ?: throw Bad()}/lists",mapOf("language" to language,"page" to "1"),token).rows("results",20)
                    .sortedByDescending{it.optInt("favorite_count")}.mapNotNull{o->
                        info(LISTS,id(o) ?: return@mapNotNull null,o.optString("name"),o.optString("description"),ListKind.LIST,o.optInt("item_count",-1).takeIf{it>=0})
                    }
            }
            RELATED->{
                if(q.isEmpty())return@guard emptyList()
                call(3,"search/multi",mapOf("query" to q,"language" to language,"include_adult" to "false","page" to "1"),token).rows("results",8).filterNot{it.optBoolean("adult")}.flatMap{o->
                    val number=id(o) ?: return@flatMap emptyList()
                    when(val type=o.optString("media_type")){
                        "movie","tv"->listOf("recommendations","similar").map{related("$it.$type.$number",o)}
                        "person"->listOf(related("person.$number",o))
                        else->emptyList()
                    }.filterNotNull()
                }
            }
            TITLES->if(q.isEmpty())emptyList() else listOfNotNull(info(TITLES,"q="+escape(q.take(100)),w("Zoekresultaten: ")+q.take(100),"",ListKind.TITLES))
            else->throw Bad()
        }.distinctBy{it.id}.take(ListsWire.MAX_LISTS).let{all->if(token==DemoMode.TOKEN)all.map{it.copy(description=neutral(it.description))} else all}
    }
    fun get(source:String,id:String,language:String,token:String):ListOutcome<ExternalListInfo> =guard{
        when(source){
            DISCOVER->dynamic(id,language,token)
            BIRTHDAY->birthday(id)
            BOOKS->(writers.firstOrNull{it.id==id}?.name ?: call(3,"person/${number(id)}",mapOf("language" to language),token).optString("name")).let{adaptations(id,it)} ?: throw Bad()
            COLLECTIONS->call(3,"collection/${number(id)}",mapOf("language" to language),token).let{o->
                info(COLLECTIONS,number(id),o.optString("name"),o.optString("overview"),ListKind.FRANCHISE,o.optJSONArray("parts")?.length()) ?: throw Bad()}
            LISTS->list(number(id),language,token)
            RELATED->{
                val parts=relation(id)
                related(id,call(3,if(parts.size==2)"person/${parts[1]}" else "${parts[1]}/${parts[2]}",mapOf("language" to language),token)) ?: throw Bad()
            }
            TITLES->info(TITLES,id,w("Zoekresultaten: ")+search(id),"",ListKind.TITLES) ?: throw Bad()
            else->throw Bad()
        }
    }
    fun items(source:String,id:String,page:Int,language:String,token:String):ListOutcome<ExternalListPage> =guard{
        if(page !in 1..ListsWire.MAX_PAGES)throw Bad()
        when(source){
            LISTS->{
                val o=call(4,"list/${number(id)}",mapOf("language" to language,"page" to "$page"),token)
                paged(o,page,ListsWire.MAX_PAGES,null,language,token,o.optInt("item_count",-1).takeIf{it>=0})
            }
            BIRTHDAY->if(id!=ALL_YEARS)paged(released(years(id),page,language,token),page,BIRTHDAY_PAGES,"MOVIE",language,token) else{
                // The best known films of each year together; one busy year does not push the others out.
                val all=if(page>1)emptyList() else map(anniversaries.flatMap{released(it,1,language,token).rows("results",20)}.sortedByDescending{it.optInt("vote_count")},"MOVIE",language,token)
                ExternalListPage(all,page,1,all.size)
            }
            BOOKS->{
                val o=call(3,"person/${number(id)}/combined_credits",mapOf("language" to language),token)
                // Famous writers have hundreds of student films; what many people know comes first.
                val rows=o.rows("crew",5000).filter{it.optString("job") in Writers.jobs}
                val all=map(rows.sortedByDescending{it.optInt("vote_count")}.distinctBy{it.optString("media_type") to it.optLong("id")}.take(200),null,language,token)
                val chunks=all.chunked(ListsWire.MAX_ITEMS)
                ExternalListPage(chunks.getOrNull(page-1).orEmpty(),page,chunks.size,all.size)
            }
            COLLECTIONS->{
                val o=call(3,"collection/${number(id)}",mapOf("language" to language),token)
                val all=o.rows("parts",ListsWire.MAX_ITEMS*5).sortedBy{it.optString("release_date").takeIf{d->d.length==10} ?: "9999"}
                    .let{rows->map(rows,"MOVIE",language,token)}
                val chunks=all.chunked(ListsWire.MAX_ITEMS)
                ExternalListPage(chunks.getOrNull(page-1).orEmpty(),page,chunks.size,all.size)
            }
            RELATED->{
                val parts=relation(id)
                if(parts.size==3)paged(call(3,"${parts[1]}/${parts[2]}/${parts[0]}",mapOf("language" to language,"page" to "$page"),token),page,5,if(parts[1]=="movie")"MOVIE" else "SERIES",language,token)
                else{
                    val o=call(3,"person/${parts[1]}/combined_credits",mapOf("language" to language),token)
                    // Talk shows and one-off crew roles would hide the work that people look for.
                    val rows=o.rows("cast",500).filter{it.optString("character").isNotBlank() && (it.optJSONArray("genre_ids")?.toString() ?: "").let{g->"10767" !in g && "10763" !in g}}+
                        o.rows("crew",500).filter{it.optString("job") in setOf("Director","Creator","Screenplay","Writer")}
                    val all=map(rows.sortedByDescending{it.optInt("vote_count")}.distinctBy{it.optString("media_type") to it.optLong("id")}.take(200),null,language,token)
                    val chunks=all.chunked(ListsWire.MAX_ITEMS)
                    ExternalListPage(chunks.getOrNull(page-1).orEmpty(),page,chunks.size,all.size)
                }
            }
            TITLES->paged(call(3,"search/multi",mapOf("query" to search(id),"language" to language,"include_adult" to "false","page" to "$page"),token),page,3,null,language,token)
            DISCOVER->{
                val o=options(id);val kind=o["kind"] ?: "MOVIE"
                val (path,query)=request(o,kind,language)
                // A dynamic list is a view on the top of a very large result, not a copy of it.
                paged(call(3,path,query+mapOf("language" to language,"page" to "$page"),token),page,DYNAMIC_PAGES,kind,language,token)
            }
            else->throw Bad()
        }
    }

    /** Names of streaming services with this title in the user's region. Never a link or a playable address. */
    fun services(kind:String,id:String,language:String,token:String):ListOutcome<List<String>> =guard{
        val o=call(3,"${when(kind){"MOVIE"->"movie";"SERIES"->"tv";else->throw Bad()}}/${number(id)}/watch/providers",emptyMap(),token).optJSONObject("results")?.optJSONObject(region(language))
        listOf("flatrate","free","ads").flatMap{o?.rows(it,20).orEmpty()}.mapNotNull{clean(it.optString("provider_name"),60)}.distinct().take(ListsWire.MAX_SERVICES)
    }
    /** Every regular season with its release dates. Seasons are read together where the bounded answer allows it. */
    fun episodes(id:String,language:String,token:String):ListOutcome<ExternalSchedule> =guard{
        val series=call(3,"tv/${number(id)}",mapOf("language" to language),token)
        val seasons=series.rows("seasons",200).map{it.optInt("season_number") to it.optInt("episode_count")}.filter{it.first in 1..9999 && it.second>0}.distinctBy{it.first}.sortedBy{it.first}
        val batches=mutableListOf<MutableList<Pair<Int,Int>>>()
        for(s in seasons.take(ListsWire.MAX_SEASONS)){
            val last=batches.lastOrNull()
            if(last==null || last.size>=20 || last.sumOf{it.second}+s.second>SEASON_BATCH)batches+=mutableListOf(s) else last+=s
        }
        var complete=seasons.size<=ListsWire.MAX_SEASONS && batches.size<=MAX_BATCHES
        val found=mutableListOf<ExternalEpisode>()
        for(batch in batches.take(MAX_BATCHES)){
            val answer=api.read(3,listOf("tv",id),mapOf("language" to language,"append_to_response" to batch.joinToString(","){"season/${it.first}"}),token)
            if(answer !is ApiOutcome.Data){
                // One season that is too large or missing does not hide the rest; a limit or rejection does stop.
                if(answer!=ApiOutcome.Failed)throw Stop(answer)
                complete=false;continue
            }
            for((season,_) in batch){
                val rows=answer.json.optJSONObject("season/$season")
                if(rows==null)complete=false
                else found+=rows.rows("episodes",ListsWire.MAX_EPISODES).mapNotNull{o->
                    ExternalEpisode(season,o.optInt("episode_number"),clean(o.optString("name"),80).orEmpty(),o.optString("air_date").takeIf{it.matches(day)}).takeIf{it.valid()}}
            }
        }
        if(found.isEmpty() && seasons.isNotEmpty())throw Stop(ApiOutcome.Failed)
        val all=found.distinctBy{it.season to it.number}
        val kept=all.take(ListsWire.MAX_EPISODES)
        // Titles of very long series would not fit; numbers and dates matter more.
        ExternalSchedule(series.optString("status") in setOf("Ended","Canceled"),complete && kept.size==all.size,if(kept.size>1000)kept.map{it.copy(title="")} else kept)
    }
    /** Which series exist is bundled knowledge; no request is needed for it. */
    fun seriesIndex():ListOutcome<List<ExternalSeriesRef>> =guard{known.all.map{ExternalSeriesRef(FEATURED+it.key,it.title)}}
    fun seriesRevisions()=known.all.associate{FEATURED+it.key to it.revision}
    /** The series of one film: a known one, otherwise the collection that TMDB itself names. Null when there is none. */
    fun seriesOf(movie:String,language:String,token:String):ListOutcome<ExternalSeries?> =guard{
        val id=number(movie)
        known.ofFilm(id)?.let{return@guard featured(it,language,token)}
        return@guard ownCollection(id,language,token)
    }
    /**
     * The collection that TMDB itself names, for a film that may also be in a known series. Null when it holds every film
     * that is known of that series: then it is the same series once more.
     */
    fun ownCollectionOf(movie:String,language:String,token:String):ListOutcome<ExternalSeries?> =guard{
        val id=number(movie);val own=ownCollection(id,language,token)
        val held=own?.items?.mapTo(HashSet()){it.externalId}.orEmpty()
        own?.takeUnless{known.ofFilm(id)?.films?.all{it.id in held}==true}
    }
    private fun ownCollection(id:String,language:String,token:String):ExternalSeries?{
        val stored=names.read("member:$id") ?: (belongs(call(3,"movie/$id",mapOf("language" to language),token)) ?: "0").also{names.save("member:$id",it)}
        return if(stored=="0")null else collection(stored,language,token)
    }
    fun series(id:String,language:String,token:String):ListOutcome<ExternalSeries?> =guard{
        when{
            id.startsWith(FEATURED)->featured(known.byKey(id.removePrefix(FEATURED)) ?: throw Bad(),language,token)
            id.startsWith(SINGLE)->collection(number(id.removePrefix(SINGLE)),language,token)
            else->throw Bad()
        }
    }
    private fun belongs(o:JSONObject)=o.optJSONObject("belongs_to_collection")?.let(::id)
    /** Announced films without a date have no place in a series yet. */
    private fun parts(o:JSONObject)=o.rows("parts",ListsWire.MAX_ITEMS).filter{it.optString("release_date").matches(day)}
    private fun collection(id:String,language:String,token:String):ExternalSeries?{
        val o=call(3,"collection/$id",mapOf("language" to language),token)
        val items=map(parts(o).sortedBy{it.optString("release_date")},"MOVIE",language,token)
        if(items.size<2)return null
        return ExternalSeries(SINGLE+id,clean(o.optString("name"),160) ?: return null,clean(o.optString("overview"),400).orEmpty(),items,emptyList(),attribution=notice(id))
    }
    /**
     * One franchise can span several TMDB collections, and spin-offs are often in none. Collection and film numbers are
     * only used when the answer confirms them: a collection must contain a known film, a film must have the known year.
     */
    private fun featured(s:FilmSeries.Series,language:String,token:String):ExternalSeries?{
        val wanted=s.films.associateBy{it.id};val found=LinkedHashMap<String,JSONObject>();val read=HashSet<String>()
        var complete=true;var text=""
        fun ask(path:String):JSONObject?=when(val r=api.read(3,path.split('/'),mapOf("language" to language),token)){
            is ApiOutcome.Data->r.json;ApiOutcome.Failed->{complete=false;null};else->throw Stop(r)}
        fun take(id:String,all:Boolean){
            if(!read.add(id))return
            val o=ask("collection/$id") ?: return
            val rows=parts(o);if(rows.none{id(it) in wanted})return
            if(text.isEmpty())text=o.optString("overview")
            // Newer films of the same collection belong here too, before this app knows them.
            for(r in rows)id(r)?.let{if(all || it in wanted)found.putIfAbsent(it,r)}
        }
        s.collections.forEach{take(it,true)}
        for(film in s.films){
            if(film.id in found)continue
            val o=ask("movie/${film.id}") ?: continue
            if(o.optString("release_date").take(4).toIntOrNull()?.let{kotlin.math.abs(it-film.year)<=1}!=true)continue
            found[film.id]=o.put("genre_ids",JSONArray(o.rows("genres",20).map{it.optInt("id")}))
            belongs(o)?.let{take(it,false)}
        }
        if(found.isEmpty())throw Stop(ApiOutcome.Failed)
        val items=map(found.values.sortedBy{it.optString("release_date")}.take(ListsWire.MAX_ITEMS),"MOVIE",language,token)
        if(items.size<2)return null
        val present=items.map{it.externalId}.toSet()
        return ExternalSeries(FEATURED+s.key,s.title,clean(text,400).orEmpty(),items,s.films.filter{it.id in present}.map{ExternalMoment(it.id,it.label)},s.note,complete,notice(s.films.first().id))
    }
    private fun adaptations(id:String,name:String)=clean(name,120)?.let{info(BOOKS,id,w("Naar het werk van ")+it,w("Films en series naar een boek, verhaal of toneelstuk van deze schrijver."),ListKind.DYNAMIC)}
    private fun years(id:String)=id.toIntOrNull()?.takeIf{it in anniversaries && id==it.toString()} ?: throw Bad()
    /** The date is part of the text, so a list that was stored yesterday says so itself. */
    private fun birthday(id:String):ExternalListInfo{
        val day=today().format(DateTimeFormatter.ofPattern("d MMMM",if(dutch)Locale("nl") else Locale.ENGLISH))
        val title=if(id==ALL_YEARS)w("Vandaag jarig") else w("Vandaag % jaar geleden").replace("%","${years(id)}")
        val text=if(id==ALL_YEARS)w("Films die op % precies 10, 25 of 50 jaar geleden uitkwamen.") else w("Films die op % uitkwamen.").replace("%","% ${today().year-years(id)}")
        return info(BIRTHDAY,id,title,text.replace("%",day),ListKind.DYNAMIC) ?: throw Bad()
    }
    private fun released(years:Int,page:Int,language:String,token:String):JSONObject{
        val now=today();val day=now.minusYears(years.toLong())
        // Films of 29 February have their birthday on the 28th in a year without that day.
        val last=if(now.monthValue==2 && now.dayOfMonth==28 && !now.isLeapYear && day.isLeapYear)day.plusDays(1) else day
        return call(3,"discover/movie",mapOf("primary_release_date.gte" to day.toString(),"primary_release_date.lte" to last.toString(),"vote_count.gte" to "5","sort_by" to "vote_count.desc","include_adult" to "false","language" to language,"page" to "$page"),token)
    }
    private fun relation(id:String)=id.split('.').takeIf{p->p.size==3 && p[0] in setOf("recommendations","similar") && p[1] in setOf("movie","tv") || p.size==2 && p[0]=="person"}?.also{number(it.last())} ?: throw Bad()
    private fun related(id:String,o:JSONObject):ExternalListInfo?{
        val name=clean(o.optString("title").ifBlank{o.optString("name")},120) ?: return null
        val year=o.optString("release_date").ifBlank{o.optString("first_air_date")}.take(4).takeIf{it.length==4}?.let{" ($it)"}.orEmpty()
        return when(id.substringBefore('.')){
            "recommendations"->info(RELATED,id,w("Aanbevolen na ")+name+year,w("Aanbevelingen van TMDB bij deze titel."),ListKind.DYNAMIC)
            "similar"->info(RELATED,id,w("Lijkt op ")+name+year,w("Titels met overeenkomstige genres en onderwerpen."),ListKind.DYNAMIC)
            else->info(RELATED,id,w("Met ")+name,w("Films en series waaraan deze persoon meewerkte."),ListKind.DYNAMIC)
        }
    }
    private fun list(id:String,language:String,token:String)=call(4,"list/$id",mapOf("language" to language,"page" to "1"),token).let{o->
        if(o.has("public") && !(o.optBoolean("public",true) || o.optInt("public",1)==1))throw Bad()
        info(LISTS,id,o.optString("name"),o.optString("description"),ListKind.LIST,(o.optInt("item_count",-1).takeIf{it>=0} ?: o.optInt("total_results",-1)).takeIf{it>=0},
            o.optJSONObject("created_by")?.optString("username")) ?: throw Bad()
    }
    private fun paged(o:JSONObject,page:Int,limit:Int,kind:String?,language:String,token:String,total:Int?=null):ExternalListPage{
        val items=map(o.rows("results",ListsWire.MAX_ITEMS),kind,language,token)
        val pages=o.optInt("total_pages",1).coerceIn(0,limit)
        val count=(total ?: o.optInt("total_results",items.size)).coerceIn(0,1_000_000)
        // The host must know how many titles it can expect, not how many exist beyond the limit.
        return ExternalListPage(items,page,pages,if(o.optInt("total_pages",1)>limit)minOf(count,limit*20) else count)
    }
    private fun map(rows:List<JSONObject>,kind:String?,language:String,token:String):List<ExternalListItem>{
        val movie=runCatching{genres("MOVIE",language,token)}.getOrDefault(emptyMap());val tv=runCatching{genres("SERIES",language,token)}.getOrDefault(emptyMap())
        return rows.mapNotNull{listItem(it,kind,movie,tv)}.distinctBy{it.kind to it.externalId}
    }

    private fun presets(language:String,token:String):List<ExternalListInfo>{
        val movie=genres("MOVIE",language,token);val tv=genres("SERIES",language,token)
        val fixed=listOf("feed" to "trending","feed" to "today","feed" to "popular","feed" to "cinema","feed" to "soon","feed" to "home","feed" to "fresh","feed" to "top","feed" to "acclaimed","feed" to "gems").map{mapOf("kind" to "MOVIE",it)}+
            listOf("trending","today","popular","tonight","airing","fresh","top","acclaimed","ended","gems").map{mapOf("kind" to "SERIES","feed" to it)}
        val themed=listOf(878,53,99,16,27,80,36,10752).mapNotNull{id->movie[id]?.let{label->mapOf("kind" to "MOVIE","genre" to "$id.${tv.entries.firstOrNull{it.value==label}?.key ?: 0}","sort" to "rating")}}
        return (fixed+themed).map{dynamic(encode(it),language,token)}
    }
    private fun dynamic(id:String,language:String,token:String):ExternalListInfo{
        val o=options(id);val kind=o["kind"] ?: "MOVIE"
        val what=w(if(kind=="MOVIE")"films" else "series")
        o["feed"]?.let{feed->
            val (title,text)=feeds[feed]?.takeIf{kind in it.third}?.let{it.first to it.second} ?: throw Bad()
            return info(DISCOVER,id,w(title).replace("%",what),w(text).replace("%",what),ListKind.DYNAMIC) ?: throw Bad()
        }
        request(o,kind,language)
        val genre=o["genre"]?.let{value->genres(kind,language,token)[genreId(value,kind)] ?: throw Bad()}
        val service=o["service"]?.let{value->runCatching{services(kind,language,token)+services("MOVIE",language,token)}.getOrDefault(emptyList()).firstOrNull{it.first.toString()==value}?.second ?: w("gekozen dienst")}
        val period=o["period"]?.let{w(periods.getValue(it))}
        val extra=listOfNotNull(o["score"]?.let(scores::getValue),o["runtime"]?.let{runtimes.getValue(it).first},o["spoken"]?.let(spoken::getValue)).map(::w)
        val title=(listOfNotNull(genre ?: w(if(kind=="MOVIE")"Films" else "Series"),if(genre!=null && kind=="SERIES")w("series") else null,period,service)+extra).joinToString(" · ")
        return info(DISCOVER,id,title,w("Wisselende selectie van %, ").replace("%",what)+w(sorts.getValue(o["sort"] ?: "popular")).lowercase()+".",ListKind.DYNAMIC) ?: throw Bad()
    }
    private fun request(o:Map<String,String>,kind:String,language:String):Pair<String,Map<String,String>>{
        val movie=kind=="MOVIE";val root=if(movie)"movie" else "tv"
        val date=if(movie)"primary_release_date" else "first_air_date";val now=today()
        when(o["feed"]){
            null->Unit
            "trending"->return "trending/$root/week" to emptyMap()
            "today"->return "trending/$root/day" to emptyMap()
            "popular"->return "$root/popular" to regional(movie,language)
            "top"->return "$root/top_rated" to regional(movie,language)
            "cinema"->return "movie/now_playing" to regional(true,language)
            "soon"->return "discover/movie" to mapOf("primary_release_date.gte" to now.plusDays(1).toString(),"primary_release_date.lte" to now.plusMonths(9).toString(),"sort_by" to "popularity.desc","include_adult" to "false")
            "airing"->return "tv/on_the_air" to emptyMap()
            "tonight"->return "tv/airing_today" to emptyMap()
            // Digital, disc and television releases in the user's region; not every release is registered.
            "home"->return "discover/movie" to mapOf("with_release_type" to "4|5|6","release_date.gte" to now.minusDays(60).toString(),"release_date.lte" to now.toString(),"region" to region(language),"sort_by" to "popularity.desc","include_adult" to "false")
            "fresh"->return "discover/$root" to mapOf("$date.gte" to now.minusDays(90).toString(),"$date.lte" to now.toString(),"sort_by" to "popularity.desc","include_adult" to "false")
            "acclaimed"->return "discover/$root" to mapOf("vote_average.gte" to "8","vote_count.gte" to if(movie)"5000" else "1500","sort_by" to "vote_average.desc","include_adult" to "false")
            "ended"->return "discover/tv" to mapOf("with_status" to "3","vote_count.gte" to "300","sort_by" to "popularity.desc","include_adult" to "false")
            "gems"->return "discover/$root" to mapOf("vote_average.gte" to "7.4","vote_count.gte" to "150","vote_count.lte" to "1500","sort_by" to "vote_average.desc","include_adult" to "false")
            else->throw Bad()
        }
        return "discover/$root" to buildMap{
            put("include_adult","false")
            put("sort_by",when(o["sort"] ?: "popular"){"popular"->"popularity.desc";"rating"->"vote_average.desc";"new"->"$date.desc";else->throw Bad()})
            // An average over a handful of votes says nothing.
            if(o["sort"]=="rating" || o["score"]!=null)put("vote_count.gte","300") else if(o["sort"]=="new"){put("vote_count.gte","10");put("$date.lte",now.toString())}
            o["genre"]?.let{put("with_genres",genreId(it,kind).toString())}
            o["period"]?.let{p->
                val (from,to)=when(p){"recent"->now.minusYears(2).toString() to now.toString();"classic"->"1900-01-01" to "1969-12-31"
                    else->{val y=p.toIntOrNull()?.takeIf{p in periods} ?: throw Bad();"$y-01-01" to "${y+9}-12-31"}}
                put("$date.gte",from);put("$date.lte",minOf(to,if(o["sort"]=="new")now.toString() else to))
            }
            o["score"]?.let{put("vote_average.gte",it)}
            o["runtime"]?.let{r->val (_,from,to)=runtimes.getValue(r);if(from>0)put("with_runtime.gte","$from");if(to>0)put("with_runtime.lte","$to")}
            o["spoken"]?.let{put("with_original_language",it)}
            o["service"]?.let{put("with_watch_providers",number(it));put("watch_region",region(language))}
        }
    }
    private fun regional(movie:Boolean,language:String)=if(movie)mapOf("region" to region(language)) else emptyMap()
    private fun genreId(value:String,kind:String):Int=value.split('.').takeIf{it.size==2}?.get(if(kind=="MOVIE")0 else 1)?.toIntOrNull()?.takeIf{it>0} ?: throw Bad()

    companion object{
        const val DISCOVER="discover"
        const val COLLECTIONS="collections"
        const val LISTS="lists"
        const val TITLES="titles"
        const val RELATED="related"
        const val BOOKS="books"
        const val BIRTHDAY="birthday"
        const val NAMESPACE="TMDB"
        private const val ALL_YEARS="all"
        private const val BIRTHDAY_PAGES=3
        private val anniversaries=listOf(10,25,50)
        private const val FEATURED="f."
        private const val SINGLE="c."
        const val DYNAMIC_PAGES=10
        private const val SEASON_BATCH=60
        private const val MAX_BATCHES=25
        private val day=Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])")
        const val NOTICE="Bron: TMDB. This application uses TMDB and the TMDB APIs but is not endorsed, certified, or otherwise approved by TMDB."
        const val DEMO_NOTICE="Fictieve demogegevens."
        /** The same explanation without the name of a service that was not asked. */
        fun neutral(text:String)=text.replace("TMDB-","demo-").replace("op TMDB","in de demo").replace("van TMDB","van de demo").replace("TMDB kan","De demo kan")
            .replace("public TMDB list","public demo list").replace("on TMDB","in the demo").replace("from TMDB","from the demo").replace("TMDB users","demo users").replace("TMDB cannot","The demo cannot")
        const val SERVICES_NOTICE="Streaminggegevens: JustWatch, via TMDB."
        private val periods=linkedMapOf("recent" to "Afgelopen twee jaar","2020" to "Jaren 20","2010" to "Jaren 10","2000" to "Jaren 00","1990" to "Jaren 90","1980" to "Jaren 80","1970" to "Jaren 70","classic" to "Voor 1970")
        private val sorts=linkedMapOf("popular" to "Populair","rating" to "Best beoordeeld","new" to "Nieuwste eerst")
        private val scores=linkedMapOf("6" to "6 of hoger","7" to "7 of hoger","8" to "8 of hoger")
        private val runtimes=linkedMapOf("short" to Triple("Tot 90 minuten",1,90),"normal" to Triple("90 tot 120 minuten",90,120),"long" to Triple("Langer dan 2 uur",120,0))
        private val spoken=linkedMapOf("nl" to "Nederlands","en" to "Engels","de" to "Duits","fr" to "Frans","es" to "Spaans","it" to "Italiaans","da" to "Deens","sv" to "Zweeds","no" to "Noors","pl" to "Pools","tr" to "Turks","ja" to "Japans","ko" to "Koreaans","hi" to "Hindi")
        private val both=setOf("MOVIE","SERIES")
        private val feeds=mapOf("trending" to Triple("Trending %","Deze week het meest bekeken op TMDB.",both),"today" to Triple("Vandaag trending: %","Vandaag het meest bekeken op TMDB.",both),"popular" to Triple("Populaire %","Nu populair op TMDB.",both),
            "top" to Triple("Best beoordeelde %","Hoogste waardering van TMDB-gebruikers.",both),"cinema" to Triple("Nu in de bioscoop","Films die nu draaien.",setOf("MOVIE")),
            "soon" to Triple("Binnenkort","Films die de komende maanden uitkomen.",setOf("MOVIE")),"airing" to Triple("Nu op televisie","Series met nieuwe afleveringen.",setOf("SERIES")),
            "tonight" to Triple("Vandaag een nieuwe aflevering","Series met een aflevering vandaag.",setOf("SERIES")),"ended" to Triple("Afgeronde series","Series waarvan alle afleveringen zijn uitgebracht.",setOf("SERIES")),
            "home" to Triple("Nieuw om thuis te kijken","Films die de afgelopen twee maanden digitaal, op schijf of op televisie uitkwamen.",setOf("MOVIE")),"fresh" to Triple("Nieuwe %","Uitgekomen in de afgelopen drie maanden.",both),
            "acclaimed" to Triple("Hooggewaardeerde %","Een 8 of hoger, van veel stemmers.",both),"gems" to Triple("Verborgen parels: %","Hoge waardering, maar bij weinig mensen bekend.",both))
        private val allowed=listOf("kind","feed","genre","period","sort","service","score","runtime","spoken")
        fun region(language:String)=language.substringAfter('-',"").takeIf{it.matches(Regex("[A-Z]{2}"))} ?: "US"
        /** Stable text for one selection, so the same choice is always the same list. */
        fun encode(o:Map<String,String>):String{if(!o.keys.all{it in allowed})throw Bad();return allowed.mapNotNull{k->o[k]?.let{"$k=$it"}}.joinToString("&").also{options(it)}}
        fun options(id:String):Map<String,String>{
            val rows=id.split('&').map{it.substringBefore('=') to it.substringAfter('=',"")}
            if(rows.size>allowed.size || rows.map{it.first}.distinct().size!=rows.size || rows.any{it.first !in allowed || !it.second.matches(Regex("[A-Za-z0-9.]{1,32}"))})throw Bad()
            val o=rows.toMap()
            if(o["kind"]!=null && o["kind"] !in both || o["period"]!=null && o["period"] !in periods || o["sort"]!=null && o["sort"] !in sorts || o["score"]!=null && o["score"] !in scores || o["runtime"]!=null && o["runtime"] !in runtimes || o["spoken"]!=null && o["spoken"] !in spoken)throw Bad()
            return o
        }
        /** The number itself, or an address of a list on the official website; nothing else is opened. */
        fun listReference(value:String):String?=value.takeIf{it.matches(Regex("[1-9][0-9]{0,9}"))}
            ?: Regex("(?:https?://)?(?:www\\.)?themoviedb\\.org/(?:[a-z]{2}(?:-[A-Z]{2})?/)?list/([1-9][0-9]{0,9})(?:[-/?#].*)?").matchEntire(value)?.groupValues?.get(1)
        private fun number(id:String)=id.takeIf{it.matches(Regex("[1-9][0-9]{0,9}"))} ?: throw Bad()
        private fun id(o:JSONObject)=o.optLong("id").takeIf{it in 1..9_999_999_999L}?.toString()
        private fun escape(q:String)=java.net.URLEncoder.encode(q,"UTF-8")
        private fun search(id:String)=id.takeIf{it.startsWith("q=")}?.let{java.net.URLDecoder.decode(it.removePrefix("q="),"UTF-8")}?.takeIf{it.isNotBlank() && it.length<=100} ?: throw Bad()
        private fun JSONObject.rows(key:String,max:Int):List<JSONObject>{
            val a=optJSONArray(key) ?: return emptyList()
            return (0 until minOf(a.length(),max)).mapNotNull{a.optJSONObject(it)}
        }
        private fun clean(value:String?,max:Int)=value?.replace(Regex("[\\p{Cntrl}\\s]+")," ")?.trim()?.take(max)?.trim()?.takeIf{it.isNotBlank() && it!="null"}
        private fun info(source:String,id:String,title:String?,text:String?,kind:ListKind,items:Int?=null,creator:String?=null)=
            clean(title,160)?.let{ExternalListInfo(source,id,it,clean(text,400).orEmpty(),kind,items,clean(creator,80))}?.takeIf{it.valid()}
        internal fun listItem(o:JSONObject,fixed:String?,movies:Map<Int,String>,series:Map<Int,String>):ExternalListItem?{
            if(o.optBoolean("adult"))return null
            val kind=fixed ?: when(o.optString("media_type")){"movie"->"MOVIE";"tv"->"SERIES";else->return null}
            val movie=kind=="MOVIE"
            val title=clean(o.optString(if(movie)"title" else "name").ifBlank{o.optString("name")},200) ?: return null
            val released=o.optString(if(movie)"release_date" else "first_air_date").takeIf{it.matches(Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])"))}
            val votes=o.optInt("vote_count",-1).takeIf{it>=0}
            val names=o.optJSONArray("genre_ids")?.let{a->(0 until minOf(a.length(),8)).mapNotNull{(if(movie)movies else series)[a.optInt(it)]}}.orEmpty()
            val number=id(o) ?: return null
            return ExternalListItem(DemoMetadata.namespaceOf(number),number,kind,title,clean(o.optString(if(movie)"original_title" else "original_name").ifBlank{o.optString("original_name")},200)?.takeIf{it!=title},
                released?.take(4)?.toInt(),released,clean(o.optString("overview"),400).orEmpty(),
                o.optDouble("vote_average",Double.NaN).takeIf{(votes ?: 0)>0 && it.isFinite() && it in 0.0..10.0},votes,names.distinct(),
                imagePath(o.optString("poster_path")),imagePath(o.optString("backdrop_path"))).takeIf{it.valid()}
        }
    }
}

package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.*
import okhttp3.mockwebserver.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** Synthetic answers of a local server; never the live service. */
class ExternalListsTest {
    private class Names:ListNames{
        val values=mutableMapOf<String,String>()
        override fun read(key:String)=values[key]
        override fun save(key:String,value:String){values[key]=value}
    }
    private val paths=java.util.Collections.synchronizedList(mutableListOf<RecordedRequest>())
    private fun <T> server(names:Names=Names(),answer:(String)->MockResponse,block:(ExternalLists)->T):T=MockWebServer().use{s->
        s.dispatcher=object:Dispatcher(){override fun dispatch(request:RecordedRequest):MockResponse{
            paths+=request
            val path=request.requestUrl!!.encodedPath
            return when(path){
                "/3/genre/movie/list"->json("""{"genres":[{"id":878,"name":"Sciencefiction"},{"id":18,"name":"Drama"}]}""")
                "/3/genre/tv/list"->json("""{"genres":[{"id":18,"name":"Drama"},{"id":10765,"name":"Sci-Fi & Fantasy"}]}""")
                "/3/watch/providers/movie","/3/watch/providers/tv"->json("""{"results":[{"provider_id":8,"provider_name":"Dienst B","display_priorities":{"NL":2}},{"provider_id":9,"provider_name":"Dienst A","display_priorities":{"NL":1}}]}""")
                else->answer(path)
            }
        }}
        s.start()
        block(ExternalLists(TmdbClient(base=s.url("/3/")),names){LocalDate.of(2026,12,24)})
    }
    private fun json(value:String)=MockResponse().setBody(value)
    private fun <T> data(o:ListOutcome<T>)=(o as ListOutcome.Data<T>).value
    private fun movie(id:Int,title:String,extra:String="")="""{"id":$id,"title":"$title","media_type":"movie","release_date":"2014-11-05","genre_ids":[878],"vote_count":10,"vote_average":8.5,"poster_path":"/p$id.jpg"$extra}"""

    @Test fun sourcesDescribeGenericChoicesAndSurviveTheWire(){
        val names=Names()
        val sources=server(names,{MockResponse().setResponseCode(404)}){lists->data(lists.sources("nl-NL","t")).also{data(lists.sources("nl-NL","t"))}}
        assertEquals(sources,ListsCodec.sources(ListsCodec.sources(sources)))
        val genre=sources.first{it.id=="discover"}.params.first{it.id=="genre"}.options
        assertTrue(ListOption("18.18","Drama") in genre && ListOption("878.0","Sciencefiction") in genre)
        assertEquals(listOf("Dienst A","Dienst B"),sources.first{it.id=="discover"}.params.first{it.id=="service"}.options.map{it.label})
        assertEquals("Names are cached",3,paths.size)
        assertTrue(sources.all{"TMDB" in it.attribution})
    }
    @Test fun namesOfListsFollowTheLanguageOfTheApp(){
        val names=Names()
        server(names,{MockResponse().setResponseCode(404)}){dutch->
            // The names were stored by the first request, so the second needs no server.
            val sources=data(dutch.sources("nl-NL","t"));val lists=data(dutch.browse("discover","",emptyMap(),"nl-NL","t"))
            val other=ExternalLists(TmdbClient(),names,dutch=false){LocalDate.of(2026,12,24)}
            val english=data(other.sources("nl-NL","t"));val listed=data(other.browse("discover","",emptyMap(),"nl-NL","t"))
            assertEquals(sources.map{it.id to it.params.map{p->p.id to p.options.map{o->o.id}}},english.map{it.id to it.params.map{p->p.id to p.options.map{o->o.id}}})
            assertEquals(lists.map{it.id},listed.map{it.id})
            assertEquals("Lists by users",english.first{it.id=="lists"}.label)
            assertEquals("Popular movies",listed.first{it.id=="kind=MOVIE&feed=popular"}.title)
            for(s in sources){val e=english.first{it.id==s.id};assertNotEquals(s.label,e.label);assertNotEquals(s.hint,e.hint);assertNotEquals(s.attribution,e.attribution)}
            for(l in lists)assertNotEquals(l.title,l.description,listed.first{it.id==l.id}.description)
        }
        assertTrue(ListWords.english.keys.none{it!=it.trim() && ListWords.english.getValue(it).trim()==ListWords.english.getValue(it)})
    }
    @Test fun publicListUsesVersionFourWithMixedKindsAndPages(){
        val page=server(answer={path->if(path=="/4/list/42")json("""{"item_count":41,"total_pages":3,"results":[${movie(1,"Film")},{"id":1,"name":"Serie","media_type":"tv","first_air_date":"2020-01-02","genre_ids":[10765]},${movie(1,"Film")},${movie(3,"Adult",",\"adult\":true")},{"id":7,"media_type":"person","name":"Iemand"}]}""") else MockResponse().setResponseCode(404)}){data(it.items("lists","42",2,"nl-NL","t"))}
        assertEquals(listOf("MOVIE" to "1","SERIES" to "1"),page.items.map{it.kind to it.externalId})
        assertEquals(3,page.pages);assertEquals(41,page.total)
        assertEquals(listOf("Sci-Fi & Fantasy"),page.items[1].genres)
        assertEquals("/p1.jpg",page.items[0].poster)
        val request=paths.first{it.path!!.startsWith("/4/list")}
        assertEquals("2",request.requestUrl!!.queryParameter("page"));assertEquals("Bearer t",request.getHeader("Authorization"))
        assertEquals(page,ListsCodec.page(ListsCodec.page(page)))
    }
    @Test fun listIsFoundByAddressNumberOrContainedTitleOnly(){
        for(ok in listOf("42","https://www.themoviedb.org/list/42","themoviedb.org/list/42-best-of","https://www.themoviedb.org/nl/list/42?page=2"))assertEquals("42",ExternalLists.listReference(ok))
        for(bad in listOf("https://example.test/list/42","https://www.themoviedb.org.example.test/list/42","0","Interstellar","https://www.themoviedb.org/movie/42"))assertNull(bad,ExternalLists.listReference(bad))
        val found=server(answer={path->when(path){
            "/3/search/multi"->json("""{"results":[{"id":9,"media_type":"person"},${movie(157336,"Interstellar")}]}""")
            "/3/movie/157336/lists"->json("""{"results":[{"id":5,"name":"Klein","item_count":3,"favorite_count":0},{"id":6,"name":"Ruimte","description":"Regel\neen","item_count":120,"favorite_count":9}]}""")
            else->MockResponse().setResponseCode(404)}}){data(it.browse("lists","Interstellar",emptyMap(),"nl-NL","t"))}
        assertEquals(listOf("Ruimte","Klein"),found.map{it.title})
        assertEquals(120,found.first().items);assertEquals("Regel een",found.first().description)
        assertEquals(found,ListsCodec.lists(ListsCodec.lists(found)))
    }
    @Test fun franchiseIsOrderedByReleaseAndUnknownDatesComeLast(){
        val page=server(answer={json("""{"id":10,"name":"Reeks","parts":[{"id":3,"title":"Later"},{"id":2,"title":"Twee","release_date":"1980-01-01"},{"id":1,"title":"Een","release_date":"1977-01-01"}]}""")}){data(it.items("collections","10",1,"nl-NL","t"))}
        assertEquals(listOf("1","2","3"),page.items.map{it.externalId});assertEquals(1,page.pages)
    }
    @Test fun dynamicChoiceIsStableAllowlistedAndBounded(){
        val options=mapOf("sort" to "rating","genre" to "878.0","kind" to "MOVIE","period" to "1990","service" to "8")
        server(answer={json("""{"total_pages":400,"total_results":8000,"results":[${movie(1,"Film",",\"media_type\":null").replace("\"media_type\":\"movie\",","")}]}""")}){lists->
            val list=data(lists.browse("discover","",options,"nl-NL","t")).single()
            assertEquals("kind=MOVIE&genre=878.0&period=1990&sort=rating&service=8",list.id)
            assertEquals("Sciencefiction · Jaren 90 · Dienst B",list.title)
            assertEquals(list,data(lists.get("discover",list.id,"nl-NL","t")))
            val page=data(lists.items("discover",list.id,1,"nl-NL","t"))
            assertEquals(10,page.pages);assertEquals(200,page.total);assertEquals("MOVIE",page.items.single().kind)
            for(bad in listOf("kind=MOVIE&api_key=x","kind=OTHER","feed=../account","genre=878.0&kind=SERIES","period=1995"))
                assertTrue(bad,lists.items("discover",bad,1,"nl-NL","t") !is ListOutcome.Data)
        }
        val url=paths.first{it.path!!.startsWith("/3/discover/movie")}.requestUrl!!
        assertEquals("878",url.queryParameter("with_genres"));assertEquals("1990-01-01",url.queryParameter("primary_release_date.gte"))
        assertEquals("1999-12-31",url.queryParameter("primary_release_date.lte"));assertEquals("NL",url.queryParameter("watch_region"))
        assertEquals("vote_average.desc",url.queryParameter("sort_by"));assertEquals("false",url.queryParameter("include_adult"))
    }
    @Test fun presetsAreValidAndEachCanBeOpened(){
        server(answer={json("""{"total_pages":1,"results":[]}""")}){lists->
            val presets=data(lists.browse("discover","",emptyMap(),"nl-NL","t"))
            assertTrue(presets.size>=12);assertEquals(presets.size,presets.map{it.id}.distinct().size)
            ListsCodec.lists(presets)
            for(p in presets){assertEquals(p,data(lists.get(p.source,p.id,"nl-NL","t")));data(lists.items(p.source,p.id,1,"nl-NL","t"))}
        }
    }
    @Test fun titleSearchKeepsSpecialCharactersAndProblemsStayVisible(){
        server(answer={path->if(path=="/3/search/multi")json("""{"total_pages":9,"total_results":170,"results":[${movie(1,"Amélie")}]}""") else MockResponse().setResponseCode(429).setHeader("Retry-After","7")}){lists->
            val list=data(lists.browse("titles","Amélie & co",emptyMap(),"nl-NL","t")).single()
            val page=data(lists.items("titles",list.id,1,"nl-NL","t"))
            assertEquals(3,page.pages);assertEquals(60,page.total)
            assertEquals("Amélie & co",paths.last{it.path!!.startsWith("/3/search")}.requestUrl!!.queryParameter("query"))
            assertEquals(ListOutcome.Problem(ApiOutcome.Backoff(7)),lists.items("lists","4",1,"nl-NL","t"))
            assertEquals(ListOutcome.Invalid,lists.items("unknown","4",1,"nl-NL","t"))
        }
    }
    @Test fun titleOrPersonGivesRecommendationsSimilarAndWork(){
        server(answer={path->when(path){
            "/3/search/multi"->json("""{"results":[${movie(5,"Film")},{"id":9,"name":"Iemand","media_type":"person"}]}""")
            "/3/movie/5"->json("""{"id":5,"title":"Film","release_date":"2014-11-05"}""")
            "/3/person/9"->json("""{"id":9,"name":"Iemand"}""")
            "/3/person/9/combined_credits"->json("""{"cast":[{"id":1,"title":"Rol","media_type":"movie","character":"X","vote_count":5},{"id":2,"name":"Praatprogramma","media_type":"tv","character":"Self","genre_ids":[10767]}],"crew":[{"id":3,"title":"Regie","media_type":"movie","job":"Director","vote_count":50},{"id":4,"title":"Dank","media_type":"movie","job":"Thanks"}]}""")
            "/3/movie/5/recommendations","/3/movie/5/similar"->json("""{"total_pages":2,"total_results":30,"results":[${movie(6,"Andere")}]}""")
            "/3/movie/5/watch/providers"->json("""{"results":{"NL":{"flatrate":[{"provider_name":"Dienst A"}],"ads":[{"provider_name":"Dienst A"},{"provider_name":"Dienst B"}],"rent":[{"provider_name":"Huur"}]}}}""")
            else->MockResponse().setResponseCode(404)}}){lists->
            val found=data(lists.browse("related","film",emptyMap(),"nl-NL","t"))
            assertEquals(listOf("recommendations.movie.5","similar.movie.5","person.9"),found.map{it.id})
            for(l in found)assertEquals(l,data(lists.get("related",l.id,"nl-NL","t")))
            assertEquals("6",data(lists.items("related","similar.movie.5",1,"nl-NL","t")).items.single().externalId)
            assertEquals(listOf("3","1"),data(lists.items("related","person.9",1,"nl-NL","t")).items.map{it.externalId})
            assertEquals(listOf("Dienst A","Dienst B"),data(lists.services("MOVIE","5","nl-NL","t")))
            assertEquals(ListOutcome.Invalid,lists.items("related","images.movie.5",1,"nl-NL","t"))
        }
    }
    @Test fun aWriterLeadsToAdaptationsAndNotToOwnScripts(){
        assertTrue(Writers.bundled.size in 30..ListsWire.MAX_LISTS);assertEquals(Writers.bundled.size,Writers.bundled.distinctBy{it.id}.size);assertEquals(Writers.bundled.size,Writers.bundled.distinctBy{it.name}.size)
        server(answer={path->when(path){
            "/3/search/person"->json("""{"results":[{"id":3027,"name":"Stephen King","known_for_department":"Writing"},{"id":77,"name":"Stephen Kingsley","known_for_department":"Writing"},{"id":78,"name":"Stephen Acteur","known_for_department":"Acting"}]}""")
            "/3/person/77"->json("""{"id":77,"name":"Stephen Kingsley"}""")
            "/3/person/3027/combined_credits"->json("""{"cast":[{"id":1,"title":"Gastrol","media_type":"movie","character":"X","vote_count":900}],"crew":[
                {"id":2,"title":"Kort","media_type":"movie","job":"Short Story","vote_count":5},{"id":3,"title":"Bekend","media_type":"movie","job":"Novel","vote_count":500},{"id":3,"title":"Bekend","media_type":"movie","job":"Characters","vote_count":500},
                {"id":3,"name":"Serie","media_type":"tv","job":"Book","vote_count":50},{"id":4,"title":"Eigen script","media_type":"movie","job":"Screenplay","vote_count":800},{"id":5,"title":"Dank","media_type":"movie","job":"Thanks","vote_count":800}]}""")
            else->MockResponse().setResponseCode(404)}}){lists->
            val all=data(lists.browse("books","",emptyMap(),"nl-NL","t"));assertTrue("no request for the choice itself",paths.isEmpty())
            assertEquals(Writers.bundled.map{it.id},all.map{it.id});assertEquals("Naar het werk van Stephen King",all.first().title);ListsCodec.lists(all)
            val found=data(lists.browse("books","stephen k",emptyMap(),"nl-NL","t"));assertEquals(listOf("3027","77"),found.map{it.id})
            for(l in found)assertEquals(l,data(lists.get("books",l.id,"nl-NL","t")))
            val page=data(lists.items("books","3027",1,"nl-NL","t"))
            assertEquals(listOf("MOVIE" to "3","SERIES" to "3","MOVIE" to "2"),page.items.map{it.kind to it.externalId});assertEquals(1,page.pages)
            for(bad in listOf("person.1","0","../3"))assertEquals(ListOutcome.Invalid,lists.items("books",bad,1,"nl-NL","t"))
        }
    }
    @Test fun aLargeBodyOfWorkStillFits(){
        val row="""{"id":%d,"title":"Bewerking","media_type":"movie","job":"Theatre Play","vote_count":1,"overview":"${"x".repeat(1200)}"}"""
        val page=server(answer={json("""{"crew":[${(1..1000).joinToString(","){row.format(it)}}]}""")}){data(it.items("books","6210",2,"nl-NL","t"))}
        assertEquals(200,page.total);assertEquals(2,page.pages);assertTrue(page.items.isNotEmpty())
    }
    @Test fun anniversariesAreExactToTheDayAndChangeDaily(){
        val names=Names();val asked=mutableListOf<Pair<String?,String?>>()
        fun on(day:LocalDate,list:String="all"):Pair<ExternalListInfo,ExternalListPage> =server(names,{
            val u=paths.last().requestUrl!!;asked+=u.queryParameter("primary_release_date.gte") to u.queryParameter("primary_release_date.lte")
            val year=asked.last().first!!.take(4).toInt();json("""{"total_pages":9,"total_results":170,"results":[{"id":$year,"title":"Film $year","release_date":"${asked.last().first}","vote_count":${year%100}}]}""")}){first->
            // The date is fixed in the helper, so another day needs its own instance with the same server.
            val lists=ExternalLists(ExternalLists::class.java.getDeclaredField("api").apply{isAccessible=true}.get(first) as TmdbClient,names){day}
            asked.clear();data(lists.get("birthday",list,"nl-NL","t")) to data(lists.items("birthday",list,1,"nl-NL","t"))}
        val (info,page)=on(LocalDate.of(2026,12,26))
        assertEquals(listOf("2016-12-26","2001-12-26","1976-12-26").map{it to it},asked.toList())
        assertEquals("Films die op 26 december precies 10, 25 of 50 jaar geleden uitkwamen.",info.description)
        assertEquals("best known first",listOf("1976","2016","2001"),page.items.map{it.externalId});assertEquals(1,page.pages)
        val (single,few)=on(LocalDate.of(2026,12,27),"25")
        assertEquals(listOf("2001-12-27" to "2001-12-27"),asked.toList());assertEquals("Vandaag 25 jaar geleden",single.title);assertEquals("Films die op 27 december 2001 uitkwamen.",single.description);assertEquals(3,few.pages)
        on(LocalDate.of(2026,2,28));assertEquals("2016-02-28" to "2016-02-29",asked.first());assertEquals("2001-02-28" to "2001-02-28",asked[1])
        on(LocalDate.of(2028,2,29));assertEquals("2018-02-28" to "2018-02-28",asked.first())
        server(names,{json("{}")}){lists->
            val offered=data(lists.browse("birthday","",emptyMap(),"nl-NL","t"));assertEquals(listOf("all","10","25","50"),offered.map{it.id})
            assertTrue(offered.all{"%" !in it.title+it.description});ListsCodec.lists(offered)
            for(bad in listOf("11","010","","x"))assertEquals(ListOutcome.Invalid,lists.items("birthday",bad,1,"nl-NL","t"))
            assertTrue(data(lists.items("birthday","all",2,"nl-NL","t")).items.isEmpty())
            val english=data(ExternalLists(TmdbClient(),names,dutch=false){LocalDate.of(2026,12,26)}.get("birthday","50","nl-NL","t"));assertEquals("50 years ago today",english.title);assertEquals("Movies released on 26 December 1976.",english.description)
        }
    }
    @Test fun episodesAreReadInBoundedBatchesWithoutSpecials(){
        fun season(n:Int,count:Int)=""""season/$n":{"episodes":[${(1..count).joinToString(","){"""{"episode_number":$it,"name":"Deel $it","air_date":"20${10+n}-01-${"%02d".format(it)}"}"""}}]}"""
        val s=server(answer={path->if(path!="/3/tv/7")MockResponse().setResponseCode(404) else when(paths.last().requestUrl!!.queryParameter("append_to_response")){
            null->json("""{"status":"Returning Series","seasons":[{"season_number":0,"episode_count":9},{"season_number":1,"episode_count":25},{"season_number":2,"episode_count":25},{"season_number":3,"episode_count":25},{"season_number":4,"episode_count":2}]}""")
            "season/1,season/2"->json("{${season(1,25)},${season(2,25)}}")
            else->json("{${season(3,25)}}")}}){data(it.episodes("7","nl-NL","t"))}
        assertEquals(3,paths.size)
        assertEquals("Season 4 was not answered",false,s.complete);assertFalse(s.ended)
        assertEquals(75,s.episodes.size);assertEquals(ExternalEpisode(3,2,"Deel 2","2013-01-02"),s.episodes[51])
        assertEquals(s,ListsCodec.schedule(ListsCodec.schedule(s)))
        assertTrue(runCatching{ListsCodec.schedule("""{"ended":true,"complete":true,"seasons":[{"season":1,"episodes":[[1,"",""],[1,"",""]]}]}""")}.isFailure)
        for(bad in listOf("""{"ended":false,"complete":true,"seasons":[],"url":"x"}""","""{"ended":false,"complete":true,"seasons":[{"season":0,"episodes":[[1,"",""]]}]}""","""{"ended":false,"complete":true,"seasons":[{"season":1,"episodes":[[1,"morgen",""]]}]}"""))
            assertTrue(bad,runCatching{ListsCodec.schedule(bad)}.isFailure)
        val long=ExternalSchedule(true,true,(1..2000).map{ExternalEpisode(1+it/40,1+it%40,"","2020-01-01")});assertEquals(long.copy(episodes=long.episodes.sortedWith(compareBy({it.season},{it.number}))),ListsCodec.schedule(ListsCodec.schedule(long)))
    }
    @Test fun extraFiltersAreAllowlistedAndReachTheRequest(){
        server(answer={json("""{"total_pages":1,"total_results":0,"results":[]}""")}){lists->
            val list=data(lists.browse("discover","",mapOf("kind" to "MOVIE","spoken" to "nl","runtime" to "short","score" to "7"),"nl-NL","t")).single()
            assertEquals("kind=MOVIE&score=7&runtime=short&spoken=nl",list.id);assertEquals("Films · 7 of hoger · Tot 90 minuten · Nederlands",list.title)
            data(lists.items("discover",list.id,1,"nl-NL","t"))
            val u=paths.last{it.path!!.startsWith("/3/discover/movie")}.requestUrl!!
            assertEquals(listOf("7","300","90","nl"),listOf("vote_average.gte","vote_count.gte","with_runtime.lte","with_original_language").map{u.queryParameter(it)})
            for(bad in listOf("kind=MOVIE&spoken=xx","kind=MOVIE&runtime=9","kind=MOVIE&score=1"))assertEquals(ListOutcome.Invalid,lists.items("discover",bad,1,"nl-NL","t"))
        }
    }
    @Test fun wireRejectsUnknownFieldsAndOversizedValues(){
        val item=ExternalListItem("TMDB","1","MOVIE","Film",year=2014,released="2014-11-05")
        val raw=ListsCodec.page(ExternalListPage(listOf(item),1,1,1))
        assertTrue(runCatching{ListsCodec.page(raw.replace("\"overview\"","\"url\""))}.isFailure)
        assertTrue(runCatching{ListsCodec.page(ExternalListPage(listOf(item,item),1,1,2))}.isFailure)
        assertTrue(runCatching{ListsCodec.page("x".repeat(ListsWire.MAX_JSON+1))}.isFailure)
        assertFalse(item.copy(title="x".repeat(201)).valid());assertFalse(item.copy(released="2014-13-05").valid())
        assertTrue(runCatching{ListsCodec.options(mapOf("Kind" to "x"))}.isFailure)
        assertEquals(item,ListsCodec.item(JSONObject(ListsCodec.item(item).toString())))
    }
}

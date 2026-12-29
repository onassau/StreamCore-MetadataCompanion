package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.*
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** The bundled demo through the real client, mapper and list translation. A request that leaves the device fails the test. */
class DemoMetadataTest{
    private val root=listOf(File("../Demo-data"),File("Demo-data")).first{it.isDirectory}
    private var today=LocalDate.of(2027,3,10)
    private val json=File(root,"metadata.json").readText()
    private val demo=DemoMetadata(json){today}
    private val outside=mutableListOf<HttpUrl>()
    private val http=OkHttpClient.Builder().addInterceptor{outside+=it.request().url;throw java.io.IOException("Network")}.build()
    private val api=TmdbClient(http=http,traffic=ApiTraffic(),demo={url,token->val only=token==DemoMode.TOKEN;demo.answer(url,only)?.let{ApiOutcome.Data(it)} ?: ApiOutcome.Failed.takeIf{only}})
    private val names=object:ListNames{val all=HashMap<String,String>();override fun read(key:String)=all[key];override fun save(key:String,value:String){all[key]=value}}
    private val lists=ExternalLists(api,names,FilmSeries(demo.filmSeries),writers=demo.writers){today}
    private val token=DemoMode.TOKEN
    private val nl="nl-NL"
    private fun <T> ListOutcome<T>.value()=(this as? ListOutcome.Data<T> ?: throw AssertionError(toString())).value
    private fun rows(name:String)=JSONObject(json).getJSONArray(name).let{a->(0 until a.length()).map(a::getJSONObject)}
    private fun matches(title:String,year:Int?,kind:String="MOVIE",access:String=token)=api.search(Lookup(title,kind,year,nl),access)

    @Test fun everyTitleIsFoundByItsNamesAndHasCompleteDetails(){
        for((table,kind) in listOf("movies" to "MOVIE","series" to "SERIES"))for(o in rows(table)){
            val id=o.getLong("id").toString();val year=o.getString(if(kind=="MOVIE")"released" else "firstAired").take(4).toInt()
            for(language in listOf("nl","en")){
                val title=o.getJSONObject("title").getString(language);val hits=(matches(title,year,kind) as SearchOutcome.Results).matches
                assertEquals(title,id,hits.first().id)
                assertTrue(demo.knows(title));assertTrue(DemoMetadata.isDemo(id))
            }
            val match=Match(id,"x",kind,year,"",null,null)
            val detail=mapDetails(match,checkNotNull(demo.answer(detailUrl(match,nl),true)){id+kind},nl)
            assertEquals(o.getJSONObject("title").getString("nl"),detail.match.title);val announced=o.optInt("votes")==0;assertEquals(announced,detail.match.rating==null);assertTrue(detail.match.overview.isNotBlank())
            val facts=JSONObject(detail.details);assertTrue(facts.getJSONArray("genres").length()>0);assertTrue(announced || facts.optInt("runtime")>0);assertTrue(announced || facts.optString("certificationRegion")=="NL")
            val extended=JSONObject(detail.extended);for(key in listOf("cast","crew","related","trailers"))assertTrue("$id $key",extended.getJSONArray(key).length()>0)
            for((path,folder) in listOf(detail.posterPath to "posters",detail.backdropPath to "backdrops")){
                assertTrue(id,DemoMode.isPicture(path!!));assertTrue(path,File(root,"$folder/${path.removePrefix(DemoMetadata.PICTURE)}").isFile)
            }
        }
        assertTrue(outside.isEmpty())
    }
    /** Every title with a score also has one of the second demo source, found through the identifier in its details. */
    @Test fun theOrderOfScoresHasSomethingToShow(){
        val scored=(rows("movies")+rows("series")).filter{it.optInt("votes")>0};assertTrue(scored.size>=60)
        for(o in scored){
            val id=o.getLong("id").toString();val kind=if(o.has("released"))"MOVIE" else "SERIES";val match=Match(id,"x",kind,null,"",null,null)
            val known=JSONObject(mapDetails(match,checkNotNull(demo.answer(detailUrl(match,nl),true)),nl).extended).getJSONArray("identifiers").getJSONObject(0)
            assertEquals(RatingSources.DEMO_NAMESPACE,known.getString("namespace"))
            assertTrue(demo.audience(listOf(known.getString("value"))).single().let{it.valid() && it.votes!=o.getInt("votes")})
        }
        assertEquals(listOf(RatingSources.DEMO,"own"),RatingSources.all(null,demo,true).map{it.id});assertTrue(RatingSources.all(null,demo,true).all{it.valid()})
    }
    @Test fun everyCollectionHasAStoryOrder(){
        val index=lists.seriesIndex().value();assertEquals(rows("collections").count{!it.optBoolean("own")},index.size)
        for(ref in index){
            val s=lists.series(ref.id,nl,token).value()!!
            assertTrue(s.title,s.complete && s.items.all{it.namespace=="DEMO" && it.valid()});assertEquals(s.items.map{it.externalId}.toSet(),s.timeline.map{it.externalId}.toSet())
            assertEquals(s.items.map{it.released},s.items.map{it.released}.sortedBy{it})
            assertEquals(s,lists.seriesOf(s.items.first().externalId,nl,token).value());assertFalse(s.attribution.contains("endorsed"))
            assertNotNull(ListsCodec.series(s))
        }
        // A film of a series can have a smaller collection of its own; a film without one says so.
        val small=rows("collections").single{it.optBoolean("own")};val first=small.getJSONArray("story").getJSONObject(0).getLong("movie").toString()
        assertEquals("c."+small.getLong("id"),lists.ownCollectionOf(first,nl,token).value()!!.id);assertNotEquals("c."+small.getLong("id"),lists.seriesOf(first,nl,token).value()!!.id)
        assertNull(lists.ownCollectionOf("9900001050",nl,token).value())
        // The seasons were made in another order than they take place.
        val time=index.first{it.title=="Time Examples"}.let{lists.series(it.id,nl,token).value()!!}
        assertNotEquals(time.items.map{it.externalId},time.timeline.map{it.externalId})
    }
    @Test fun everyListAndChoiceAnswers(){
        val sources=lists.sources(nl,token).value();assertTrue(sources.all{it.valid()});assertTrue(sources.none{"endorsed" in it.attribution || "op TMDB" in it.hint})
        val presets=lists.browse(ExternalLists.DISCOVER,"",emptyMap(),nl,token).value();assertTrue(presets.size>=20)
        val filled=presets.count{lists.items(it.source,it.id,1,nl,token).value().items.isNotEmpty()};assertTrue("$filled of ${presets.size}",filled>=presets.size-6)
        for(source in listOf(ExternalLists.COLLECTIONS to "lattice",ExternalLists.LISTS to "Interstellar Dawn",ExternalLists.RELATED to "Asfaltkoning",ExternalLists.RELATED to "Mira Valkenhorst",ExternalLists.TITLES to "time examples")){
            val found=lists.browse(source.first,source.second,emptyMap(),nl,token).value();assertTrue(source.toString(),found.isNotEmpty())
            for(l in found){assertNotNull(lists.get(l.source,l.id,nl,token).value());val page=lists.items(l.source,l.id,1,nl,token).value();assertTrue(l.title,page.items.isNotEmpty() && page.items.all{it.namespace=="DEMO"})}
        }
        assertEquals(listOf("Demoflix"),lists.services("SERIES","9900002001",nl,token).value());assertTrue(names.all.keys.all{it.startsWith("demo:")});assertTrue(outside.isEmpty())
    }
    @Test fun aRunningSeriesHasDatesAroundToday(){
        val running=rows("series").first{s->(0 until s.getJSONArray("seasons").length()).any{s.getJSONArray("seasons").getJSONObject(it).has("weekly")}}
        fun dates()=lists.episodes(running.getLong("id").toString(),nl,token).value().also{assertTrue(it.complete && !it.ended)}.episodes.filter{it.season==2}.map{LocalDate.parse(it.released)}
        val before=dates();assertTrue(before.any{it<=today} && before.any{it>today});assertTrue(before.all{it.dayOfWeek.value==4})
        today=today.plusWeeks(5);assertEquals(before.map{it.plusWeeks(5)},dates())
        // The same example as in the test of the demo provider in Core.
        assertEquals(LocalDate.of(2027,3,11),DemoMetadata.weeklyDate(0,4,0,LocalDate.of(2027,3,8)));assertEquals(LocalDate.of(2027,3,18),DemoMetadata.weeklyDate(-1,4,2,LocalDate.of(2027,3,8)))
    }
    @Test fun writersAndAnniversariesHaveDemoTitles(){
        val writers=lists.browse(ExternalLists.BOOKS,"",emptyMap(),nl,token).value();assertEquals(listOf("Naar het werk van Elsa Brandwacht","Naar het werk van Cornelis Inktpot"),writers.map{it.title})
        assertEquals(writers.take(1),lists.browse(ExternalLists.BOOKS,"elsa",emptyMap(),nl,token).value())
        for(w in writers)assertTrue(lists.items(w.source,w.id,1,nl,token).value().items.let{it.size>=2 && it.all{i->i.namespace=="DEMO"}})
        for(year in 2026..2030)for(day in listOf(LocalDate.of(year,2,28),LocalDate.of(year,12,26))){
            today=day;val page=lists.items(ExternalLists.BIRTHDAY,"all",1,nl,token).value()
            assertTrue("$day",page.items.isNotEmpty());assertTrue(page.items.all{it.released!!.endsWith(day.toString().drop(4)) && year-it.year!! in listOf(10,25,50)})
        }
        today=LocalDate.of(2026,12,26);assertEquals(setOf("Neonrivier","The Lattice"),lists.items(ExternalLists.BIRTHDAY,"all",1,nl,token).value().items.map{it.title}.toSet())
        assertTrue(outside.isEmpty())
    }
    @Test fun everyPersonHasWorkAndPortraitsExist(){
        val people=rows("people");val without=people.filter{!it.has("photo")};assertTrue(without.size in 1..6)
        val credited=(rows("movies")+rows("series")).flatMap{o->listOf("cast","crew").flatMap{k->o.getJSONArray(k).let{a->(0 until a.length()).map{a.getJSONObject(it).getLong("person")}}}}.toSet()
        for(p in people){
            val work=People(api){today}.work(p.getLong("id").toString(),nl,token,"").value();assertTrue(work.valid())
            assertEquals(p.getString("name"),p.getLong("id") in credited,work.titles.isNotEmpty())
            if(p.has("photo"))assertTrue(File(root,"people/${p.getString("photo")}.jpg").isFile)
        }
        // Played in it and wrote it: one film.
        val both=People(api){today}.work("9900004001",nl,token,"").value().titles.single{it.externalId=="9900001001"};assertEquals(listOf("Commissaris Vos","Screenplay"),both.roles)
        val match=Match("9900001001","x","MOVIE",null,"",null,null);val cast=JSONObject(mapDetails(match,demo.answer(detailUrl(match,nl),true)!!,nl).extended).getJSONArray("cast")
        assertEquals("9900004004" to "/scdemo-people-elias-stormhoek.jpg",cast.getJSONObject(0).let{it.getString("person") to it.getString("photo")});assertTrue(outside.isEmpty())
    }
    @Test fun withAnAccountOnlyDemoTitlesStayHere(){
        assertEquals(1,(matches("Asfaltkoning",2024,access="own-token") as SearchOutcome.Results).matches.size);assertTrue(outside.isEmpty())
        assertEquals(SearchOutcome.Failed,matches("Some Real Film",2020,access="own-token"));assertEquals("api.themoviedb.org",outside.single().host)
        assertTrue(api.details(Match("603","x","MOVIE",1999,"",null,null),nl,"own-token") is ApiOutcome.Failed);assertEquals(2,outside.size)
        assertFalse(DemoMetadata.isDemo("603"));assertEquals("TMDB",DemoMetadata.namespaceOf("603"))
    }
    @Test fun theStandInForATokenNeverLeavesTheDevice(){
        val off=TmdbClient(http=http,traffic=ApiTraffic(),demo={_,_->null})
        assertEquals(ApiOutcome.Rejected,off.checkConnection(DemoMode.TOKEN));assertTrue(outside.isEmpty())
        assertTrue(api.checkConnection(token) is ApiOutcome.Data)
    }
}

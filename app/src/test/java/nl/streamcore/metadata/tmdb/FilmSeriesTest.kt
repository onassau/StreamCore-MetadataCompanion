package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic answers of a local server; never the live service. */
class FilmSeriesTest {
    private class Names:ListNames{
        val values=mutableMapOf<String,String>()
        override fun read(key:String)=values[key]
        override fun save(key:String,value:String){values[key]=value}
    }
    private val paths=java.util.Collections.synchronizedList(mutableListOf<String>())
    private val known=FilmSeries(FilmSeries.parse("""
        # comment
        = saga | De Saga | 10,20 | Een notitie.
        3 2010 1940 | Voorloper
        1 2000 | Eerste
        2 2004 Later | Tweede
        9 2012 | Zijspoor
        8 2013 | Verkeerd nummer
    """.trimIndent()))
    private fun <T> server(names:Names=Names(),answer:(String)->String?,block:(ExternalLists)->ListOutcome<T>):ListOutcome<T> =MockWebServer().use{s->
        s.dispatcher=object:Dispatcher(){override fun dispatch(request:RecordedRequest):MockResponse{
            val path=request.requestUrl!!.encodedPath.removePrefix("/3/");paths+=path
            if(path.startsWith("genre"))return MockResponse().setBody("""{"genres":[{"id":18,"name":"Drama"}]}""")
            return answer(path)?.let{if(it.length==3)MockResponse().setResponseCode(it.toInt()) else MockResponse().setBody(it)} ?: MockResponse().setResponseCode(404)
        }}
        s.start();block(ExternalLists(TmdbClient(base=s.url("/3/")),names,known))
    }
    private fun <T> data(o:ListOutcome<T>)=(o as ListOutcome.Data<T>).value
    private fun film(id:Int,date:String,extra:String="")="""{"id":$id,"title":"Film $id","release_date":"$date","genre_ids":[18],"vote_count":10,"vote_average":8.0$extra}"""

    @Test fun knownSeriesCombinesCollectionsSpinOffsAndStoryOrder(){
        val s=data(server(answer={when(it){
            "collection/10"->"""{"id":10,"name":"Verzameling","overview":"Over de saga","parts":[${film(2,"2004-01-01")},${film(1,"2000-01-01")},${film(7,"2031-01-01")},${film(6,"")}]}"""
            // A number that turned out to be something else contributes nothing.
            "collection/20"->"""{"id":20,"name":"Iets anders","parts":[${film(50,"1999-01-01")}]}"""
            "movie/3"->film(3,"2010-01-01",""","belongs_to_collection":{"id":30}""")
            "collection/30"->"""{"id":30,"name":"Zijreeks","parts":[${film(3,"2010-01-01")},${film(9,"2012-01-01")},${film(51,"2015-01-01")}]}"""
            "movie/8"->film(8,"1950-01-01")
            else->null
        }}){it.series("f.saga","nl-NL","t")})!!
        assertEquals("De Saga",s.title);assertEquals("Over de saga",s.description);assertEquals("Een notitie.",s.note)
        assertEquals("release order, with a new film and without strangers",listOf("1","2","3","9","7"),s.items.map{it.externalId})
        assertEquals(listOf(ExternalMoment("3","1940"),ExternalMoment("1"),ExternalMoment("2","Later"),ExternalMoment("9")),s.timeline)
        assertTrue(s.complete)
        assertFalse("found through the collection of film 3","movie/9" in paths)
        assertEquals(s,ListsCodec.series(ListsCodec.series(s)))
    }
    @Test fun filmLeadsToItsSeriesWithAndWithoutKnownOrder(){
        val names=Names()
        val answer:(String)->String?={when(it){
            "movie/100"->film(100,"2001-01-01",""","belongs_to_collection":{"id":40}""")
            "movie/200"->film(200,"2001-01-01",""","belongs_to_collection":null""")
            "collection/40"->"""{"id":40,"name":"Tweeluik","parts":[${film(101,"2003-01-01")},${film(100,"2001-01-01")}]}"""
            "collection/10"->"""{"id":10,"name":"V","parts":[${film(1,"2000-01-01")},${film(2,"2004-01-01")}]}"""
            else->null}}
        val pair=data(server(names,answer){it.seriesOf("100","nl-NL","t")})!!
        assertEquals("c.40",pair.id);assertEquals(listOf("100","101"),pair.items.map{it.externalId});assertTrue("unknown, so not invented",pair.timeline.isEmpty())
        assertNull(data(server(names,answer){it.seriesOf("200","nl-NL","t")}))
        paths.clear()
        assertNull(data(server(names,answer){it.seriesOf("200","nl-NL","t")}))
        assertTrue("the answer is remembered",paths.none{it.startsWith("movie")})
        val saga=data(server(names,answer){it.seriesOf("2","nl-NL","t")})!!
        assertEquals("f.saga",saga.id);assertFalse("films that did not answer are reported",saga.complete)
    }
    @Test fun aFilmOfAKnownSeriesCanHaveACollectionOfItsOwn(){
        val answer:(String)->String?={when(it){
            "movie/3"->film(3,"2010-01-01",""","belongs_to_collection":{"id":30}""")
            "movie/1"->film(1,"2000-01-01",""","belongs_to_collection":{"id":10}""")
            "movie/9"->film(9,"2012-01-01")
            "collection/30"->"""{"id":30,"name":"Voorlopers","parts":[${film(3,"2010-01-01")},${film(51,"2015-01-01")}]}"""
            "collection/10"->"""{"id":10,"name":"De Saga Collectie","parts":[${listOf(1,2,3,8,9).joinToString(","){film(it,"200$it-01-01")}}]}"""
            else->null}}
        assertEquals("f.saga",known.ofFilm("3")?.key?.let{"f.$it"})
        val own=data(server(answer=answer){it.ownCollectionOf("3","nl-NL","t")})!!
        assertEquals("c.30",own.id);assertEquals(listOf("3","51"),own.items.map{it.externalId})
        assertNull("the same series once more",data(server(answer=answer){it.ownCollectionOf("1","nl-NL","t")}))
        assertNull("in no collection",data(server(answer=answer){it.ownCollectionOf("9","nl-NL","t")}))
    }
    @Test fun limitsRefusalsAndStrangeReferencesAreNotHiddenAsAnEmptySeries(){
        assertTrue(server(answer={"429"}){it.series("f.saga","nl-NL","t")} is ListOutcome.Problem)
        assertTrue(server(answer={"401"}){it.series("f.saga","nl-NL","t")} is ListOutcome.Problem)
        assertTrue(server(answer={null}){it.series("f.saga","nl-NL","t")} is ListOutcome.Problem)
        for(bad in listOf("f.onbekend","c.0","c.1/../2","10"))assertEquals(bad,ListOutcome.Invalid,server(answer={null}){it.series(bad,"nl-NL","t")})
    }
    @Test fun bundledSeriesAreConsistentAndFitTheWire(){
        val all=FilmSeries.bundled.all
        assertTrue(all.size>=60 && all.size<=ListsWire.MAX_SERIES)
        assertEquals(all.size,all.map{it.key}.distinct().size)
        val films=all.flatMap{s->s.films.map{it.id}}
        assertEquals("a film belongs to one series",films.size,films.distinct().size)
        for(s in all){
            assertTrue(s.key,s.films.size>=2 && s.films.size<=50 && s.collections.isNotEmpty() && s.note.length<=300)
            assertTrue(s.key,(s.films.map{it.id}+s.collections).all{it.matches(Regex("[1-9][0-9]{0,9}"))})
            assertTrue(s.key,s.films.all{it.year in 1900..2030 && it.label.length<=40})
        }
        val order=FilmSeries.bundled.ofFilm("673")!!
        assertEquals("harry-potter",order.key)
        assertEquals("674",order.films[order.films.indexOfFirst{it.id=="673"}+1].id)
        val refs=all.map{ExternalSeriesRef("f."+it.key,it.title)}
        assertEquals(refs,ListsCodec.seriesIndex(ListsCodec.seriesIndex(refs)))
        assertEquals(refs,data(server(answer={null}){ExternalLists(TmdbClient(),Names()).seriesIndex()}))
    }
    @Test fun theBundledListPassesTheRulesOfAFetchedOne(){
        val text=FilmSeries::class.java.getResourceAsStream("/film-series.txt")!!.bufferedReader().readText()
        val list=FilmSeries.checked(text,FilmSeries.bundled)
        assertEquals(FilmSeries.bundled.all,list.all);assertTrue(list.version>0);assertEquals(list.version,FilmSeries.bundled.version)
        val marks=ExternalLists(TmdbClient(),Names()).seriesRevisions();assertEquals(marks,ListsCodec.revisions(ListsCodec.revisions(marks)))
    }
    private val base=FilmSeries.read(list(1))
    private fun list(version:Int,extra:String="",format:Int=1)="# version $version\n# format $format\n= a | Een | 10 | \n1 2000 | X\n2 2001 | Y\n= b | Twee | 20 | \n3 2000 | X\n4 2001 | Y\n$extra"
    @Test fun aFetchedListIsRefusedAsAWholeWhenAnythingIsWrong(){
        assertEquals(3,FilmSeries.checked(list(2,"= c | Drie |  | \n5 2000 1942 | X\n6 2001 | Y"),base).all.size)
        for(bad in listOf("<html>404</html>","",list(0),list(2,format=2),list(2,"= a | Dubbel | | \n5 2000 | X\n6 2001 | Y"),list(2,"= c | Drie | | \n5 2000 | X"),
            list(2,"= c | Drie | | \n5 2000 | X\n5 2000 | X"),list(2,"= c | Drie | x | \n5 2000 | X\n6 2001 | Y"),list(2,"= c | Drie | | \n../5 2000 | X\n6 2001 | Y"),
            list(2,"= c | Drie | | \n5 20000 | X\n6 2001 | Y"),"# version 9\n# format 1\n","# version 9\n# format 1\n1 2000 | X"))
            assertTrue(bad,runCatching{FilmSeries.checked(bad,base)}.isFailure)
        val large=FilmSeries.read(list(1,(1..4).joinToString("\n"){"= x$it | X | | \n${it}1 2000 | X\n${it}2 2001 | Y"}))
        assertTrue("suddenly much shorter",runCatching{FilmSeries.checked(list(2),large)}.isFailure)
    }
    @Test fun updatesAreFetchedSparinglyAndTheBundledListRemainsTheBase(){
        val file=java.io.File.createTempFile("series",".txt").apply{delete()}
        val marks=object:SeriesMarks{val m=HashMap<String,String?>();override fun text(key:String)=m[key];override fun save(key:String,value:String?){m[key]=value}}
        var now=1_000_000_000_000L;val day=86_400_000L
        MockWebServer().use{s->
            s.start();val lists=SeriesList(file,marks,s.url("/list").toString(),base){now}
            s.enqueue(MockResponse().setResponseCode(404));assertEquals(SeriesListResult.FAILED,lists.refresh());assertSame(base,lists.current())
            assertEquals("not again at once",SeriesListResult.CURRENT,lists.refresh());assertEquals(1,s.requestCount)
            now+=day/20;s.enqueue(MockResponse().setBody(list(2,"= c | Drie | | \n5 2000 | X\n6 2001 | Y")).setHeader("ETag","\"v2\""))
            assertEquals(SeriesListResult.UPDATED,lists.refresh());assertEquals(3,lists.current().all.size);assertTrue(lists.state().newer)
            s.takeRequest();s.takeRequest();lists.refresh();assertEquals("once a day",2,s.requestCount)
            now+=day+1;s.enqueue(MockResponse().setResponseCode(304));assertEquals(SeriesListResult.CURRENT,lists.refresh());assertEquals("\"v2\"",s.takeRequest().getHeader("If-None-Match"))
            now+=day+1;s.enqueue(MockResponse().setBody("kapot"));assertEquals(SeriesListResult.FAILED,lists.refresh());assertEquals("what worked stays",2,lists.current().version)
            s.enqueue(MockResponse().setResponseCode(302).setHeader("Location","/elders"));assertEquals("no other address",SeriesListResult.FAILED,lists.refresh(true))
            val asked=s.requestCount;now+=day;lists.enabled=false
            assertSame("off is the list of this app",base,lists.current());lists.refresh();assertEquals(asked,s.requestCount);lists.enabled=true;assertEquals(2,lists.current().version)
            val newerApp=SeriesList(file,marks,s.url("/list").toString(),FilmSeries.read(list(5))){now};assertEquals("an app update wins",5,newerApp.current().version)
        }
        file.delete()
    }
    @Test fun onlyAChangedSeriesGetsAnotherMark(){
        val a=FilmSeries.read(list(1)).all;val b=FilmSeries.read(list(2).replace("4 2001","4 2001 1942")).all
        assertEquals(a[0].revision,b[0].revision);assertNotEquals(a[1].revision,b[1].revision)
    }
}

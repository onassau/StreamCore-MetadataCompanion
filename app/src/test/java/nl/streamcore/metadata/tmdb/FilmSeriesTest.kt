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
}

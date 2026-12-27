package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PeopleTest{
    private val people=People(TmdbClient()){LocalDate.of(2026,12,27)}
    private fun film(id:Int,votes:Int=1,more:String="")="""{"id":$id,"media_type":"movie","title":"Film $id","release_date":"2020-01-0${1+id%9}","vote_count":$votes$more}"""
    private fun work(cast:String="",crew:String="")=people.map(JSONObject("""{"cast":[$cast],"crew":[$crew]}"""),"Bron")

    @Test fun actingAndDirectingIsOneTitleWithBothRoles(){
        val w=work(film(1,5,""","character":"Held""""),film(1,5,""","job":"Director"""")+","+film(1,5,""","job":"Director"""")+","+film(2,9,""","job":"Writer""""))
        assertEquals(listOf("2","1"),w.titles.map{it.externalId});assertEquals(listOf("Held","Director"),w.titles.last().roles)
        assertEquals("Bron",w.attribution);assertEquals(0,w.moreFilms+w.moreSeries)
    }
    @Test fun aFilmAndASeriesWithOneNumberStayApart(){
        val w=work(film(1)+""",{"id":1,"media_type":"tv","name":"Serie","original_name":"Series","first_air_date":"2019-05-01"}""")
        assertEquals(setOf("MOVIE" to "1","SERIES" to "1"),w.titles.map{it.kind to it.externalId}.toSet());assertEquals("Series",w.titles.single{it.kind=="SERIES"}.originalTitle)
    }
    @Test fun guestsThanksAdultAndUnusableRowsAreLeftOut(){
        val w=work("""{"id":3,"media_type":"tv","name":"Praat","genre_ids":[35,10767]},{"id":4,"media_type":"tv","name":"Nieuws","genre_ids":[10763]},${film(5,1,""","adult":true""")},{"media_type":"movie","title":"Zonder nummer"},{"id":6,"media_type":"movie","title":" "}""",
            film(7,1,""","job":"Thanks""""))
        assertTrue(w.titles.isEmpty())
    }
    @Test fun anUnknownDateStaysUnknown(){
        val t=work("""{"id":3,"media_type":"movie","title":"Ooit","release_date":"","character":""}""").titles.single()
        assertNull(t.released);assertNull(t.year);assertTrue(t.roles.isEmpty())
    }
    @Test fun aVeryLongCareerIsCutButStillCounted(){
        val rows=(1..PeopleWire.MAX_TITLES).joinToString(","){film(it,1000)}+","+film(900)+","+film(901)+""",{"id":902,"media_type":"movie","title":"Later","release_date":"2030-01-01"},{"id":1,"media_type":"tv","name":"Serie","first_air_date":"2001-01-01"}"""
        val w=work(rows);assertEquals(PeopleWire.MAX_TITLES,w.titles.size);assertEquals(2 to 1,w.moreFilms to w.moreSeries)
        assertEquals(w,PeopleCodec.work(PeopleCodec.work(w)))
    }
    @Test fun theLargestAnswerFitsAndABadOneIsRefused(){
        val long="é".repeat(200);val t=(1..PeopleWire.MAX_TITLES).map{PersonTitle("$it","MOVIE",long,long,2020,"2020-01-01","/${"p".repeat(60)}.jpg",List(2){"r".repeat(60)})}
        assertTrue(PeopleCodec.work(PersonWork(t)).length<=PeopleWire.MAX_JSON)
        val good=PeopleCodec.work(PersonWork(t.take(1)));for(bad in listOf(good.replace("\"MOVIE\"","\"PERSON\""),good.replace("2020-01-01","soon"),good.replace("\"moreFilms\":0","\"moreFilms\":-1")))assertTrue(runCatching{PeopleCodec.work(bad)}.isFailure)
    }
    @Test fun creditsCarryAReferenceAndTheFirstJobsComeFirst(){
        val o=JSONObject("""{"id":5,"name":"Serie","created_by":[{"id":70,"name":"Maker","profile_path":"/maker.jpg"}],"credits":{"cast":[{"id":8,"name":"Speler","character":"Held","profile_path":"/speler.jpg"},{"name":"Zonder"}],
            "crew":[${(1..30).joinToString(","){"""{"id":$it,"name":"Licht $it","job":"Gaffer"}"""}},{"id":60,"name":"Regie","job":"Director","profile_path":"https://elders/x.jpg"}]}}""")
        val x=JSONObject(mapDetails(Match("5","Serie","SERIES",null,"",null,null),o,"nl-NL").extended);val cast=x.getJSONArray("cast");val crew=x.getJSONArray("crew")
        assertEquals("8" to "/speler.jpg",cast.getJSONObject(0).let{it.getString("person") to it.getString("photo")});assertFalse(cast.getJSONObject(1).has("person"))
        assertEquals(listOf("Creator","Director","Gaffer"),(0..2).map{crew.getJSONObject(it).getString("role")});assertEquals(20,crew.length());assertFalse(crew.getJSONObject(1).has("photo"))
    }
}

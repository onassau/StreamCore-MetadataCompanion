package nl.streamcore.metadata.tmdb

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class TmdbClientTest {
    private val q=Lookup("Amélie & friends","MOVIE",2001,"nl-NL")
    @Test fun requestContainsOnlySearchFields(){
        val url=searchUrl(q)
        assertEquals("api.themoviedb.org",url.host)
        assertEquals("/3/search/movie",url.encodedPath)
        assertEquals(q.title,url.queryParameter("query"))
        assertEquals("2001",url.queryParameter("primary_release_year"))
        assertEquals("false",url.queryParameter("include_adult"))
        assertNull(url.queryParameter("api_key"))
        assertEquals("/3/search/tv",searchUrl(q.copy(kind="SERIES")).encodedPath)
    }
    @Test fun resultsAreBoundedAndUnknownRatingsRemainUnknown(){
        val result=parseMatches("""{"results":[{"id":42,"title":"Film","release_date":"2001-01-01","vote_count":0,"vote_average":0},{"id":43,"title":"Adult","adult":true},{"id":44,"title":"Film 2","vote_count":5,"vote_average":8.0}]}""","MOVIE")
        assertEquals(listOf("42","44"),result.map{it.id})
        assertNull(result[0].rating)
        assertEquals(8.0,result[1].rating!!,0.0)
    }
    @Test fun detailsUseSelectedIdAndMapCoreCompatibleFields(){
        val selected=Match("42","Film","MOVIE",2001,"",null,null)
        val raw="""{"id":42,"title":"Film","release_date":"2001-01-01","runtime":112,"original_language":"en","vote_count":100,"vote_average":8.0,"genres":[{"name":"Drama"}],"poster_path":"/Poster.jpg","backdrop_path":"/Backdrop.jpg","credits":{"cast":[{"name":"Actor","character":"Lead"}],"crew":[{"name":"Director","job":"Director"}]},"release_dates":{"results":[{"iso_3166_1":"NL","release_dates":[{"certification":"12"}]}]},"recommendations":{"results":[{"title":"Another film","release_date":"2002-01-01"},{"title":"Adult","adult":true}]},"videos":{"results":[{"name":"Official preview","type":"Trailer","iso_639_1":"en","key":"external-key"}]},"external_ids":{"imdb_id":"tt123"},"production_companies":[{"name":"Studio"}]}"""
        MockWebServer().use{server->
            server.enqueue(MockResponse().setBody(raw))
            val c=TmdbClient(server.url("/3/"))
            val response=c.details(selected,"nl-NL","synthetic") as ApiOutcome.Data
            val request=server.takeRequest()
            assertEquals("/3/movie/42",request.requestUrl!!.encodedPath)
            assertEquals("Bearer synthetic",request.getHeader("Authorization"))
            assertTrue(request.requestUrl!!.queryParameter("append_to_response")!!.contains("credits"))
            val e=mapDetails(selected,response.json,"nl-NL")
            val d=org.json.JSONObject(e.details)
            val x=org.json.JSONObject(e.extended)
            assertEquals(112,d.getInt("runtime"))
            assertEquals("NL",d.getString("certificationRegion"))
            assertEquals("12",d.getString("certification"))
            assertEquals("Drama",d.getJSONArray("genres").getString(0))
            assertEquals("Actor",x.getJSONArray("cast").getJSONObject(0).getString("name"))
            assertEquals(1,x.getJSONArray("related").length())
            assertFalse(e.extended.contains("external-key"))
            assertEquals("/Poster.jpg",e.posterPath)
            assertEquals(8.0,e.match.rating!!,0.0)
        }
    }
    /** The service sends the title and poster of the country of origin when it has none in the language that was asked for. */
    @Test fun aTitleWithoutTranslationComesInEnglish(){
        fun row(title:String)="""{"id":42,"title":"$title","original_title":"\ud56d\uad6c 2","original_language":"ko","release_date":"2024-01-01","poster_path":"/Korean.jpg"}"""
        fun images(vararg p:String)=""","images":{"posters":[${p.joinToString(",")}]}}"""
        val original="\ud56d\uad6c 2"
        MockWebServer().use{server->
            val c=TmdbClient(server.url("/3/"))
            fun answers(vararg body:String)=body.forEach{server.enqueue(MockResponse().setBody(it))}
            answers("""{"results":[${row(original)}]}""","""{"results":[${row("Harbor 2")}]}""")
            val found=(c.search(Lookup("Harbor 2","MOVIE",2024,"nl-NL"),"synthetic") as SearchOutcome.Results).matches.single()
            assertEquals("Harbor 2" to original,found.title to found.originalTitle)
            assertEquals("The poster is compared with the one of the stream","/Korean.jpg",found.posterPath)
            assertEquals(listOf("nl-NL","en-US"),List(2){server.takeRequest().requestUrl!!.queryParameter("language")})

            answers(row(original),row("Harbor 2").dropLast(1)+images("""{"iso_639_1":null,"file_path":"/Plain.jpg"}""","""{"iso_639_1":"en","file_path":"/English.jpg"}"""))
            fun details(m:Match)=mapDetails(m,(c.details(m,"nl-NL","synthetic") as ApiOutcome.Data).json,"nl-NL")
            details(found).let{assertEquals("Harbor 2" to "/English.jpg",it.match.title to it.posterPath)}
            server.takeRequest();assertEquals("nl,en,null",server.takeRequest().requestUrl!!.queryParameter("include_image_language"))
            // Refreshing a title that was stored with its original name.
            val stored=Match("42",original,"MOVIE",2024,"",null,null)
            answers(row(original),row("Harbor 2").dropLast(1)+images("""{"iso_639_1":"en","file_path":"/English.jpg"}""","""{"iso_639_1":"nl","file_path":"/Dutch.jpg"}"""))
            details(stored).let{assertEquals("Harbor 2" to "/Dutch.jpg",it.match.title to it.posterPath)}
            answers(row("Haven 2"),row("Harbor 2").dropLast(1)+images("""{"iso_639_1":"en","file_path":"/English.jpg"}""","""{"iso_639_1":null,"file_path":"/Korean.jpg"}"""))
            details(stored).let{assertEquals("A translated title and a poster without text stay","Haven 2" to "/Korean.jpg",it.match.title to it.posterPath)}
            // Nothing in English either, or no answer: what there is.
            answers(row(original),row(original).dropLast(1)+images());details(stored).let{assertEquals(original to "/Korean.jpg",it.match.title to it.posterPath)}
            answers(row(original));server.enqueue(MockResponse().setResponseCode(500));details(stored).let{assertEquals(original,it.match.title)}
        }
    }
    @Test fun aTitleInTheLanguageOfTheUserOrInEnglishTakesOneRequest(){
        for((language,original) in listOf("nl-NL" to "en","nl-NL" to "nl","en-US" to "ko"))MockWebServer().use{server->
            val c=TmdbClient(server.url("/3/"))
            val row="""{"id":42,"title":"Film","original_title":"Film","original_language":"$original"}"""
            server.enqueue(MockResponse().setBody("""{"results":[$row]}"""));server.enqueue(MockResponse().setBody(row))
            val m=(c.search(Lookup("Film","MOVIE",null,language),"synthetic") as SearchOutcome.Results).matches.single()
            assertTrue(c.details(m,language,"synthetic") is ApiOutcome.Data)
            assertEquals(2,server.requestCount)
        }
    }
    @Test fun invalidPathsAndMismatchedDetailsAreRejected(){
        assertNull(imagePath("https://example.test/secret.jpg"))
        assertNull(imagePath("/../secret.jpg"))
        assertNull(imagePath("/file.svg"))
        assertEquals("/abc-123.jpg",imagePath("/abc-123.jpg"))
        assertFalse(tokenValid("Bearer secret"))
        assertTrue(tokenValid("synthetic"))
        val selected=Match("42","Film","MOVIE",null,"",null,null)
        assertTrue(runCatching{mapDetails(selected,org.json.JSONObject("""{"id":43}"""),"nl-NL")}.isFailure)
        assertTrue(runCatching{mapDetails(selected,org.json.JSONObject("""{"id":42,"adult":true}"""),"nl-NL")}.isFailure)
    }
    @Test fun apiTrafficUsesRealAttemptsAndOptionalBudget(){
        val traffic=ApiTraffic()
        assertEquals(0L,traffic.reserve(1000L))
        assertNull(traffic.snapshot(1000L).remaining)
        traffic.response(1000L,200,2,null)
        assertEquals(5L,traffic.reserve(1000L))
        assertEquals(1L,traffic.snapshot(1000L).attempts)
        assertEquals(0L,traffic.reserve(6000L))
        traffic.response(6000L,429,null,30L)
        assertEquals(30L,traffic.reserve(6000L))
        assertEquals(2L,traffic.snapshot(6000L).attempts)
        assertNull(traffic.snapshot(6000L).remaining)
        assertEquals(0L,traffic.reserve(36000L))
    }
    @Test fun localBudgetCannotSpin(){
        val traffic=ApiTraffic()
        repeat(API_PER_MINUTE){assertEquals(0L,traffic.reserve(1000L))}
        assertEquals(60L,traffic.reserve(1000L))
        assertEquals(API_PER_MINUTE.toLong(),traffic.snapshot(1000L).attempts)
        assertEquals(0L,traffic.reserve(61000L))
    }
    @Test fun rateLimitPreventsFurtherRequestsAndRedirectsAreNotFollowed(){
        MockWebServer().use{server->
            server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After","30"))
            var now=1000L
            val client=TmdbClient(server.url("/3/"),OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build()){now}
            assertEquals(SearchOutcome.Backoff(30),client.search(q,"synthetic"))
            assertEquals(SearchOutcome.Backoff(30),client.search(q,"synthetic"))
            assertEquals(1,server.requestCount)
            assertEquals("Bearer synthetic",server.takeRequest().getHeader("Authorization"))
            now+=30_000
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location",server.url("/other")))
            assertEquals(SearchOutcome.Failed,client.search(q,"synthetic"))
            assertEquals(2,server.requestCount)
        }
    }
}

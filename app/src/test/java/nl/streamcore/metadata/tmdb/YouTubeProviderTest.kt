package nl.streamcore.metadata.tmdb

import okhttp3.Dns
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.nio.ByteBuffer

/** Synthetic responses only; the real service is never contacted by a test. */
class YouTubeProviderTest {
    private lateinit var server:MockWebServer
    private val http get()=TrailerHttp(secure=false,dns=Dns.SYSTEM)
    private val july2024=1_720_000_000_000L
    private val provider get()=YouTubeProvider("youtube",server.url("/"),{it=="media.example.test"}){july2024}
    @Before fun start(){server=MockWebServer().apply{start()}}
    @After fun stop()=server.shutdown()
    private fun movie(title:String,year:Int?=2024)=TrailerQuery(listOf(title),"MOVIE",year,"nl-NL")
    private fun upload(name:String,published:Long?=july2024)=TrailerEntry("youtube","AAAAAAAAAAA",name,null,published,120)

    @Test fun uploadNamesTheCompleteTitle(){
        for(good in listOf("Example | Official Trailer","EXAMPLE - Official Trailer (2024)","Example Official Trailer #2 (2024)","Example Studios' Example | Teaser","Example | Official Trailer | In Cinemas July 25","Official Trailer: Example (2024)"))
            assertNotNull(good,matchUpload(movie("Example"),upload(good)))
        for(other in listOf("Example 2 | Official Trailer","Example Part Two | Official Trailer","The Other Example | Official Trailer","Example Trailer Reaction","Example | Concept Trailer","Example | Official Game Trailer","Example Trailer (2019)","Example | Behind the scenes","Example | Part Two | Official Trailer","Example | Season 2 | Official Trailer"))
            assertNull(other,matchUpload(movie("Example"),upload(other)))
        assertEquals("teaser",matchUpload(movie("Example"),upload("Example | Teaser"))?.type)
    }
    @Test fun withoutYearInTheNameTheUploadDecides(){
        assertNull(matchUpload(movie("Example",1994),upload("Example | Official Trailer")))
        assertNotNull(matchUpload(movie("Example",1994),upload("Example (1994) Official Trailer")))
        assertNull(matchUpload(movie("Example"),upload("Example | Official Trailer",null)))
        assertNull(matchUpload(movie("Example",null),upload("Example (2024) Trailer")))
        assertEquals(2,matchUpload(TrailerQuery(listOf("Example"),"SERIES",2019,"nl-NL"),upload("Example: Season 2 | Official Trailer"))?.season)
    }
    @Test fun listedVideosNeedNoRequest(){
        fun row(key:String,type:String,official:Boolean,site:String="YouTube",language:String="en")=JSONObject().put("key",key).put("site",site).put("type",type).put("official",official).put("name","$type $key").put("iso_639_1",language)
        val rows=JSONArray(listOf(row("teaser_____","Teaser",true),row("fan________","Trailer",false),row("official___","Trailer",true,language="nl"),row("elsewhere__","Trailer",true,"Vimeo"),row("../bad","Trailer",true),row("bloopers___","Bloopers",true)))
        val found=provider.known(rows)
        assertEquals(listOf("official___","fan________","teaser_____"),found.map{it.entry.asset})
        assertEquals("nl",found[0].entry.language);assertEquals(0,server.requestCount)
    }
    private fun result(key:String,name:String,length:String="2:10",verified:Boolean=true)=JSONObject().put("videoRenderer",JSONObject().put("videoId",key)
        .put("title",JSONObject().put("runs",JSONArray(listOf(JSONObject().put("text",name))))).put("lengthText",JSONObject().put("simpleText",length))
        .put("publishedTimeText",JSONObject().put("simpleText","2 months ago"))
        .apply{if(verified)put("ownerBadges",JSONArray(listOf(JSONObject().put("metadataBadgeRenderer",JSONObject().put("style","BADGE_STYLE_TYPE_VERIFIED")))))})
    /** Nothing that could recognize a person, device or session. */
    private fun assertAnonymous(r:RecordedRequest){
        for(h in listOf("Cookie","Referer","Origin","Authorization","X-Goog-Visitor-Id","X-Goog-AuthUser","Accept-Language"))assertNull(h,r.getHeader(h))
        val body=JSONObject(r.body.readUtf8());assertEquals(setOf("client"),body.getJSONObject("context").keys().asSequence().toSet())
        val client=body.getJSONObject("context").getJSONObject("client")
        assertTrue(client.keys().asSequence().all{it in setOf("clientName","clientVersion","hl","gl","deviceMake","deviceModel","osName","osVersion","androidSdkVersion")})
        assertEquals("en",client.getString("hl"));assertEquals("US",client.getString("gl"))
    }
    @Test fun searchKeepsVerifiedShortMatchesAndStaysAnonymous(){
        server.enqueue(MockResponse().setHeader("Set-Cookie","VISITOR=synthetic").setBody(JSONObject().put("contents",JSONObject().put("list",JSONArray(listOf(
            result("unverified_","Example | Official Trailer",verified=false),result("full_film__","Example (2024) Trailer","1:42:10"),
            result("teaser_____","Example | Official Teaser"),result("trailer____","Example | Official Trailer"),result("other______","Other | Official Trailer"))))).toString()))
        assertEquals(listOf("trailer____","teaser_____"),provider.search(http,movie("Example"),5).map{it.entry.asset})
        val r=server.takeRequest();assertEquals("/youtubei/v1/search?prettyPrint=false",r.path)
        assertEquals("Example 2024 official trailer",JSONObject(r.body.clone().readUtf8()).getString("query"));assertAnonymous(r)
        server.enqueue(MockResponse().setBody("{}"));assertTrue(provider.search(http,movie("Example"),5).isEmpty())
        server.takeRequest().let{assertNull(it.getHeader("Cookie"))}
    }
    private fun track(mime:String,height:Int,bitrate:Int,url:String="https://media.example.test/$height")=JSONObject().put("url",url).put("mimeType",mime).put("height",height).put("width",height*16/9).put("bitrate",bitrate)
        .put("initRange",JSONObject().put("start","0").put("end","700")).put("indexRange",JSONObject().put("start","701").put("end","900")).put("contentLength","1000000")
    private fun player(vararg tracks:JSONObject,status:String="OK",id:String="AAAAAAAAAAA",formats:List<JSONObject> = emptyList())=MockResponse().setBody(JSONObject()
        .put("playabilityStatus",JSONObject().put("status",status)).put("videoDetails",JSONObject().put("videoId",id).put("lengthSeconds","120"))
        .put("playbackTracking",JSONObject().put("videostatsPlaybackUrl",JSONObject().put("baseUrl",server.url("/api/stats/playback").toString()))).put("adPlacements",JSONArray(listOf(JSONObject().put("url",server.url("/ads").toString()))))
        .put("streamingData",JSONObject().put("adaptiveFormats",JSONArray(tracks.toList())).put("formats",JSONArray(formats))).toString())
    @Test fun resolvesPictureAndSoundAndIgnoresReportingAddresses(){
        val avc="video/mp4; codecs=\"avc1.64002a\"";val aac="audio/mp4; codecs=\"mp4a.40.2\""
        server.enqueue(player(track(avc,2160,9),track("video/mp4; codecs=\"av01.0.08M.08\"",1080,9),track(avc,1080,5),track(avc,1080,8,"https://elsewhere.example.test/1080"),track(avc,720,3),
            track(aac,0,128),track(aac,0,256).put("audioTrack",JSONObject().put("audioIsDefault",false))))
        val (video,audio)=provider.resolve(http,upload("Example")).tracks!!
        assertEquals("https://media.example.test/1080",video.url.toString());assertEquals(128,audio.bitrate)
        assertAnonymous(server.takeRequest());assertEquals(1,server.requestCount)
        server.enqueue(player(formats=listOf(track("video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",360,1))))
        assertEquals(360,provider.resolve(http,upload("Example")).let{assertNull(it.tracks);it.height})
    }
    @Test fun refusalEndsThereWithoutAnotherAttempt(){
        server.enqueue(player(status="LOGIN_REQUIRED"));assertTrue(runCatching{provider.resolve(http,upload("Example"))}.isFailure)
        server.enqueue(player(id="BBBBBBBBBBB"));assertTrue(runCatching{provider.resolve(http,upload("Example"))}.isFailure)
        assertEquals(2,server.requestCount)
    }
    @Test fun onlyTheServiceAndItsVideoServersAreReachable(){
        val real=YouTubeProvider("youtube")
        for(host in listOf("www.youtube.com","rr1---sn-example.googlevideo.com"))assertTrue(host,real.allowed(host))
        for(host in listOf("youtube.com","s.youtube.com","i.ytimg.com","www.google.com","accounts.google.com","googleads.g.doubleclick.net","play.google.com","evilgooglevideo.com","googlevideo.com.example.test"))assertFalse(host,real.allowed(host))
    }
    @Test fun fragmentTableBecomesALocalPlaylist(){
        fun table(vararg rows:Pair<Int,Int>,kind:String="sidx")=ByteBuffer.allocate(20+32+rows.size*12).apply{
            position(20);putInt(32+rows.size*12);put(kind.toByteArray());putInt(0);putInt(1);putInt(1000);putInt(0);putInt(0);putShort(0);putShort(rows.size.toShort())
            for((bytes,duration) in rows){putInt(bytes);putInt(duration);putInt(0)}
        }.array()
        val list=fragmentPlaylist(table(100 to 5000,50 to 2500),19,226,"video.mp4")!!
        assertTrue(list,list.contains("#EXT-X-TARGETDURATION:5\n"));assertTrue(list.contains("URI=\"video.mp4\",BYTERANGE=\"20@0\""))
        assertTrue(list.contains("#EXTINF:5.000000,\n#EXT-X-BYTERANGE:100@76\nvideo.mp4\n#EXTINF:2.500000,\n#EXT-X-BYTERANGE:50@176\nvideo.mp4\n#EXT-X-ENDLIST"))
        assertNull(fragmentPlaylist(table(100 to 5000,50 to 2500),19,225,"v"));assertNull(fragmentPlaylist(table(100 to 5000,kind="free"),19,500,"v"))
        assertNull(fragmentPlaylist(table(-5 to 5000),19,500,"v"));assertNull(fragmentPlaylist(table(100 to 0),19,500,"v"));assertNull(fragmentPlaylist(ByteArray(10),19,500,"v"))
    }
}

package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ExtrasResult
import nl.streamcore.ipc.ExtrasResultCodec
import nl.streamcore.ipc.ExtrasVideo
import okhttp3.Dns
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.util.UUID
import kotlin.random.Random

/** Synthetic responses only. */
class TrailerProvidersTest {
    private lateinit var server:MockWebServer
    private val http get()=TrailerHttp(secure=false,dns=Dns.SYSTEM)
    @Before fun start(){server=MockWebServer().apply{start()}}
    @After fun stop()=server.shutdown()
    private fun movie(title:String,year:Int?=2024)=TrailerQuery(listOf(title),"MOVIE",year,"nl-NL")
    private fun entry(name:String,year:Int?=null,published:Long?=null)=TrailerEntry("s",name,name,year,published)
    private val july2024=1_720_000_000_000L

    @Test fun matchesCompleteTitlesOnly(){
        assertNotNull(matchTrailer(movie("Example: Part Two"),entry("Example: Part Two - Official Trailer 2 (2024) [HD]")))
        assertNotNull(matchTrailer(movie("Example"),entry("Official Teaser Trailer: Example 2024")))
        for(other in listOf("Example Part Two Trailer (2024)","Example 3 Trailer (2024)","The Example Trailer (2024)","Making of Example (2024)","EXAMPLE (2024) Trailer Music [Music Only Trailer]","EXAMPLE 2 (2024) - Trailer"))
            assertNull(other,matchTrailer(movie("Example"),entry(other)))
        assertEquals("teaser",matchTrailer(movie("Example"),entry("Example Teaser (2024)"))?.type)
    }
    @Test fun realCatalogNotationsAreRecognized(){
        assertNotNull(matchTrailer(movie("Example"),entry("EXAMPLE (2024) - Festival Announcement Teaser [4K Ultra HD]")))
        assertNotNull(matchTrailer(movie("Example: Folie à Deux"),entry("EXAMPLE 2: FOLIE A DEUX (2024) - Teaser")))
        assertNotNull(matchTrailer(movie("Alpha & Beta"),entry("FRANCHISE 3 - ALPHA AND BETA (2024) - Red Band Uncensored Full Trailer")))
        assertNull(matchTrailer(movie("Beta"),entry("ALPHA: BETA (2024) - Trailer")))
        assertNotNull(matchTrailer(movie("The Example",1951),entry("Example, The - trailer",1951)))
        assertNotNull(matchTrailer(movie("Example",1973),entry("Example [1973] - Trailer")))
        assertEquals("de",matchTrailer(movie("Example",1989),entry("Example (German trailer)",1989))?.entry?.language)
        assertEquals(1,matchTrailer(TrailerQuery(listOf("Example"),"SERIES",2024,"nl-NL"),entry("EXAMPLE: SEASON 1 (2024) - Trailer #2 [4K Ultra HD]"))?.season)
        assertEquals("nl",trailerLanguage("dut"));assertEquals("en",trailerLanguage("English"));assertNull(trailerLanguage("mul"))
    }
    @Test fun archiveListIsFetchedWithoutSearchTerms(){
        server.enqueue(MockResponse().setBody("""{"items":[{"identifier":"one","title":"Example (1980) Trailer","year":1980,"language":"eng"}],"cursor":"next"}"""))
        server.enqueue(MockResponse().setBody("""{"items":[{"identifier":"two","title":"Other - trailer"},{"identifier":"../bad","title":"x"}]}"""))
        val all=ArchiveProvider("a",listOf("x","y"),server.url("/")).index(http,emptyList()){false}
        assertEquals(listOf(TrailerEntry("a","one","Example (1980) Trailer",1980,language="en"),TrailerEntry("a","two","Other - trailer")),all)
        assertEquals("mediatype:movies AND title:(trailer OR teaser) AND (collection:x OR collection:y)",server.takeRequest().requestUrl!!.queryParameter("q"))
        assertEquals("next",server.takeRequest().requestUrl!!.queryParameter("cursor"))
    }
    @Test fun numericTitlesAreNotConfusedWithYears(){
        assertNotNull(matchTrailer(movie("1917",2019),entry("1917 Trailer (2019)")))
        assertNotNull(matchTrailer(movie("2012",2009),entry("2012 - Trailer",2009)))
        assertNull(matchTrailer(movie("1917",2019),entry("1917 Trailer")))
    }
    @Test fun yearEvidenceIsRequired(){
        assertNull(matchTrailer(movie("Example"),entry("Example Trailer (1984)")))
        assertNull(matchTrailer(movie("Example"),entry("Example Trailer")))
        assertNull(matchTrailer(movie("Example",null),entry("Example Trailer (2024)")))
        assertNotNull(matchTrailer(movie("Example"),entry("Example Trailer",published=july2024)))
        assertNull(matchTrailer(movie("Example",1999),entry("Example Trailer",published=july2024)))
    }
    @Test fun exactYearIsPreferredOverNeighbour(){
        val found=findTrailers(movie("Example"),listOf(entry("Example (2023) Trailer"),entry("Example (2024) Trailer")),5)
        assertEquals(listOf(2024),found.map{it.year})
        assertEquals(1,findTrailers(movie("Example"),listOf(entry("Example (2023) Trailer")),5).size)
    }
    @Test fun seasonsBelongToSeries(){
        val season=entry("Example Season 3 Official Trailer",published=july2024)
        assertNull(matchTrailer(movie("Example"),season))
        assertEquals(3,matchTrailer(TrailerQuery(listOf("Example"),"SERIES",2019,"en-US"),season)?.season)
        assertNull(matchTrailer(TrailerQuery(listOf("Example"),"SERIES",2026,"en-US"),season))
    }
    @Test fun peerTubeListIsPagedWithoutSearchTermsAndUpdatedIncrementally(){
        fun id(i:Int)="00000000-0000-4000-8000-%012d".format(i)
        val total=150
        server.dispatcher=object:Dispatcher(){override fun dispatch(request:RecordedRequest):MockResponse{
            val start=request.requestUrl!!.queryParameter("start")!!.toInt()
            return MockResponse().setBody(JSONObject().put("total",total).put("data",JSONArray((start until minOf(start+100,total)).map{
                JSONObject().put("uuid",id(it)).put("name","Example $it Trailer").put("duration",if(it==7)9000 else 90)
                    .put("nsfw",it==8).put("publishedAt","2026-01-02T03:04:05.000Z").put("language",JSONObject().put("id","en"))
            })).toString())
        }}
        val provider=PeerTubeProvider("s",server.url("/"),"channel")
        val all=provider.index(http,emptyList()){false}
        assertEquals(148,all.size)
        assertEquals("en",all.first().language)
        assertEquals(2,server.requestCount)
        assertEquals(148,provider.index(http,all){false}.size)
        assertEquals(3,server.requestCount)
        repeat(3){
            val request=server.takeRequest()
            assertEquals(setOf("start","count","sort"),request.requestUrl!!.queryParameterNames)
            assertNull(request.getHeader("Cookie"));assertNull(request.getHeader("Referer"));assertNull(request.getHeader("Authorization"))
        }
        assertTrue(runCatching{provider.index(http,emptyList()){true}}.isFailure)
    }
    @Test fun peerTubeResolvesOwnMuxedFileAtMost1080p(){
        val uuid="00000000-0000-4000-8000-000000000001"
        val host=server.hostName
        fun file(name:String,height:Int)=JSONObject().put("fileUrl",name).put("size",1000).put("resolution",JSONObject().put("id",height))
        server.enqueue(MockResponse().setBody(JSONObject().put("uuid",uuid).put("files",JSONArray()).put("streamingPlaylists",JSONArray(listOf(JSONObject().put("files",JSONArray(listOf(
            file("https://$host/2160.mp4",2160),file("https://$host/1080.mp4",1080),file("https://$host/720.mp4",720),
            file("https://other.example.test/1080.mp4",1080),file("https://$host/a.torrent",1080),
            file("https://$host/video-only.mp4",1080).put("hasAudio",false))))))).toString()))
        val media=PeerTubeProvider("s",server.url("/"),"channel").resolve(http,TrailerEntry("s",uuid,"Example"))
        assertEquals("/1080.mp4",media.url.encodedPath)
        assertEquals(1080,media.height)
    }
    @Test fun archiveSkipsFullFilmsAndRestrictedItems(){
        fun item(length:String,restricted:Boolean=false)=MockResponse().setBody(JSONObject().put("metadata",JSONObject().put("identifier","item").apply{if(restricted)put("access-restricted-item","true")})
            .put("files",JSONArray(listOf(JSONObject().put("name","sub/a trailer.mp4").put("size","1000").put("length",length).put("height","480")))).toString())
        val provider=ArchiveProvider("a",listOf("x"),server.url("/"))
        val entry=TrailerEntry("a","item","Example")
        server.enqueue(item("132.7"));assertEquals("/download/item/sub/a%20trailer.mp4",provider.resolve(http,entry).url.encodedPath)
        server.enqueue(item("1:32:07"));assertTrue(runCatching{provider.resolve(http,entry)}.isFailure)
        server.enqueue(item("132.7",true));assertTrue(runCatching{provider.resolve(http,entry)}.isFailure)
        assertFalse(provider.allowed("archive.org.example.test"));assertFalse(provider.allowed("evilarchive.org"))
    }
    @Test fun redirectsStayWithinTheSource(){
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location","https://video.example.test/x.mp4"))
        assertTrue(runCatching{http.open(server.url("/x"),{it==server.hostName})}.isFailure)
        assertEquals(1,server.requestCount)
        // Production policy refuses plain HTTP before connecting.
        assertTrue(runCatching{TrailerHttp().open(server.url("/x"),{true})}.isFailure)
        assertEquals(1,server.requestCount)
    }
    @Test fun privateAddressesAndDeadProxyFailClosed(){
        for(a in listOf("127.0.0.1","10.0.0.1","192.168.1.1","169.254.1.1","100.64.0.1","0.0.0.0","::1","fd00::1","fe80::1"))
            assertFalse(a,publicAddress(InetAddress.getByName(a)))
        assertTrue(publicAddress(InetAddress.getByName("93.184.216.34")))
        val unused=java.net.ServerSocket(0).use{it.localPort}
        assertTrue(runCatching{TrailerHttp(TrailerRoute("127.0.0.1",unused),false).open(server.url("/x"),{true})}.isFailure)
        assertEquals(0,server.requestCount)
        assertFalse(TrailerRoute("bad host",1).valid());assertFalse(TrailerRoute("localhost",0).valid())
    }
    private fun ranged(data:ByteArray)=object:Dispatcher(){override fun dispatch(request:RecordedRequest):MockResponse{
        val from=request.getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-").toInt()
        return MockResponse().setResponseCode(206).setHeader("Content-Range","bytes $from-${data.size-1}/${data.size}").setBody(Buffer().write(data,from,data.size-from))
    }}
    @Test fun rangeReaderReturnsExactBytesForAnyOrder(){
        val data=Random(1).nextBytes(3_000_000)
        server.dispatcher=ranged(data)
        val reader=RangeReader(http,server.url("/v.mp4"),{true})
        assertEquals(3_000_000L,reader.size)
        val random=Random(2)
        for(offset in listOf(0,2_999_990,131_000,131_072)+List(40){random.nextInt(3_000_000)}){
            val target=ByteArray(70_000)
            val n=reader.read(offset.toLong(),target.size,target)
            assertEquals(minOf(70_000,3_000_000-offset),n)
            assertArrayEquals(data.copyOfRange(offset,offset+n),target.copyOf(n))
        }
        assertEquals(0,reader.read(3_000_000,10,ByteArray(10)))
        reader.close()
        assertTrue(runCatching{reader.read(0,10,ByteArray(10))}.isFailure)
    }
    @Test fun playlistIsRebuiltWithoutSourceLinks(){
        val raw="#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-TARGETDURATION:6\n#EXT-X-MAP:URI=\"https://example.test/v.mp4\",BYTERANGE=\"100@0\"\n#EXTINF:5.083333,\n#EXT-X-BYTERANGE:400@100\nhttps://example.test/v.mp4\n#EXTINF:1.5,\n#EXT-X-BYTERANGE:500@500\nother.mp4\n#EXT-X-ENDLIST\n"
        val local=localPlaylist(raw,1000,"video.mp4")!!
        assertFalse(local.contains("example"));assertFalse(local.contains("other"))
        assertTrue(local.contains("#EXTINF:5.083333,\n#EXT-X-BYTERANGE:400@100\nvideo.mp4\n#EXTINF:1.500000,\n#EXT-X-BYTERANGE:500@500\nvideo.mp4\n#EXT-X-ENDLIST"))
        assertNull(localPlaylist(raw,999,"video.mp4"))
        assertNull(localPlaylist(raw.replace("#EXT-X-ENDLIST\n",""),1000,"video.mp4"))
        assertNull(localPlaylist(raw.replace("#EXTINF:1.5","#EXT-X-KEY:METHOD=AES-128,URI=\"k\"\n#EXTINF:1.5"),1000,"video.mp4"))
    }
    @Test fun sequentialPlaybackUsesOneConnection(){
        server.dispatcher=ranged(ByteArray(2_000_000))
        val reader=RangeReader(http,server.url("/v.mp4"),{true})
        for(at in 0 until 2_000_000 step 65_536)reader.read(at.toLong(),65_536,ByteArray(65_536))
        assertEquals(1,server.requestCount)
        reader.close()
    }
    @Test fun serverWithoutRangesIsRejected(){
        server.enqueue(MockResponse().setBody("complete"))
        assertTrue(runCatching{RangeReader(http,server.url("/v.mp4"),{true})}.isFailure)
    }
    @Test fun resultCodecRejectsUrlsAndUnknownSources(){
        val video=ExtrasVideo(UUID.randomUUID().toString(),"s","Example Trailer","trailer","en",null,90)
        val good=ExtrasResult(listOf(video),mapOf("s" to "ok"))
        assertEquals(good,ExtrasResultCodec.decode(ExtrasResultCodec.encode(good)))
        assertTrue(runCatching{ExtrasResultCodec.encode(good.copy(outcomes=emptyMap()))}.isFailure)
        val raw=JSONObject(ExtrasResultCodec.encode(good)).apply{getJSONArray("videos").getJSONObject(0).put("url","https://example.test/")}
        assertTrue(runCatching{ExtrasResultCodec.decode(raw.toString())}.isFailure)
    }
}

package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.*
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
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Synthetic responses only. */
class SubtitlesTest{
    private lateinit var server:MockWebServer
    private val http=SubtitleHttp("Test v1",secure=false,dns=Dns.SYSTEM)
    private val log=mutableListOf<RecordedRequest>()
    private var answer:(RecordedRequest)->MockResponse={MockResponse().setResponseCode(500)}
    private class Accounts(vararg fields:Pair<String,String>):SubtitleAccounts{
        val map=fields.toMap().toMutableMap();var saved:String?=null;var last:SubtitleQuota?=null
        override fun has(name:String)=name in map
        override fun read(name:String)=map[name]
        override fun token()=saved
        override fun keep(token:String,host:String?){saved=token}
        override var refused=false
        override fun quota(value:SubtitleQuota){last=value}
    }
    @Before fun start(){server=MockWebServer().apply{dispatcher=object:Dispatcher(){override fun dispatch(request:RecordedRequest)=synchronized(log){log+=request;answer(request)}};start()}}
    @After fun stop()=server.shutdown()
    private fun json(o:JSONObject,code:Int=200)=MockResponse().setResponseCode(code).setBody(o.toString())
    private val srt="1\n00:00:01,000 --> 00:00:02,000\nHallo\n"
    private fun movie(languages:List<String> =listOf("nl","en"),id:String="603")=SubtitleQuery(listOf("Voorbeeld Film"),"MOVIE",2020,null,null,languages,if(id.isEmpty())"" else "TMDB",id)
    private fun episode(id:String="1399")=SubtitleQuery(listOf("Voorbeeld Serie"),"EPISODE",2011,2,5,listOf("nl"),if(id.isEmpty())"" else "TMDB",id)
    private fun zip(vararg files:Pair<String,ByteArray>)=ByteArrayOutputStream().also{out->ZipOutputStream(out).use{z->files.forEach{(n,b)->z.putNextEntry(ZipEntry(n));z.write(b);z.closeEntry()}}}.toByteArray()
    private fun open(a:Accounts)=OpenSubtitles(http,a,server.url("/api/v1/")){it==server.hostName}
    private fun row(file:Int,language:String,extra:JSONObject.()->Unit={})=JSONObject().put("attributes",JSONObject().put("language",language).put("release","R$file").put("download_count",file).put("files",JSONArray().put(JSONObject().put("file_id",file))).apply(extra))

    @Test fun wireKeepsEverythingAndRefusesTheRest(){
        val q=episode();assertEquals(q,SubtitlesCodec.query(SubtitlesCodec.query(q)))
        assertFalse(q.copy(season=null).valid());assertFalse(q.copy(languages=emptyList()).valid());assertFalse(q.copy(languages=listOf("Dutch")).valid());assertFalse(movie().copy(episode=1).valid())
        val r=SubtitleOffers(listOf(SubtitleOffer(UUID.randomUUID().toString(),"a","pt-BR","x",hearing=true,forced=true,machine=true,downloads=3)),mapOf("a" to "ok","b" to "limit"))
        assertEquals(r,SubtitlesCodec.offers(SubtitlesCodec.offers(r)))
        assertThrows(IllegalArgumentException::class.java){SubtitlesCodec.offers(r.copy(outcomes=mapOf("b" to "ok")))}
        val s=listOf(SubtitleSourceInfo("a","A","n",true,4),SubtitleSourceInfo("b","B","",false));assertEquals(s,SubtitlesCodec.sources(SubtitlesCodec.sources(s)))
        assertEquals("héé €",SubtitlesCodec.unpack(SubtitlesCodec.pack("héé €")))
        assertThrows(Exception::class.java){SubtitlesCodec.unpack(ByteArrayOutputStream().also{o->java.util.zip.GZIPOutputStream(o).use{z->repeat(40){z.write(ByteArray(100_000))}}}.toByteArray())}
    }
    @Test fun openSubtitlesSearchesInOrderAndReadsTheMarks(){
        answer={json(JSONObject().put("data",JSONArray().put(row(1,"nl")).put(row(2,"pt-br"){put("hearing_impaired",true)}).put(row(3,"en"){put("ai_translated",true)})
            .put(row(4,"nl"){put("files",JSONArray().put(JSONObject().put("file_id",4)).put(JSONObject().put("file_id",5)))})))}
        val found=open(Accounts(SubtitleAccounts.OPEN_KEY to "k")).search(movie())
        assertEquals(listOf("nl","pt-BR","en"),found.map{it.language});assertTrue(found[1].hearing);assertTrue(found[2].machine)
        assertEquals("/api/v1/subtitles?languages=en%2Cnl&tmdb_id=603&type=movie",log.single().path!!.replace("en,nl","en%2Cnl"));assertEquals("k",log.single().getHeader("Api-Key"));assertEquals("Test v1",log.single().getHeader("User-Agent"))
        log.clear();open(Accounts(SubtitleAccounts.OPEN_KEY to "k")).search(episode())
        assertEquals(listOf("episode_number","languages","parent_tmdb_id","season_number","type"),log.single().requestUrl!!.queryParameterNames.toList())
    }
    @Test fun withoutAnIdentifierOnlyTheSameTitleCounts(){
        fun about(title:String,year:Int)=JSONObject().put("title",title).put("year",year)
        answer={json(JSONObject().put("data",JSONArray().put(row(1,"nl"){put("feature_details",about("Voorbeeld film",2020))}).put(row(2,"nl"){put("feature_details",about("Voorbeeld film 2",2020))}).put(row(3,"nl"){put("feature_details",about("Voorbeeld film",2010))})))}
        assertEquals(listOf("1"),open(Accounts(SubtitleAccounts.OPEN_KEY to "k")).search(movie(id="")).map{it.key})
    }
    @Test fun aLoginIsRenewedOnceAndRefusedOnlyOnce(){
        var tokens=0;var downloads=0
        answer={r->when(r.path){
            "/api/v1/login"->json(JSONObject().put("token","t${++tokens}").put("base_url","api.opensubtitles.com"))
            "/api/v1/download"->if(r.getHeader("Authorization")=="Bearer old"){downloads++;MockResponse().setResponseCode(401)} else{downloads++;json(JSONObject().put("link",server.url("/file.srt").toString()).put("remaining",7))}
            "/file.srt"->MockResponse().setBody(srt);else->MockResponse().setResponseCode(404)
        }}
        val a=Accounts(SubtitleAccounts.OPEN_KEY to "k",SubtitleAccounts.OPEN_USER to "u",SubtitleAccounts.OPEN_PASSWORD to "p").also{it.saved="old"}
        assertEquals(srt,open(a).fetch(FoundSubtitle("opensubtitles","12","nl","")).toString(Charsets.UTF_8))
        assertEquals(1,tokens);assertEquals(2,downloads);assertEquals(7,a.last?.remaining)
        // The file itself is fetched without any secret when it stands elsewhere, and never needs the login.
        a.saved=null;answer={MockResponse().setResponseCode(401)};log.clear()
        repeat(2){assertThrows(SubtitleAccount::class.java){open(a).fetch(FoundSubtitle("opensubtitles","12","nl",""))}}
        assertEquals(1,log.size)
    }
    @Test fun nothingLeftTodayIsALimit(){
        val a=Accounts(SubtitleAccounts.OPEN_KEY to "k");answer={json(JSONObject().put("message","quota").put("remaining",-1),406)}
        assertThrows(SubtitleLimit::class.java){open(a).fetch(FoundSubtitle("opensubtitles","12","nl",""))};assertEquals(0,a.last?.remaining)
    }
    @Test fun secretsStayWithTheirOwnHost(){
        val other=MockWebServer().apply{enqueue(MockResponse().setBody(srt));start()}
        try{
            answer={MockResponse().setResponseCode(302).setHeader("Location",other.url("/x"))}
            http.call(server.url("/a"),{true},mapOf("Api-Key" to "k"));assertNull(other.takeRequest().getHeader("Api-Key"))
            assertThrows(java.io.IOException::class.java){http.call(server.url("/a"),{it=="nowhere.example"})}
        }finally{other.shutdown()}
    }
    @Test fun subDlAsksPerLanguageAndTakesTheRightEpisode(){
        fun sub(url:String,extra:JSONObject.()->Unit={})=JSONObject().put("url",url).put("release_name","R").put("season",2).put("episode",5).apply(extra)
        val pack=zip("S02E04.srt" to "x".toByteArray(),"S02E05.srt" to srt.toByteArray(),"readme.txt" to "hoi".toByteArray())
        answer={r->if(r.path!!.startsWith("/subtitle/"))MockResponse().setBody(Buffer().write(pack)) else json(JSONObject().put("status",true).put("results",JSONArray().put(JSONObject().put("tmdb_id",1399).put("name","Voorbeeld Serie")))
            .put("subtitles",JSONArray().put(sub("/subtitle/1-1.zip"){put("full_season",true)}).put(sub("/subtitle/1-2.zip"){put("episode",6)}).put(sub("https://elsewhere.example/1.zip")).put(sub("/subtitle/1-3.zip"){put("hi",true)})))}
        val p=SubDl(http,Accounts(SubtitleAccounts.SUBDL_KEY to "k"),server.url("/api"),server.url("/"))
        val found=p.search(episode());assertEquals(listOf("/subtitle/1-1.zip","/subtitle/1-3.zip"),found.map{it.key});assertTrue(found[1].hearing);assertEquals("NL",log.single().requestUrl!!.queryParameter("languages"))
        assertEquals(srt,p.fetch(found[0]).toString(Charsets.UTF_8))
        assertEquals("Another title",emptyList<FoundSubtitle>(),p.search(episode().copy(externalId="7")))
        answer={json(JSONObject().put("status",false).put("error","can't find movie or tv"))};assertEquals(0,p.search(movie()).size)
        answer={json(JSONObject().put("status",false).put("error","Invalid API key"),403)};assertThrows(SubtitleAccount::class.java){p.search(movie())}
    }
    @Test fun gestdownKnowsSeriesByName(){
        answer={r->when{
            r.path!!.startsWith("/shows/search/")->json(JSONObject().put("shows",JSONArray().put(JSONObject().put("id","aa-1").put("name","Voorbeeld Serie Extra")).put(JSONObject().put("id","bb-2").put("name","Voorbeeld Serie (2011)"))))
            r.path=="/subtitles/get/bb-2/2/5/nld"->json(JSONObject().put("matchingSubtitles",JSONArray().put(JSONObject().put("downloadUri","/subtitles/download/9f-1").put("version","WEB").put("completed",true)).put(JSONObject().put("downloadUri","/subtitles/download/9f-2").put("completed",false))))
            else->MockResponse().setResponseCode(404)
        }}
        val p=Gestdown(http,server.url("/"));assertEquals(listOf("/subtitles/download/9f-1"),p.search(episode()).map{it.key});assertFalse(p.handles(movie()))
        answer={MockResponse().setResponseCode(423)};assertThrows(SubtitleLimit::class.java){p.search(episode())}
    }
    @Test fun zipAndTextAreCheckedBeforeTheyAreUsed(){
        assertNull("A film in halves",SubtitleText.unzip(zip("film.cd1.srt" to srt.toByteArray(),"film.cd2.srt" to srt.toByteArray()),null,null))
        assertNull("Another episode",SubtitleText.unzip(zip("Serie.S02E04.srt" to srt.toByteArray()),2,5))
        assertEquals("Without a number",srt,SubtitleText.unzip(zip("serie.srt" to srt.toByteArray()),2,5)?.toString(Charsets.UTF_8))
        assertEquals("Zażółć",SubtitleText.read(("1\n00:00:01,000 --> 00:00:02,000\nZażółć").toByteArray(charset("windows-1250")),"pl").lines().last())
        assertThrows(java.io.IOException::class.java){SubtitleText.read("<html>Too many requests</html>".toByteArray(),"nl")}
        assertThrows(java.io.IOException::class.java){SubtitleText.unzip(zip(*Array(16){"$it.bin" to ByteArray(2_000_000)}),null,null)}
    }
    @Test fun oneSourceThatFailsLeavesTheOthers(){
        class Fake(override val id:String,val result:()->List<FoundSubtitle>):SubtitleProvider{override fun search(q:SubtitleQuery)=result();override fun fetch(found:FoundSubtitle)=srt.toByteArray();override fun check():SubtitleQuota?=null}
        var on=setOf("opensubtitles","subdl","gestdown")
        val engine=SubtitleEngine({on},listOf(Fake("opensubtitles"){throw SubtitleLimit()},Fake("subdl"){listOf(FoundSubtitle("subdl","1","nl","a"),FoundSubtitle("subdl","2","fr","b"))},Fake("gestdown"){error("x")}))
        val r=engine.search(movie());assertEquals(mapOf("opensubtitles" to "limit","subdl" to "ok","gestdown" to "failed"),r.outcomes);assertEquals(listOf("nl"),r.offers.map{it.language})
        assertEquals(srt,engine.fetch(r.offers.single().ref));assertNull(engine.fetch(UUID.randomUUID().toString()))
        on=emptySet();assertNull("Switched off meanwhile",engine.fetch(r.offers.single().ref));assertEquals(0,engine.sources(true).size)
    }
    @Test fun demoSubtitlesAreRealSubtitles(){
        val rows=DemoSubtitles.search(episode());assertEquals(3,rows.size);rows.forEach{SubtitleText.read(DemoSubtitles.text(it).toByteArray(),it.language)}
    }
}

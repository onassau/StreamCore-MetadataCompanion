package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ExternalScore
import nl.streamcore.ipc.RatingSourceInfo
import nl.streamcore.ipc.RatingsCodec
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

/** Invented numbers and no network; nothing of IMDb is used. */
class ImdbRatingsTest{
    @get:Rule val folder=TemporaryFolder()
    private val memory=HashMap<String,String>()
    private val marks=object:SeriesMarks{override fun text(key:String)=memory[key];override fun save(key:String,value:String?){if(value==null)memory.remove(key) else memory[key]=value}}
    private var text="tconst\taverageRating\tnumVotes\ntt0000009\t5.5\t12\ntt10000000\t9.3\t3100000\ntt0000120\t10.0\t7\nbroken line\ntt77\tN/A\t3\ntt0000121\t0.0\t0\n"
    private var code=200
    private var asked=0
    private var tag:String?=null
    private var now=1_000_000_000_000L
    private var mobile=false
    private val file by lazy{File(folder.root,"scores.bin")}
    private val http=OkHttpClient.Builder().addInterceptor{chain->
        asked++;tag=chain.request().header("If-None-Match")
        val body=ByteArrayOutputStream().also{o->GZIPOutputStream(o).use{it.write(text.toByteArray())}}.toByteArray()
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("Test").header("ETag","\"one\"").body((if(code==200)body else ByteArray(0)).toResponseBody()).build()
    }.build()
    private fun ratings(minimum:Int=1)=ImdbRatings(file,marks,minimum=minimum,metered={mobile},http=http){now}

    @Test fun offUntilSwitchedOnAndOffDeletesEverything(){
        val r=ratings();assertFalse(r.refresh());assertFalse(r.due());assertNull(r.source());assertEquals(0,asked)
        r.enabled=true;assertEquals("",r.source()!!.revision);assertTrue(r.refresh())
        assertTrue(r.source()!!.revision.isNotEmpty() && r.source()!!.valid());assertEquals(4,r.state().count)
        r.enabled=false;assertFalse(file.exists());assertTrue(memory.isEmpty());assertTrue(r.find(listOf("tt0000009")).isEmpty())
    }
    @Test fun findsExactTitlesOnly(){
        val r=ratings();r.enabled=true;r.refresh()
        assertEquals(listOf(ExternalScore("tt10000000",9.3,3_100_000),ExternalScore("tt0000009",5.5,12),ExternalScore("tt0000120",10.0,7),ExternalScore("tt0000121",0.0,0)),
            r.find(listOf("tt10000000","tt0000009","tt0000120","tt0000121","tt0000122","tt77","nm0000009","tt99999999999")))
    }
    @Test fun aBadFileNeverReplacesAGoodOne(){
        val r=ratings();r.enabled=true;r.refresh();val revision=r.revision()
        now+=2*86_400_000L;text="something else\n";assertFalse(r.refresh());assertEquals(1,r.find(listOf("tt0000009")).size);assertEquals(revision,r.revision());assertTrue(r.state().failed)
        assertFalse(ratings(minimum=100).refresh())
        code=500;assertFalse(r.refresh());assertFalse(File(file.path+".tmp").exists())
        // Tried again after an hour, not at once.
        assertFalse(r.due());now+=3_700_000L;assertTrue(r.due())
    }
    @Test fun onceADayAndOnceAWeekOverMobileData(){
        val r=ratings();r.enabled=true;assertTrue(r.due());r.refresh();assertFalse(r.due())
        now+=86_400_001L;assertTrue(r.due());mobile=true;assertFalse(r.due());now+=6*86_400_000L;assertTrue(r.due())
        // Unchanged: the scores stay, and count as fresh.
        code=304;val revision=r.revision();assertTrue(r.refresh());assertEquals("\"one\"",tag);assertEquals(revision,r.revision());assertFalse(r.due())
    }
    @Test fun aSourceThatIsOffIsNotMentioned(){
        val on=RatingSourceInfo(ImdbRatings.ID,"IMDb",ImdbRatings.NOTICE,ImdbRatings.NAMESPACE,"7")
        assertEquals(listOf("own"),RatingSources.all(null,null,false).map{it.id})
        assertEquals(listOf("imdb","own"),RatingSources.all(on,null,false).map{it.id})
        val all=RatingSources.all(on,null,false);assertEquals(all,RatingsCodec.sources(RatingsCodec.sources(all)))
        assertTrue(runCatching{RatingsCodec.scores("""[{"id":"a","rating":11,"votes":1}]""")}.isFailure)
    }
}

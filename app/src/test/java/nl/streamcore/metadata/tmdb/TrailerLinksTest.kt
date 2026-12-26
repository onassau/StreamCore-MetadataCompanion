package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ExtrasResult
import nl.streamcore.ipc.ExtrasResultCodec
import nl.streamcore.ipc.ExtrasVideo
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Synthetic service and answers only. */
class TrailerLinksTest {
    private val source=LinkSource("example","Example","P1",Regex("[A-Za-z0-9_-]{11}"))
    private fun claim(value:Any?,rank:String="preferred")=JSONObject().put("rank",rank).put("mainsnak",JSONObject().put("datavalue",JSONObject().put("value",value)))
    private fun format(vararg rows:JSONObject)=source.format(JSONObject().put("claims",JSONObject().put("P1630",JSONArray(rows.toList()))))
    private val good="https://www.example.test/watch?v=\$1"

    @Test fun onlyListedVideosOfThisServiceAreUsed(){
        fun row(key:String,type:String,official:Boolean,site:String="Example",language:String="en")=JSONObject().put("key",key).put("site",site).put("type",type).put("official",official).put("name","$type $key").put("iso_639_1",language)
        val found=source.known(JSONArray(listOf(row("teaser_____","Teaser",true),row("fan________","Trailer",false),row("official___","Trailer",true,language="nl"),
            row("elsewhere__","Trailer",true,"Other"),row("../bad","Trailer",true),row("bloopers___","Bloopers",true))))
        assertEquals(listOf("official___","fan________","teaser_____"),found.map{it.entry.asset})
        assertEquals("nl",found[0].entry.language)
    }
    @Test fun thePreferredFormatMakesTheLink(){
        assertEquals(good,format(claim("https://img.example.test/\$1.jpg","normal"),claim(good),claim("https://old.example.test/\$1","deprecated")))
        assertEquals("https://www.example.test/watch?v=AAAAAAAAAAA",source.link(good,"AAAAAAAAAAA").toString())
        assertNull(source.link(good,"AAAAAAAAAA&"));assertNull(source.link(good,"short"))
    }
    @Test fun anAlteredOrUnclearFormatIsRefused(){
        assertNull(format());assertNull(source.format(JSONObject()))
        assertNull(format(claim(good,"normal")));assertNull(format(claim(good),claim("https://www.example.test/\$1")))
        for(bad in listOf("http://www.example.test/\$1","https://www.other.test/\$1","https://example.other.test/\$1","https://notexample.test/\$1","https://user@www.example.test/\$1",
            "https://www.example.test:8443/\$1","https://www.example.test/","https://www.example.test/\$1/\$1","https://\$1.example.test/","intent://www.example.test/\$1","javascript:\$1",7))
            assertNull(bad.toString(),format(claim(bad)))
    }
    @Test fun anExternalResultNeverCarriesAnAddress(){
        val video=ExtrasVideo("00000000-0000-4000-8000-000000000000","example","Trailer","trailer",external=true)
        val raw=ExtrasResultCodec.encode(ExtrasResult(listOf(video,video.copy(ref="00000000-0000-4000-8000-000000000001",external=false)),mapOf("example" to "ok")))
        assertFalse(raw.contains("http"));assertEquals(listOf(true,false),ExtrasResultCodec.decode(raw).videos.map{it.external})
        // A host without this feature sees exactly the fields it already knows.
        assertEquals(1,Regex("\"external\"").findAll(raw).count())
    }
}

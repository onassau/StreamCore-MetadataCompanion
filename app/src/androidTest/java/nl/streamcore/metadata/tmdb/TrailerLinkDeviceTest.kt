package nl.streamcore.metadata.tmdb

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.Dns
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrailerLinkDeviceTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun formatIsFetchedOnceAndKeptWhenTheCatalogFails()=MockWebServer().use{server->
        context.getSharedPreferences("trailer_link_formats",0).edit().clear().commit();LinkFormats.retry()
        val source=LinkSource("example","Example","P1",Regex("[a-z]{3}"))
        val formats=LinkFormats(context,server.url("/"));val http=TrailerHttp(secure=false,dns=Dns.SYSTEM,agent=LinkFormats.AGENT)
        val good="https://www.example.test/\$1"
        server.enqueue(MockResponse().setBody("""{"claims":{"P1630":[{"mainsnak":{"datavalue":{"value":"$good"}},"rank":"preferred"}]}}"""))
        assertEquals(good,formats.get(source,http));assertEquals(good,formats.get(source,http))
        val request=server.takeRequest()
        assertEquals("/w/api.php?action=wbgetclaims&entity=P1&property=P1630&format=json",request.path)
        assertEquals(LinkFormats.AGENT,request.getHeader("User-Agent"));assertNull(request.getHeader("Cookie"))
        server.enqueue(MockResponse().setResponseCode(429))
        assertTrue(runCatching{formats.get(source,http,true)}.isFailure)
        assertEquals(good,formats.get(source,http));assertEquals(2,server.requestCount)
        context.getSharedPreferences("trailer_link_formats",0).edit().clear().commit();LinkFormats.retry()
    }
    @Test fun handoverBelongsToThisAppAndCannotBeChanged(){
        val link=externalView(context,"https://www.example.test/abc".asUrl())
        assertEquals(context.packageName,link.creatorPackage)
        if(Build.VERSION.SDK_INT>=31){assertTrue(link.isActivity);assertTrue(link.isImmutable)}
        link.cancel()
    }
    @Test fun anEarlierPlaybackChoiceIsNotAChoiceToOpenLinks(){
        val prefs=context.getSharedPreferences("trailer_sources",0);prefs.edit().clear().putBoolean("enabled_youtube",true).commit()
        val sources=TrailerSources(context)
        assertFalse(sources.enabled("youtube"));assertTrue(sources.descriptors(true).isEmpty())
        prefs.edit().clear().commit()
    }
}

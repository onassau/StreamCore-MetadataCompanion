package nl.streamcore.metadata.tmdb

import java.io.FileInputStream
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.Dns
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/** The actual content URI that a paired player opens, backed by a synthetic loopback server. */
@RunWith(AndroidJUnit4::class)
class TrailerStreamTest {
    @Test fun grantedStreamIsSeekableAndStopsAfterRelease(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val data=Random(3).nextBytes(1_500_000)
        MockWebServer().use{server->
            server.dispatcher=object:Dispatcher(){override fun dispatch(request:RecordedRequest):MockResponse{
                val from=request.getHeader("Range")!!.removePrefix("bytes=").removeSuffix("-").toInt()
                return MockResponse().setResponseCode(206).setHeader("Content-Range","bytes $from-${data.size-1}/${data.size}")
                    .setBody(Buffer().write(data,from,data.size-from))
            }}
            server.start()
            val reader=RangeReader(TrailerHttp(secure=false,dns=Dns.SYSTEM),server.url("/v.mp4"),{true})
            val owner=Any()
            val list="#EXTM3U\n#EXT-X-ENDLIST\n"
            val stream=TrailerGrants.create(context,reader,list,context.packageName,owner)
            assertEquals("application/x-mpegURL",stream.mime)
            assertEquals(list,context.contentResolver.openInputStream(stream.uri)!!.use{it.readBytes().toString(Charsets.UTF_8)})
            val uri=stream.uri.buildUpon().path("/"+stream.uri.pathSegments[0]+"/video.mp4").build()
            context.contentResolver.openAssetFileDescriptor(uri,"r")!!.use{fd->
                assertEquals(1_500_000L,fd.parcelFileDescriptor.statSize)
                FileInputStream(fd.fileDescriptor).use{input->
                    for(offset in listOf(0,1_400_000,200_000)){
                        input.channel.position(offset.toLong())
                        val target=ByteArray(50_000);var done=0
                        while(done<target.size){val n=input.read(target,done,target.size-done);assertTrue(n>0);done+=n}
                        assertArrayEquals(data.copyOfRange(offset,offset+50_000),target)
                    }
                }
            }
            assertTrue(runCatching{context.contentResolver.openAssetFileDescriptor(stream.uri.buildUpon().appendPath("x").build(),"r")}.isFailure)
            TrailerGrants.release(context,owner)
            // Picture and sound apart: every file of this stream opens, and nothing else.
            fun reader()=RangeReader(TrailerHttp(secure=false,dns=Dns.SYSTEM),server.url("/v.mp4"),{true})
            val both=TrailerGrants.create(context,mapOf("video.mp4" to reader(),"audio.mp4" to reader()),mapOf("index.m3u8" to list,"video.m3u8" to list,"audio.m3u8" to list),context.packageName,owner)
            fun part(name:String)=both.uri.buildUpon().path("/"+both.uri.pathSegments[0]+"/"+name).build()
            for(name in listOf("index.m3u8","video.m3u8","audio.m3u8"))assertEquals("application/x-mpegURL",context.contentResolver.getType(part(name)))
            for(name in listOf("video.mp4","audio.mp4","video.m3u8","audio.m3u8"))context.contentResolver.openAssetFileDescriptor(part(name),"r")!!.close()
            assertTrue(runCatching{context.contentResolver.openAssetFileDescriptor(part("other.mp4"),"r")}.isFailure)
            TrailerGrants.release(context,owner)
            assertTrue(runCatching{context.contentResolver.openAssetFileDescriptor(part("audio.mp4"),"r")}.isFailure)
            assertTrue(runCatching{context.contentResolver.openAssetFileDescriptor(uri,"r")}.isFailure)
        }
    }
}

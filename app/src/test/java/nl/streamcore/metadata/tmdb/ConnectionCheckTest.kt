package nl.streamcore.metadata.tmdb

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test

class ConnectionCheckTest {
    @Test fun explicitAuthenticationCheckSendsNoTitleOrQuery(){
        MockWebServer().use{server->
            server.enqueue(MockResponse().setBody("""{"success":true}"""))
            val result=TmdbClient(server.url("/3/")).checkConnection("synthetic")
            assertTrue(result is ApiOutcome.Data && result.json.optBoolean("success"))
            val request=server.takeRequest()
            assertEquals("/3/authentication",request.path)
            assertEquals("Bearer synthetic",request.getHeader("Authorization"))
        }
    }
    @Test fun authenticationFailureAndRateLimitAreNotSuccess(){
        MockWebServer().use{server->
            server.enqueue(MockResponse().setResponseCode(401))
            server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After","30"))
            val client=TmdbClient(server.url("/3/"))
            assertEquals(ApiOutcome.Rejected,client.checkConnection("synthetic"))
            assertEquals(ApiOutcome.Backoff(30),client.checkConnection("synthetic"))
            assertTrue(client.checkConnection("synthetic") is ApiOutcome.Backoff)
            assertEquals(2,server.requestCount)
        }
    }
}

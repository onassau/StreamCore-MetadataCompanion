package nl.streamcore.metadata.tmdb

import org.junit.Assert.*
import org.junit.Test

class AdaptivePacingTest{
    @Test fun learnsAndRespectsManualAndRetryAfter(){
        val traffic=ApiTraffic(2000)
        assertEquals(0L,traffic.reserve(1000))
        assertEquals(2000L,traffic.paceWait(1000))
        repeat(30){traffic.response(1000,200,null,null)}
        assertEquals(1900,traffic.snapshot(1000).intervalMs)
        traffic.configure(500)
        assertEquals(500L,traffic.paceWait(1000))
        traffic.response(1000,429,null,30)
        assertTrue(traffic.snapshot(1000).intervalMs>1900)
        assertEquals(30L,traffic.reserve(1000))
        traffic.configure(0)
        assertTrue(traffic.paceWait(1000)>1900)
    }
    @Test fun startsAtThreeRequestsASecondAndNeverGoesFaster(){
        val traffic=ApiTraffic(API_INTERVAL)
        var now=1000L
        // A full minute at this pace stays below the local limit.
        repeat(200){assertEquals(0L,traffic.reserve(now));traffic.response(now,200,null,null);assertEquals(300L,traffic.paceWait(now));now+=300}
        assertEquals(300,traffic.snapshot(now).intervalMs)
        traffic.response(now,429,null,2)
        assertEquals(400,traffic.snapshot(now).intervalMs)
        assertEquals(2L,traffic.reserve(now))
    }
}

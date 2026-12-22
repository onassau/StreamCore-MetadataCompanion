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
}

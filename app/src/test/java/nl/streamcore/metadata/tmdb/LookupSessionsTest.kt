package nl.streamcore.metadata.tmdb

import org.junit.Assert.*
import org.junit.Test

class LookupSessionsTest {
    @Test fun anotherLookupLeavesTheResultsOfSomebodyWhoIsStillChoosing(){
        var now=0L;val gone=mutableSetOf<String>()
        val sessions=LookupSessions<String,Long>(3){owner,expires->now<expires && owner !in gone}
        sessions.put("user",100L);sessions.put("background",100L)
        assertEquals(100L,sessions["user"])
        // A new search of the same client replaces its own results only.
        sessions.put("background",120L);sessions.remove("background")
        assertEquals(100L,sessions["user"]);assertNull(sessions["background"])
        // Results end by time and with their client, and then make room first.
        sessions.put("a",50L);sessions.put("b",200L);now=60L
        assertNull(sessions["a"])
        sessions.put("c",200L);assertEquals(100L,sessions["user"])
        gone+="b";assertNull(sessions["b"])
        sessions.put("d",200L);assertEquals(100L,sessions["user"])
        // The number stays bounded: the oldest goes.
        sessions.put("e",200L);assertNull(sessions["user"]);assertEquals(200L,sessions["c"])
        sessions.clear();assertNull(sessions["c"])
    }
}

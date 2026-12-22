package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ExtrasProviderCodec
import nl.streamcore.ipc.ExtrasProviderDescriptor
import org.junit.Assert.*
import org.junit.Test

class ExtrasProviderTest {
    @Test fun registryHasUniqueStableIds(){
        val sources=TrailerSources.registry
        assertEquals(2,sources.size)
        assertEquals(sources.size,sources.distinctBy{it.id}.size)
        assertTrue(sources.all{ExtrasProviderDescriptor(it.id,it.label,false,false).valid()})
    }
    @Test fun descriptorCodecRejectsUnexpectedFieldsAndDuplicateIds(){
        val candidate=ExtrasProviderDescriptor("example","Example",false,false)
        assertEquals(listOf(candidate),ExtrasProviderCodec.decode(ExtrasProviderCodec.encode(listOf(candidate))))
        assertTrue(runCatching{ExtrasProviderCodec.encode(listOf(candidate,candidate))}.isFailure)
        assertTrue(runCatching{ExtrasProviderCodec.decode("""[{"id":"example","label":"Example","enabled":false,"ready":true}]""")}.isFailure)
        assertTrue(runCatching{ExtrasProviderCodec.decode("""[{"id":"example","label":"Example","enabled":false,"ready":false,"url":"https://example.test/"}]""")}.isFailure)
    }
}

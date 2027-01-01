package nl.streamcore

import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test

/** One search for films, series and people: suggestions while typing, everything after the search key, and somebody's page. */
class SearchRenderTest:RenderBase(){
    private fun type(words:String,name:String){ui.onAllNodes(hasSetTextAction())[0].performTextReplacement(words);settle(3000);shot(name);tree(name)}
    private fun there(tag:String)=ui.onAllNodesWithTag(tag).fetchSemanticsNodes().size
    @Test fun search()=film{
        tap("Films");settle(8000)
        ui.onAllNodes(hasSetTextAction())[0].performClick();settle(3000)
        type("ko","suggest-two");assertEquals(1,there("search-suggestions"))
        type("de","suggest-de")
        type("mira valkenhorst","suggest-person");assertEquals("The name of a person",1,there("search-group:PERSON"))
        ui.onNodeWithTag("person:Mira Valkenhorst").performClick();settle(5000);shot("suggest-person-page");assertEquals(1,there("person-page"));back()
        type("ma","suggest-ma")
        ui.onAllNodes(hasSetTextAction())[0].performImeAction();settle(5000);shot("results");tree("results");assertEquals(1,there("search-results"))
        ui.onNodeWithTag("search-group:PERSON").performClick();settle(3000);shot("results-people");assertEquals(1,there("search-people"));back()
        ui.onNodeWithTag("search-group:MOVIE").performClick();settle(6000);shot("results-films");assertEquals(0,there("search-over"));back();settle(2000)
        assertEquals("Back at the results",1,there("search-results"));back();settle(2000);assertEquals(0,there("search-over"));shot("search-closed")
        tap("TV",0);settle(4000);type("nieuws","suggest-tv")
    }
}

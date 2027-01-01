package nl.streamcore
import androidx.compose.ui.test.*
import org.junit.Test
/** The two screens of the panel about searching: suggestions while typing, and all results after the search key. */
class SearchPanelTest:RenderBase(){
    @Test fun panel()=film{
        tap("Films");settle(6000)
        ui.onAllNodes(hasSetTextAction())[0].performClick();settle(500)
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("st");settle(3000);shot("search-type")
        ui.onAllNodes(hasSetTextAction())[0].performImeAction();settle(4000);shot("search-results")
    }
}

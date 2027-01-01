package nl.streamcore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.streamcore.metadata.tmdb.DemoMode
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** Choosing takes a person longer than a lookup takes the background. Each class has its own process. */
class KeptResultsTest:RenderBase(){
    @Test fun aLookupInBetweenDoesNotTakeTheChoiceAway()=work{withContext(Dispatchers.Main){
        val choice=ExtensionPreference(app).read()!!;val title=DEMO_TITLE
        suspend fun client()=MetadataServiceClient(app,choice).also{it.connect();it.status()}
        val user=client();val query=MetadataQuery(title,"MOVIE",null,"nl-NL");val found=user.search(query)
        repeat(3){val other=client();other.search(query.copy(title=OTHER_TITLE));other.close()}
        assertEquals(title,user.details(found,found.candidates.first{it.title==title}).title);user.close()
    }}
}
private const val DEMO_TITLE="Noorderlicht";private const val OTHER_TITLE="Zandzee"
abstract class ChoicePanelBase:RenderBase(){
    internal var saved:MetadataRecord?=null
    /** Two years that contradict each other: StreamCore never matches this by itself. */
    protected val media=Media("m","choice","$DEMO_TITLE (2010)",MediaKind.MOVIE,providerYear=2014)
    protected fun show(content:@androidx.compose.runtime.Composable ()->Unit){
        shadowOf(app.packageManager).addOrUpdateActivity(android.content.pm.ActivityInfo().apply{packageName=app.packageName;name=ComponentActivity::class.java.name;applicationInfo=app.applicationInfo})
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent{Surface{Column(Modifier.verticalScroll(rememberScrollState())){content()}}}
    }
    /** Says what stood on the screen instead. */
    protected fun wait(ready:()->Boolean)=try{ui.waitUntil(15_000){shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20));ready()}}catch(e:ComposeTimeoutException){
        throw AssertionError("On screen: "+ui.onAllNodes(SemanticsMatcher("text"){true}).fetchSemanticsNodes().mapNotNull{it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString()},e)
    }
    protected fun await(text:String)=wait{ui.onAllNodes(hasText(text,true)).fetchSemanticsNodes().isNotEmpty()}
    protected fun tap(node:SemanticsMatcher){wait{ui.onAllNodes(node and isEnabled()).fetchSemanticsNodes().isNotEmpty()};ui.onAllNodes(node)[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)}
    /** The metadata app cannot answer at the moment of confirming; afterwards one tap is enough. */
    protected fun confirmTwice(){
        tap(hasText("$DEMO_TITLE ·",true) and hasClickAction())
        wait{ui.onAllNodes(hasContentDescription("Bevestigen") or hasText("Bevestigen")).fetchSemanticsNodes().isNotEmpty()}
        DemoMode.set(app,false)
        tap((hasContentDescription("Bevestigen") or hasText("Bevestigen")) and hasClickAction())
        await("Je keuze is onthouden: $DEMO_TITLE")
        DemoMode.set(app,true)
        tap(hasText("Opnieuw proberen") and hasClickAction())
    }
    internal fun stored()=work{MetadataEngine.open(app).cache.match(metadataCacheKey(media,"nl-NL"))}
}
class ManualChoiceTest:ChoicePanelBase(){
    @Test fun tryAgainUsesTheSameChoice(){
        show{HeadlessLookupPanel(media,MetadataQuery(DEMO_TITLE,"MOVIE",null,"nl-NL")){saved=it}}
        tap(hasText("Zoeken binnen StreamCore"));confirmTwice()
        wait{saved!=null};assertEquals(DEMO_TITLE,saved?.title);assertEquals("MANUAL",stored()?.origin)
    }
}
class DetailChoiceTest:ChoicePanelBase(){
    @Test fun tryAgainUsesTheSameChoice(){
        ResourcePreferences(app).setPosterMode(0)
        show{AutomaticMetadataPanel(media,"nl-NL",listOf(media.source)){}}
        confirmTwice()
        wait{stored()!=null};assertEquals("MANUAL",stored()?.origin);assertEquals(DEMO_TITLE,stored()?.title)
    }
}

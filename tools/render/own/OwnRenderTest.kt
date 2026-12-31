package nl.streamcore.metadata.tmdb

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The real screens with an invented state: no token, no paired app and no network are involved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rGB-w411dp-h891dp-night-xhdpi",application=android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OwnRenderTest{
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val out=File(System.getProperty("render.out")!!).also{it.mkdirs()}
    private var shown by mutableStateOf(state(0))
    private fun state(step:Int,paired:Boolean=false,on:Set<String> =emptySet(),host:String?=null,imdb:ImdbState=ImdbState(),subtitles:List<SubtitleSourceState> =subtitles())=CompanionSnapshot(
        step=step,token=paired,logo=null,reviewed=false,metadataHost="nl.streamcore".takeIf{paired},metadataPaired=paired,trailerHost="nl.streamcore".takeIf{paired},trailerPaired=paired,
        sources=TrailerSources.registry.map{it to (it.id in on)},route=Triple(false,"127.0.0.1",9050),caller=host,pin="6dbff9d6d88efc16f5c5a46c120c46e565b87c0e1d84b1036d49cd4b05093c93".takeIf{host!=null},
        extrasOnly=false,lastCheck=0L,traffic=TmdbClient(traffic=ApiTraffic()).snapshot(),theme="dark",series=SeriesListState(true,1,79,false,0L),version="0.8.6 · build 28",demo=true,together=host!=null,imdb=imdb,subtitles=subtitles)
    private fun subtitles(vararg on:String,key:Boolean=false)=SubtitleSources.LABELS.map{(id,label)->SubtitleSourceState(id,label,id in on,id=="gestdown" || key,key && id=="opensubtitles",if(key && id=="opensubtitles")SubtitleQuota(14,20) else null)}
    private fun shot(name:String){
        ui.waitForIdle();val v=ui.activity.window.decorView;val image=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888);v.draw(Canvas(image))
        File(out,"$name.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun screens(){
        val nothing=CompanionActions({},{},{},{},{},{},{},{},{_,_->},{},{_,_,_->},{},{},{},{},{},{},{},{})
        ui.setContent{CompanionExperience(shown,false,false,"",nothing)}
        for((name,value) in listOf("own-welcome" to state(0),"own-token" to state(1),"own-trailers" to state(2,on=setOf("digital-digest","internet-archive")),"own-ratings" to state(5,true,imdb=ImdbState(true,1_500_000,1_798_300_000_000L)),"own-dashboard" to state(5,true,setOf("digital-digest","internet-archive")),"own-subtitles" to state(5,true,subtitles=subtitles("opensubtitles","subdl","gestdown",key=true)),"own-subtitles-new" to state(5,true,subtitles=subtitles("opensubtitles")),"own-together" to state(0,host="nl.streamcore"))){
            ui.runOnUiThread{shown=value};shot(name)
            if(name=="own-ratings"){ui.onNodeWithTag("section-ratings").performScrollTo().performClick();ui.waitForIdle();ui.onNodeWithTag("section-ratings").performScrollTo();shot(name)}
            if(name.startsWith("own-subtitles")){val section=ui.onNodeWithTag("section-subtitles");section.performScrollTo();if(name=="own-subtitles")section.performClick();ui.waitForIdle();ui.onNodeWithTag("subtitles-opensubtitles").performScrollTo();shot(name)
                ui.onAllNodes(hasScrollAction())[0].performTouchInput{swipeUp(startY=height*.9f,endY=height*.3f,durationMillis=500)};shot(name+"2")}
            if(name=="own-trailers"){ui.onAllNodes(hasScrollAction())[0].performTouchInput{swipeUp(startY=height*.9f,endY=height*.1f,durationMillis=500)};shot("own-trailers2")}
        }
    }
}

package nl.streamcore

import android.content.*
import android.content.pm.*
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.*
import nl.streamcore.metadata.tmdb.DemoMode
import nl.streamcore.metadata.tmdb.MetadataLookupService
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowBinder
import java.io.File
import java.security.Security

/**
 * The real app, the real import and the real metadata service with the bundled demo. Nothing is mocked above the key store
 * and the identity of the two apps, so this is an end-to-end check and the source of the screenshots at the same time.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="nl-rNL-w411dp-h891dp-xhdpi",application=StreamCoreApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class RenderBase{
    @get:Rule val ui=createEmptyComposeRule()
    private val app:Context get()=ApplicationProvider.getApplicationContext()
    private val extension="nl.streamcore.metadata.tmdb"
    private val out=File(System.getProperty("render.out")!!).also{it.mkdirs()}
    private fun <T> work(block:suspend ()->T):T{
        val job=CoroutineScope(Dispatchers.IO).async{block()};val end=System.currentTimeMillis()+60_000
        while(!job.isCompleted){pass(10);Thread.sleep(1);check(System.currentTimeMillis()<end){"Timeout"}}
        return runBlocking{job.await()}
    }
    /** What the app does title by title in the background, here in one go. */
    private suspend fun recognise(){
        val engine=CatalogEngine(app);val dao=engine.db.identityIndex();val sources=listOf(DemoProvider.SOURCE);val prefs=ResourcePreferences(app)
        val index=ProgressiveIdentityIndex(engine.db,MetadataCacheDb.get(app),engine.crypto,{ExtensionPreference(app).read()}){prefs.posterMode()}
        for(kind in listOf("MOVIE","SERIES")){
            var title=""
            while(true){
                val batch=dao.categoryBuckets(sources,kind,title,64,true);if(batch.isEmpty())break
                for(task in batch){
                    var rounds=0
                    while(needsBucketEvidence(app,engine,task,sources) && collectBucketEvidence(app,engine,task,sources) && rounds++<8)Unit
                    check(index.process(task,sources,IndexBudget(prefs.budgetMiB()*MIB,dao.estimatedBytes())))
                }
                title=batch.last().identityTitle
            }
        }
    }
    private fun pass(millis:Long)=shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis))
    @Before fun install(){
        Security.removeProvider("AndroidKeyStore");Security.addProvider(RenderKeys())
        WorkManagerTestInitHelper.initializeTestWorkManager(app,Configuration.Builder().setExecutor(SynchronousExecutor()).setTaskExecutor(java.util.concurrent.Executors.newSingleThreadExecutor()).build())
        val pm=shadowOf(app.packageManager);val component=ComponentName(extension,MetadataLookupService::class.java.name)
        @Suppress("DEPRECATION")
        pm.installPackage(PackageInfo().apply{packageName=extension;versionName="demo";applicationInfo=ApplicationInfo().apply{packageName=this@RenderBase.extension;uid=UID;name="Metadata Companion";nonLocalizedLabel="Metadata Companion"}
            signingInfo=org.robolectric.shadow.api.Shadow.newInstanceOf(SigningInfo::class.java).also{shadowOf(it).setSignatures(arrayOf(Signature("abcd")))}})
        pm.setPackagesForUid(UID,extension)
        pm.addOrUpdateService(ServiceInfo().apply{packageName=component.packageName;name=component.className;exported=true;nonLocalizedLabel="Metadata Companion";applicationInfo=ApplicationInfo().apply{packageName=this@RenderBase.extension;uid=UID}})
        pm.addIntentFilterForService(component,IntentFilter(nl.streamcore.ipc.MetadataWire.SERVICE))
        ShadowBinder.setCallingUid(UID)
        DemoMode.set(app,true)
        val service=Robolectric.buildService(MetadataLookupService::class.java).create().get()
        shadowOf(app as android.app.Application).setComponentNameAndServiceForBindService(component,service.onBind(Intent(nl.streamcore.ipc.MetadataWire.SERVICE)))
        // What a person does in the app: switch the demo on, choose the companion and allow automatic metadata.
        Store(app).saveSources(listOf(DemoProvider.source()))
        val choice=discoverMetadataServices(app).single();assertTrue(ExtensionPreference(app).choose(choice))
        MetadataPreferences(app).apply{setAutomatic(true);setVisibleAutomatic(true)}
        ResourcePreferences(app).setPosterMode(PosterMatching.AUTO)
    }
    /** Every listing through the same search, ranking and storage as in the app; returns the titles without a match. */
    private suspend fun enrich():List<String>{
        val engine=CatalogEngine(app);val cache=MetadataCache(MetadataCacheDb.get(app),engine.crypto,engine.db);val choice=ExtensionPreference(app).read()!!;val language=MetadataPreferences(app).language()
        val missed=mutableListOf<String>();val learned=TitleRulePreferences(app).read()
        val client=MetadataServiceClient(app,choice);client.connect();client.status()
        for(kind in listOf("MOVIE","SERIES"))for(id in engine.dao.activeIds(DemoProvider.SOURCE,kind)){
            val m=engine.crypto.media(engine.dao.playableRow(DemoProvider.SOURCE,kind,id)!!);val query=presentationMetadataQuery(m,language,learned)
            val (found,ranked)=searchRankedMetadata(query,client::search)
            val match=automaticTextMetadataMatch(m,learned,query,ranked) ?: run{
                // Another language: the picture decides, as in the app with automatic poster matching.
                PosterEvidence.ensure(app,m,DemoProvider.source(),1)
                val references=confirmedPosterReferences(app,engine.db,engine.crypto,m,listOf(DemoProvider.SOURCE))
                if(references.isEmpty() || ranked.choices.isEmpty())null
                else collectCandidatePosters(client,found,ranked.choices).let{rankPosterMatches(query,ranked.choices,references,it.images,it.complete,requireFullPoster=requiresTitleReview(m,learned)).also{r->if(r.automatic==null)println("RENDER "+m.title+": "+r)}.automatic}
            }
            if(match==null){missed+=m.title;continue}
            val record=client.details(found,match)
            cache.save(metadataCacheKey(m,language),record,identity=MetadataFilterIdentity.from(m),language=language,match=RememberedMetadataMatch.from(choice,record,m.identity().year,"AUTO_TITLE"),requireUnchanged=true,guard={true})
        }
        withContext(Dispatchers.Main){client.close()}
        return missed
    }
    protected fun settle(millis:Long=1500){
        // The clock of the device stands still until it is moved; background work needs real time in between.
        repeat((millis/16).toInt()){pass(16);ui.mainClock.advanceTimeByFrame();Thread.sleep(10)}
    }
    protected fun shot(name:String){
        // A cross-fade only advances when something draws it.
        repeat(3){settle(300);picture()}
        val image=picture()
        File(out,"$name.png").outputStream().use{image.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    private fun picture():Bitmap{
        val views=android.view.inspector.WindowInspector.getGlobalWindowViews().filter{it.isShown && it.width>0}
        val image=Bitmap.createBitmap(views.first().width,views.first().height,Bitmap.Config.ARGB_8888);val canvas=android.graphics.Canvas(image)
        for((i,v) in views.withIndex()){
            if(i>0){val p=v.layoutParams as android.view.WindowManager.LayoutParams;if(p.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND!=0)canvas.drawColor(android.graphics.Color.argb((p.dimAmount*255).toInt(),0,0,0))}
            val at=IntArray(2).also(v::getLocationOnScreen);canvas.save();canvas.translate(at[0].toFloat(),at[1].toFloat());v.draw(canvas);canvas.restore()
        }
        return image
    }
    protected fun film(scene:RenderBase.()->Unit){
        work{assertTrue(CatalogEngine(app).sync(DemoProvider.source(),SyncSelection(SyncSelection.CATALOG or SyncSelection.EPG)))}
        assertEquals("Every listing finds its film or series",emptyList<String>(),work{enrich()})
        // The background step that recognises streams of the same title.
        val started=System.currentTimeMillis();work{recognise()};println("RENDER bundles "+(System.currentTimeMillis()-started)+" ms")
        ui.mainClock.autoAdvance=false
        ActivityScenario.launch(MainActivity::class.java).use{settle(3000);scene()}
    }
    protected fun scroll(part:Float=.5f){val n=ui.onAllNodes(isRoot());n[n.fetchSemanticsNodes().size-1].performTouchInput{swipeUp(startY=height*.8f,endY=height*(.8f-part),durationMillis=600)};settle(2000)}
    /** The visible thing with this text or description that can be tapped; the last one is on top. */
    protected fun tap(label:String,index:Int=-1){
        val nodes=ui.onAllNodes((hasText(label,substring=true) or hasContentDescription(label,substring=true)) and hasClickAction());val n=nodes.fetchSemanticsNodes().size
        check(n>0){tree("failed");shot("failed");"Nothing to tap: $label"}
        nodes[if(index<0)n-1 else index].performClick();settle(1200)
    }
    protected fun open(title:String){
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement(title);settle(7000);shot("search-"+title.take(5).trim());tree("search")
        ui.onAllNodes(hasText(title,substring=true) and !hasSetTextAction() and hasClickAction())[0].performClick();settle(5000)
    }
    protected fun back(){val top=android.view.inspector.WindowInspector.getGlobalWindowViews().last{it.isShown && it.width>0}
        for(action in 0..1)top.dispatchKeyEvent(android.view.KeyEvent(action,android.view.KeyEvent.KEYCODE_BACK));settle(1500)}
    protected fun tree(name:String)=File(out,"$name.txt").writeText(ui.onAllNodes(isRoot()).printToString(60))
    private companion object{const val UID=10777}
}

class BrowseRenderTest:RenderBase(){
    @Test fun browse()=film{
        shot("sources");tap("TV");settle(3000);shot("tv");tap("EPG");settle(3000);shot("guide")
        tap("Series");settle(6000);shot("series");tap("Movies");settle(6000);shot("movies");scroll();shot("rails");scroll();shot("rails2")
    }
}
class FilmRenderTest:RenderBase(){
    @Test fun films()=film{
        tap("Movies");settle(4000)
        open("Asfaltkoning");shot("film");tap("Beschikbare streams");shot("streams");scroll(.6f);shot("film2");back()
        open("Time Examples");scroll(.4f);shot("time-year");tap("Tijdlijn");settle(2000);shot("time-story");tree("time");back()
        open("The Lattice 2");scroll(.4f);shot("lattice");back()
    }
}
class TogetherRenderTest:RenderBase(){
    @Test fun together()=film{
        tap("Series");settle(6000);open("Silent Orbit");shot("serie");scroll();shot("serie2");tree("serie");back()
        tap("Movies");tap("Ontdekken");settle(2000);tap("Filmreeksen");settle(4000);shot("collections");tree("collections");back()
        tap("Swipe en kies");settle(3000);shot("swipe-setup");tree("swipe-setup")
    }
}

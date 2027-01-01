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
import kotlinx.coroutines.flow.first
import nl.streamcore.metadata.tmdb.DemoMode
import nl.streamcore.metadata.tmdb.MetadataLookupService
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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
    protected val app:Context get()=ApplicationProvider.getApplicationContext()
    private val extension="nl.streamcore.metadata.tmdb"
    private val out=File(System.getProperty("render.out")!!).also{it.mkdirs()}
    protected fun <T> work(block:suspend ()->T):T{
        val job=CoroutineScope(Dispatchers.IO).async{block()};val end=System.currentTimeMillis()+60_000
        while(!job.isCompleted){pass(10);Thread.sleep(1);check(System.currentTimeMillis()<end){"Timeout"}}
        return runBlocking{job.await()}
    }
    /** What the app does title by title in the background, here in one go. */
    private suspend fun recognise(){
        val engine=CatalogEngine(app);val dao=engine.db.identityIndex();val sources=Store(app).sources().filter{it.enabled}.map{it.id}.ifEmpty{listOf(DemoProvider.SOURCE)};val prefs=ResourcePreferences(app)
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
    /** The words in these tests are the Dutch ones, which are also the keys of every other language. */
    private val language=System.getProperty("render.language") ?: AppLanguage.SOURCE
    protected val dutch get()=language==AppLanguage.SOURCE
    protected val plain get()=System.getProperty("render.plain")=="true"
    @Before fun install(){
        if(!dutch){MetadataPreferences(app).setLanguage("en-US");RuntimeEnvironment.setQualifiers("+$language-rGB");AppLanguage.choose(app,language)}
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
        if(plain){ExtensionPreference(app).clear();MetadataPreferences(app).apply{setAutomatic(false);setVisibleAutomatic(false)}}
        FirstRun.move(app,FirstRunStage.DONE)
        ProcessQueuePreference.write(app,0)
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
            val at=IntArray(2).also(v::getLocationOnScreen);
            // Without a window manager a dialog stays in the corner; a device puts it in the middle.
            if(i>0 && at[0]==0 && at[1]==0 && v.height<image.height){at[0]=(image.width-v.width)/2;at[1]=(image.height-v.height)/2}
            canvas.save();canvas.translate(at[0].toFloat(),at[1].toFloat());v.draw(canvas);canvas.restore()
        }
        return image
    }
    protected lateinit var show:ActivityScenario<MainActivity>
    protected fun film(scene:RenderBase.()->Unit){
        work{assertTrue(CatalogEngine(app).sync(DemoProvider.source(),SyncSelection(SyncSelection.CATALOG or SyncSelection.EPG)))}
        // With -Drender.plain=true StreamCore is alone, as in its own README: no add-on, only what the provider sends.
        if(plain){
            work{secondProvider()}
            work{val engine=CatalogEngine(app);for(source in Store(app).sources())for(kind in listOf("MOVIE","SERIES"))for(id in engine.dao.activeIds(source.id,kind))PosterEvidence.ensure(app,engine.crypto.media(engine.dao.playableRow(source.id,kind,id)!!),source,1)}
        }else assertEquals("Every listing finds its film or series",emptyList<String>(),work{enrich()})
        // The background step that recognises streams of the same title.
        val started=System.currentTimeMillis();work{recognise()};println("RENDER bundles "+(System.currentTimeMillis()-started)+" ms")
        ui.mainClock.autoAdvance=false
        ActivityScenario.launch(MainActivity::class.java).use{show=it;settle(3000);scene()}
    }
    /** A second made-up provider with the same films, because one film at several providers is the everyday case. */
    private suspend fun secondProvider(){
        val engine=CatalogEngine(app);val dao=engine.dao;val source=Source("second",if(dutch)"Tweede provider" else "Second provider","https://second.example",SourceKind.XTREAM,"u","p")
        val store=Store(app);store.saveSources(store.sources()+source)
        val films=dao.activeIds(DemoProvider.SOURCE,"MOVIE").map{engine.crypto.media(dao.playableRow(DemoProvider.SOURCE,"MOVIE",it)!!)}
        for((i,name) in listOf("NL | Asfaltkoning (2024)","EN | The Long Orbit (2011)").withIndex()){
            val film=films.first{it.title.startsWith(name)}
            for((k,quality) in listOf("1080P","720P").withIndex()){val id="${90+i*10+k}"
                dao.insert(listOf(engine.crypto.row(film.copy(id=stableId(source.id,"MOVIE",id),source=source.id,title="$name [$quality]",url=xtream(source)!!.stream("movie",id,"mkv")),"one")))}
        }
        dao.activate(ActiveCatalog(source.id,"MOVIE","one"));dao.migrated(MigratedSource(source.id))
    }
    /** A negative part goes back up. */
    protected fun scroll(part:Float=.5f){val n=ui.onAllNodes(isRoot());n[n.fetchSemanticsNodes().size-1].performTouchInput{val from=if(part<0).05f else .8f;swipe(androidx.compose.ui.geometry.Offset(centerX,height*from),androidx.compose.ui.geometry.Offset(centerX,height*(from-part)),600)};settle(2000)}
    /** The visible thing with this text or description that can be tapped; the last one is on top. */
    protected fun tap(words:String,index:Int=-1){
        val label=AppLanguage.text(words)
        val nodes=ui.onAllNodes((hasText(label,substring=true) or hasContentDescription(label,substring=true)) and hasClickAction());val n=nodes.fetchSemanticsNodes().size
        check(n>0){tree("failed");shot("failed");"Nothing to tap: $label"}
        nodes[if(index<0)n-1 else index].performClick();settle(1200)
    }
    /** The titles in these tests with another name in English. */
    protected fun local(title:String)=if(dutch || plain)title else mapOf("Asfaltkoning" to "Asphalt King","De Wachter van Kaap Noord" to "The Keeper of North Cape","Koraal" to "Coral")[title] ?: title
    protected fun open(title:String){search(title)
        // Without an add-on a tap plays; the menu leads to the details.
        if(plain){
            for(i in 0..9){val last=ui.onAllNodes(hasContentDescription(AppLanguage.text("Media-opties"),substring=true) and hasClickAction()).fetchSemanticsNodes().size-1;tap("Media-opties",i);settle(1000);tap("etails");settle(5000)
                // The card with all versions; a title with an unusual label is a card of its own without an add-on.
                if(i>=last || title !in listOf("Asfaltkoning","The Long Orbit") || ui.onAllNodes(hasText(AppLanguage.text("Beschikbare streams · ")+"4",substring=true)).fetchSemanticsNodes().isNotEmpty())return
                back()
            }
        }
        ui.onAllNodes(hasText(local(title),substring=true) and !hasSetTextAction() and hasClickAction())[0].performClick();settle(5000)
    }
    /** The demo provider writes its stories in Dutch; an add-on would bring them in the language of the app. */
    protected fun foldSummary(){if(plain && !dutch)tap("Samenvatting",0)}
    protected fun search(title:String,shot:String="search-"+title.take(5).trim()){
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement(local(title));settle(7000);shot(shot);tree("search")
    }
    protected fun back(){val top=android.view.inspector.WindowInspector.getGlobalWindowViews().last{it.isShown && it.width>0}
        for(action in 0..1)top.dispatchKeyEvent(android.view.KeyEvent(action,android.view.KeyEvent.KEYCODE_BACK));settle(1500)}
    protected fun tree(name:String)=File(out,"$name.txt").writeText(ui.onAllNodes(isRoot()).printToString(60))
    private companion object{const val UID=10777}
}

class BrowseRenderTest:RenderBase(){
    @Test fun browse()=film{
        shot("sources");tap("TV",0);settle(3000);shot("tv");tap("Tv-gids");settle(3000);shot("guide")
        tap("Series");settle(6000);shot("series");tap("Films");settle(12000);shot("movies");scroll();shot("rails");scroll();shot("rails2")
    }
}
class FilmRenderTest:RenderBase(){
    @Test fun films()=film{
        tap("Films");settle(4000)
        open(if(plain && !dutch)"The Long Orbit" else "Asfaltkoning");foldSummary();shot("film");tap("Beschikbare streams · ");shot("streams");scroll(.6f);shot("film2");back()
        if(plain)return@film
        open("The Lattice 2");scroll(.4f);shot("lattice");back()
        open("House of the First Flame");scroll(.4f);shot("crowns");back()
        tap("Ontdekken");settle(2000);tap("Filmreeksen");settle(5000)
        val fields=ui.onAllNodes(hasSetTextAction());fields[fields.fetchSemanticsNodes().size-1].performTextReplacement("Time Ex");settle(5000)
        tap("Time Examples");settle(4000);repeat(2){scroll(.5f)};shot("time-year");tap("Tijdlijn");settle(2000);shot("time-story");tree("time")
    }
}
class SeriesRenderTest:RenderBase(){
    @Test fun series()=film{
        tap("Series");settle(6000);open("Silent Orbit");foldSummary();shot("serie");tree("serie");repeat(3){scroll(.7f)};tap("Beschikbare bronnen · ");settle(3000);scroll(.5f);shot("serie-sources");repeat(6){scroll(-.7f)};ui.onNodeWithTag("season-1").performClick();settle(4000);shot("episodes");tree("episodes")
        if(plain)return@film
        repeat(2){back()}
        open("The Cartographers");tap("atchlist",0);scroll(.4f);shot("serie-weekly");back()
        tap("Ontdekken");settle(2000);tap("Releasekalender");settle(3000);tap("Nu bijwerken");settle(6000);shot("calendar");tree("calendar")
    }
}
class TogetherRenderTest:RenderBase(){
    @Test fun together()=film{
        tap("Films");settle(3000);tap("Ontdekken");settle(2000);shot("discover")
        tap("Filmreeksen");settle(6000);shot("collections");scroll();shot("collections2");back()
        tap("Swipe en kies");settle(3000);tap("Tablet Kelly");tap("Telefoon Sam");shot("swipe-setup")
        ui.onNodeWithTag("start-swipe").performClick();settle(6000);shot("swipe-lobby");tree("swipe-lobby")
        ui.onNodeWithTag("live-start").performClick();settle(6000);shot("swipe-card");tree("swipe-card")
        var cards=0;var match=false
        while(cards++<30 && ui.onAllNodesWithTag("start-swipe").fetchSemanticsNodes().isEmpty()){
            val like=ui.onAllNodes(hasContentDescription(AppLanguage.text("Leuk")) and hasClickAction());if(like.fetchSemanticsNodes().isEmpty())break
            like[0].performClick();settle(900)
            if(!match && ui.onAllNodesWithTag("live-match").fetchSemanticsNodes().isNotEmpty()){match=true;shot("swipe-match")}
        }
        println("RENDER swiped $cards, match $match");settle(8000);shot("swipe-result");tree("swipe-result")
        assertTrue("Three people like something together",match)
    }
}
/** Without the guided start (its own tests are in Core): nothing but one button, and the ordinary import behind it. */
class StartRenderTest:RenderBase(){
    @Test fun start(){
        Store(app).saveSources(emptyList())
        ui.mainClock.autoAdvance=false
        ActivityScenario.launch(MainActivity::class.java).use{
            settle(3000);if(plain)tap("Niet nu");settle(500);shot("start");tap("Demo provider inschakelen");settle(12000);shot("started");tree("started")
            assertEquals(DemoProvider.SOURCE,Store(app).sources().single().id)
            assertTrue("The catalog is there",work{CatalogEngine(app).dao.activeIds(DemoProvider.SOURCE,"MOVIE").size}>100)
            assertTrue("The guide is there",work{CatalogEngine(app).dao.guideCounts().first().sumOf{it.count}}>1000)
        }
    }
}
/** Core without any add-on: the same film with only what the provider sends. */
class AloneRenderTest:RenderBase(){
    @Test fun alone(){
        ExtensionPreference(app).clear();MetadataPreferences(app).apply{setAutomatic(false);setVisibleAutomatic(false)}
        work{assertTrue(CatalogEngine(app).sync(DemoProvider.source(),SyncSelection(SyncSelection.CATALOG)))}
        ui.mainClock.autoAdvance=false
        ActivityScenario.launch(MainActivity::class.java).use{
            settle(3000);tap("Films");settle(6000);shot("alone-movies");search("Asfaltkoning","alone-search")
            // Without an add-on a tap plays; the menu leads to the details.
            tap("Media-opties",0);settle(1000);tree("alone-menu");tap("etails");settle(5000);shot("alone")
        }
    }
}
/** The lists that this companion offers; Core shows them without knowing them. */
class ListsRenderTest:RenderBase(){
    private fun own(text:String)=nl.streamcore.metadata.tmdb.ListWords.of(text,dutch)
    @Test fun lists()=film{
        tap("Films");settle(3000);tap("Ontdekken");settle(2000);tap("Lijsten ontdekken");settle(4000);shot("lists")
        tap(own("Vandaag jarig"));settle(3000);shot("birthday-lists");tap(own("Vandaag jarig"));settle(5000);shot("birthday");tree("birthday");back()
        tap(own("Van boek naar film"));settle(3000);shot("writers");tree("writers");tap("Elsa Brandwacht");settle(5000);shot("writer");tree("writer")
    }
}
/** The answer per device after "synchronize", over the details of a film. The devices are invented and nothing is sent. */
class SyncRenderTest:RenderBase(){
    @Test fun sync()=film{
        tap("Films");settle(4000);open("Asfaltkoning")
        val dialog=Class.forName("nl.streamcore.KnowledgeSyncUiKt").declaredMethods.single{it.name=="KnowledgeSyncDialog"}.also{it.isAccessible=true}
        val film=work{val e=CatalogEngine(app);e.dao.activeIds(DemoProvider.SOURCE,"MOVIE").map{e.crypto.media(e.dao.playableRow(DemoProvider.SOURCE,"MOVIE",it)!!)}.first{it.title.contains("Asfaltkoning")}.copy(title=local("Asfaltkoning")+" (2024)")}
        for((name,sam) in listOf("sync-done" to PeerSyncState.APPLIED,"sync-waiting" to PeerSyncState.WAITING)){
            val names=listOf("Tablet Kelly" to PeerSyncState.APPLIED,(if(dutch)"Telefoon Sam" else "Phone Sam") to sam)
            val known=KnowledgeDevices(KnowledgeAccess.READY,names.map{SyncDevice(it.first,it.second,0,it.first)})
            val view=arrayOfNulls<android.view.View>(1)
            show.onActivity{a->view[0]=androidx.compose.ui.platform.ComposeView(a).also{v->v.setContent{StreamTheme{
                dialog.invoke(null,film,0,known,names.map{KnowledgePeerRow("",it.first,it.first,it.second.name,0)},emptyList<KnowledgeDecisionRow>(),null,{},androidx.compose.runtime.currentComposer,0)
            }};a.addContentView(v,android.view.ViewGroup.LayoutParams(1,1))}}
            settle(2000);shot(name);show.onActivity{(view[0]!!.parent as android.view.ViewGroup).removeView(view[0])};settle(1000)
        }
    }
}
/** The invented second source of scores: on a film, and its place in the order. */
class RatingsRenderTest:RenderBase(){
    @Test fun ratings()=film{
        tap("Films");settle(8000);open("Asfaltkoning");shot("rating-film")
        assertEquals(2,TitleRatings.state.value.sources.size);assertTrue(TitleRatings.state.value.scores.isNotEmpty());back()
        tap("Instellingen");settle(2000);tap("Metadata, trailers en processen");tap("Metadata ophalen")
        for(i in 1..12)if(ui.onAllNodes(hasTestTag("rating-order")).fetchSemanticsNodes().isEmpty())scroll() else break
        scroll(.3f);shot("rating-order");tree("rating-order");tap(" omlaag",0);settle(2000);shot("rating-order2")
        assertTrue("The own source is first now",TitleRatings.state.value.sources.first().own)
    }
}
/** The people in a film, one of them with everything they made, and a title from there that is not in the catalog. */
class CastRenderTest:RenderBase(){
    private fun counts()=ui.onAllNodesWithTag("person-counts",useUnmergedTree=true).fetchSemanticsNodes().size
    @Test fun cast()=film{
        // Nothing is known yet and the lookup waits for its turn: the row keeps its place.
        assertTrue(work{withTimeout(30_000){while(!DetailLookupGate.mutex.tryLock())delay(20);true}});work{MetadataCache(MetadataCacheDb.get(app),CatalogEngine(app).crypto,CatalogEngine(app).db).clear()}
        tap("Films");settle(4000);open("Asfaltkoning");scroll(.3f);shot("cast-loading");assertEquals(0,counts());DetailLookupGate.mutex.unlock();settle(6000)
        for(i in 1..8)if(counts()<2){scroll(.3f);settle(1500)} else break
        shot("cast");tree("cast");assertTrue("Counts under the photos",counts()>=2)
        tap("Mira Valkenhorst");settle(5000);shot("person");tree("person")
        assertEquals("Films and series",2,ui.onAllNodesWithTag("person-total",useUnmergedTree=true).fetchSemanticsNodes().size)
        // Two of the films of this one are not in the demo catalog.
        back();tap("Elias Stormhoek");settle(5000);shot("person2")
        val missing=hasText(AppLanguage.text("Niet beschikbaar")) and hasClickAction()
        for(i in 1..4)if(ui.onAllNodes(missing).fetchSemanticsNodes().isEmpty())scroll(.5f) else break
        ui.onAllNodes(missing)[0].performClick();settle(5000);shot("person-title");tree("person-title");scroll(.5f);shot("person-title2")
        repeat(2){back()}
        assertTrue("Back at the film",counts()>=2)
        // Stored before the add-on knew people: the first visit after its update completes the title.
        back();val pack=shadowOf(app.packageManager).getInternalMutablePackageInfo("nl.streamcore.metadata.tmdb")
        val engine=CatalogEngine(app);val film=work{engine.dao.activeIds(DemoProvider.SOURCE,"MOVIE").map{engine.crypto.media(engine.dao.playableRow(DemoProvider.SOURCE,"MOVIE",it)!!)}}.filter{"Asfaltkoning" in it.title || "Asphalt King" in it.title}
        val cache=MetadataCache(MetadataCacheDb.get(app),engine.crypto,engine.db);val language=MetadataPreferences(app).language();val then=System.currentTimeMillis()-1000
        val old=work{film.count{m->
            val key=metadataCacheKey(m,language);val known=cache.read(key) ?: return@count false;fun names(c:List<MetadataCredit>)=c.map{it.copy(person=null,photo=null)}
            cache.save(key,known.copy(extended=known.extended!!.let{it.copy(cast=names(it.cast),crew=names(it.crew))}),now=then,identity=MetadataFilterIdentity.from(m),language=language,match=cache.match(key))
        }};assertTrue(old>0);pack.lastUpdateTime=System.currentTimeMillis()
        open("Asfaltkoning");for(i in 1..8)if(counts()<2){scroll(.3f);settle(1500)} else break
        shot("cast-completed");assertTrue("An older title is completed",counts()>=2)
    }
}
/** A film in two collections, one of which is only found through the film; then its contents are changed by hand. */
class CollectionsRenderTest:RenderBase(){
    private val moreRows=if(dutch)"Meer collecties" else "More collections";private val part=if(dutch)"Deel " else "Part "
    private fun place(text:String)=ui.onAllNodes(hasText(AppLanguage.text(text),substring=true)).fetchSemanticsNodes().size
    /** The rows of the editor stand in a column that scrolls by itself, so the ordinary tap finds them everywhere. */
    private fun tag(name:String){ui.onNodeWithTag(name).performClick();settle(2500)}
    @Test fun collections()=film{
        tap("Films");settle(8000);tag("billboard-title");settle(3000);shot("collections-title");assertTrue("The title opens the details",place("Beschikbare streams · ")>0);back()
        open("De Wachter van Kaap Noord");for(i in 1..8)if(place(moreRows)==0){scroll(.3f);settle(1500)} else break
        shot("collections-closed");tree("collections-closed");assertEquals("One of eight",1,place(part))
        // The heading exists before it is in view, and a tap below the picture lands somewhere else.
        val more=hasText(moreRows,substring=true) and hasClickAction()
        for(i in 1..8){val at=ui.onNode(more).fetchSemanticsNode();if(at.boundsInRoot.height<40f || at.boundsInRoot.bottom>1500f)scroll(.3f) else break}
        shot("collections-more");ui.onNode(more).performClick();settle(3000);scroll(.45f);shot("collections-open");tree("collections-open")
        assertEquals("Both collections",2,place(part))
        val menus=ui.onAllNodes(hasTestTag("series-menu"));menus[menus.fetchSemanticsNodes().size-1].performClick();settle(1000);shot("collections-menu");tag("series-edit");shot("collections-editor");tree("collections-editor")
        tag("series-add");shot("collections-related");ui.onNodeWithTag("add-film-query").performTextReplacement(local("Koraal"));settle(5000);shot("collections-search");tree("collections-search")
        tag("add:"+local("Koraal"));shot("collections-added");repeat(2){back()}
        val out=ui.onAllNodes(hasContentDescription(AppLanguage.text("{0} weglaten").replace("{0}","").trim(),substring=true) and hasClickAction());assertEquals("Three and the new one",4,out.fetchSemanticsNodes().size)
        out[1].performClick();settle(2500);shot("collections-changed");tree("collections-changed");assertTrue(place("Weggelaten uit deze reeks")>0)
        back();settle(2000);shot("collections-after")
    }
}
/** Changes to a film series that another device made: asked once, shared after a tap, and switched on and off in the menu and the settings. */
class SeriesShareRenderTest:RenderBase(){
    @Test fun share()=film{
        tap("Films");settle(8000);tap("De Vuurtorenkronieken");settle(3000)
        work{
            val library=SeriesSync.library(app);val s=library.read().first{"Vuurtoren" in it.title};val (_,id)=library.origin(library.dao.series(s.key)!!)!!
            val out=SharedFilm.of(library.items(listOf(s.films[1].ref)).single().second)
            SeriesShare.receive(app,SeriesShareWire.EDIT,SharedSeries(id,System.currentTimeMillis(),"0123456789abcdef","Tablet",removed=listOf(out)).encode())
        }
        settle(3000);shot("share-offer");tree("share-offer");ui.onNodeWithTag("series-shared-accept").performClick();settle(4000);shot("share-accepted")
        assertTrue(SeriesShare.sharing(app,ProfileContext.LOCAL));assertEquals(0,ui.onAllNodes(hasTestTag("series-shared")).fetchSemanticsNodes().size)
        ui.onNodeWithTag("series-menu").performClick();settle(1000);shot("share-menu");ui.onNodeWithTag("series-edit").performClick();settle(2000);shot("share-editor");back();back()
        tap("Instellingen");settle(2000);tap("Voorkeuren");settle(1000);tap("Filmreeksen");settle(2000);scroll();shot("share-settings");tree("share-settings")
        tap("Reeksaanpassingen delen");settle(1500);assertFalse(SeriesShare.sharing(app,ProfileContext.LOCAL))
    }
}
/** Extra subtitles of the demo: found through the real connection, chosen by hand, fetched by themselves, and their settings. */
class SubtitlesRenderTest:RenderBase(){
    private fun titles(kind:String)=work{val e=CatalogEngine(app);e.dao.activeIds(DemoProvider.SOURCE,kind).map{e.crypto.media(e.dao.playableRow(DemoProvider.SOURCE,kind,it)!!)}}
    private fun kept(m:Media)=(work{ExtraSubtitles.kept(app,ProfileContext.LOCAL,m)} as? KeptSubtitle.Text)?.subtitle
    private fun offers()=ui.onAllNodesWithTag("subtitle-offer").fetchSemanticsNodes().size
    @Test fun subtitles()=film{
        // By itself: only without the wished language, also for an episode, and the result is kept.
        val wish=if(dutch)"nl" else "en";val films=titles("MOVIE").filter{local("Asfaltkoning") in it.title || "Asfaltkoning" in it.title};val film=films.first()
        assertNull("Already spoken in this language",work{ExtraSubtitles.automatic(app,ProfileContext.LOCAL,film,wish)})
        val found=work{ExtraSubtitles.automatic(app,ProfileContext.LOCAL,film,"ja")}!!;assertEquals(wish,found.language);assertFalse(found.machine || found.hearing);assertEquals(found,kept(film))
        val series=titles("SERIES").first{"Silent Orbit" in it.title}
        val episode=Media("e1",DemoProvider.SOURCE,"S01E02",MediaKind.EPISODE,"https://example.invalid/e1",seriesId=series.id,season=1,episode=2)
        assertTrue("S01E02" in work{ExtraSubtitles.automatic(app,ProfileContext.LOCAL,episode,"ja")}!!.release)
        // By hand, from the menu of the film.
        tap("Films");settle(4000);open("Asfaltkoning");tap("Afspeelopties",0);settle(500);shot("subtitles-menu");tap("Extra ondertitels");settle(3000)
        shot("subtitles");tree("subtitles");assertEquals("Without machine translations",2,offers())
        if(!dutch)tap("Meer talen")
        ui.onNodeWithTag("subtitle-language-"+(if(dutch)"en" else "nl")).performClick();settle(2500);if(!dutch)tap("Minder talen");tap("Ook machinevertaling");settle(1000);assertTrue(offers()>=4);shot("subtitles-filters")
        tap("Meer talen");settle(1000);shot("subtitles-languages");tap("Minder talen");tap("BluRay");settle(3000)
        val chosen=films.mapNotNull(::kept).single{it.chosen};assertTrue(chosen.hearing);assertEquals("The finder closed",0,offers())
        // The lines over a picture, as the player draws them.
        back()
        val view=arrayOfNulls<android.view.View>(1)
        show.onActivity{a->view[0]=androidx.compose.ui.platform.ComposeView(a).also{v->v.setBackgroundColor(android.graphics.Color.rgb(38,66,52));v.setContent{StreamTheme{SubtitleOverlay(chosen,1f,{6000L},androidx.compose.ui.Modifier)}};a.addContentView(v,android.view.ViewGroup.LayoutParams(-1,500))}}
        settle(2000);shot("subtitles-overlay");show.onActivity{(view[0]!!.parent as android.view.ViewGroup).removeView(view[0])}
        tap("Instellingen");settle(2000);tap("Voorkeuren");tap("Extra ondertitels");settle(3000);shot("subtitles-settings");tree("subtitles-settings");scroll();shot("subtitles-settings2")
    }
}

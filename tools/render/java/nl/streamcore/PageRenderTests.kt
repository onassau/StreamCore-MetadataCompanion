package nl.streamcore

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Test

/** The screens of the user guide that the tour of the README does not show. */
class LibraryRenderTest:RenderBase(){
    private fun find(kind:String,title:String)=work{val e=CatalogEngine(app);e.dao.activeIds(DemoProvider.SOURCE,kind).map{e.crypto.media(e.dao.playableRow(DemoProvider.SOURCE,kind,it)!!)}.first{title in it.title}}
    private fun vm(use:(MainModel)->Unit)=show.onActivity{use(ViewModelProvider(it)[MainModel::class.java])}
    @Test fun library()=film{
        for((title,part) in listOf("Asfaltkoning" to .4,"Koraal" to .7,"House of the First Flame" to .2)){val m=find("MOVIE",title);vm{it.position(m,(6_600_000*part).toLong(),6_600_000)};settle(600)}
        for(title in listOf("The Lattice 2","Koraal","Asfaltkoning"))find("MOVIE",title).let{m->vm{it.watchlist(m);it.favorite(m)};settle(600)}
        tap("Bibliotheek");settle(5000);shot("library");tree("library")
        ui.onAllNodes(hasText("atchlist",true) and hasClickAction()).let{if(it.fetchSemanticsNodes().isNotEmpty()){it[0].performClick();settle(4000);shot("library-watchlist")}}
    }
}
class TimeMachineRenderTest:RenderBase(){
    @Test fun timeline()=film{
        // The demo provider changes its list on every next synchronization.
        repeat(2){work{CatalogEngine(app).sync(DemoProvider.source(),SyncSelection(SyncSelection.CATALOG))};settle(1000)}
        tap("Catalog Time Machine");settle(5000);shot("timeline");tree("timeline");scroll(.4f);shot("timeline2")
    }
}
class SettingsRenderTest:RenderBase(){
    @Test fun settings()=film{
        tap("Instellingen");settle(2000);shot("settings");tree("settings")
        tap("Voorkeuren");settle(1500);shot("settings-preferences");tree("settings-preferences")
        tap("Voorkeuren");tap("Add-ons",0);settle(1500);scroll(.3f);shot("settings-addons");tree("settings-addons")
    }
}
class ProfilesRenderTest:RenderBase(){
    @Test fun profiles(){LocalProfiles(app).run{for(name in listOf("Sam","Kelly"))save(read().active,null,name,false)};film{pages()}}
    private fun pages(){
        tap("Profielen");settle(3000);shot("profiles");tree("profiles")
    }
}
/** Only the first step: this test draws in software, which cannot do the blur of an explanation. */
class HelpRenderTest:RenderBase(){
    @Test fun help()=film{tap("Films");settle(6000);tap("Instellingen");settle(2000);tap("Tik iets aan en zie wat het doet");settle(2500);shot("help-pick");tree("help-pick")}
}
/** Swiping on one device, for one person or passed around; this needs no add-on. */
class SwipeRenderTest:RenderBase(){
    @Test fun swipe()=film{
        tap("Films");settle(4000);tap("Ontdekken");settle(2000);tap("Swipe en kies");settle(3000);shot("swipe-one-setup");tree("swipe-one-setup")
        ui.onNodeWithTag("start-swipe").performClick();settle(6000);shot("swipe-one-card");tree("swipe-one-card")
        for(i in 1..20){val like=ui.onAllNodes(hasContentDescription(AppLanguage.text(if(i%3==0)"Leuk" else "Niet leuk")) and hasClickAction());if(like.fetchSemanticsNodes().isEmpty())break;like[0].performClick();settle(900)}
        settle(3000);shot("swipe-one-result");tree("swipe-one-result")
    }
}
/** The other device and the add-on are stand-ins; only their answers are filled in. */
class WatchOnRenderTest:RenderBase(){
    private val tablet=SyncDevice("0123456789abcdef",PeerSyncState.IDLE,0,"Tablet Kelly")
    private val phone=SyncDevice("fedcba9876543210",PeerSyncState.IDLE,0,if(System.getProperty("render.language")=="en")"Phone Sam" else "Telefoon Sam")
    @Test fun watch()=film{
        WatchOn.devices={listOf(tablet,phone)}
        WatchOn.post={c,row->MetadataCacheDb.get(c).knowledge().let{it.requestState(row.ref,"SUBMITTED",row.updatedAt);it.putPeers(listOf(KnowledgePeerRow(row.ref,tablet.id,tablet.label,PeerSyncState.APPLIED.name,row.updatedAt)))};SyncStart.PLANNED}
        tap("Films");settle(5000);open("Asfaltkoning");tap("Afspeelopties",0);settle(2000);shot("watch-menu");ui.onNodeWithTag("watch-on-add").performClick();settle(3000);shot("watch-choose");tree("watch-choose")
        ui.onAllNodesWithTag("watch-on-send")[0].performClick();settle(4000);shot("watch-asked");tree("watch-asked")
        repeat(3){back();settle(800)}
        val ask=WatchAsk("00000000-0000-4000-8000-0000000000aa",1,WatchSpot(null,43*60_000L,7_200_000L),System.currentTimeMillis(),phone.label,false)
        val row=work{val e=CatalogEngine(app);e.dao.activeIds(DemoProvider.SOURCE,"MOVIE").map{e.dao.playableRow(DemoProvider.SOURCE,"MOVIE",it)!!}.first{"Koraal" in e.crypto.media(it).title}}
        assertEquals(1,work{WatchOn.receive(app,WatchOnWire.ASK,ask.encode(),"MOVIE",listOf(row))}.applied);settle(5000);shot("watch-call");tree("watch-call")
    }
}
/** One made-up provider with two accounts. It answers for the accounts and has no video. */
class AccountsRenderTest:RenderBase(){
    @Test fun accounts(){
        val names=if(dutch)listOf("Woonkamer" to "u","Slaapkamer" to "v") else listOf("Living room" to "u","Bedroom" to "v")
        val sources=names.mapIndexed{i,(name,user)->Source("accounts-$i",name,"https://provider.example",SourceKind.XTREAM,user,"p")}
        val store=Store(app);store.saveSources(sources)
        sources.forEachIndexed{i,s->store.saveSnapshot(s.id,Snapshot(account=Account("Active",1-i,1,1830000000000),synced=System.currentTimeMillis()))}
        work{val dao=CatalogDb.open(app).catalog();for(s in sources){
            listOf("8352910" to "Asfaltkoning (2024)","8352911" to "Northbound (2025)").forEach{(id,title)->dao.insert(listOf(store.catalogCrypto().row(Media(stableId(s.id,"MOVIE",id),s.id,title,MediaKind.MOVIE,xtream(s)!!.stream("movie",id,"mkv")),"one")))}
            dao.activate(ActiveCatalog(s.id,"MOVIE","one"));dao.migrated(MigratedSource(s.id))}}
        ui.mainClock.autoAdvance=false
        androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use{show=it;settle(2500);if(plain)tap("Niet nu");shot("accounts-sources");tree("accounts-sources")
            tap("Films");settle(6000);open("Asfaltkoning");settle(5000);tap("Beschikbare streams · ");settle(2000);shot("accounts-film");tree("accounts-film")}
    }
}
/** The menu of a film and the remote. The TV itself is not here; what it would report is filled in. */
class ScreenRenderTest:RenderBase(){
    @Test fun tv()=film{
        val m=work{val e=CatalogEngine(app);e.dao.activeIds(DemoProvider.SOURCE,"MOVIE").map{e.crypto.media(e.dao.playableRow(DemoProvider.SOURCE,"MOVIE",it)!!)}.first{"Koraal" in it.title}}
        tap("Films");settle(5000);open("Koraal");tap("Media-opties",0);settle(1500);shot("screen-menu");repeat(3){back();settle(1500)}
        @Suppress("UNCHECKED_CAST") val state=StreamTo::class.java.getDeclaredField("state").apply{isAccessible=true}.get(StreamTo) as kotlinx.coroutines.flow.MutableStateFlow<StreamToSession?>
        state.value=StreamToSession(StreamToDevice("tv",if(dutch)"TV woonkamer" else "Living room TV","192.168.1.20",dlna="/d.xml"),StreamToItem(m,m.displayTitle(),listOf(m.url),0,ProfileContext.LOCAL),StreamToStage.ACTIVE,receiverState(ReceiverPhase.PLAYING,47*60_000L,112*60_000L),true,18,route=StreamToRoute.DLNA_TS)
        settle(2000);show.onActivity{a->androidx.lifecycle.ViewModelProvider(a)[MainModel::class.java].tvRemoteOpen=true};settle(3000);shot("screen-remote");tree("screen-remote")
        state.value=null
    }
}
/** The page with the switch that goes on with another version. */
class FailoverRenderTest:RenderBase(){
    @Test fun failover()=film{
        tap("Instellingen");settle(2000);tap("Profiel en privacy");settle(1500);tap("Verder kijken en geschiedenis");settle(2000);shot("settings-failover");tree("settings-failover")
    }
}

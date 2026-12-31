package nl.streamcore.metadata.tmdb

import android.content.Context
import nl.streamcore.ipc.*
import java.io.IOException
import java.util.UUID

/** Keys and logins of the subtitle sources, sealed on this device. Nothing of it ever goes to StreamCore. */
internal interface SubtitleAccounts{
    fun has(name:String):Boolean
    fun read(name:String):String?
    /** A login that still counts; null when there is none. */
    fun token():String?
    fun keep(token:String,host:String?)
    var refused:Boolean
    fun quota(value:SubtitleQuota)
    companion object{
        const val OPEN_KEY="open_key";const val OPEN_USER="open_user";const val OPEN_PASSWORD="open_password";const val OPEN_TOKEN="open_token";const val OPEN_HOST="open_host"
        const val SUBDL_KEY="subdl_key"
    }
}
internal class StoredSubtitleAccounts(context:Context):SubtitleAccounts{
    private val store=SealedStore(context,"subtitle_accounts","streamcore.metadata.subtitles.v1")
    private val prefs=context.applicationContext.getSharedPreferences("subtitle_state",Context.MODE_PRIVATE)
    override fun has(name:String)=store.has(name)
    override fun read(name:String)=store.read(name)
    override fun token()=if(System.currentTimeMillis()-prefs.getLong("token_at",0) in 0..DAY)store.read(SubtitleAccounts.OPEN_TOKEN) else null
    override fun keep(token:String,host:String?){
        store.save(SubtitleAccounts.OPEN_TOKEN,token);if(host!=null)store.save(SubtitleAccounts.OPEN_HOST,host) else store.remove(SubtitleAccounts.OPEN_HOST)
        prefs.edit().putLong("token_at",System.currentTimeMillis()).apply()
    }
    override var refused:Boolean
        get()=prefs.getBoolean("refused",false)
        set(value){prefs.edit().putBoolean("refused",value).apply()}
    override fun quota(value:SubtitleQuota){prefs.edit().putInt("remaining",value.remaining).putLong("remaining_at",System.currentTimeMillis()).apply{value.allowed?.let{putInt("allowed",it)}}.apply()}
    /** What the source said today; yesterday's number says nothing any more. */
    fun quota():SubtitleQuota?=if(!prefs.contains("remaining") || System.currentTimeMillis()-prefs.getLong("remaining_at",0) !in 0..DAY)null else SubtitleQuota(prefs.getInt("remaining",0),prefs.getInt("allowed",0).takeIf{it>0})
    fun saveOpen(key:String,user:String,password:String){
        forgetOpen();store.save(SubtitleAccounts.OPEN_KEY,key)
        if(user.isNotEmpty()){store.save(SubtitleAccounts.OPEN_USER,user);store.save(SubtitleAccounts.OPEN_PASSWORD,password)}
    }
    fun forgetOpen(){
        store.remove(SubtitleAccounts.OPEN_KEY,SubtitleAccounts.OPEN_USER,SubtitleAccounts.OPEN_PASSWORD,SubtitleAccounts.OPEN_TOKEN,SubtitleAccounts.OPEN_HOST)
        prefs.edit().clear().apply()
    }
    fun saveSubdl(key:String)=store.save(SubtitleAccounts.SUBDL_KEY,key)
    fun forgetSubdl()=store.remove(SubtitleAccounts.SUBDL_KEY)
    private companion object{const val DAY=23*60*60*1000L}
}

internal data class SubtitleSourceState(val id:String,val label:String,val enabled:Boolean,val key:Boolean,val login:Boolean,val quota:SubtitleQuota?)
/** Which sources may be asked. Off by default; a source that is off is not even named to StreamCore. */
internal class SubtitleSources(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("subtitle_sources",Context.MODE_PRIVATE)
    val accounts=StoredSubtitleAccounts(context)
    fun enabled(id:String)=id in LABELS && prefs.getBoolean(id,false)
    fun setEnabled(id:String,value:Boolean){require(id in LABELS);prefs.edit().putBoolean(id,value).apply()}
    fun states()=LABELS.map{(id,label)->SubtitleSourceState(id,label,enabled(id),when(id){
        "opensubtitles"->accounts.has(SubtitleAccounts.OPEN_KEY);"subdl"->accounts.has(SubtitleAccounts.SUBDL_KEY);else->true},
        id=="opensubtitles" && accounts.has(SubtitleAccounts.OPEN_USER),if(id=="opensubtitles")accounts.quota() else null)}
    companion object{
        val LABELS=linkedMapOf("opensubtitles" to "OpenSubtitles.com","subdl" to "SubDL","gestdown" to "Gestdown")
        const val DEMO="demo"
        fun notice(id:String,dutch:Boolean)=when(id){
            "opensubtitles"->if(dutch)"Ondertitels van OpenSubtitles.com" else "Subtitles from OpenSubtitles.com"
            "subdl"->if(dutch)"Ondertitels van SubDL" else "Subtitles from SubDL"
            "gestdown"->if(dutch)"Ondertitels van Addic7ed via Gestdown" else "Subtitles from Addic7ed through Gestdown"
            else->if(dutch)"Verzonnen ondertitels van de demo" else "Invented subtitles of the demo"
        }
    }
}

/** Asks the sources that are on, and remembers which offer is whose. One request at a time. */
internal class SubtitleEngine(private val enabled:()->Set<String>,private val providers:List<SubtitleProvider>,private val remaining:()->Int?={null},private val start:()->Unit={},private val stop:()->Unit={}){
    private val offered=object:LinkedHashMap<String,FoundSubtitle>(){override fun removeEldestEntry(e:MutableMap.MutableEntry<String,FoundSubtitle>?)=size>600}
    /** A cancelled request ends at once; the next one starts afresh. */
    fun begin()=start()
    fun cancel()=stop()
    /** With the demo on, its own titles never leave this device. */
    private fun ours(q:SubtitleQuery)=DemoMode.data?.let{d->if(q.externalId.isNotEmpty())DemoMetadata.isDemo(q.externalId) else q.titles.any(d::knows)}==true
    fun sources(dutch:Boolean):List<SubtitleSourceInfo>{
        val on=enabled()
        return (if(DemoMode.on)listOf(SubtitleSourceInfo(SubtitleSources.DEMO,"Demo",SubtitleSources.notice(SubtitleSources.DEMO,dutch),true)) else emptyList())+
            providers.filter{it.id in on}.map{SubtitleSourceInfo(it.id,SubtitleSources.LABELS.getValue(it.id),SubtitleSources.notice(it.id,dutch),it.ready,if(it.id=="opensubtitles")remaining() else null)}
    }
    fun search(q:SubtitleQuery):SubtitleOffers{
        val outcomes=linkedMapOf<String,String>()
        val found=if(ours(q)){outcomes[SubtitleSources.DEMO]=SubtitlesWire.OK;DemoSubtitles.search(q)} else{
            val on=enabled()
            providers.filter{it.id in on && it.handles(q)}.map{p->
                if(!p.ready){outcomes[p.id]=SubtitlesWire.ACCOUNT;return@map emptyList()}
                try{p.search(q).filter{it.language in q.languages}.also{outcomes[p.id]=if(it.isEmpty())SubtitlesWire.NONE else SubtitlesWire.OK}}
                catch(_:SubtitleAccount){outcomes[p.id]=SubtitlesWire.ACCOUNT;emptyList()}
                catch(_:SubtitleLimit){outcomes[p.id]=SubtitlesWire.LIMIT;emptyList()}
                catch(_:Exception){outcomes[p.id]=SubtitlesWire.FAILED;emptyList()}
            }.let(::share)
        }
        return SubtitleOffers(synchronized(offered){found.take(SubtitlesWire.MAX_OFFERS).map{f->
            val ref=UUID.randomUUID().toString();offered[ref]=f
            SubtitleOffer(ref,f.source,f.language,f.release.take(200),f.hearing,f.forced,f.machine,f.downloads)
        }},outcomes)
    }
    /** Room for every source and every language, the most used first. */
    private fun share(all:List<List<FoundSubtitle>>):List<FoundSubtitle>{
        val rows=all.flatMap{list->list.distinctBy{it.key}.groupBy{it.language}.values.map{l->l.sortedWith(compareBy<FoundSubtitle>{it.machine}.thenByDescending{it.downloads ?: 0})}}
        return (0 until (rows.maxOfOrNull{it.size} ?: 0)).flatMap{i->rows.mapNotNull{it.getOrNull(i)}}
    }
    /** Null: the reference is not known any more. */
    fun fetch(ref:String):String?{
        val f=synchronized(offered){offered[ref]} ?: return null
        if(f.source==SubtitleSources.DEMO)return DemoSubtitles.text(f)
        // Switched off in the meantime means that it is not asked any more.
        val p=providers.firstOrNull{it.id==f.source && it.id in enabled()} ?: return null
        return SubtitleText.read(p.fetch(f),f.language)
    }
    companion object{
        fun create(context:Context):SubtitleEngine{
            val app=context.applicationContext;val sources=SubtitleSources(app)
            val http=SubtitleHttp("StreamCore Metadata Companion v"+app.packageManager.getPackageInfo(app.packageName,0).versionName)
            return SubtitleEngine({SubtitleSources.LABELS.keys.filter(sources::enabled).toSet()},providers(http,sources.accounts),{sources.accounts.quota()?.remaining},http::begin,http::cancel)
        }
        fun providers(http:SubtitleHttp,accounts:SubtitleAccounts)=listOf(OpenSubtitles(http,accounts),SubDl(http,accounts),Gestdown(http))
    }
}

/** Invented subtitles for every demo title, so the choice can be tried without an account or internet. */
internal object DemoSubtitles{
    private val lines=mapOf(
        "nl" to listOf("Goedemorgen, bos!","Wat een prachtige dag.","Ruik je dat? Verse bloemen.","Hé, wie gooide daar een noot?","Laat die vlinder met rust.","Dat was de laatste keer.","Nu heb ik een plan."),
        "en" to listOf("Good morning, forest!","What a beautiful day.","Do you smell that? Fresh flowers.","Hey, who threw that nut?","Leave that butterfly alone.","That was the last time.","Now I have a plan."),
        "de" to listOf("Guten Morgen, Wald!","Was für ein schöner Tag.","Riechst du das? Frische Blumen.","He, wer hat die Nuss geworfen?","Lass den Schmetterling in Ruhe.","Das war das letzte Mal.","Jetzt habe ich einen Plan."),
        "fr" to listOf("Bonjour, la forêt !","Quelle belle journée.","Tu sens ça ? Des fleurs fraîches.","Hé, qui a lancé cette noix ?","Laisse ce papillon tranquille.","C'était la dernière fois.","Maintenant, j'ai un plan."),
        "es" to listOf("¡Buenos días, bosque!","Qué día tan bonito.","¿Hueles eso? Flores frescas.","Oye, ¿quién tiró esa nuez?","Deja en paz a esa mariposa.","Esa fue la última vez.","Ahora tengo un plan."))
    private val sounds=mapOf("nl" to "[vogels fluiten]","en" to "[birds singing]","de" to "[Vögel zwitschern]","fr" to "[chants d'oiseaux]","es" to "[pájaros cantando]")
    fun search(q:SubtitleQuery):List<FoundSubtitle>{
        val name=q.titles.first().replace(' ','.')+if(q.kind=="EPISODE")".S%02dE%02d".format(q.season,q.episode) else q.year?.let{".$it"}.orEmpty()
        return q.languages.filter{it in lines}.flatMap{l->listOf(
            FoundSubtitle(SubtitleSources.DEMO,"plain",l,"$name.1080p.WEB-DL.DEMO",downloads=4210),FoundSubtitle(SubtitleSources.DEMO,"sounds",l,"$name.1080p.BluRay.DEMO",hearing=true,downloads=1830),
            FoundSubtitle(SubtitleSources.DEMO,"machine",l,"$name.720p.HDTV.DEMO",machine=true,downloads=95))}
    }
    fun text(f:FoundSubtitle):String{
        val all=(if(f.hearing)listOf(sounds.getValue(f.language)) else emptyList())+lines.getValue(f.language)
        fun clock(s:Int)="%02d:%02d:%02d,000".format(s/3600,s/60%60,s%60)
        // The demo film lasts ten minutes; the lines come back so there is always one near.
        return (0 until 150).joinToString("\n"){i->"${i+1}\n${clock(1+i*4)} --> ${clock(4+i*4)}\n${all[i%all.size]}\n"}
    }
}

package nl.streamcore.metadata.tmdb

import android.app.Service
import android.content.Intent
import android.os.*
import nl.streamcore.ipc.MetadataWire as W
import nl.streamcore.ipc.ExtrasProviderCodec
import nl.streamcore.ipc.ExtrasResultCodec
import nl.streamcore.ipc.ExtrasWire as X
import nl.streamcore.ipc.ListsCodec
import nl.streamcore.ipc.ListsWire as L
import nl.streamcore.ipc.PeopleCodec
import nl.streamcore.ipc.PeopleWire as P
import nl.streamcore.ipc.RatingsCodec
import nl.streamcore.ipc.RatingsWire as R
import nl.streamcore.ipc.SubtitlesCodec
import nl.streamcore.ipc.SubtitlesWire as T
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.Callable

/** Background lookups come from a new client each; this many can pass while somebody is still choosing. */
private const val MAX_SESSIONS=100
/** No Activity launches, no background scheduler; one authorized interactive request at a time. */
class MetadataLookupService:Service(){
    private data class Candidate(val handle:String,val match:Match)
    private data class Session(val uid:Int,val owner:IBinder,val id:String,val query:Lookup,
        val expires:Long,val candidates:Map<String,Candidate>)
    private data class Request(val uid:Int,val id:String,val op:Int,val reply:Messenger,val data:Bundle)
    private data class Result(val status:String,val data:Bundle=Bundle(),val session:Session?=null)
    private lateinit var pairing:HostPairing
    private lateinit var credentials:CredentialStore
    private val api=TmdbClient()
    private val artwork=ArtworkClient()
    private val extras by lazy{TrailerEngine(applicationContext)}
    private val extrasApi=TmdbClient()
    private val extrasWorker=Executors.newSingleThreadExecutor()
    private val extrasPending=java.util.concurrent.ConcurrentHashMap<String,IBinder>()
    private val extrasClients=mutableMapOf<IBinder,IBinder.DeathRecipient>()
    @Volatile private var extrasRunning:IBinder?=null
    private val listsApi=TmdbClient()
    private val listsArtwork=ArtworkClient()
    private val seriesList by lazy{SeriesList(applicationContext)}
    private val listNames by lazy{StoredListNames(applicationContext)}
    private fun lists(token:String,dutch:Boolean=true)=ExternalLists(listsApi,listNames,DemoMode.series(token,seriesList.current()),dutch,DemoMode.writers(token))
    private val listsWorker=Executors.newSingleThreadExecutor()
    private val listsImages=Executors.newSingleThreadExecutor()
    /** The daily check of the list can wait on a slow network; a film that somebody opens must not wait with it. */
    private val listsIndex=Executors.newSingleThreadExecutor()
    private val ratingsWorker=Executors.newSingleThreadExecutor()
    /** Somebody looks at these people now; a long list or film series in the other queue must not hold them up. */
    private val peopleApi=TmdbClient()
    private val peopleWorker=Executors.newSingleThreadExecutor()
    /** Subtitle sources answer in seconds, not in a moment; a lookup or a list never waits for them. */
    private val subtitles by lazy{SubtitleEngine.create(this)}
    private val subtitlesWorker=Executors.newSingleThreadExecutor()
    @Volatile private var subtitlesRunning:String?=null
    private val imdb by lazy{ImdbRatings(applicationContext)}
    private val listsPending=java.util.concurrent.ConcurrentHashMap<String,IBinder>()
    private val listsClients=mutableMapOf<IBinder,IBinder.DeathRecipient>()
    @Volatile private var listsRunning:String?=null
    private val worker=Executors.newSingleThreadExecutor()
    private val images=Executors.newFixedThreadPool(3)
    private val selectedImages=Executors.newFixedThreadPool(2)
    private data class ImageTask(val client:ArtworkClient,val future:Future<ByteArray?>)
    private val prefetch=linkedMapOf<String,ImageTask>()
    private var selectedTask:ImageTask?=null
    private var prefetchedSession:String?=null
    private val main=Handler(Looper.getMainLooper())
    private var active:Request?=null
    @Volatile private var cancelled=false
    private val sessions=LookupSessions<IBinder,Session>(MAX_SESSIONS){owner,s->owner.isBinderAlive && SystemClock.elapsedRealtime()<s.expires}
    @Volatile private var destroyed=false
    private var death:IBinder.DeathRecipient?=null
    private var owner:IBinder?=null
    private val messenger=Messenger(object:Handler(Looper.getMainLooper()){
        override fun handleMessage(msg:Message){receive(msg)}
    })
    override fun onCreate(){
        super.onCreate()
        pairing=HostPairing(this)
        credentials=CredentialStore(this)
        api.restore(getSharedPreferences("api_pacing",MODE_PRIVATE).getInt("learned_interval_v2",API_INTERVAL))
    }
    override fun onBind(intent:Intent?):IBinder?=if(intent?.action==W.SERVICE)messenger.binder else null
    private fun configured()=File(filesDir,"approved_logo.png").isFile &&
        getSharedPreferences("acceptance_policy",MODE_PRIVATE).getBoolean("reviewed",false)
    /** The own token once setup is complete, otherwise the demo when that is switched on. */
    private fun access()=DemoMode.access(if(configured())credentials.read() else null).also{demoOnly=it==DemoMode.TOKEN}
    @Volatile private var demoOnly=false
    private fun respond(r:Request,result:Result){
        try{
            val data=Bundle(result.data).apply{
                putInt("version",W.VERSION);putString("id",r.id);putInt("operation",r.op);putString("status",result.status)
                if(pairing.authorized(r.uid)){
                    val traffic=api.snapshot()
                    putLong(W.API_ATTEMPTS,traffic.attempts)
                    traffic.remaining?.let{putInt(W.API_REMAINING,it)}
                    traffic.lastStatus?.let{putInt(W.API_LAST_STATUS,it)}
                    putLong(W.API_COOLDOWN,traffic.cooldown)
                    putInt(W.API_INTERVAL,if(demoOnly)100 else traffic.intervalMs)
                    getSharedPreferences("api_pacing",MODE_PRIVATE).edit().putInt("learned_interval_v2",traffic.intervalMs).apply()
                }
            }
            r.reply.send(Message.obtain(null,W.RESPONSE).apply{this.data=data})
        }catch(_:Exception){/* Caller disappeared. No retry or logging. */}
    }
    private fun stopPrefetch(keep:String?=null):ImageTask?{
        val selected=keep?.let{prefetch[it]}
        prefetch.entries.filter{it.key!=keep}.forEach{(_,task)->task.client.cancel();task.future.cancel(true)}
        prefetch.clear()
        return selected
    }
    private fun cancelImages(){
        stopPrefetch()
        selectedTask?.let{it.client.cancel();it.future.cancel(true)}
        selectedTask=null
    }
    private fun prefetchPosters(r:Request,s:Session,handles:List<String>){
        stopPrefetch()
        prefetchedSession=s.id
        for(handle in handles){
            val candidate=s.candidates.getValue(handle)
            val client=ArtworkClient()
            val future=images.submit(Callable<ByteArray?>{
                if(Thread.currentThread().isInterrupted || destroyed)return@Callable null
                val bytes=client.fetch(candidate.match.posterPath,false)
                main.post{
                    if(!destroyed && sessions[s.owner]===s && prefetch.containsKey(handle) && pairing.authorized(r.uid) &&
                        (configured() || DemoMode.on) && SystemClock.elapsedRealtime()<s.expires && bytes!=null){
                        runCatching{r.reply.send(Message.obtain(null,W.POSTER_EVENT).apply{
                            data=Bundle().apply{putInt("version",W.VERSION);putString("session",s.id)
                                putString("handle",handle);putByteArray("poster",bytes)}
                        })}
                    }
                }
                bytes
            })
            prefetch[handle]=ImageTask(client,future)
        }
    }
    private fun receive(msg:Message){
        val reply=msg.replyTo ?: return
        val b=runCatching{msg.data}.getOrNull() ?: return
        val id=runCatching{b.getString("id")}.getOrNull() ?: return
        if(!W.validId(id))return
        val r=Request(msg.sendingUid,id,msg.what,reply,b)
        try{
            if(b.getInt("version",-1)!=W.VERSION){respond(r,Result(W.INCOMPATIBLE));return}
            if(r.op in setOf(W.EXTRAS_STATUS,X.SEARCH,X.OPEN,X.RELEASE)){receiveExtras(r);return}
            if(!pairing.authorized(r.uid)){respond(r,Result(W.UNPAIRED));return}
            if(r.op in L.STATUS..L.SERIES_INDEX){receiveLists(r);return}
            if(r.op==R.STATUS || r.op==R.LOOKUP){receiveRatings(r);return}
            if(r.op==P.WORK){receivePeople(r);return}
            if(r.op in T.STATUS..T.FETCH){receiveSubtitles(r);return}
            if(r.op==W.CANCEL){
                if(active?.let{it.uid==r.uid && it.reply.binder==reply.binder && it.id==b.getString("target")}==true){
                    cancelled=true;api.cancel();artwork.cancel();cancelImages()
                }
                respond(r,Result(W.OK));return
            }
            if(r.op==W.STATUS){
                // Credential decryption is performed on the worker, not the Binder handler.
                if(active!=null){respond(r,Result(W.BUSY));return}
                start(r){token->
                    Result(if(token!=null)W.OK else W.SETUP_REQUIRED,Bundle().apply{putString("capabilities",W.CAPABILITIES+","+P.CAPABILITY)})
                };return
            }
            if(r.op !in setOf(W.SEARCH,W.DETAILS,W.ARTWORK,W.PREFETCH,W.REFRESH)){respond(r,Result(W.INVALID));return}
            if(active!=null){respond(r,Result(W.BUSY));return}
            if(r.op in setOf(W.SEARCH,W.DETAILS,W.REFRESH) && b.containsKey(W.API_INTERVAL))api.configure(b.getInt(W.API_INTERVAL))
            if(r.op==W.SEARCH){
                val q=Lookup(b.getString("title").orEmpty(),b.getString("kind").orEmpty(),
                    b.getInt("year",0).takeIf{it!=0},b.getString("language").orEmpty())
                if(!q.valid()){respond(r,Result(W.INVALID));return}
                cancelImages();sessions.remove(reply.binder)
                start(r){token->if(token==null)Result(W.SETUP_REQUIRED) else search(r,q,token)}
                return
            }
            if(r.op==W.REFRESH){
                val q=Lookup(b.getString("title").orEmpty(),b.getString("kind").orEmpty(),
                    b.getInt("year",0).takeIf{it!=0},b.getString("language").orEmpty())
                val external=b.getString("externalId").orEmpty()
                if(!q.valid() || !external.matches(Regex("[1-9][0-9]{0,18}"))){respond(r,Result(W.INVALID));return}
                cancelImages();sessions.remove(reply.binder)
                val c=Candidate(UUID.randomUUID().toString(),Match(external,q.title,q.kind,q.year,"",null,null))
                start(r){token->if(token==null)Result(W.SETUP_REQUIRED) else details(q,c,token,null)}
                return
            }
            val s=sessions[reply.binder]
            if(r.op==W.PREFETCH){
                if(s!=null && prefetchedSession==s.id){respond(r,Result(W.BUSY));return}
                val handles=b.getStringArrayList("handles").orEmpty()
                if(s==null || s.uid!=r.uid || s.owner!=reply.binder || s.id!=b.getString("session") ||
                    SystemClock.elapsedRealtime()>=s.expires || handles.size !in 1..W.MAX_PREFETCH ||
                    handles.distinct().size!=handles.size || handles.any{it !in s.candidates}){
                    respond(r,Result(W.INVALID));return
                }
                start(r,onSuccess={if(sessions[reply.binder]===s)prefetchPosters(r,s,handles)}){token->
                    Result(if(token==null)W.SETUP_REQUIRED else W.OK)
                }
                return
            }
            val handle=b.getString("handle")
            val candidate=handle?.let{s?.candidates?.get(it)}
            if(s==null || s.uid!=r.uid || s.owner!=reply.binder || s.id!=b.getString("session") ||
                SystemClock.elapsedRealtime()>=s.expires || candidate==null){
                respond(r,Result(W.EXPIRED));return
            }
            if(r.op==W.ARTWORK){
                start(r){token->
                    if(token==null)Result(W.SETUP_REQUIRED) else Result(W.OK,Bundle().apply{
                        putString("handle",candidate.handle)
                        artwork.fetch(candidate.match.posterPath,false)?.let{putByteArray("poster",it)}
                    })
                }
            }else{
                val selected=stopPrefetch(candidate.handle)
                selectedTask=selected
                start(r){token->
                    try{if(token==null)Result(W.SETUP_REQUIRED) else details(s.query,candidate,token,selected)}
                    finally{selected?.client?.cancel();selected?.future?.cancel(true)}
                }
            }
        }catch(_:Exception){respond(r,Result(W.INVALID))}
    }
    /** Same authorization as metadata, but an own queue: a long list never blocks or cancels a lookup. */
    private fun receiveLists(r:Request){
        val client=r.reply.binder;val b=r.data
        val language=b.getString("language").orEmpty()
        val source=b.getString("source").orEmpty();val list=b.getString("list").orEmpty()
        if(r.op==L.CANCEL){
            val target=b.getString("target")
            if(target!=null && listsPending[target]==client){listsPending.remove(target);if(listsRunning==target)listsApi.cancel();if(subtitlesRunning==target)subtitles.cancel()}
            respond(r,Result(W.OK));return
        }
        if(r.op==L.ARTWORK){
            val paths=b.getStringArrayList("artwork").orEmpty();val large=b.getBoolean("large");val landscape=b.getBoolean("landscape");val portrait=b.getBoolean(P.PORTRAIT)
            if(paths.size !in 1..L.MAX_ARTWORK || paths.any{imagePath(it)==null}){respond(r,Result(W.INVALID));return}
            startLists(r,listsImages){Result(W.OK,Bundle().apply{paths.forEachIndexed{i,path->
                if(listsPending.containsKey(r.id))listsArtwork.fetch(path,landscape,large,portrait)?.let{putByteArray("image$i",it)}
            }})}
            return
        }
        if(!language.matches(Regex("[a-z]{2}(-[A-Z]{2})?")) || r.op in L.BROWSE..L.ITEMS && !L.sourceId.matches(source) || r.op in setOf(L.GET,L.ITEMS,L.SERVICES,L.EPISODES) && !L.validRef(list) || r.op==L.EPISODES && b.getString("namespace")!=DemoMetadata.namespaceOf(list)){respond(r,Result(W.INVALID));return}
        // One series is asked for by its reference or by a title that this extension identified, never both.
        val external=b.getString("externalId").orEmpty()
        if(r.op==L.SERIES && !(external.isEmpty() && L.validRef(list) || list.isEmpty() && L.validRef(external) && b.getString("namespace")==DemoMetadata.namespaceOf(external))){respond(r,Result(W.INVALID));return}
        val query=b.getString("query").orEmpty();val options=runCatching{ListsCodec.options(b.getString("options") ?: "{}")}.getOrNull()
        if(!L.validText(query,L.MAX_QUERY) || options==null){respond(r,Result(W.INVALID));return}
        val page=b.getInt("page",1)
        startLists(r,if(r.op==L.SERIES_INDEX)listsIndex else listsWorker){
            val token=access() ?: return@startLists Result(W.SETUP_REQUIRED)
            // Optional field: the language of the app that asks; an older one was Dutch.
            val dutch=b.getString("appLanguage","nl")!="en"
            val lists=lists(token,dutch)
            when(r.op){
                L.STATUS->listResult(lists.sources(language,token)){putString(L.FEATURES,L.FEATURE+","+L.FEATURE_EPISODES+","+L.FEATURE_SERIES);putString("sources",ListsCodec.sources(it))}
                L.BROWSE->listResult(lists.browse(source,query,options,language,token)){putString("lists",ListsCodec.lists(it))}
                L.GET->listResult(lists.get(source,list,language,token)){putString("lists",ListsCodec.lists(listOf(it)))}
                L.SERVICES->listResult(lists.services(b.getString("kind").orEmpty(),list,language,token)){putString("services",ListsCodec.names(it));putString("attribution",if(DemoMetadata.isDemo(list))DemoMode.data?.notice.orEmpty() else ListWords.of(ExternalLists.SERVICES_NOTICE,dutch))}
                L.EPISODES->listResult(lists.episodes(list,language,token)){putString("schedule",ListsCodec.schedule(it))}
                L.SERIES_INDEX->{
                    // The demo works without a network and asks nothing outside this device.
                    if(token!=DemoMode.TOKEN)seriesList.refresh()
                    val now=lists(token)
                    listResult(now.seriesIndex()){putString("index",ListsCodec.seriesIndex(it));putString("revisions",ListsCodec.revisions(now.seriesRevisions()));putBoolean(L.OWN,true)}
                }
                L.SERIES->listResult(if(external.isEmpty())lists.series(list,language,token) else if(b.getBoolean(L.OWN))lists.ownCollectionOf(external,language,token) else lists.seriesOf(external,language,token)){s->s?.let{putString("series",ListsCodec.series(it))}}
                else->listResult(lists.items(source,list,page,language,token)){putString("page",ListsCodec.page(it))}
            }
        }
    }
    /** Reads a local table; a download happens beside it and never holds up an answer. */
    private fun receiveRatings(r:Request){
        val b=r.data;val source=b.getString("source").orEmpty();val ids=b.getStringArrayList("ids").orEmpty()
        if(r.op==R.LOOKUP && (!R.sourceId.matches(source) || ids.size !in 1..R.MAX_IDS || ids.any{!R.externalId.matches(it)})){respond(r,Result(W.INVALID));return}
        startLists(r,ratingsWorker){
            val token=access() ?: return@startLists Result(W.SETUP_REQUIRED)
            val only=token==DemoMode.TOKEN;val demo=DemoMode.data
            if(!only)imdb.refreshSoon()
            val sources=RatingSources.all(imdb.source(),demo,only)
            if(r.op==R.STATUS)Result(W.OK,Bundle().apply{putString(R.FEATURES,R.FEATURE);putString("sources",RatingsCodec.sources(sources))})
            else if(sources.none{it.id==source && !it.own})Result(W.INVALID)
            else Result(W.OK,Bundle().apply{putString("scores",RatingsCodec.scores(if(source==RatingSources.DEMO)demo?.audience(ids).orEmpty() else imdb.find(ids)))})
        }
    }
    private fun receivePeople(r:Request){
        val b=r.data;val person=b.getString("person").orEmpty();val language=b.getString("language").orEmpty()
        if(!People.reference.matches(person) || !language.matches(Regex("[a-z]{2}(-[A-Z]{2})?")) || b.getString("namespace")!=DemoMetadata.namespaceOf(person)){respond(r,Result(W.INVALID));return}
        val dutch=b.getString("appLanguage","nl")!="en"
        startLists(r,peopleWorker){
            val token=access() ?: return@startLists Result(W.SETUP_REQUIRED)
            val notice=if(DemoMetadata.isDemo(person))DemoMode.data?.notice.orEmpty() else ListWords.of(ExternalLists.NOTICE,dutch)
            listResult(People(peopleApi).work(person,language,token,notice)){putString("work",PeopleCodec.work(it))}
        }
    }
    /** The answer never holds a key, a login or an address. Needs no account of the metadata service: these are other sources. */
    private fun receiveSubtitles(r:Request){
        val b=r.data;val dutch=b.getString("appLanguage","nl")!="en"
        when(r.op){
            T.STATUS->startLists(r,subtitlesWorker){Result(W.OK,Bundle().apply{putString(T.FEATURES,T.FEATURE);putString("sources",SubtitlesCodec.sources(subtitles.sources(dutch)))})}
            T.SEARCH->{
                val q=runCatching{SubtitlesCodec.query(b.getString("query").orEmpty())}.getOrNull()
                if(q==null){respond(r,Result(W.INVALID));return}
                startLists(r,subtitlesWorker){Result(W.OK,Bundle().apply{putString("result",SubtitlesCodec.offers(subtitles.search(q)))})}
            }
            else->{
                val ref=b.getString("ref")
                if(!W.validId(ref)){respond(r,Result(W.INVALID));return}
                startLists(r,subtitlesWorker){
                    try{subtitles.fetch(ref!!)?.let{text->Result(W.OK,Bundle().apply{putByteArray("text",SubtitlesCodec.pack(text))})} ?: Result(W.EXPIRED)}
                    catch(e:SubtitleLimit){Result(W.RATE_LIMIT,Bundle().apply{putLong("retrySeconds",e.seconds)})}
                    catch(_:SubtitleAccount){Result(W.REJECTED)}
                }
            }
        }
    }
    private fun <T> listResult(outcome:ListOutcome<T>,fill:Bundle.(T)->Unit):Result=when(outcome){
        is ListOutcome.Data->Result(W.OK,Bundle().apply{fill(outcome.value)})
        ListOutcome.Invalid->Result(W.INVALID)
        is ListOutcome.Problem->when(val o=outcome.outcome){
            is ApiOutcome.Backoff->Result(W.RATE_LIMIT,Bundle().apply{putLong("retrySeconds",o.seconds)})
            ApiOutcome.Rejected->Result(W.REJECTED)
            else->Result(W.FAILED)
        }
    }
    private fun startLists(r:Request,on:java.util.concurrent.Executor,task:()->Result){
        val client=r.reply.binder
        if(listsPending.size>=8){respond(r,Result(W.BUSY));return}
        if(client !in listsClients){
            val recipient=IBinder.DeathRecipient{main.post{releaseLists(client)}}
            client.linkToDeath(recipient,0);listsClients[client]=recipient
        }
        listsPending[r.id]=client
        on.execute{
            if(destroyed || !listsPending.containsKey(r.id))return@execute
            if(on===listsWorker)listsRunning=r.id;if(on===subtitlesWorker){subtitlesRunning=r.id;subtitles.begin()}
            val result=runCatching(task).getOrElse{Result(W.FAILED)}
            if(on===listsWorker)listsRunning=null;if(on===subtitlesWorker)subtitlesRunning=null
            main.post{
                val wanted=listsPending.remove(r.id)!=null
                if(!destroyed && wanted)respond(r,if(pairing.authorized(r.uid))result else Result(W.UNPAIRED))
            }
        }
    }
    private fun releaseLists(client:IBinder){
        val mine=listsPending.entries.filter{it.value==client}.map{it.key}
        if(listsRunning in mine)listsApi.cancel()
        if(subtitlesRunning in mine)subtitles.cancel()
        mine.forEach(listsPending::remove)
        listsClients.remove(client)?.let{runCatching{client.unlinkToDeath(it,0)}}
    }
    /** Separate consent, queue and cancellation: trailers never wait for or interrupt a metadata request. */
    private fun receiveExtras(r:Request){
        val trailers=TrailerSources(this)
        if(!trailers.authorized(r.uid)){respond(r,Result(W.UNPAIRED));return}
        val client=r.reply.binder
        val links=X.FEATURE_LINK in r.data.getString(X.FEATURES).orEmpty().split(",")
        when(r.op){
            W.EXTRAS_STATUS->respond(r,Result(W.OK,Bundle().apply{
                putString("extrasVersion","1");putString(X.FEATURES,X.FEATURE_STREAM+","+X.FEATURE_LINK)
                putString("providers",ExtrasProviderCodec.encode(trailers.descriptors(links)))
            }))
            X.RELEASE->{releaseExtras(client);respond(r,Result(W.OK))}
            X.SEARCH->{
                val titles=r.data.getStringArrayList("titles").orEmpty()
                val q=TrailerQuery(titles,r.data.getString("kind").orEmpty(),r.data.getInt("year",0).takeIf{it!=0},r.data.getString("language").orEmpty())
                val external=r.data.getString("externalId")
                if(titles.size>X.MAX_TITLES || !q.valid() || external!=null && !external.matches(Regex("[1-9][0-9]{0,18}"))){respond(r,Result(W.INVALID));return}
                val metadata=pairing.authorized(r.uid)
                startExtras(r){
                    val names=if(external!=null && metadata)aliases(q,external) else emptyList()
                    Result(W.OK,Bundle().apply{putString("result",ExtrasResultCodec.encode(extras.search(q.copy(titles=(titles+names).distinct()),links){if(external!=null && metadata)listed(q,external) else null}))})
                }
            }
            X.OPEN->{
                val ref=r.data.getString("ref")
                val host=trailers.pairedName()
                if(!W.validId(ref) || host==null){respond(r,Result(W.INVALID));return}
                startExtras(r){
                    extras.external(ref!!)?.let{return@startExtras Result(W.OK,Bundle().apply{putParcelable(X.LINK,it)})}
                    val stream=extras.open(ref,host,client)
                    if(stream==null)Result(W.EXPIRED) else Result(W.OK,Bundle().apply{putString("uri",stream.uri.toString());putString("mime",stream.mime)})
                }
            }
        }
    }
    private fun startExtras(r:Request,task:()->Result){
        val client=r.reply.binder
        if(extrasPending.size>=4){respond(r,Result(W.BUSY));return}
        if(client !in extrasClients){
            val recipient=IBinder.DeathRecipient{main.post{releaseExtras(client)}}
            client.linkToDeath(recipient,0);extrasClients[client]=recipient
        }
        extrasPending[r.id]=client
        extrasWorker.execute{
            if(destroyed || !extrasPending.containsKey(r.id))return@execute
            extrasRunning=client
            val result=runCatching(task).getOrElse{Result(W.FAILED)}
            extrasRunning=null
            main.post{
                val wanted=extrasPending.remove(r.id)!=null
                // Consent and the client are checked again before a stream is handed over.
                if(destroyed || !wanted || !TrailerSources(this).authorized(r.uid)){
                    TrailerGrants.release(this,client);if(!destroyed)respond(r,Result(if(wanted)W.UNPAIRED else W.CANCELLED))
                }else respond(r,result)
            }
        }
    }
    private fun releaseExtras(client:IBinder){
        extrasPending.entries.removeIf{it.value==client}
        if(extrasRunning==client){extras.cancel();extrasApi.cancel()}
        TrailerGrants.release(this,client)
        extrasClients.remove(client)?.let{runCatching{client.unlinkToDeath(it,0)}}
    }
    /** At most one request per title to the metadata service that already supplied this identity. */
    private fun aliases(q:TrailerQuery,id:String):List<String>{
        val store=TitleAliases(this)
        store.read(q.kind,id)?.let{return it}
        val token=access() ?: return emptyList()
        val data=(extrasApi.details(Match(id,q.titles.first(),q.kind,q.year,"",null,null),"en-US",token) as? ApiOutcome.Data)?.json ?: return emptyList()
        val keys=if(q.kind=="MOVIE")listOf("title","original_title") else listOf("name","original_name")
        return keys.map{data.optString(it,"").trim().take(200)}.filter{it.isNotBlank() && it!="null"}.distinct().also{store.save(q.kind,id,it)}
    }
    private val listedVideos=object:LinkedHashMap<String,org.json.JSONArray>(){override fun removeEldestEntry(e:MutableMap.MutableEntry<String,org.json.JSONArray>?)=size>60}
    /** The exact videos of a recognized title, as the metadata service lists them. In memory only; a failure is not "no videos". */
    private fun listed(q:TrailerQuery,id:String):org.json.JSONArray?{
        synchronized(listedVideos){listedVideos[q.kind+id]}?.let{return it}
        val token=access() ?: return null
        val languages=listOf(q.language.take(2),"en","null").distinct().joinToString(",")
        val data=(extrasApi.read(3,listOf(if(q.kind=="MOVIE")"movie" else "tv",id,"videos"),mapOf("include_video_language" to languages),token) as? ApiOutcome.Data)?.json ?: error("Unavailable")
        return data.optJSONArray("results")?.also{synchronized(listedVideos){listedVideos[q.kind+id]=it}}
    }
    private fun watch(binder:IBinder){
        if(owner==binder)return
        death?.let{old->runCatching{owner?.unlinkToDeath(old,0)}}
        cancelImages()
        owner=binder
        val recipient=IBinder.DeathRecipient{main.post{
            sessions.remove(binder)
            if(owner==binder){
                cancelled=true;api.cancel();artwork.cancel();cancelImages();owner=null;death=null
            }
        }}
        try{binder.linkToDeath(recipient,0);death=recipient}
        catch(e:Exception){owner=null;death=null;throw e}
    }
    private fun start(r:Request,onSuccess:()->Unit={},task:(String?)->Result){
        watch(r.reply.binder)
        active=r;cancelled=false
        worker.execute{
            val result=runCatching{
                val token=access()
                if(cancelled || destroyed)Result(W.CANCELLED) else task(token)
            }.getOrElse{Result(W.FAILED)}
            main.post{
                if(destroyed)return@post
                active=null
                if(cancelled || !pairing.authorized(r.uid) || !r.reply.binder.isBinderAlive){
                    cancelImages();sessions.remove(r.reply.binder)
                    if(!cancelled)respond(r,Result(W.UNPAIRED))
                }else{
                    result.session?.let{sessions.put(it.owner,it)}
                    if(result.status==W.OK)onSuccess()
                    if(r.op==W.DETAILS)selectedTask=null
                    respond(r,result)
                }
            }
        }
    }
    private fun search(r:Request,q:Lookup,token:String):Result=when(val outcome=api.search(q,token)){
        is SearchOutcome.Results->{
            val candidates=outcome.matches.take(W.MAX_CANDIDATES).map{Candidate(UUID.randomUUID().toString(),it)}
            val s=Session(r.uid,r.reply.binder,UUID.randomUUID().toString(),q,
                SystemClock.elapsedRealtime()+W.SESSION_MS,candidates.associateBy{it.handle})
            val rows=JSONArray(candidates.map{c->
                val m=c.match
                JSONObject().put("handle",c.handle).put("title",m.title).put("kind",m.kind)
                    .put("year",m.year ?: JSONObject.NULL).put("overview",m.overview.take(240))
                    .put("originalTitle",m.originalTitle ?: JSONObject.NULL)
                    .put("rating",m.rating ?: JSONObject.NULL).put("votes",m.votes ?: JSONObject.NULL)
            }).toString()
            if(rows.length>W.MAX_CANDIDATE_JSON)Result(W.FAILED)
            else Result(W.OK,Bundle().apply{putString("session",s.id);putString("candidates",rows)},s)
        }
        is SearchOutcome.Backoff->Result(W.RATE_LIMIT,Bundle().apply{putLong("retrySeconds",outcome.seconds)})
        SearchOutcome.Rejected->Result(W.REJECTED)
        SearchOutcome.Failed->Result(W.FAILED)
    }
    private fun details(q:Lookup,c:Candidate,token:String,selected:ImageTask?):Result=when(val response=api.details(c.match,q.language,token)){
        is ApiOutcome.Data->{
            val detail=mapDetails(c.match,response.json,q.language)
            val m=detail.match
            // Images use fixed origin, bounded bytes and no token. Failure does not discard text.
            val posterWork=selectedImages.submit(Callable<ByteArray?>{
                if(cancelled || destroyed)return@Callable null
                val reused=if(c.match.posterPath==detail.posterPath)runCatching{selected?.future?.get(12,TimeUnit.SECONDS)}.getOrNull() else null
                reused ?: if(!cancelled && !destroyed)artwork.fetch(detail.posterPath,false) else null
            })
            val backdropWork=selectedImages.submit(Callable<ByteArray?>{
                if(cancelled || destroyed)null else artwork.fetch(detail.backdropPath,true)
            })
            val poster=runCatching{posterWork.get(15,TimeUnit.SECONDS)}.getOrNull()
            val backdrop=runCatching{backdropWork.get(1,TimeUnit.SECONDS)}.getOrNull()
            posterWork.cancel(true);backdropWork.cancel(true)
            Result(W.OK,Bundle().apply{
                putString("handle",c.handle);putString("provider",DemoMetadata.namespaceOf(m.id));putString("externalId",m.id)
                putString("title",m.title);putString("kind",m.kind);putInt("year",m.year ?: 0)
                putString("overview",m.overview);putString("details",detail.details);putString("extended",detail.extended)
                m.rating?.let{putDouble("rating",it)};m.votes?.let{putInt("votes",it)}
                poster?.let{putByteArray("poster",it)};backdrop?.let{putByteArray("backdrop",it)}
            })
        }
        is ApiOutcome.Backoff->Result(W.RATE_LIMIT,Bundle().apply{putLong("retrySeconds",response.seconds)})
        ApiOutcome.Rejected->Result(W.REJECTED)
        ApiOutcome.Failed->Result(W.FAILED)
    }
    private fun releaseAllExtras(){
        (extrasClients.keys+extrasPending.values).toSet().forEach(::releaseExtras)
        TrailerGrants.release(this,null)
    }
    override fun onUnbind(intent:Intent?):Boolean{
        sessions.clear();cancelled=true;api.cancel();artwork.cancel();cancelImages();releaseAllExtras()
        listsClients.keys.toList().forEach(::releaseLists)
        death?.let{d->runCatching{owner?.unlinkToDeath(d,0)}}
        owner=null;death=null
        return false
    }
    override fun onDestroy(){
        destroyed=true;releaseAllExtras();extrasWorker.shutdownNow()
        listsClients.keys.toList().forEach(::releaseLists);listsApi.cancel();listsArtwork.cancel();listsWorker.shutdownNow();listsImages.shutdownNow();listsIndex.shutdownNow();peopleApi.cancel();peopleWorker.shutdownNow();if(subtitlesRunning!=null)subtitles.cancel();subtitlesWorker.shutdownNow();ratingsWorker.shutdownNow()
        api.cancel();artwork.cancel();cancelImages();worker.shutdownNow();images.shutdownNow();selectedImages.shutdownNow()
        death?.let{d->runCatching{owner?.unlinkToDeath(d,0)}}
        owner=null;death=null
        super.onDestroy()
    }
}

package nl.streamcore.metadata.tmdb

import android.app.PendingIntent
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.SystemClock
import android.os.storage.StorageManager
import android.system.ErrnoException
import android.system.OsConstants
import android.util.AtomicFile
import nl.streamcore.ipc.ExtrasResult
import nl.streamcore.ipc.ExtrasVideo
import nl.streamcore.ipc.ExtrasWire
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID

/** Public source catalog only; contains nothing about the user's library or searches. */
internal class TrailerIndexStore(private val directory:File){
    data class Index(val entries:List<TrailerEntry>,val fetched:Long,val complete:Long)
    private fun file(id:String)=AtomicFile(File(directory,"trailer_index_"+id+".json"))
    fun read(id:String):Index?=runCatching{
        val o=JSONObject(String(file(id).readFully(),Charsets.UTF_8))
        val rows=o.getJSONArray("entries")
        Index((0 until rows.length()).map{i->
            val e=rows.getJSONObject(i)
            TrailerEntry(id,e.getString("a"),e.getString("n"),e.optInt("y",0).takeIf{it>0},
                if(e.has("p"))e.getLong("p") else null,e.optInt("s",0).takeIf{it>0},e.optString("l","").takeIf{it.isNotBlank()})
        },o.getLong("fetched"),o.getLong("complete"))
    }.getOrNull()
    fun write(id:String,index:Index){
        val rows=JSONArray(index.entries.map{e->JSONObject().put("a",e.asset).put("n",e.name).apply{
            e.year?.let{put("y",it)};e.published?.let{put("p",it)};e.seconds?.let{put("s",it)};e.language?.let{put("l",it)}
        }})
        val file=file(id);val out=file.startWrite()
        try{out.write(JSONObject().put("fetched",index.fetched).put("complete",index.complete).put("entries",rows).toString().toByteArray());file.finishWrite(out)}
        catch(e:Exception){file.failWrite(out);throw e}
    }
}
/** Runs on one worker thread; [cancel] and [release] may be called from any thread. */
internal class TrailerEngine(private val context:Context){
    companion object{
        private const val DAY=86_400_000L
        private const val RETRY=15*60_000L
        // Shared by the settings screen and the service, which run in one process.
        private val memory=java.util.concurrent.ConcurrentHashMap<String,TrailerIndexStore.Index>()
        private val failed=java.util.concurrent.ConcurrentHashMap<String,Long>()
        /** A changed route may be tried immediately. */
        fun retry(){failed.clear();LinkFormats.retry()}
    }
    private val sources=TrailerSources(context)
    private val store=TrailerIndexStore(context.noBackupFilesDir)
    private val refs=object:LinkedHashMap<String,TrailerEntry>(){
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,TrailerEntry>?)=size>200
    }
    @Volatile private var http:TrailerHttp?=null
    @Volatile private var generation=0
    fun cancel(){generation++;http?.cancel()}

    /** Stale data is kept when a refresh fails. A full rebuild every two weeks drops removed videos. */
    fun index(provider:TrailerProvider,force:Boolean=false):List<TrailerEntry>{
        val now=System.currentTimeMillis()
        val old=memory[provider.id] ?: store.read(provider.id)?.also{memory[provider.id]=it}
        if(!force && old!=null && now-old.fetched in 0 until DAY)return old.entries
        if(!force && SystemClock.elapsedRealtime()<(failed[provider.id] ?: 0L))return old?.entries ?: throw IllegalStateException("Unavailable")
        val started=generation
        return try{
            val incremental=old!=null && now-old.complete in 0 until 14*DAY
            val entries=provider.index(TrailerHttp(sources.route()).also{http=it},if(incremental)old!!.entries else emptyList()){generation!=started}
            check(entries.isNotEmpty())
            val fresh=TrailerIndexStore.Index(entries,now,if(incremental)old!!.complete else now)
            store.write(provider.id,fresh);memory[provider.id]=fresh;failed.remove(provider.id)
            entries
        }catch(e:Exception){
            if(generation==started)failed[provider.id]=SystemClock.elapsedRealtime()+RETRY
            if(force)throw e
            old?.entries ?: throw e
        }
    }
    /** Says whether links can be made; the service itself is not contacted. */
    fun checkLinks(source:LinkSource){format(source,true)}
    private fun format(source:LinkSource,force:Boolean=false)=
        LinkFormats(context).get(source,TrailerHttp(sources.route(),agent=LinkFormats.AGENT).also{http=it},force)
    /** [links]: the host can hand over to another app. [known]: what the metadata service lists for this title, only requested when used. */
    fun search(q:TrailerQuery,links:Boolean=false,known:()->JSONArray?={null}):ExtrasResult{
        val outcomes=linkedMapOf<String,String>()
        // A title of the demo has one trailer, and no other source hears about it.
        DemoMode.data?.takeIf{d->q.titles.any(d::knows)}?.let{d->
            val ref=UUID.randomUUID().toString();synchronized(refs){refs[ref]=TrailerEntry(DemoMode.SOURCE,"trailer",d.trailerTitle,seconds=d.trailerSeconds,language="en")}
            return ExtrasResult(listOf(ExtrasVideo(ref,DemoMode.SOURCE,d.trailerTitle,"trailer","en",null,d.trailerSeconds)),mapOf(DemoMode.SOURCE to "ok"))
        }
        val found=TrailerSources.providers.filter{sources.enabled(it.id)}.flatMap{p->
            val matches=runCatching{findTrailers(q,index(p),ExtrasWire.MAX_VIDEOS/2)}.getOrNull()
            outcomes[p.id]=when{matches==null->"failed";matches.isEmpty()->"none";else->"ok"}
            matches.orEmpty()
        }.toMutableList()
        if(links)for(s in TrailerSources.links.filter{sources.enabled(it.id)}){
            val matches=runCatching{listed(s,q,known()).also{if(it.isNotEmpty())format(s)}}.getOrNull()
            outcomes[s.id]=when{matches==null->"failed";matches.isEmpty()->"none";else->"ok"}
            found+=matches.orEmpty()
        }
        return ExtrasResult(found.take(ExtrasWire.MAX_VIDEOS).map{m->
            val ref=UUID.randomUUID().toString()
            synchronized(refs){refs[ref]=m.entry}
            ExtrasVideo(ref,m.entry.source,m.entry.name,m.type,m.entry.language,m.season,m.entry.seconds,TrailerSources.links.any{it.id==m.entry.source})
        },outcomes)
    }
    private fun listed(s:LinkSource,q:TrailerQuery,rows:JSONArray?):List<TrailerMatch>{
        val own=q.language.take(2)
        return rows?.let(s::known).orEmpty().filter{it.entry.language in setOf(null,"en",own)}.sortedBy{if(it.entry.language==own)0 else 1}.take(ExtrasWire.MAX_VIDEOS/2)
    }
    /** Null when [ref] is not a link. The choice of the user is checked again. */
    fun external(ref:String):PendingIntent?{
        val entry=synchronized(refs){refs[ref]} ?: return null
        val source=TrailerSources.links.firstOrNull{it.id==entry.source} ?: return null
        check(sources.enabled(source.id))
        return externalView(context,checkNotNull(source.link(format(source),entry.asset)))
    }
    data class Stream(val uri:Uri,val mime:String)
    fun open(ref:String,host:String,owner:Any):Stream?{
        val entry=synchronized(refs){refs[ref]} ?: return null
        if(entry.source==DemoMode.SOURCE)return TrailerGrants.create(context,DemoMode.trailer(),null,host,owner)
        val provider=TrailerSources.providers.first{it.id==entry.source}
        check(sources.enabled(provider.id))
        val route=sources.route()
        val lookup=TrailerHttp(route).also{http=it}
        val media=provider.resolve(lookup,entry)
        val list=media.playlist?.let{runCatching{lookup.text(it,provider::allowed,256L*1024)}.getOrNull()}
        // A separate client per stream: cancelling a search does not interrupt playback.
        val reader=RangeReader(TrailerHttp(route).also{http=it},media.url,provider::allowed)
        http=null
        return TrailerGrants.create(context,reader,list?.let{localPlaylist(it,reader.size,TrailerGrants.VIDEO)},host,owner)
    }
}
/** Short-lived, unguessable streams; read access is granted to the paired host only. */
internal object TrailerGrants{
    const val VIDEO="video.mp4"
    const val PLAYLIST="index.m3u8"
    class Grant(val reader:MediaReader,val playlist:ByteArray?,internal val owner:Any,internal val expires:Long)
    private val grants=linkedMapOf<String,Grant>()
    private fun uri(context:Context,token:String,file:String):Uri=Uri.Builder().scheme("content").authority(context.packageName+".trailers").appendPath(token).appendPath(file).build()
    @Synchronized fun create(context:Context,reader:MediaReader,playlist:String?,host:String,owner:Any):TrailerEngine.Stream{
        release(context,owner)
        while(grants.size>=3)remove(context,grants.keys.first())
        val token=UUID.randomUUID().toString()
        grants[token]=Grant(reader,playlist?.toByteArray(),owner,SystemClock.elapsedRealtime()+60*60_000L)
        for(file in listOfNotNull(VIDEO,PLAYLIST.takeIf{playlist!=null}))
            context.grantUriPermission(host,uri(context,token,file),Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return if(playlist!=null)TrailerEngine.Stream(uri(context,token,PLAYLIST),"application/x-mpegURL")
            else TrailerEngine.Stream(uri(context,token,VIDEO),"video/mp4")
    }
    private fun remove(context:Context,token:String){
        grants.remove(token)?.reader?.close()
        for(file in listOf(VIDEO,PLAYLIST))runCatching{context.revokeUriPermission(uri(context,token,file),Intent.FLAG_GRANT_READ_URI_PERMISSION)}
    }
    @Synchronized fun release(context:Context,owner:Any?){
        grants.filterValues{owner==null || it.owner==owner}.keys.toList().forEach{remove(context,it)}
    }
    @Synchronized fun find(token:String?):Grant?=grants[token]?.takeIf{SystemClock.elapsedRealtime()<it.expires}
}
/** Not exported. Android enforces the per-URI grant before a call reaches this class. */
class TrailerStreamProvider:ContentProvider(){
    override fun onCreate()=true
    override fun getType(uri:Uri)=if(uri.lastPathSegment==TrailerGrants.PLAYLIST)"application/x-mpegURL" else "video/mp4"
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor{
        val path=uri.pathSegments
        val grant=if(mode=="r" && path.size==2)TrailerGrants.find(path[0]) else null
        val list=grant?.playlist
        return when{
            grant!=null && path[1]==TrailerGrants.VIDEO->serve(grant.reader.size,grant.reader::read)
            list!=null && path[1]==TrailerGrants.PLAYLIST->serve(list.size.toLong()){offset,length,target->
                val from=offset.coerceIn(0,list.size.toLong()).toInt()
                val n=minOf(length,list.size-from)
                list.copyInto(target,0,from,from+n);n
            }
            else->throw FileNotFoundException("Unavailable")
        }
    }
    private fun serve(total:Long,read:(Long,Int,ByteArray)->Int):ParcelFileDescriptor{
        val thread=HandlerThread("trailer-stream").apply{start()}
        return try{
            checkNotNull(context).getSystemService(StorageManager::class.java).openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY,
                object:ProxyFileDescriptorCallback(){
                    override fun onGetSize()=total
                    override fun onRead(offset:Long,size:Int,data:ByteArray):Int=
                        try{read(offset,size,data)}catch(_:Exception){throw ErrnoException("read",OsConstants.EIO)}
                    override fun onRelease(){thread.quitSafely()}
                },Handler(thread.looper))
        }catch(e:Exception){thread.quitSafely();throw FileNotFoundException("Unavailable")}
    }
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,args:Array<out String>?,sort:String?)=null
    override fun insert(uri:Uri,values:ContentValues?)=null
    override fun delete(uri:Uri,selection:String?,args:Array<out String>?)=0
    override fun update(uri:Uri,values:ContentValues?,selection:String?,args:Array<out String>?)=0
}
/** Trailers are usually listed under the English or original title, not a localized one. */
internal class TitleAliases(context:Context){
    private val prefs=context.getSharedPreferences("title_aliases",Context.MODE_PRIVATE)
    fun read(kind:String,id:String):List<String>?=prefs.getString("$kind:$id",null)?.let{raw->
        runCatching{JSONArray(raw).let{a->(0 until a.length()).map{a.getString(it)}}}.getOrNull()
    }
    fun save(kind:String,id:String,titles:List<String>){
        prefs.edit().apply{if(prefs.all.size>=2000)clear()}.putString("$kind:$id",JSONArray(titles).toString()).apply()
    }
}

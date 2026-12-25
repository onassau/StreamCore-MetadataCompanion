package nl.streamcore.metadata.tmdb

import android.content.Context
import nl.streamcore.ipc.ExtrasProviderDescriptor
import nl.streamcore.ipc.SigningIdentity

/** Separate host consent: metadata pairing never grants trailer discovery. */
internal class TrailerSources(private val context:Context){
    private val prefs=context.getSharedPreferences("trailer_sources",Context.MODE_PRIVATE)
    data class Source(val id:String,val label:String,val description:String)
    companion object{
        val registry=listOf(
            Source("digital-digest","Digital Digest","PeerTube trailer catalog. Recent releases; coverage and usage rights vary."),
            Source("internet-archive","Internet Archive","Curated trailer collections. Classic trailers; usage rights vary."),
            Source("youtube","YouTube","Largest choice. Video data only: no player, account, cookies, advertisements or scripts.")
        )
        val providers:List<TrailerProvider> =listOf(
            PeerTubeProvider("digital-digest","https://trailers.ddigest.com/".asUrl(),"digital_digest_trailers"),
            ArchiveProvider("internet-archive",listOf("sabucat_trailers","movie_trailers")),
            YouTubeProvider("youtube")
        )
    }
    fun enabled(id:String)=registry.any{it.id==id} && prefs.getBoolean("enabled_"+id,false)
    fun setEnabled(id:String,value:Boolean){
        require(registry.any{it.id==id})
        prefs.edit().putBoolean("enabled_"+id,value).apply()
    }
    fun descriptors()=(if(DemoMode.on)listOf(ExtrasProviderDescriptor(DemoMode.SOURCE,"Demo",true,true)) else emptyList())+registry.map{ExtrasProviderDescriptor(it.id,it.label,enabled(it.id),enabled(it.id))}
    /** Null means a direct connection. An invalid stored route fails closed. */
    fun route():TrailerRoute?=if(!routed())null else TrailerRoute(routeHost(),routePort()).also{require(it.valid())}
    fun routed()=prefs.getBoolean("route_enabled",false)
    fun routeHost()=prefs.getString("route_host",null) ?: "127.0.0.1"
    fun routePort()=prefs.getInt("route_port",9050)
    fun setRoute(enabled:Boolean,host:String,port:Int):Boolean =
        TrailerRoute(host,port).valid() && prefs.edit().putBoolean("route_enabled",enabled).putString("route_host",host).putInt("route_port",port).commit()
    fun authorize(name:String,pin:String):Boolean{
        val uid=SigningIdentity.uid(context,name) ?: return false
        if(name==context.packageName || !SigningIdentity.ownsUid(context,name,uid) || SigningIdentity.fingerprint(context,name)!=pin)return false
        return prefs.edit().putString("host",name).putString("pin",pin).commit()
    }
    fun authorized(uid:Int):Boolean{
        val name=prefs.getString("host",null) ?: return false
        val pin=prefs.getString("pin",null) ?: return false
        return SigningIdentity.ownsUid(context,name,uid) && SigningIdentity.fingerprint(context,name)==pin
    }
    fun pairedName()=prefs.getString("host",null)
    fun revoke()=prefs.edit().remove("host").remove("pin").commit()
}

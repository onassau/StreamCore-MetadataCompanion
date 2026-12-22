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
            Source("internet-archive","Internet Archive","Archive collection search. Classic trailers; usage rights vary.")
        )
    }
    fun enabled(id:String)=registry.any{it.id==id} && prefs.getBoolean("enabled_"+id,false)
    fun setEnabled(id:String,value:Boolean){
        require(registry.any{it.id==id})
        prefs.edit().putBoolean("enabled_"+id,value).apply()
    }
    fun descriptors()=registry.map{ExtrasProviderDescriptor(it.id,it.label,enabled(it.id),false)}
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

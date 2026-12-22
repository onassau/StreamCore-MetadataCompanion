package nl.streamcore.metadata.tmdb

import android.content.Context
import nl.streamcore.ipc.SigningIdentity

/** One explicitly authorized host. An update with a different signer requires pairing again. */
internal class HostPairing(private val context:Context){
    private val prefs=context.getSharedPreferences("headless_pairing",Context.MODE_PRIVATE)
    fun pair(name:String,expectedFingerprint:String):Boolean{
        val uid=SigningIdentity.uid(context,name) ?: return false
        if(name==context.packageName || !SigningIdentity.ownsUid(context,name,uid) ||
            SigningIdentity.fingerprint(context,name)!=expectedFingerprint)return false
        return prefs.edit().putString("package",name).putString("fingerprint",expectedFingerprint).commit()
    }
    fun authorized(uid:Int):Boolean{
        val name=prefs.getString("package",null) ?: return false
        val pinned=prefs.getString("fingerprint",null) ?: return false
        return SigningIdentity.ownsUid(context,name,uid) && SigningIdentity.fingerprint(context,name)==pinned
    }
    fun pairedName()=prefs.getString("package",null)
    fun clear()=prefs.edit().clear().commit()
}

package nl.streamcore.ipc

import android.content.Context
import android.content.pm.PackageManager
import java.security.MessageDigest

/** Pin the actual current signer set, not just a package name or a historical signer. */
object SigningIdentity {
    fun fingerprint(context:Context,name:String):String?=runCatching{
        @Suppress("DEPRECATION")
        val info=context.packageManager.getPackageInfo(name,PackageManager.GET_SIGNING_CERTIFICATES)
        val signers=info.signingInfo?.apkContentsSigners ?: return null
        if(signers.isEmpty())return null
        signers.map{sig->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString(""){b->"%02x".format(b.toInt() and 255)}
        }.sorted().joinToString(":")
    }.getOrNull()
    fun uid(context:Context,name:String):Int?=runCatching{
        @Suppress("DEPRECATION")
        context.packageManager.getApplicationInfo(name,0).uid
    }.getOrNull()
    fun ownsUid(context:Context,name:String,uid:Int):Boolean =
        uid>=0 && SigningIdentity.uid(context,name)==uid &&
            context.packageManager.getPackagesForUid(uid)?.toSet()==setOf(name)
}

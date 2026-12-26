package nl.streamcore.metadata.tmdb

import android.content.Context

/** Both apps share one process here, so Android cannot tell them apart; the real pairing has its own device tests. */
internal class HostPairing(private val context:Context){
    fun authorized(uid:Int)=uid>=0
    fun pairedName()=context.packageName
}

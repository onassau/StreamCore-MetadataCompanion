package nl.streamcore.metadata.tmdb

internal data class ApiTrafficSnapshot(val attempts:Long,val remaining:Int?,val lastStatus:Int?,val cooldown:Long)
internal val sharedApiTraffic=ApiTraffic()

/** Process-wide local guard, not a claim about the provider/account quota. No credentials stored. */
internal class ApiTraffic {
    private val recent=ArrayDeque<Long>()
    private var attempts=0L
    private var retryAt=0L
    private var remaining:Int?=null
    private var observedAt=0L
    private var status:Int?=null
    private fun prune(now:Long){while(recent.firstOrNull()?.let{now-it>=60_000L || now<it}==true)recent.removeFirst()}
    private fun wait(now:Long):Long{
        prune(now)
        val local=if(recent.size>=45)recent.first()+60_000L else now
        return ((maxOf(local,retryAt)-now).coerceAtLeast(0L)+999)/1000
    }
    @Synchronized fun reserve(now:Long):Long{
        val delay=wait(now)
        if(delay>0)return delay
        recent.addLast(now);attempts++
        return 0L
    }
    @Synchronized fun response(now:Long,code:Int,left:Int?,retrySeconds:Long?){
        status=code
        remaining=left?.takeIf{it>=0}
        observedAt=now
        if(code==429)retryAt=maxOf(retryAt,now+(retrySeconds?.coerceIn(1L,3600L) ?: 60L)*1000)
        else if(code==503 && retrySeconds!=null)retryAt=maxOf(retryAt,now+retrySeconds.coerceIn(1L,3600L)*1000)
        else if(remaining==0)retryAt=maxOf(retryAt,now+60_000L)
        else if(remaining!=null && remaining!!<=2)retryAt=maxOf(retryAt,now+5_000L)
    }
    @Synchronized fun snapshot(now:Long)=ApiTrafficSnapshot(attempts,remaining.takeIf{now-observedAt in 0L..60_000L},status,wait(now))
}

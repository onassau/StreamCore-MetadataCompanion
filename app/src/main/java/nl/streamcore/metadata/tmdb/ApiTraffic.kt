package nl.streamcore.metadata.tmdb

internal data class ApiTrafficSnapshot(val attempts:Long,val remaining:Int?,val lastStatus:Int?,val cooldown:Long,val intervalMs:Int)
/** The service accepts about forty requests a second; a slower answer or a refusal still lowers the pace. */
internal const val API_INTERVAL=300
internal const val API_PER_MINUTE=240
internal val sharedApiTraffic=ApiTraffic(API_INTERVAL)

/** Process-wide local guard, not a claim about the provider/account quota. No credentials stored. */
internal class ApiTraffic(initialInterval:Int=0) {
    private var learned=initialInterval
    private var manual=0
    private var successes=0
    private var lastAttempt:Long?=null
    @Synchronized fun configure(interval:Int){manual=interval.takeIf{it in 100..10_000 && it%100==0} ?: 0}
    @Synchronized fun paceWait(now:Long):Long=(lastAttempt?.let{it+maxOf(learned.takeIf{manual==0} ?: manual,0)-now} ?: 0).coerceIn(0L,10_000L)
    @Synchronized fun restore(interval:Int){if(interval in API_INTERVAL..10_000 && interval%100==0)learned=interval}

    private val recent=ArrayDeque<Long>()
    private var attempts=0L
    private var retryAt=0L
    private var remaining:Int?=null
    private var observedAt=0L
    private var status:Int?=null
    private fun prune(now:Long){while(recent.firstOrNull()?.let{now-it>=60_000L || now<it}==true)recent.removeFirst()}
    private fun wait(now:Long):Long{
        prune(now)
        val local=if(recent.size>=API_PER_MINUTE)recent.first()+60_000L else now
        return ((maxOf(local,retryAt)-now).coerceAtLeast(0L)+999)/1000
    }
    @Synchronized fun reserve(now:Long):Long{
        val delay=maxOf(wait(now),(paceWait(now)+999)/1000)
        if(delay>0)return delay
        recent.addLast(now);attempts++;lastAttempt=now
        return 0L
    }
    @Synchronized fun response(now:Long,code:Int,left:Int?,retrySeconds:Long?){
        status=code
        remaining=left?.takeIf{it>=0}
        observedAt=now
        if(code==429){
            successes=0
            if(learned>0)learned=(learned+maxOf(100,learned/2)/100*100).coerceAtMost(10_000)
        }else if(code in 200..299 && learned>0 && manual==0 && ++successes>=30){
            learned=(learned-100).coerceAtLeast(API_INTERVAL);successes=0
        }
        if(code==429)retryAt=maxOf(retryAt,now+(retrySeconds?.coerceIn(1L,3600L) ?: 60L)*1000)
        else if(code==503 && retrySeconds!=null)retryAt=maxOf(retryAt,now+retrySeconds.coerceIn(1L,3600L)*1000)
        else if(remaining==0)retryAt=maxOf(retryAt,now+60_000L)
        else if(remaining!=null && remaining!!<=2)retryAt=maxOf(retryAt,now+5_000L)
    }
    @Synchronized fun snapshot(now:Long)=ApiTrafficSnapshot(attempts,remaining.takeIf{now-observedAt in 0L..60_000L},status,wait(now),learned)
}

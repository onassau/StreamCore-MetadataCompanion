package nl.streamcore.metadata.tmdb

/**
 * The results that may still be chosen from, per client. Somebody can take minutes to compare posters, and the lookups
 * that go on in the meantime come from other clients: they must not take these results away.
 * In memory only, and confined to one thread. A client has one set of results, which ends by time, with its client, or when [max] others came after it.
 */
internal class LookupSessions<O:Any,S:Any>(private val max:Int,private val valid:(O,S)->Boolean){
    private val kept=linkedMapOf<O,S>()
    operator fun get(owner:O):S?=kept[owner]?.takeIf{valid(owner,it)}
    fun put(owner:O,session:S){
        kept.remove(owner);kept.entries.removeAll{!valid(it.key,it.value)}
        while(kept.size>=max)kept.remove(kept.keys.first())
        kept[owner]=session
    }
    fun remove(owner:O){kept.remove(owner)}
    fun clear()=kept.clear()
}

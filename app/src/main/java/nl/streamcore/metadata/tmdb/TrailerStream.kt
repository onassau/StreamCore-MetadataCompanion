package nl.streamcore.metadata.tmdb

import okhttp3.HttpUrl
import okhttp3.Response
import java.io.IOException

/**
 * Random access over one HTTPS file, for a player in another process. Nothing is written to storage.
 * A small block cache absorbs the reordered reads of the kernel.
 */
internal class RangeReader(private val http:TrailerHttp,private val url:HttpUrl,private val allowed:(String)->Boolean):MediaReader{
    private companion object{const val BLOCK=128*1024;const val CACHED=48;const val SKIP=1024L*1024}
    private val blocks=object:LinkedHashMap<Long,ByteArray>(16,.75f,true){
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<Long,ByteArray>?)=size>CACHED
    }
    private var response:Response?=null
    private var position=0L
    @Volatile private var closed=false
    override val size:Long
    init{
        size=connect(0)
        if(size !in 1..MAX_TRAILER_BYTES){close();throw IOException("Unexpected size")}
    }
    /** Returns the total size. Only a correct partial response is usable. */
    private fun connect(from:Long):Long{
        response?.close();response=null
        if(closed)throw IOException("Closed")
        val r=http.open(url,allowed,from)
        val range=Regex("bytes ([0-9]+)-[0-9]+/([0-9]+)").matchEntire(r.header("Content-Range").orEmpty())
        if(r.code!=206 || range==null || range.groupValues[1].toLongOrNull()!=from || r.body==null){r.close();throw IOException("Range not supported")}
        response=r;position=from
        return range.groupValues[2].toLongOrNull() ?: throw IOException("Unknown size")
    }
    private fun load(index:Long):ByteArray{
        val start=index*BLOCK
        val target=ByteArray(minOf(BLOCK.toLong(),size-start).toInt())
        if(response==null || start<position || start-position>SKIP)connect(start)
        val source=checkNotNull(response?.body).source()
        if(start>position){source.skip(start-position);position=start}
        source.readFully(target)
        position+=target.size
        return target
    }
    private fun block(index:Long)=blocks[index] ?: run{
        val data=try{load(index)}catch(e:IOException){
            // One reconnect for a dropped connection.
            response?.close();response=null
            if(closed)throw e
            load(index)
        }
        data.also{blocks[index]=it}
    }
    @Synchronized override fun read(offset:Long,length:Int,target:ByteArray):Int{
        if(closed)throw IOException("Closed")
        if(offset<0 || offset>=size)return 0
        val total=minOf(length.toLong(),size-offset,target.size.toLong()).toInt()
        var done=0
        while(done<total){
            val at=offset+done
            val data=block(at/BLOCK)
            val inside=(at%BLOCK).toInt()
            val n=minOf(data.size-inside,total-done)
            data.copyInto(target,done,inside,inside+n)
            done+=n
        }
        return total
    }
    /** Safe while another thread is blocked in read: cancelling the client aborts its socket. */
    override fun close(){closed=true;http.cancel();if(Thread.holdsLock(this))response?.close()}
}

/**
 * Rebuilds a single-file VOD playlist from its byte ranges and durations only. No tag, key or link of
 * the source is copied: every entry refers to the local stream.
 */
internal fun localPlaylist(raw:String,size:Long,file:String):String?{
    val header=Regex("#EXT-X-MAP:.*BYTERANGE=\"([0-9]+)@([0-9]+)\".*")
    val lines=raw.lineSequence().map{it.trim()}.toList()
    fun range(length:String,from:String):Pair<Long,Long>?{
        val n=length.toLongOrNull() ?: return null;val at=from.toLongOrNull() ?: return null
        return (n to at).takeIf{n in 1..size && at in 0..size-n}
    }
    val map=lines.firstNotNullOfOrNull{header.matchEntire(it)}?.let{range(it.groupValues[1],it.groupValues[2])} ?: return null
    if(lines.any{it.startsWith("#EXT-X-KEY")} || "#EXT-X-ENDLIST" !in lines)return null
    var seconds:Double?=null
    val segments=mutableListOf<Triple<Double,Long,Long>>()
    for(line in lines){
        if(line.startsWith("#EXTINF:"))seconds=line.removePrefix("#EXTINF:").substringBefore(',').toDoubleOrNull()?.takeIf{it>0 && it<=60} ?: return null
        else if(line.startsWith("#EXT-X-BYTERANGE:")){
            val part=line.removePrefix("#EXT-X-BYTERANGE:").split("@")
            val r=if(part.size==2)range(part[0],part[1]) else null
            segments+=Triple(seconds ?: return null,(r ?: return null).first,r.second)
            seconds=null
        }
    }
    if(segments.size !in 1..2000)return null
    return buildString{
        append("#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-TARGETDURATION:").append(kotlin.math.ceil(segments.maxOf{it.first}).toInt())
        append("\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-MAP:URI=\"$file\",BYTERANGE=\"${map.first}@${map.second}\"\n")
        for((duration,length,at) in segments)append("#EXTINF:").append(String.format(java.util.Locale.ROOT,"%.6f",duration)).append(",\n#EXT-X-BYTERANGE:$length@$at\n$file\n")
        append("#EXT-X-ENDLIST\n")
    }
}

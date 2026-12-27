package nl.streamcore.metadata.tmdb

import android.content.Context
import android.content.res.AssetFileDescriptor
import nl.streamcore.ipc.ListsWire
import okhttp3.HttpUrl
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Switches the bundled demo on. It works without an account; with an own token the demo titles come from here and
 * everything else from the service, as always. [TOKEN] stands for "no account" and never leaves the device.
 */
internal object DemoMode{
    const val TOKEN="streamcore-demo"
    const val SOURCE="demo"
    @Volatile private var app:Context?=null
    @Volatile var on=false
        private set
    private val loaded by lazy{DemoMetadata(checkNotNull(app).assets.open("metadata.json").use{it.readBytes().toString(Charsets.UTF_8)})}
    val data:DemoMetadata? get()=if(on)loaded else null
    private fun prefs(context:Context)=context.applicationContext.getSharedPreferences("demo",Context.MODE_PRIVATE)
    fun attach(context:Context){app=context.applicationContext;on=prefs(context).getBoolean("on",false)}
    fun set(context:Context,value:Boolean){attach(context);prefs(context).edit().putBoolean("on",value).apply();on=value}
    /** What a request may use: the own token when it is ready for use, otherwise the demo alone. */
    fun access(own:String?):String?=own ?: TOKEN.takeIf{on}
    /** Null: not for the demo, ask the service. */
    fun answer(url:HttpUrl,token:String):ApiOutcome?{
        val only=token==TOKEN;val demo=data ?: return if(only)ApiOutcome.Rejected else null
        val json=runCatching{demo.answer(url,only)}.getOrElse{return ApiOutcome.Failed}
        return if(json!=null)ApiOutcome.Data(json) else if(only)ApiOutcome.Failed else null
    }
    fun isPicture(path:String)=path.startsWith(DemoMetadata.PICTURE)
    fun picture(path:String,landscape:Boolean):ByteArray?=if(!on)null else
        checkNotNull(app).assets.open(if(path.startsWith(DemoMetadata.PORTRAIT))"people/"+path.removePrefix(DemoMetadata.PORTRAIT) else (if(landscape)"backdrops/" else "posters/")+path.removePrefix(DemoMetadata.PICTURE)).use{it.readBytes()}
    fun trailer():MediaReader=AssetReader(checkNotNull(app).assets.openFd(checkNotNull(data).trailerFile))
    /** With the demo alone, only its own series can be opened. */
    fun series(token:String?,own:FilmSeries=FilmSeries.bundled):FilmSeries=data?.let{FilmSeries(it.filmSeries+if(token==TOKEN)emptyList() else own.all)} ?: own
    fun writers(token:String?)=data?.let{(it.writers+if(token==TOKEN)emptyList() else Writers.bundled).take(ListsWire.MAX_LISTS)} ?: Writers.bundled
}
/** Random access over something that a player in another process reads. */
internal interface MediaReader{
    val size:Long
    fun read(offset:Long,length:Int,target:ByteArray):Int
    fun close()
}
/** An uncompressed file inside the APK. Reads by position, so no state is shared between two readers. */
private class AssetReader(private val file:AssetFileDescriptor):MediaReader{
    private val channel=FileInputStream(file.fileDescriptor).channel
    override val size=file.length
    override fun read(offset:Long,length:Int,target:ByteArray):Int{
        if(offset<0 || offset>=size)return 0
        val buffer=ByteBuffer.wrap(target,0,minOf(length.toLong(),size-offset,target.size.toLong()).toInt())
        while(buffer.hasRemaining()){if(channel.read(buffer,file.startOffset+offset+buffer.position())<0)throw IOException("Demo trailer")}
        return buffer.position()
    }
    override fun close(){runCatching{channel.close()};runCatching{file.close()}}
}

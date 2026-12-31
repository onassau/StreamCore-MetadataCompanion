package nl.streamcore.metadata.tmdb

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/** Fixed HTTPS CDN, no bearer token or cookies, no redirects. Bounded static inline artwork. */
internal class ArtworkClient{
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(6,TimeUnit.SECONDS).readTimeout(8,TimeUnit.SECONDS).callTimeout(12,TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()
    fun cancel(){http.dispatcher.cancelAll()}
    fun fetch(path:String?,landscape:Boolean,large:Boolean=false,portrait:Boolean=false):ByteArray?{
        val safe=imagePath(path) ?: return null
        return runCatching{
            if(DemoMode.isPicture(safe))return DemoMode.picture(safe,landscape)?.let{bounded(it,landscape)}
            val url="https://image.tmdb.org/t/p/".toHttpUrl().newBuilder()
                .addPathSegment(if(portrait)(if(large)"h632" else "w185") else if(landscape)"w780" else if(large)"w500" else "w342").addPathSegment(safe.removePrefix("/")).build()
            http.newCall(Request.Builder().url(url).header("Accept","image/jpeg,image/png").build()).execute().use{r->
                if(!r.isSuccessful)return null
                val body=r.body ?: return null
                val bytes=readBounded(body,2L*1024*1024)
                bounded(bytes,landscape)
            }
        }.getOrNull()
    }
    private fun bounded(bytes:ByteArray,landscape:Boolean):ByteArray?{
        val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
        if(opt.outWidth !in 1..1600 || opt.outHeight !in 1..1600 ||
            opt.outMimeType !in setOf("image/jpeg","image/png"))return null
        val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: return null
        try{
            val w=if(landscape)768 else 512
            val h=if(landscape)512 else 768
            val factor=minOf(1.0,w.toDouble()/bitmap.width,h.toDouble()/bitmap.height)
            val scaled=if(factor==1.0)bitmap else Bitmap.createScaledBitmap(bitmap,
                (bitmap.width*factor).toInt().coerceAtLeast(1),(bitmap.height*factor).toInt().coerceAtLeast(1),true)
            try{
                for(quality in listOf(88,76,64,52,40)){
                    val out=ByteArrayOutputStream()
                    if(scaled.compress(Bitmap.CompressFormat.JPEG,quality,out) && out.size()<=96*1024)return out.toByteArray()
                }
                return null
            }finally{if(scaled!==bitmap)scaled.recycle()}
        }finally{bitmap.recycle()}
    }
}

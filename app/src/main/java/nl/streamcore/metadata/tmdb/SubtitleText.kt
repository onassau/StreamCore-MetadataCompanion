package nl.streamcore.metadata.tmdb

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream

/** Makes readable text of what a source sends, and finds the right file in a zip. */
internal object SubtitleText{
    const val MAX=2*1024*1024
    private const val MAX_FILES=300
    private const val MAX_TOTAL=24L*1024*1024
    private val timing=Regex("\\d{1,2}:\\d{2}[,.]\\d{1,3}\\s*-->\\s*(\\d{1,3}:)?\\d{1,2}:\\d{2}[,.]\\d{1,3}")
    /** Many older files are not UTF-8. Their alphabet follows from the language. */
    private fun charset(language:String)=when(language.substringBefore('-')){
        "pl","cs","sk","hu","sl","hr","ro","bs","sq"->"windows-1250";"ru","uk","bg","mk","be","sr"->"windows-1251";"el"->"windows-1253";"tr"->"windows-1254"
        "he"->"windows-1255";"ar","fa","ur"->"windows-1256";"et","lv","lt"->"windows-1257";"vi"->"windows-1258";"th"->"windows-874"
        "ja"->"Shift_JIS";"ko"->"EUC-KR";"zh"->if(language=="zh-TW")"Big5" else "GB18030";else->"windows-1252"
    }.let{runCatching{Charset.forName(it)}.getOrDefault(Charsets.ISO_8859_1)}
    private fun decode(bytes:ByteArray,language:String):String{
        fun at(i:Int)=bytes.getOrElse(i){0}.toInt() and 255
        if(at(0)==0xFF && at(1)==0xFE)return String(bytes,2,bytes.size-2,Charsets.UTF_16LE)
        if(at(0)==0xFE && at(1)==0xFF)return String(bytes,2,bytes.size-2,Charsets.UTF_16BE)
        return try{Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")}
        catch(_:CharacterCodingException){String(bytes,charset(language))}
    }
    /** SRT or WebVTT as text; anything else, such as an error page, is refused. */
    fun read(bytes:ByteArray,language:String):String{
        if(bytes.size !in 1..MAX)throw IOException("Subtitle size")
        return decode(bytes,language).also{if(!timing.containsMatchIn(it))throw IOException("Not a subtitle")}
    }
    fun isZip(bytes:ByteArray)=bytes.size>4 && bytes[0]=='P'.code.toByte() && bytes[1]=='K'.code.toByte() && bytes[2].toInt()==3 && bytes[3].toInt()==4
    private val numbered=listOf(Regex("(?i)(?<![a-z0-9])s(\\d{1,2})[ ._-]*e(\\d{1,3})(?!\\d)"),Regex("(?i)(?<![a-z0-9])(\\d{1,2})x(\\d{1,3})(?!\\d)"))
    /** The season and episode that a name states. */
    fun numbers(name:String):Pair<Int,Int>?=numbered.firstNotNullOfOrNull{it.find(name)}?.groupValues?.let{it[1].toInt() to it[2].toInt()}
    private val disc=Regex("(?i)(?<![a-z0-9])(cd|disc|part)[ ._-]?[1-9](?!\\d)")
    /** Null when it is not certain which file belongs to the title, for example a film in two halves. */
    fun unzip(bytes:ByteArray,season:Int?,episode:Int?):ByteArray?{
        val found=ArrayList<Pair<String,ByteArray>>();var total=0L;var files=0
        ZipInputStream(bytes.inputStream()).use{zip->
            while(true){
                val entry=zip.nextEntry ?: break
                if(++files>MAX_FILES)throw IOException("Too many files")
                val name=entry.name.substringAfterLast('/').substringAfterLast('\\')
                val wanted=!entry.isDirectory && !name.startsWith(".") && name.substringAfterLast('.',"").lowercase() in setOf("srt","vtt")
                val body=bounded(zip,if(wanted)MAX else null){total+=it;if(total>MAX_TOTAL)throw IOException("Zip size")}
                if(wanted && body!=null && body.isNotEmpty())found+=name to body
            }
        }
        if(episode!=null){
            found.firstOrNull{numbers(it.first)==((season ?: 0) to episode)}?.let{return it.second}
            return found.singleOrNull()?.takeIf{numbers(it.first)==null}?.second
        }
        if(found.size>1 && found.any{disc.containsMatchIn(it.first)})return null
        return found.maxByOrNull{it.second.size}?.second
    }
    /** Reads a file to its end; keeps nothing without a [limit] or beyond it. */
    private fun bounded(input:InputStream,limit:Int?,count:(Int)->Unit):ByteArray?{
        val out=ByteArrayOutputStream();val part=ByteArray(16*1024);var fits=limit!=null
        while(true){val n=input.read(part);if(n<0)break;count(n);if(fits && out.size()+n<=limit!!)out.write(part,0,n) else fits=false}
        return out.toByteArray().takeIf{fits}
    }
}

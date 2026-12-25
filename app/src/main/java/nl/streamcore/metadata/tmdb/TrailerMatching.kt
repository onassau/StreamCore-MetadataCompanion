package nl.streamcore.metadata.tmdb

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** One asset in a locally stored source index. Contains public catalog data only. */
internal data class TrailerEntry(val source:String,val asset:String,val name:String,val year:Int?=null,
    val published:Long?=null,val seconds:Int?=null,val language:String?=null)
internal data class TrailerQuery(val titles:List<String>,val kind:String,val year:Int?,val language:String){
    fun valid()=titles.isNotEmpty() && titles.all{it.isNotBlank() && it.length<=200} &&
        kind in setOf("MOVIE","SERIES") && (year==null || year in 1800..2199) && language.matches(Regex("[a-z]{2}(-[A-Z]{2})?"))
}
internal data class TrailerMatch(val entry:TrailerEntry,val type:String,val season:Int?,val year:Int?)

private val marks=Regex("\\p{M}+")
private val separators=Regex("[^\\p{L}\\p{N}]+")
internal fun titleTokens(value:String):List<String> =
    separators.split(marks.replace(Normalizer.normalize(value.replace("'","").replace("’",""),Normalizer.Form.NFKD),"")
        .lowercase(Locale.ROOT).replace("&"," and ")).filter{it.isNotBlank()}

// Descriptive words only. Anything else after a title means that it may be a different work.
private val noise=setOf("official","final","new","trailer","trailers","teaser","clip","clips","featurette","spot","tv","theatrical",
    "original","international","us","uk","hd","4k","uhd","hdr","1080p","2160p","720p","english","german","french","italian","spanish","dutch","japanese","korean","language","spots","subtitles","subtitled","subbed","red","green","band","imax",
    "first","look","sneak","peek","preview","promo","extended","movie","film","series","season","restored","remastered","version","prores","x264","x265","laserdisc","dvd","vhs","blu","ray","bluray","quality","in","cinemas","theaters")
private val numbered=setOf("trailer","teaser","spot","clip","season","featurette","promo")
private val year=Regex("(?:18|19|20)[0-9]{2}")

private fun descriptive(tokens:List<String>):Boolean=tokens.withIndex().all{(i,t)->
    t in noise || t.matches(year) || t.length<=2 && t.all(Char::isDigit) && tokens.getOrNull(i-1) in numbered
}
internal fun trailerType(tokens:List<String>)=when{
    "teaser" in tokens->"teaser"
    "trailer" in tokens || "trailers" in tokens->"trailer"
    "featurette" in tokens->"featurette"
    "spot" in tokens || "spots" in tokens->"spot"
    "clip" in tokens || "clips" in tokens->"clip"
    else->"trailer"
}
private fun publishedYear(millis:Long)=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply{timeInMillis=millis}.get(Calendar.YEAR)

private val spoken=mapOf("english" to "en","dutch" to "nl","german" to "de","french" to "fr","spanish" to "es","italian" to "it","japanese" to "ja","korean" to "ko")
/** ISO 639-2 codes and English names, as used by archives. */
internal fun trailerLanguage(value:String?):String?=value?.trim()?.lowercase(Locale.ROOT)?.let{v->
    mapOf("eng" to "en","dut" to "nl","nld" to "nl","ger" to "de","deu" to "de","fre" to "fr","fra" to "fr","spa" to "es","ita" to "it","jpn" to "ja","kor" to "ko")[v]
        ?: spoken[v] ?: v.takeIf{it.matches(Regex("[a-z]{2}"))}
}
// "TITLE (2024) - anything" and "TITLE [1957] - Trailer": text after a bracketed year is a description.
private val dated=Regex("^(.+?)\\s*[(\\[]\\s*((?:18|19|20)[0-9]{2})\\s*[)\\]](.*)$")
private val article=Regex("^(.+), (the|a|an|les|la|le|de|het|der|die|das)$",RegexOption.IGNORE_CASE)

/** Descriptive words around the complete title, or null when the text names something else. */
private fun around(tokens:List<String>,wanted:List<String>):List<String>?{
    if(wanted.isEmpty())return null
    return (0..tokens.size-wanted.size).firstNotNullOfOrNull{at->
        val before=tokens.subList(0,at);val after=tokens.subList(at+wanted.size,tokens.size)
        (before+after).takeIf{tokens.subList(at,at+wanted.size)==wanted && descriptive(before) && descriptive(after)}
    }
}
internal fun descriptiveAround(tokens:List<String>,wanted:List<String>)=around(tokens,wanted)!=null
/**
 * Strict identity: the complete title plus descriptive words only. A sequel, spin-off or remake is
 * rejected, and an entry without any usable year evidence is never matched automatically.
 */
internal fun matchTrailer(q:TrailerQuery,entry:TrailerEntry):TrailerMatch?{
    val wantedYear=q.year ?: return null
    val split=dated.matchEntire(entry.name.trim())
    val wanted=q.titles.map(::titleTokens)
    val named=split?.groupValues?.get(2)?.toInt()
    val extra:List<String>
    if(split!=null){
        val head=split.groupValues[1].trim()
        val trailing=titleTokens(split.groupValues[3])
        if("music" in trailing || "song" in trailing || "songs" in trailing || "reaction" in trailing)return null
        val forms=listOf(head,head.replace(article,"$2 $1"),
            // Numbered release names: "SERIES 2: SUBTITLE" for the film "Series: Subtitle".
            head.replace(Regex(" [0-9]{1,2}(?=:| - )"),"")).distinct().map(::titleTokens)
        // "FRANCHISE - FULL TITLE": distinctive titles from exactly the same year only.
        val part=if(named==wantedYear)Regex(": | - ").split(head,2).getOrNull(1)?.let(::titleTokens)?.takeIf{it.size>=2} else null
        extra=(wanted.firstNotNullOfOrNull{w->(forms+listOfNotNull(part)).firstNotNullOfOrNull{around(it,w)}} ?: return null)+trailing
    }else{
        val name=entry.name.replace(Regex("[ -]+(?:official |teaser )?trailer\\s*$",RegexOption.IGNORE_CASE),"").trim()
        extra=wanted.firstNotNullOfOrNull{w->
            around(titleTokens(entry.name),w) ?: around(titleTokens(name.replace(article,"$2 $1")),w)
        } ?: return null
    }
    val at=extra.indexOf("season")
    val season=if(at<0)null else extra.getOrNull(at+1)?.takeIf{it.length<=2}?.toIntOrNull()
    val serial=at>=0 || "series" in extra
    if(q.kind=="MOVIE" && serial)return null
    val year=named ?: extra.lastOrNull{it.matches(year)}?.toInt() ?: entry.year
    val released=entry.published?.let(::publishedYear)
    val compatible=when{
        q.kind=="SERIES" && serial->(year ?: released ?: return null)>=wantedYear-1
        year!=null->year in wantedYear-1..wantedYear+1
        // An upload date alone is only accepted around the release itself.
        released!=null->released in wantedYear-1..wantedYear
        else->false
    }
    if(!compatible)return null
    val language=extra.firstNotNullOfOrNull{spoken[it]}.takeIf{"subtitled" !in extra && "subtitles" !in extra && "subbed" !in extra}
    return TrailerMatch(if(language!=null)entry.copy(language=language) else entry,trailerType(extra),season,year)
}
internal fun findTrailers(q:TrailerQuery,entries:List<TrailerEntry>,limit:Int):List<TrailerMatch>{
    require(q.valid())
    val language=q.language.take(2)
    val types=listOf("trailer","teaser","featurette","clip","spot")
    val found=entries.mapNotNull{matchTrailer(q,it)}.distinctBy{it.entry.source to it.entry.asset}
    // A neighbouring year only covers release differences; it never competes with the exact year.
    val exact=found.filter{it.year==q.year}
    return (if(q.kind=="MOVIE" && exact.isNotEmpty())exact else found)
        .sortedWith(compareBy<TrailerMatch>({when(it.entry.language){language->0;"en",null->1;else->2}},{types.indexOf(it.type)})
            .thenByDescending{it.entry.published ?: 0L}).take(limit)
}

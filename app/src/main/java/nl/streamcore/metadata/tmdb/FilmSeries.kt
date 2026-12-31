package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.ListsWire

/**
 * Well-known film series with the order in which their story takes place. TMDB has no such order, so it is bundled:
 * see docs/technical/film-series.md for the origin and the rules. Films and pictures themselves always come from TMDB.
 */
internal class FilmSeries(val all:List<Series>,val version:Int=0){
    data class Film(val id:String,val year:Int,val label:String)
    /** [films] in story order. [collections] are the TMDB collections that together hold the series. */
    data class Series(val key:String,val title:String,val collections:List<String>,val note:String,val films:List<Film>){
        /** Changes exactly when the contents change, so StreamCore only reads that series again. */
        val revision by lazy{java.security.MessageDigest.getInstance("SHA-256").digest("$key|$title|$collections|$note|$films".toByteArray()).take(8).joinToString(""){"%02x".format(it)}}
    }
    private val keys=all.associateBy{it.key}
    private val members=HashMap<String,Series>().apply{all.forEach{s->s.films.forEach{putIfAbsent(it.id,s)}}}
    fun byKey(key:String)=keys[key]
    fun ofFilm(id:String)=members[id]
    companion object{
        val bundled by lazy{read(requireNotNull(FilmSeries::class.java.getResourceAsStream("/film-series.txt")).bufferedReader().use{it.readText()})}
        const val MAX_TEXT=256*1024
        private const val FORMAT=1
        fun read(text:String)=FilmSeries(parse(text),mark(text,"version") ?: 0)
        private fun mark(text:String,name:String)=text.lineSequence().takeWhile{it.isBlank() || it.startsWith("#")}
            .firstNotNullOfOrNull{Regex("# $name ([0-9]{1,8})").matchEntire(it.trim())?.groupValues?.get(1)?.toInt()}
        /** Every rule that the unit tests demand of the bundled list also holds for a fetched one; anything else is refused. */
        fun checked(text:String,base:FilmSeries):FilmSeries{
            require(text.length<=MAX_TEXT && mark(text,"format")==FORMAT)
            val list=read(text)
            require(list.version>0 && list.all.size in maxOf(1,base.all.size/2)..ListsWire.MAX_SERIES && list.all.distinctBy{it.key}.size==list.all.size)
            for(s in list.all){
                require(s.key.matches(Regex("[a-z0-9-]{1,40}")) && s.title.isNotBlank() && ListsWire.validText(s.title,160) && ListsWire.validText(s.note,300))
                require(s.collections.size<=20 && s.collections.all(number::matches) && s.films.size in 2..ListsWire.MAX_ITEMS && s.films.distinctBy{it.id}.size==s.films.size)
                require(s.films.all{number.matches(it.id) && it.year in 1880..2199 && ListsWire.validText(it.label,24)})
            }
            return list
        }
        private val number=Regex("[1-9][0-9]{0,9}")
        /** "= key | title | collections | note", then one film per line: "number year label | title". */
        fun parse(text:String):List<Series>{
            val result=mutableListOf<Series>()
            for(line in text.lineSequence()){
                if(line.isBlank() || line.startsWith("#"))continue
                if(line.startsWith("=")){
                    val p=line.drop(1).split('|').map{it.trim()};require(p.size==4)
                    result+=Series(p[0],p[1],p[2].split(',').filter{it.isNotBlank()},p[3],emptyList())
                }else{
                    val p=line.substringBefore('|').trim().split(' ',limit=3)
                    result[result.lastIndex]=result.last().let{it.copy(films=it.films+Film(p[0],p[1].toInt(),p.getOrElse(2){""}))}
                }
            }
            return result
        }
    }
}

package nl.streamcore.metadata.tmdb

/**
 * Well-known film series with the order in which their story takes place. TMDB has no such order, so it is bundled:
 * see docs/film-series.md for the origin and the rules. Films and pictures themselves always come from TMDB.
 */
internal class FilmSeries(val all:List<Series>){
    data class Film(val id:String,val year:Int,val label:String)
    /** [films] in story order. [collections] are the TMDB collections that together hold the series. */
    data class Series(val key:String,val title:String,val collections:List<String>,val note:String,val films:List<Film>)
    private val keys=all.associateBy{it.key}
    private val members=HashMap<String,Series>().apply{all.forEach{s->s.films.forEach{putIfAbsent(it.id,s)}}}
    fun byKey(key:String)=keys[key]
    fun ofFilm(id:String)=members[id]
    companion object{
        val bundled by lazy{FilmSeries(parse(requireNotNull(FilmSeries::class.java.getResourceAsStream("/film-series.txt")).bufferedReader().use{it.readText()}))}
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

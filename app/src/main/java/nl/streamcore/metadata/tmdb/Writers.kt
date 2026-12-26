package nl.streamcore.metadata.tmdb

/** The writers that are offered as a choice. Any other writer is found by name; the films always come from TMDB. */
internal object Writers{
    data class Writer(val id:String,val name:String)
    val bundled by lazy{parse(requireNotNull(Writers::class.java.getResourceAsStream("/writers.txt")).bufferedReader().use{it.readText()})}
    fun parse(text:String)=text.lineSequence().map{it.trim()}.filter{it.isNotEmpty() && !it.startsWith("#")}.map{line->
        val (id,name)=line.split('|').map{it.trim()};require(id.matches(Regex("[1-9][0-9]{0,9}")) && name.isNotEmpty());Writer(id,name)}.toList()
    /** The jobs that say that a film was made from someone's earlier work; writing the film itself is something else. */
    val jobs=setOf("Novel","Book","Short Story","Original Story","Theatre Play","Graphic Novel","Comic Book","Author","Characters")
}

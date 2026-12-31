package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.PeopleWire
import nl.streamcore.ipc.PersonTitle
import nl.streamcore.ipc.PersonWork
import org.json.JSONObject
import java.time.LocalDate

/** Everything one person played in or worked on, from one request. Someone who acted in a film and directed it has one film. */
internal class People(private val api:TmdbClient,private val today:()->LocalDate={LocalDate.now()}){
    fun work(id:String,language:String,token:String,notice:String):ListOutcome<PersonWork> =when(val r=api.read(3,listOf("person",id,"combined_credits"),mapOf("language" to language),token)){
        is ApiOutcome.Data->runCatching{ListOutcome.Data(map(r.json,notice))}.getOrElse{ListOutcome.Problem(ApiOutcome.Failed)}
        else->ListOutcome.Problem(r)
    }
    private class Entry(val row:JSONObject){val roles=LinkedHashSet<String>()}
    internal fun map(o:JSONObject,notice:String):PersonWork{
        val found=LinkedHashMap<Pair<String,String>,Entry>()
        for((key,role) in listOf("cast" to "character","crew" to "job"))for(row in o.array(key,5000)){
            val kind=when(row.optString("media_type")){"movie"->"MOVIE";"tv"->"SERIES";else->continue}
            val id=row.optLong("id",0L).takeIf{it>0} ?: continue
            if(row.optBoolean("adult") || key=="crew" && row.optString("job") in thanked)continue
            // Being a guest in a talk show or in the news is not a role, and would make the number of series meaningless.
            if(kind=="SERIES" && row.optJSONArray("genre_ids").let{g->(0 until (g?.length() ?: 0)).any{g!!.optInt(it) in guests}})continue
            found.getOrPut(kind to id.toString()){Entry(row)}.apply{text(row.optString(role),120)?.let(roles::add)}
        }
        val all=found.entries.sortedByDescending{it.value.row.optInt("vote_count")}.mapNotNull{(key,e)->
            val movie=key.first=="MOVIE";val title=text(e.row.optString(if(movie)"title" else "name"),200) ?: return@mapNotNull null
            val released=e.row.optString(if(movie)"release_date" else "first_air_date").takeIf{it.matches(day)}
            PersonTitle(key.second,key.first,title,text(e.row.optString(if(movie)"original_title" else "original_name"),200)?.takeIf{it!=title},
                released?.take(4)?.toInt(),released,imagePath(e.row.optString("poster_path")),e.roles.take(PeopleWire.MAX_ROLES)).takeIf{it.valid()}
        }
        // Text dates compare like dates.
        val now=today().toString();val more=all.drop(PeopleWire.MAX_TITLES).filter{it.released!=null && it.released<=now}
        return PersonWork(all.take(PeopleWire.MAX_TITLES),more.count{it.kind=="MOVIE"},more.count{it.kind=="SERIES"},notice)
    }
    private fun text(value:String,max:Int)=value.filterNot{it.isISOControl()}.trim().take(max).takeIf{it.isNotBlank() && it!="null"}
    companion object{
        private val guests=setOf(10767,10763)
        private val thanked=setOf("Thanks","In Memory Of")
        private val day=Regex("(18|19|20|21)\\d{2}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])")
        val reference=Regex("[1-9][0-9]{0,18}")
        /** What people look for first; a long list of crew is cut off after it. */
        private val jobs=listOf("Creator","Director","Screenplay","Writer","Story","Novel","Original Music Composer","Director of Photography","Producer","Executive Producer","Editor")
        fun rank(job:String)=jobs.indexOf(job).let{if(it<0)jobs.size else it}
    }
}

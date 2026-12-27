package nl.streamcore.metadata.tmdb

import org.json.JSONArray
import org.json.JSONObject

internal data class EnrichedMatch(val match:Match,val details:String,val extended:String,
    val posterPath:String?,val backdropPath:String?)

private fun JSONObject.str(key:String,max:Int)=optString(key,"").takeUnless{it=="null"}.orEmpty().trim().take(max)
internal fun JSONObject.array(key:String,max:Int):List<JSONObject>{
    val a=optJSONArray(key) ?: return emptyList()
    return (0 until minOf(a.length(),max)).mapNotNull{a.optJSONObject(it)}
}
private fun JSONObject.intOrNull(key:String,range:IntRange)=optInt(key,-1).takeIf{it in range}
internal fun imagePath(value:String?):String?=value?.takeIf{it.matches(Regex("/[A-Za-z0-9_-]{1,120}\\.(jpg|jpeg|png)"))}
internal fun mapDetails(selected:Match,j:JSONObject,language:String):EnrichedMatch{
    require(j.optLong("id").toString()==selected.id && !j.optBoolean("adult",false))
    val kind=selected.kind
    val movie=kind=="MOVIE"
    val title=j.str(if(movie)"title" else "name",200).ifBlank{selected.title}
    val year=j.str(if(movie)"release_date" else "first_air_date",10).take(4).toIntOrNull()?.takeIf{it in 1800..2199} ?: selected.year
    val votes=j.intOrNull("vote_count",0..Int.MAX_VALUE)
    val rating=j.optDouble("vote_average",Double.NaN).takeIf{votes!=null && votes>0 && it.isFinite() && it in 0.0..10.0}
    val match=selected.copy(title=title,year=year,overview=j.str("overview",2000).ifBlank{selected.overview},rating=rating,votes=votes)
    val region=language.substringAfter('-', "").takeIf{it.matches(Regex("[A-Z]{2}"))}
    val certification=if(region==null)null else if(movie){
        j.optJSONObject("release_dates")?.array("results",250)?.firstOrNull{it.str("iso_3166_1",2)==region}
            ?.array("release_dates",30)?.map{it.str("certification",24)}?.filter{it.isNotBlank()}?.distinct()?.singleOrNull()
    }else j.optJSONObject("content_ratings")?.array("results",250)?.firstOrNull{it.str("iso_3166_1",2)==region}?.str("rating",24)?.takeIf{it.isNotBlank()}
    val runtime=if(movie)j.intOrNull("runtime",1..1440) else j.optJSONArray("episode_run_time")?.let{a->
        (0 until minOf(a.length(),20)).map{a.optInt(it,-1)}.filter{it in 1..1440}.distinct().singleOrNull()
    }
    val details=JSONObject().put("genres",JSONArray(j.array("genres",20).map{it.str("name",60)}.filter{it.isNotBlank()}.distinct()))
        .put("runtime",runtime ?: JSONObject.NULL)
        .put("originalLanguage",j.str("original_language",3).takeIf{it.matches(Regex("[a-z]{2,3}"))} ?: JSONObject.NULL)
        .put("certification",certification ?: JSONObject.NULL).put("certificationRegion",if(certification!=null)region else JSONObject.NULL)
        .put("seasons",if(movie)JSONObject.NULL else j.intOrNull("number_of_seasons",0..999) ?: JSONObject.NULL)
    fun credits(rows:List<JSONObject>,role:(JSONObject)->String,limit:Int)=JSONArray(rows.take(limit).mapNotNull{o->
        val name=o.str("name",120).takeIf{it.isNotBlank()} ?: return@mapNotNull null
        JSONObject().put("name",name).put("role",role(o)).apply{
            // Opaque to the host: it can ask for the work and the portrait with them. An older host ignores both.
            o.optLong("id",0L).takeIf{it>0}?.let{put("person",it.toString())};imagePath(o.str("profile_path",130))?.let{put("photo",it)}
        }
    })
    val people=j.optJSONObject("credits")
    // Creators of a series stand apart from its crew. The first ones are kept, so what people look for comes first.
    val makers=(j.array("created_by",10).map{it.put("job","Creator")}+people?.array("crew",1000).orEmpty()).sortedBy{People.rank(it.optString("job"))}
    val related=j.optJSONObject("recommendations")?.array("results",20).orEmpty().mapNotNull{o->
        if(o.optBoolean("adult",false))return@mapNotNull null
        val name=o.str(if(movie)"title" else "name",200).takeIf{it.isNotBlank()} ?: return@mapNotNull null
        val y=o.str(if(movie)"release_date" else "first_air_date",10).take(4).toIntOrNull()?.takeIf{it in 1800..2199}
        JSONObject().put("title",name).put("kind",kind).put("year",y ?: JSONObject.NULL)
    }
    val trailers=j.optJSONObject("videos")?.array("results",40).orEmpty().filter{it.str("type",30)=="Trailer"}.take(10).mapNotNull{o->
        val name=o.str("name",120).takeIf{it.isNotBlank()} ?: return@mapNotNull null
        JSONObject().put("title",name).put("language",o.str("iso_639_1",3).takeIf{it.matches(Regex("[a-z]{2,3}"))} ?: JSONObject.NULL)
    }
    // Opaque namespace/value pairs are not rendered by the Core host.
    val identifiers=JSONArray()
    j.optJSONObject("external_ids")?.let{o->
        listOf("imdb_id","tvdb_id","wikidata_id",RatingSources.DEMO_NAMESPACE).forEach{k->
            o.str(k,128).takeIf{it.isNotBlank()}?.let{identifiers.put(JSONObject().put("namespace",k).put("value",it))}
        }
    }
    val extended=JSONObject().put("cast",credits(people?.array("cast",30).orEmpty(),{it.str("character",120)},30)).put("crew",credits(makers,{it.str("job",120)},20))
        .put("companies",JSONArray(j.array("production_companies",20).map{it.str("name",120)}.filter{it.isNotBlank()}))
        .put("related",JSONArray(related)).put("trailers",JSONArray(trailers)).put("identifiers",identifiers)
    return EnrichedMatch(match,details.toString(),extended.toString(),
        imagePath(j.str("poster_path",130)),imagePath(j.str("backdrop_path",130)))
}

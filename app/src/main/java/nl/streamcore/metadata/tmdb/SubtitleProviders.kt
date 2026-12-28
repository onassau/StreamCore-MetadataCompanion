package nl.streamcore.metadata.tmdb

import nl.streamcore.ipc.SubtitleQuery
import nl.streamcore.ipc.SubtitlesWire
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** What a source found; [key] is how the source itself names it and stays in this app. */
internal data class FoundSubtitle(val source:String,val key:String,val language:String,val release:String,val hearing:Boolean=false,val forced:Boolean=false,
    val machine:Boolean=false,val downloads:Int?=null,val season:Int?=null,val episode:Int?=null)
/** The source answered, but gives nothing for now. */
internal class SubtitleLimit(val seconds:Long=0):IOException("Limit")
/** The source refuses the key or the login that was filled in. */
internal class SubtitleAccount:IOException("Account")

/** One external service. Only the title that somebody opens is asked for, and only what is needed to find it. */
internal interface SubtitleProvider{
    val id:String
    /** Something still has to be filled in when false. */
    val ready:Boolean get()=true
    fun handles(q:SubtitleQuery)=true
    fun search(q:SubtitleQuery):List<FoundSubtitle>
    fun fetch(found:FoundSubtitle):ByteArray
    /** Asks the service whether it works; what it says about the account, if anything. */
    fun check():SubtitleQuota?
}
internal data class SubtitleQuota(val remaining:Int,val allowed:Int?)

private fun JSONObject.text(key:String,max:Int=200)=if(isNull(key))"" else optString(key,"").replace(Regex("\\p{Cntrl}+")," ").trim().take(max)
private fun JSONObject.flag(key:String)=when(val v=opt(key)){is Boolean->v;is Number->v.toInt()!=0;is String->v=="1" || v.equals("true",true);else->false}
private fun JSONObject.number(key:String)=when(val v=opt(key)){is Number->v.toInt();is String->v.toIntOrNull();else->null}
private fun JSONArray?.objects()=if(this==null)emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}
private fun same(a:String,b:String)=titleTokens(a).let{it.isNotEmpty() && it==titleTokens(b)}
/** The identifier of the metadata service, which most subtitle sources know too. */
private val SubtitleQuery.known get()=externalId.takeIf{namespace==ExternalLists.NAMESPACE && it.matches(Regex("[1-9][0-9]{0,18}"))}

/**
 * OpenSubtitles.com, with the key of the user's own free account. Searching is free; every fetched file counts for the
 * daily number. Without a login that number is lower. See https://opensubtitles.stoplight.io.
 */
internal class OpenSubtitles(private val http:SubtitleHttp,private val account:SubtitleAccounts,private val base:HttpUrl="https://api.opensubtitles.com/api/v1/".asUrl(),
    private val files:(String)->Boolean={it=="opensubtitles.com" || it.endsWith(".opensubtitles.com") || it=="opensubtitles.org" || it.endsWith(".opensubtitles.org")}):SubtitleProvider{
    override val id="opensubtitles"
    override val ready get()=account.has(SubtitleAccounts.OPEN_KEY)
    private fun url(path:String,host:String=base.host)=base.newBuilder().host(host).addPathSegments(path)
    /** A paid account works at another address of the same service. */
    private fun home()=account.read(SubtitleAccounts.OPEN_HOST)?.takeIf{it in HOSTS} ?: base.host
    private fun call(url:HttpUrl,post:JSONObject?=null,token:String?=null):SubtitleReply{
        val key=account.read(SubtitleAccounts.OPEN_KEY) ?: throw SubtitleAccount()
        val secrets=buildMap{put("Api-Key",key);token?.let{put("Authorization","Bearer $it")}}
        var reply=http.call(url,{it==url.host},secrets,post)
        // The service allows a few requests per second; one short wait is enough for a person.
        if(reply.code==429 && (reply.retryAfter ?: 1)<=2){Thread.sleep((reply.retryAfter ?: 1).coerceAtLeast(1)*1000L);reply=http.call(url,{it==url.host},secrets,post)}
        return reply
    }
    private fun checked(r:SubtitleReply):JSONObject=when{
        r.ok->r.json()
        r.code==401 || r.code==403->throw SubtitleAccount()
        r.code==429->throw SubtitleLimit((r.retryAfter ?: 60).toLong())
        else->throw IOException("HTTP "+r.code)
    }
    /** The service takes parameters in alphabetical order and small letters; anything else costs a redirect. */
    override fun search(q:SubtitleQuery):List<FoundSubtitle>{
        val series=q.kind=="EPISODE";val known=q.known
        val fields=sortedMapOf("languages" to q.languages.map(::code).sorted().joinToString(","),"type" to if(series)"episode" else "movie")
        if(known!=null)fields[if(series)"parent_tmdb_id" else "tmdb_id"]=known
        else{fields["query"]=q.titles.first().lowercase();if(!series)q.year?.let{fields["year"]=it.toString()}}
        if(series){fields["season_number"]=q.season.toString();fields["episode_number"]=q.episode.toString()}
        val answer=checked(call(url("subtitles").apply{fields.forEach{(k,v)->addQueryParameter(k,v)}}.build()))
        return answer.optJSONArray("data").objects().mapNotNull{it.optJSONObject("attributes")}.mapNotNull{a->
            // A film in two files does not fit a stream that is one file.
            val file=a.optJSONArray("files").objects().singleOrNull()?.optLong("file_id",0)?.takeIf{it>0} ?: return@mapNotNull null
            val about=a.optJSONObject("feature_details")
            if(known==null && !fits(q,about))return@mapNotNull null
            FoundSubtitle(id,file.toString(),tag(a.text("language",10)) ?: return@mapNotNull null,a.text("release"),a.flag("hearing_impaired"),a.flag("foreign_parts_only"),
                a.flag("ai_translated") || a.flag("machine_translated"),a.number("download_count")?.coerceAtLeast(0))
        }
    }
    private fun fits(q:SubtitleQuery,about:JSONObject?):Boolean{
        if(about==null)return false
        val names=if(q.kind=="EPISODE")listOf(about.text("parent_title")) else listOf(about.text("title"),about.text("movie_name").replace(Regex("^\\d{4} - "),""))
        val year=about.number("year")
        return q.titles.any{t->names.any{same(t,it)}} && (q.kind=="EPISODE" || q.year==null || year==null || kotlin.math.abs(q.year-year)<=1)
    }
    private fun login(fresh:Boolean):String?{
        val user=account.read(SubtitleAccounts.OPEN_USER) ?: return null;val password=account.read(SubtitleAccounts.OPEN_PASSWORD) ?: return null
        if(!fresh)account.token()?.let{return it}
        // Refused once is refused until something else is filled in: the service blocks who keeps trying.
        if(account.refused)throw SubtitleAccount()
        val r=call(url("login").build(),JSONObject().put("username",user).put("password",password))
        if(r.code==400 || r.code==401 || r.code==403){account.refused=true;throw SubtitleAccount()}
        val o=checked(r);val token=o.text("token",4000).takeIf(::tokenValid) ?: throw IOException("No token")
        account.keep(token,o.text("base_url",100).takeIf{it in HOSTS})
        return token
    }
    /** A login ends after a day; then one new one follows by itself. */
    private fun <T> signedIn(run:(String?)->SubtitleReply,read:(SubtitleReply)->T):T{
        val token=login(false);val first=run(token)
        return read(if(first.code==401 && token!=null)run(login(true)) else first)
    }
    override fun fetch(found:FoundSubtitle):ByteArray{
        val o=signedIn({token->call(url("download",if(token!=null)home() else base.host).build(),JSONObject().put("file_id",found.key.toLong()).put("sub_format","srt"),token)}){r->
            // Both numbers are used for "nothing left today".
            if(r.code==406 || r.code==407){account.quota(SubtitleQuota(0,null));throw SubtitleLimit()}
            checked(r)
        }
        o.number("remaining")?.let{account.quota(SubtitleQuota(it.coerceAtLeast(0),null))}
        val link=o.text("link",4000).takeIf{it.isNotEmpty()} ?: throw SubtitleLimit()
        return http.call(link.asUrl(),files).also{if(!it.ok)throw IOException("HTTP "+it.code)}.body
    }
    override fun check():SubtitleQuota?{
        if(!account.has(SubtitleAccounts.OPEN_USER)){checked(call(url("infos/formats").build()));return null}
        val o=signedIn({token->call(url("infos/user",home()).build(),token=token)},::checked).optJSONObject("data") ?: return null
        return SubtitleQuota(o.number("remaining_downloads") ?: return null,o.number("allowed_downloads")).also(account::quota)
    }
    companion object{
        val HOSTS=setOf("api.opensubtitles.com","vip-api.opensubtitles.com")
        fun code(tag:String)=when(tag){"pt"->"pt-pt";"zh"->"zh-cn";else->tag.lowercase()}
        fun tag(code:String):String?=when(val c=code.lowercase()){"pt-pt"->"pt";"pt-br"->"pt-BR";"zh-cn"->"zh";"zh-tw"->"zh-TW";else->c.takeIf{SubtitlesWire.language.matches(it)}}
    }
}

/** SubDL, with the user's own free key. One request per language, because the answer does not name the language. */
internal class SubDl(private val http:SubtitleHttp,private val account:SubtitleAccounts,private val base:HttpUrl="https://api.subdl.com/api/v1/subtitles".asUrl(),
    private val files:HttpUrl="https://dl.subdl.com/".asUrl()):SubtitleProvider{
    override val id="subdl"
    override val ready get()=account.has(SubtitleAccounts.SUBDL_KEY)
    private fun ask(fields:Map<String,String>):JSONObject{
        val key=account.read(SubtitleAccounts.SUBDL_KEY) ?: throw SubtitleAccount()
        val r=http.call(base.newBuilder().addQueryParameter("api_key",key).apply{fields.forEach{(k,v)->addQueryParameter(k,v)}}.build(),{it==base.host})
        if(r.code==401 || r.code==403)throw SubtitleAccount()
        if(r.code==429)throw SubtitleLimit((r.retryAfter ?: 3600).toLong())
        val o=runCatching{r.json()}.getOrNull() ?: throw IOException("HTTP "+r.code)
        if(o.flag("status"))return o
        val error=o.text("error").lowercase()
        when{
            "key" in error || "auth" in error->throw SubtitleAccount()
            "limit" in error || "quota" in error->throw SubtitleLimit(3600)
            // "Can't find" is an answer, not a failure.
            r.ok || r.code==404 || "find" in error || "found" in error->return JSONObject()
            else->throw IOException("HTTP "+r.code)
        }
    }
    override fun search(q:SubtitleQuery)=q.languages.flatMap{language->
        val series=q.kind=="EPISODE"
        val o=ask(buildMap{
            put("type",if(series)"tv" else "movie");put("languages",code(language));put("subs_per_page","30")
            if(q.known!=null)put("tmdb_id",q.known!!) else{put("film_name",q.titles.first());q.year?.takeIf{!series}?.let{put("year",it.toString())}}
            if(series){put("season_number",q.season.toString());put("episode_number",q.episode.toString())}
        })
        // The subtitles belong to the first title of the answer; without an identifier that has to be the same title.
        val title=o.optJSONArray("results").objects().firstOrNull()
        val right=title!=null && if(q.known!=null)title.number("tmdb_id").let{it==null || it.toString()==q.known} else q.titles.any{same(it,title.text("name"))} && (series || q.year==null || title.number("year").let{it==null || kotlin.math.abs(it-q.year)<=1})
        if(!right)emptyList() else o.optJSONArray("subtitles").objects().mapNotNull{s->
            val path=s.text("url").takeIf{it.matches(Regex("/subtitle/[A-Za-z0-9_-]{1,80}\\.zip"))} ?: return@mapNotNull null
            if(series && !covers(s,q.season!!,q.episode!!))return@mapNotNull null
            FoundSubtitle(id,path,language,s.text("release_name").ifEmpty{s.text("name").removePrefix("SUBDL.com::").removeSuffix(".zip")},s.flag("hi"),season=q.season,episode=q.episode)
        }
    }
    private fun covers(s:JSONObject,season:Int,episode:Int):Boolean{
        if((s.number("season") ?: season).let{it!=0 && it!=season})return false
        if(s.flag("full_season"))return true
        val from=s.number("episode_from")?.takeIf{it>0};val end=s.number("episode_end")?.takeIf{it>0}
        if(from!=null && end!=null)return episode in from..end
        return (s.number("episode") ?: 0).let{it==0 || it==episode}
    }
    override fun fetch(found:FoundSubtitle):ByteArray{
        val r=http.call(files.newBuilder().addPathSegments(found.key.removePrefix("/")).build(),{it==files.host},limit=12L*1024*1024)
        if(r.code==429)throw SubtitleLimit((r.retryAfter ?: 3600).toLong())
        if(!r.ok)throw IOException("HTTP "+r.code)
        return if(SubtitleText.isZip(r.body))SubtitleText.unzip(r.body,found.season,found.episode) ?: throw IOException("No fitting file") else r.body
    }
    override fun check():SubtitleQuota?{ask(mapOf("film_name" to "Big Buck Bunny","type" to "movie","languages" to "EN","subs_per_page" to "1"));return null}
    companion object{fun code(tag:String)=when(tag){"pt-BR"->"BR_PT";"zh-TW"->"ZH_BG";else->tag.substringBefore('-').uppercase()}}
}

/** Gestdown: the subtitles of Addic7ed for series, without an account. It knows titles by name. */
internal class Gestdown(private val http:SubtitleHttp,private val base:HttpUrl="https://api.gestdown.info/".asUrl()):SubtitleProvider{
    override val id="gestdown"
    override fun handles(q:SubtitleQuery)=q.kind=="EPISODE"
    private fun ask(url:HttpUrl):JSONObject?{
        val r=http.call(url,{it==base.host})
        return when{
            r.code==404 || r.code==400->null
            // 423: the source is being read again; a moment later it answers.
            r.code==429 || r.code==423->throw SubtitleLimit((r.retryAfter ?: 60).toLong())
            r.ok->r.json()
            else->throw IOException("HTTP "+r.code)
        }
    }
    private fun show(q:SubtitleQuery):String?{
        for(title in q.titles){
            val shows=ask(base.newBuilder().addPathSegments("shows/search").addPathSegment(title).build())?.optJSONArray("shows").objects()
            val found=shows.firstOrNull{q.known!=null && it.number("tmdbId")?.toString()==q.known} ?: shows.firstOrNull{s->
                val other=s.number("tmdbId")
                same(s.text("name").replace(Regex(" \\(\\d{4}\\)$"),""),title) && (q.known==null || other==null || other==0) && (q.year==null || Regex("\\((\\d{4})\\)$").find(s.text("name"))?.let{it.groupValues[1].toInt()==q.year} ?: true)
            }
            found?.text("id",64)?.takeIf{it.matches(Regex("[A-Za-z0-9-]{1,64}"))}?.let{return it}
        }
        return null
    }
    override fun search(q:SubtitleQuery):List<FoundSubtitle>{
        if(!handles(q))return emptyList()
        val show=show(q) ?: return emptyList()
        return q.languages.flatMap{language->
            // This source does not tell a country's own translation apart, so it never stands in for one.
            val iso=if('-' in language)null else runCatching{java.util.Locale.forLanguageTag(language).getISO3Language()}.getOrNull()?.takeIf{it.length==3}
            if(iso==null)return@flatMap emptyList()
            ask(base.newBuilder().addPathSegments("subtitles/get/$show/${q.season}/${q.episode}/$iso").build())?.optJSONArray("matchingSubtitles").objects().filter{!it.has("completed") || it.flag("completed")}.mapNotNull{s->
                val path=s.text("downloadUri").takeIf{it.matches(Regex("/subtitles/download/[A-Za-z0-9-]{1,80}"))} ?: return@mapNotNull null
                FoundSubtitle(id,path,language,s.text("version"),s.flag("hearingImpaired"),downloads=s.number("downloadCount")?.coerceAtLeast(0))
            }
        }
    }
    override fun fetch(found:FoundSubtitle):ByteArray{
        val r=http.call(base.newBuilder().addPathSegments(found.key.removePrefix("/")).build(),{it==base.host})
        if(r.code==429 || r.code==423)throw SubtitleLimit((r.retryAfter ?: 60).toLong())
        if(!r.ok)throw IOException("HTTP "+r.code)
        return r.body
    }
    override fun check():SubtitleQuota?{ask(base.newBuilder().addPathSegments("shows/search/doctor who").build()) ?: throw IOException("No answer");return null}
}

package nl.streamcore.metadata.tmdb

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.text.DateFormat
import java.util.Date

internal data class CompanionSnapshot(
    val step:Int, val token:Boolean, val logo:File?, val reviewed:Boolean,
    val metadataHost:String?, val metadataPaired:Boolean, val trailerHost:String?, val trailerPaired:Boolean,
    val sources:List<Pair<TrailerSources.Source,Boolean>>, val route:Triple<Boolean,String,Int>, val caller:String?, val pin:String?,
    val extrasOnly:Boolean, val lastCheck:Long, val traffic:ApiTrafficSnapshot, val theme:String,
    val series:SeriesListState, val version:String, val demo:Boolean=false, val together:Boolean=false,
    val imdb:ImdbState=ImdbState(), val subtitles:List<SubtitleSourceState> =emptyList()
){
    val subtitlesReady get()=metadataPaired && subtitles.any{it.enabled && it.key}
    val accountReady get()=token && logo!=null && reviewed
    val metadataConfigured get()=demo || accountReady
    val trailersReady get()=trailerPaired && (demo || sources.any{it.second})
    val metadataReady get()=metadataConfigured && metadataPaired
}
internal data class CompanionActions(
    val step:(Int)->Unit, val token:()->Unit, val removeToken:()->Unit, val checkToken:()->Unit,
    val importLogo:()->Unit, val removeLogo:()->Unit, val review:(Boolean)->Unit, val openOfficial:(String)->Unit,
    val enableSource:(String,Boolean)->Unit, val testSource:(String)->Unit, val route:(Boolean,String,Int)->Unit, val authorize:(Boolean)->Unit, val revoke:(Boolean)->Unit,
    val launchCore:()->Unit, val theme:(String)->Unit, val refresh:()->Unit, val close:()->Unit,
    val updateSeries:(Boolean)->Unit, val checkSeries:()->Unit, val demo:(Boolean)->Unit={}, val allSources:()->Unit={}, val language:(String)->Unit={},
    val imdb:(Boolean)->Unit={}, val fetchImdb:()->Unit={},
    val subtitle:(String,Boolean)->Unit={_,_->}, val subtitleAccount:(String)->Unit={}, val forgetSubtitle:(String)->Unit={}, val testSubtitle:(String)->Unit={}
)
private val darkColors=darkColorScheme(
    primary=Color(0xFFA6D8B5), onPrimary=Color(0xFF173B25), secondaryContainer=Color(0xFF304E39),
    primaryContainer=Color(0xFF254838), onPrimaryContainer=Color(0xFFC6F2D5),
    background=Color(0xFF101714), surface=Color(0xFF101714), surfaceVariant=Color(0xFF26362C), surfaceContainer=Color(0xFF1D2621),
    onSurface=Color(0xFFE7EEE9), onBackground=Color(0xFFE7EEE9), onSurfaceVariant=Color(0xFFB8C6BE)
)
private val lightColors=lightColorScheme(
    primary=Color(0xFF306743), onPrimary=Color.White, secondaryContainer=Color(0xFFD4EADB),
    primaryContainer=Color(0xFFD8EDE0), onPrimaryContainer=Color(0xFF153922),
    background=Color(0xFFF6FAF6), surface=Color(0xFFF6FAF6), surfaceVariant=Color(0xFFE9EFEA), surfaceContainer=Color(0xFFFFFFFF),
    onSurface=Color(0xFF17271D), onBackground=Color(0xFF17271D), onSurfaceVariant=Color(0xFF43564A)
)
private class Copy(private val nl:Boolean){
    val dutch get()=nl
    operator fun invoke(n:String,e:String)=if(nl)n else e
}

@Composable
internal fun CompanionExperience(s:CompanionSnapshot,nl:Boolean,busy:Boolean,status:String,a:CompanionActions){
    val t=Copy(nl)
    val dark=when(s.theme){"dark"->true;"light"->false;else->isSystemInDarkTheme()}
    BackHandler(enabled=s.caller==null && s.step in 1..4 && !busy){a.step(s.step-1)}
    MaterialTheme(colorScheme=if(dark)darkColors else lightColors){
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment=Alignment.CenterHorizontally
            ){
                Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer,CircleShape),
                        contentAlignment=Alignment.Center){
                        Image(painterResource(R.drawable.streamcore_brand),contentDescription=null,modifier=Modifier.size(42.dp))
                    }
                    Column(Modifier.weight(1f).padding(start=12.dp)){
                        Text("StreamCore",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        Text("Metadata Companion",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(t("Versie ","Version ")+s.version,Modifier.testTag("app-version"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick=a.close,enabled=!busy){Icon(Icons.Default.Close,t("Sluiten","Close"))}
                }
                if(s.caller==null && s.step<5){
                    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        repeat(5){i->Box(Modifier.weight(1f).height(4.dp).background(
                            if(i<=s.step)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,CircleShape))}
                    }
                }
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(status.isNotBlank())Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(12.dp),
                    modifier=Modifier.padding(horizontal=20.dp,vertical=6.dp).fillMaxWidth()){
                    Text(status,Modifier.padding(12.dp),style=MaterialTheme.typography.bodyMedium)
                }
                key(if(s.caller!=null)10 else s.step){
                    Column(Modifier.weight(1f).widthIn(max=620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement=Arrangement.spacedBy(12.dp)){
                        when{
                            s.caller!=null && s.together->Together(s,t,busy,a)
                            s.caller!=null->Setup(s,t,busy,a)
                            s.step<5->Wizard(s,t,busy,a)
                            else->Dashboard(s,t,busy,a)
                        }
                    }
                }
                if(s.caller!=null && s.together)Button(onClick={a.authorize(false)},enabled=!busy && s.pin!=null && s.metadataConfigured,
                    modifier=Modifier.widthIn(max=620.dp).fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp).heightIn(min=48.dp).testTag("together-allow")){
                    Text(t("Toestaan en terug","Authorize and return"))
                }
                if(s.caller==null && s.step<5){
                    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        if(s.step>0)OutlinedButton(onClick={a.step(s.step-1)},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){
                            Icon(Icons.Default.ArrowBack,null,Modifier.size(18.dp))
                        }
                        if(s.step in 1..3)TextButton(onClick={a.step(s.step+1)},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){
                            Text(t("Overslaan","Skip"))
                        }
                        Button(onClick={a.step(s.step+1)},enabled=!busy,modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("onboarding-next")){
                            Text(if(s.step==4)t("Naar dashboard","Go to dashboard") else t("Verder","Continue"))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Heading(title:String,subtitle:String){
    Text(title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold)
    Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun Panel(content:@Composable ColumnScope.()->Unit){
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),
        shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
@Composable private fun Action(label:String,enabled:Boolean,onClick:()->Unit){
    OutlinedButton(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(label)}
}
@Composable private fun Line(title:String,detail:String,ready:Boolean=false,icon:ImageVector=Icons.Default.Info){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(11.dp)),contentAlignment=Alignment.Center){
            Icon(if(ready)Icons.Default.CheckCircle else icon,null,tint=MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f)){
            Text(title,style=MaterialTheme.typography.titleSmall)
            Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun Readiness(s:CompanionSnapshot,t:Copy){
    Panel{
        Line(t("Metadata","Metadata"),if(s.metadataReady)t("Geconfigureerd en gekoppeld","Configured and paired") else t("Instellen of koppelen","Setup or pairing needed"),s.metadataReady)
        HorizontalDivider()
        Line("Artwork",if(s.metadataReady)t("Beschikbaar via metadata","Available through metadata") else t("Vereist metadata-configuratie","Requires metadata setup"),s.metadataReady)
        HorizontalDivider()
        Line(t("Trailers & extra's","Trailers & extras"),
            when{
                s.trailersReady->t("Gekoppeld en ingeschakeld","Paired and enabled")
                s.trailerPaired->t("Gekoppeld · kies een trailerbron","Paired · choose a trailer source")
                else->t("Optioneel · koppel vanuit StreamCore","Optional · pair from StreamCore")
            },s.trailersReady)
        HorizontalDivider()
        Line(t("Extra ondertitels","Extra subtitles"),when{
            s.subtitlesReady->s.subtitles.filter{it.enabled && it.key}.joinToString(" · "){it.label}
            s.subtitles.any{it.enabled && it.key}->t("Bron staat aan · koppel metadata met StreamCore","Source is on · pair metadata with StreamCore")
            s.subtitles.any{it.enabled}->t("Vul nog een sleutel in","A key still has to be filled in")
            else->t("Optioneel · kies een ondertitelbron","Optional · choose a subtitle source")
        },s.subtitlesReady)
    }
}
@Composable private fun Wizard(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    when(s.step){
        0->{
            Heading(t("Breng je catalogus tot leven","Bring your catalog to life"),
                t("Verrijk films en series in StreamCore. Jij kiest welke diensten je gebruikt.","Enrich films and series in StreamCore. Choose which services you use."))
            Panel{
                Line(t("Metadata","Metadata"),t("Ratings, acteurs, genres en verhaallijnen","Ratings, cast, genres and storylines"))
                HorizontalDivider()
                Line("Artwork",t("Posters en achtergronden","Posters and backdrops"))
                HorizontalDivider()
                Line(t("Trailers & extra's","Trailers & extras"),t("Optionele bronnen, elk standaard uit en zonder volgsoftware","Optional sources, each off by default and without tracking software"))
            }
            DemoPanel(s,t,busy,a)
            Panel{Text(t("Privé en lokaal","Private and local"),fontWeight=FontWeight.SemiBold)
                Text(t("Geen account bij StreamCore. Je eigen API-token blijft versleuteld op dit toestel.","No StreamCore account. Your API token stays encrypted on this device."))}
        }
        1->{
            if(s.demo)DemoPanel(s,t,busy,a)
            Heading(t("Verbind je TMDB-account","Connect your TMDB account"),
                t("Gebruik je eigen Read Access Token. Deze stap is optioneel voor trailers.","Use your own Read Access Token. This step is optional for trailers."))
            Panel{Credentials(s,t,busy,a)}
            Panel{Attribution(s,t,busy,a)}
            Panel{ImdbScores(s,t,busy,a)}
        }
        2->{
            Heading(t("Trailers en ondertitels","Trailers and subtitles"),
                t("Kies optionele bronnen. Trailers hebben een eigen toestemming; ondertitels horen bij metadata.","Choose optional sources. Trailers have a permission of their own; subtitles belong to metadata."))
            Sources(s,t,busy,a)
            Text(t("Extra ondertitels","Extra subtitles"),style=MaterialTheme.typography.titleMedium)
            Subtitles(s,t,busy,a)
        }
        3->{
            Heading(t("Koppelen met StreamCore","Pair with StreamCore"),
                t("Open StreamCore en kies Koppelen / instellen bij de metadata- of trailerinstellingen. Bevestig daarvandaan de app-identiteit.","Open StreamCore and choose pairing/setup in metadata or trailer settings. Confirm the app identity from that request."))
            Readiness(s,t)
            Action(t("Open StreamCore","Open StreamCore"),!busy,a.launchCore)
            Action(t("Status vernieuwen","Refresh status"),!busy,a.refresh)
        }
        4->{
            Heading(t("Klaar voor gebruik","Ready to use"),t("Dit is wat nu beschikbaar is. Je kunt alles later aanpassen.","Here is what is available now. You can change settings later."))
            Readiness(s,t)
            Action(t("Open StreamCore","Open StreamCore"),!busy,a.launchCore)
        }
    }
}
/** The bundled catalogue: the same screens and requests, answered from this app. */
@Composable private fun DemoPanel(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Panel{
        Row(Modifier.fillMaxWidth().toggleable(s.demo,enabled=!busy,role=Role.Switch,onValueChange=a.demo).testTag("demo-mode"),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(end=12.dp)){
                Text(t("Demo gebruiken","Use the demo"),style=MaterialTheme.typography.titleMedium)
                Text(t("Metadata, posters, filmreeksen en trailers bij de demo provider van StreamCore. Zonder token en zonder internet.",
                    "Metadata, posters, film series and trailers for the StreamCore demo provider. No token and no internet needed."),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(s.demo,null,enabled=!busy)
        }
        if(s.demo)Text(if(s.accountReady)t("Demotitels komen uit deze app, alle andere titels van TMDB.","Demo titles come from this app, all other titles from TMDB.")
            else t("Alleen de demotitels worden herkend. Voeg een token toe voor je eigen catalogus.","Only demo titles are recognized. Add a token for your own catalog."),style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun Credentials(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Line(t("API-token","API token"),if(s.token)t("Versleuteld opgeslagen","Encrypted on this device") else t("Niet ingesteld","Not configured"),s.token)
    Action(t("TMDB API-instellingen","TMDB API settings"),!busy){a.openOfficial("https://www.themoviedb.org/settings/api")}
    Action(if(s.token)t("Token vervangen","Replace token") else t("Token toevoegen","Add token"),!busy,a.token)
    Action(t("Verbinding testen","Test connection"),!busy && s.accountReady,a.checkToken)
    if(s.lastCheck>0 && s.token)Text(t("Laatste geslaagde test: ","Last successful test: ")+DateFormat.getDateTimeInstance().format(Date(s.lastCheck)),style=MaterialTheme.typography.bodySmall)
    if(s.token)ConfirmAction(t("Token verwijderen","Remove token"),t("Metadata-opvragen stopt totdat je een nieuw token configureert.","Metadata lookups stop until you configure a new token."),!busy,a.removeToken)
}
@Composable private fun Attribution(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Text(t("Logo & bronvermelding","Logo & attribution"),fontWeight=FontWeight.SemiBold)
    val image=remember(s.logo?.lastModified()){s.logo?.let{BitmapFactory.decodeFile(it.path)?.asImageBitmap()}}
    if(image!=null)Image(image,"TMDB official logo",modifier=Modifier.widthIn(max=140.dp).heightIn(max=76.dp))
    Text(TMDB_NOTICE,style=MaterialTheme.typography.bodySmall)
    Action(t("Officieel TMDB-logo","Official TMDB logo"),!busy){a.openOfficial("https://www.themoviedb.org/about/logos-attribution")}
    Action(t("API-documentatie en voorwaarden","API documentation and terms"),!busy){a.openOfficial("https://developer.themoviedb.org/docs/getting-started")}
    Action(if(s.logo==null)t("Goedgekeurd PNG-logo importeren","Import approved PNG logo") else t("Logo vervangen","Replace logo"),!busy,a.importLogo)
    Row(verticalAlignment=Alignment.CenterVertically){
        Checkbox(checked=s.reviewed && s.logo!=null,onCheckedChange=a.review,enabled=!busy && s.logo!=null)
        Text(t("Ik heb de voorwaarden, bronvermelding, lokale opslag en doorgifte aan Core beoordeeld en bevestigd dat deze zijn toegestaan.",
            "I reviewed the terms, attribution, local caching and transfer to Core and confirmed they are permitted."),style=MaterialTheme.typography.bodySmall)
    }
    Text(t("Schakel metadata niet in als bronvermelding in Core verplicht is of rechten onduidelijk zijn.",
        "Do not enable metadata if host-side attribution is required or rights are unclear."),style=MaterialTheme.typography.bodySmall)
    if(s.logo!=null)ConfirmAction(t("Logo en beoordeling verwijderen","Remove logo and review"),t("De metadata-configuratie wordt hiermee onvolledig.","This makes metadata setup incomplete."),!busy,a.removeLogo)
}
@Composable private fun Sources(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Text(t("Digital Digest en Internet Archive: zoeken gebeurt op dit toestel in een opgehaalde lijst; de bron ziet niet waarnaar je zoekt. Bij ophalen en afspelen ziet de bron wel je IP-adres en de gekozen trailer, tenzij je een proxy gebruikt. Beschikbaarheid en rechten verschillen per bron.",
        "Digital Digest and Internet Archive: searches run on this device in a downloaded list; the source cannot see what you look for. When fetching the list or playing, the source does see your IP address and the chosen trailer, unless you use a proxy. Coverage and rights vary per source."),style=MaterialTheme.typography.bodySmall)
    s.sources.filter{!it.first.external}.forEach{(source,enabled)->
        SourcePanel(source,enabled,when(source.id){
            "digital-digest"->t("PeerTube · recente releases","PeerTube · recent releases")
            "internet-archive"->t("Archiefcollecties · klassieke trailers","Archive collections · classic trailers")
            else->source.description
        },t("Bron testen en lijst ophalen","Test source and fetch list"),busy,a)
    }
    Text(t("Openen buiten StreamCore","Open outside StreamCore"),style=MaterialTheme.typography.titleMedium)
    Text(t("Deze trailers openen in de app van de dienst als je die hebt, en anders in je browser. Daar gelden de voorwaarden, advertenties en volgsystemen van die dienst. StreamCore en deze app volgen niets en maken zelf geen verbinding met de dienst. Staat dit uit, dan toont StreamCore deze trailers niet.",
        "These trailers open in the service's own app if you have it, and otherwise in your browser. The terms, advertisements and tracking of that service apply there. StreamCore and this app track nothing and never connect to the service themselves. When this is off, StreamCore does not show these trailers."),style=MaterialTheme.typography.bodySmall)
    s.sources.filter{it.first.external}.forEach{(source,enabled)->
        SourcePanel(source,enabled,t("Grootste aanbod. Vereist gekoppelde metadata: die noemt de trailers van een titel. Het linkformaat komt van Wikidata. De proxy hieronder geldt niet voor wat je buiten StreamCore opent.",
            "Largest choice. Requires paired metadata, which names the trailers of a title. The link format comes from Wikidata. The proxy below does not apply to what you open outside StreamCore."),
            t("Links testen","Test links"),busy,a)
    }
    Route(s,t,busy,a)
}
@Composable private fun SourcePanel(source:TrailerSources.Source,enabled:Boolean,detail:String,test:String,busy:Boolean,a:CompanionActions){
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(source.label,style=MaterialTheme.typography.titleMedium)
                Text(detail,style=MaterialTheme.typography.bodySmall)
            }
            Switch(checked=enabled,onCheckedChange={a.enableSource(source.id,it)},enabled=!busy,modifier=Modifier.testTag("source-"+source.id))
        }
        Action(test,!busy && enabled){a.testSource(source.id)}
    }
}
@Composable private fun Route(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    val (enabled,savedHost,savedPort)=s.route
    var host by rememberSaveable(savedHost){mutableStateOf(savedHost)}
    var port by rememberSaveable(savedPort){mutableStateOf(savedPort.toString())}
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(t("IP-adres verbergen","Hide IP address"),style=MaterialTheme.typography.titleMedium)
                Text(t("Trailerverkeer via een SOCKS-proxy, bijvoorbeeld Tor met Orbot. Zonder werkende proxy is er geen verbinding. Geldt niet voor metadata.",
                    "Trailer traffic through a SOCKS proxy, for example Tor with Orbot. No connection is made if the proxy fails. Does not apply to metadata."),style=MaterialTheme.typography.bodySmall)
            }
            Switch(checked=enabled,onCheckedChange={a.route(it,host.trim(),port.toIntOrNull() ?: 0)},enabled=!busy)
        }
        OutlinedTextField(host,{host=it.take(253)},label={Text(t("Proxyadres","Proxy address"))},singleLine=true,enabled=!busy && !enabled,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(port,{port=it.filter(Char::isDigit).take(5)},label={Text(t("Poort","Port"))},singleLine=true,enabled=!busy && !enabled,modifier=Modifier.fillMaxWidth())
    }
}
@Composable private fun ImdbScores(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Row(Modifier.fillMaxWidth().toggleable(s.imdb.enabled,enabled=!busy,role=Role.Switch,onValueChange=a.imdb).testTag("imdb-ratings"),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(end=12.dp)){
            Text(t("Cijfers van IMDb","Scores from IMDb"),style=MaterialTheme.typography.titleMedium)
            Text(t("Vaak meer stemmen dan TMDB. Voor eigen gebruik haalt dit toestel hooguit één keer per dag één bestand met alle cijfers op (ongeveer 8 MB, via mobiele data één keer per week). IMDb ziet je IP-adres, niet welke titels je hebt. Teksten en posters blijven van TMDB. In StreamCore kies je welke bron voorgaat.",
                "Often more votes than TMDB. For your own use, this device fetches one file with all scores at most once a day (about 8 MB, once a week over mobile data). IMDb sees your IP address, not which titles you have. Texts and posters still come from TMDB. StreamCore is where you choose which source goes first."),style=MaterialTheme.typography.bodySmall)
        }
        Switch(s.imdb.enabled,null,enabled=!busy)
    }
    if(s.imdb.enabled){
        Text(when{
            s.imdb.count>0->java.text.NumberFormat.getIntegerInstance().format(s.imdb.count)+t(" titels met een cijfer · "," titles with a score · ")+DateFormat.getDateTimeInstance().format(Date(s.imdb.fetchedAt))
            s.imdb.busy->t("Cijfers worden opgehaald…","Fetching scores…")
            s.imdb.failed->t("Nog niet opgehaald. Tot dan gelden de cijfers van TMDB.","Not fetched yet. Until then the scores of TMDB count.")
            else->t("Nog geen cijfers op dit toestel.","No scores on this device yet.")
        },style=MaterialTheme.typography.bodySmall)
        Action(t("Nu ophalen","Fetch now"),!busy,a.fetchImdb)
    }
    Text(ImdbRatings.NOTICE,style=MaterialTheme.typography.bodySmall)
}
private fun subtitleDetail(id:String,t:Copy)=when(id){
    "opensubtitles"->t("Films en series in bijna elke taal. Gratis account en eigen sleutel nodig. Volgens de dienst 5 ondertitels per dag met alleen een sleutel, en meer als je ook inlogt.","Films and series in almost every language. Needs a free account and your own key. According to the service 5 subtitles a day with only a key, and more when you also sign in.")
    "subdl"->t("Films en series, ook hele seizoenen. Gratis account en eigen sleutel nodig. Volgens de dienst tot 300 ondertitels per dag.","Films and series, including whole seasons. Needs a free account and your own key. According to the service up to 300 subtitles a day.")
    else->t("Alleen series, zonder account. Geeft de ondertitels van Addic7ed door.","Series only, without an account. Passes on the subtitles of Addic7ed.")
}
private fun subtitleAccountPage(id:String)=if(id=="opensubtitles")"https://www.opensubtitles.com/consumers" else "https://subdl.com/panel/api"
@Composable private fun Subtitles(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Text(t("Zoekt ondertitels bij de film of aflevering die je opent, in de talen die je in StreamCore kiest. Een bron ziet dan je IP-adres en om welke titel het gaat, niet je IPTV-account of de naam van je stream. Volgorde, talen en automatisch ophalen stel je in StreamCore in.",
        "Finds subtitles for the film or episode that you open, in the languages you choose in StreamCore. A source then sees your IP address and which title it is, not your IPTV account or the name of your stream. Order, languages and automatic fetching are set in StreamCore."),style=MaterialTheme.typography.bodySmall)
    s.subtitles.forEach{source->Panel{
        Row(Modifier.fillMaxWidth().toggleable(source.enabled,enabled=!busy,role=Role.Switch,onValueChange={a.subtitle(source.id,it)}).testTag("subtitles-"+source.id),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(end=12.dp)){
                Text(source.label,style=MaterialTheme.typography.titleMedium)
                Text(subtitleDetail(source.id,t),style=MaterialTheme.typography.bodySmall)
            }
            Switch(source.enabled,null,enabled=!busy)
        }
        if(source.enabled && source.id!="gestdown"){
            Text(when{
                !source.key->t("Nog geen sleutel ingevuld.","No key filled in yet.")
                source.login->t("Sleutel en login versleuteld op dit toestel.","Key and login encrypted on this device.")
                source.id=="opensubtitles"->t("Sleutel versleuteld op dit toestel, zonder login.","Key encrypted on this device, without a login.")
                else->t("Sleutel versleuteld op dit toestel.","Key encrypted on this device.")
            }+(source.quota?.let{q->" "+t("Vandaag nog ","Left today: ")+q.remaining+(q.allowed?.let{t(" van "," of ")+it}.orEmpty())+t(" te gaan.",".")}.orEmpty()),style=MaterialTheme.typography.bodyMedium)
            if(!source.key)Action(t("Gratis sleutel aanmaken","Create a free key"),!busy){a.openOfficial(subtitleAccountPage(source.id))}
            Action(if(source.key)t("Sleutel wijzigen","Change key") else t("Sleutel invullen","Fill in key"),!busy){a.subtitleAccount(source.id)}
        }
        if(source.enabled && source.key)Action(t("Bron testen","Test source"),!busy){a.testSubtitle(source.id)}
        if(source.key && source.id!="gestdown")ConfirmAction(t("Sleutel verwijderen","Remove key"),t("Deze bron werkt pas weer als je opnieuw een sleutel invult.","This source works again only after you fill in a key."),!busy){a.forgetSubtitle(source.id)}
    }}
}
@Composable private fun SeriesUpdates(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Row(verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(t("Tijdlijnen bijwerken via internet","Update timelines over the internet"),style=MaterialTheme.typography.titleMedium)
            Text(t("Haalt hooguit één keer per dag een openbare lijst op bij GitHub, zodat nieuwe films en tijdlijnen geen app-update kosten. Er wordt niets meegestuurd; GitHub ziet wel je IP-adres. Uit: de lijst van deze app-versie.",
                "Fetches a public list from GitHub at most once a day, so new films and timelines need no app update. Nothing is sent along, but GitHub does see your IP address. Off: the list of this app version."),style=MaterialTheme.typography.bodySmall)
        }
        Switch(checked=s.series.enabled,onCheckedChange=a.updateSeries,enabled=!busy,modifier=Modifier.testTag("series-updates"))
    }
    Text(t("Lijst ","List ")+s.series.version+" · "+s.series.count+t(" reeksen met een tijdlijn"," series with a timeline")+" · "+(if(s.series.newer)t("opgehaald","fetched") else t("ingebouwd","built in")))
    if(s.series.checkedAt>0)Text(t("Laatst gecontroleerd: ","Last checked: ")+DateFormat.getDateTimeInstance().format(Date(s.series.checkedAt)),style=MaterialTheme.typography.bodySmall)
    Action(t("Nu controleren","Check now"),!busy && s.series.enabled,a.checkSeries)
}
/** During the first start of StreamCore: both permissions and every choice on one page. */
@Composable private fun Together(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Heading(t("Koppelen met StreamCore","Pair with StreamCore"),
        t("Je geeft deze app toegang tot metadata, afbeeldingen, ondertitels en trailers. Intrekken kan altijd in deze add-on.","You give this app access to metadata, artwork, subtitles and trailers. You can always revoke it in this add-on."))
    Panel{
        Text(s.caller.orEmpty(),style=MaterialTheme.typography.titleMedium)
        Text("SHA-256 "+(s.pin?:t("Niet beschikbaar","Not available")),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if(s.demo || !s.accountReady)DemoPanel(s,t,busy,a)
    if(!s.metadataConfigured){Panel{Credentials(s,t,busy,a)};Panel{Attribution(s,t,busy,a)}}
    Panel{
        Text(t("Wat mag deze add-on ophalen?","What may this add-on fetch?"),style=MaterialTheme.typography.titleMedium)
        Text(t("Alles staat uit tot jij het aanzet. De bron ziet bij ophalen en afspelen je IP-adres.","Everything is off until you switch it on. A source sees your IP address when fetching and playing."),
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        s.sources.forEach{(source,enabled)->
            Choice(t("Trailers van ","Trailers from ")+source.label,when{
                source.external->t("Opent buiten StreamCore, met de voorwaarden, advertenties en volgsystemen van die dienst","Opens outside StreamCore, with the terms, advertisements and tracking of that service")
                source.id=="internet-archive"->t("Klassieke trailers","Classic trailers")
                else->t("Recente releases","Recent releases")
            },enabled,busy,"source-"+source.id){a.enableSource(source.id,it)}
        }
        Choice(t("Filmreeksen bijwerken","Update film series"),t("Haalt af en toe een nieuwe lijst met tijdlijnen op bij GitHub","Occasionally fetches a new list of timelines from GitHub"),s.series.enabled,busy,"series-updates",a.updateSeries)
        Choice(t("Cijfers van IMDb","Scores from IMDb"),t("Meer stemmen per titel. Haalt hooguit één keer per dag een bestand met alle cijfers op. ","More votes per title. Fetches one file with all scores, at most once a day. ")+ImdbRatings.NOTICE,s.imdb.enabled,busy,"imdb-ratings",a.imdb)
        s.subtitles.forEach{source->
            Choice(t("Ondertitels van ","Subtitles from ")+source.label,subtitleDetail(source.id,t),source.enabled,busy,"subtitles-"+source.id){a.subtitle(source.id,it)}
            if(source.enabled && !source.key)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                TextButton(onClick={a.openOfficial(subtitleAccountPage(source.id))},enabled=!busy){Text(t("Sleutel aanmaken","Create key"))}
                TextButton(onClick={a.subtitleAccount(source.id)},enabled=!busy){Text(t("Sleutel invullen","Fill in key"))}
            }
        }
        if(!s.series.enabled || !s.imdb.enabled || s.subtitles.any{it.id=="gestdown" && !it.enabled} || s.sources.any{!it.second})OutlinedButton(onClick=a.allSources,enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("together-all")){Text(t("Alles aanzetten","Switch everything on"))}
    }
}
@Composable private fun Choice(title:String,detail:String,on:Boolean,busy:Boolean,tag:String,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().toggleable(on,enabled=!busy,role=Role.Switch,onValueChange=change).testTag(tag),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(end=12.dp)){
            Text(title,style=MaterialTheme.typography.titleSmall)
            Text(detail,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on,null,enabled=!busy)
    }
}
@Composable private fun Setup(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Heading(if(s.extrasOnly)t("Trailer-toegang bevestigen","Authorize trailer access") else t("Metadata-toegang bevestigen","Authorize metadata access"),
        t("Controleer de identiteit van de app die verbinding vraagt.","Verify the identity of the requesting app."))
    Panel{
        Text(s.caller.orEmpty(),style=MaterialTheme.typography.titleMedium)
        Text("SHA-256",style=MaterialTheme.typography.labelMedium)
        Text(s.pin?:t("Niet beschikbaar","Not available"),style=MaterialTheme.typography.bodySmall)
        Text(if(s.extrasOnly)t("Afzonderlijke toestemming voor trailers en extra's.","Separate permission for trailers and extras.")
            else t("Sta metadata en artwork toe voor deze ondertekende app.","Allow metadata and artwork for this signed app."),style=MaterialTheme.typography.bodyMedium)
        Button(onClick={a.authorize(s.extrasOnly)},enabled=!busy && s.pin!=null && (s.extrasOnly || s.metadataConfigured),
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(t("Toestaan en terug","Authorize and return"))}
    }
    if(s.demo || !s.metadataConfigured || s.extrasOnly && !s.trailersReady)DemoPanel(s,t,busy,a)
    if(s.extrasOnly)Sources(s,t,busy,a)
    else if(!s.metadataConfigured){Panel{Credentials(s,t,busy,a)};Panel{Attribution(s,t,busy,a)}}
}
@Composable private fun Section(label:String,icon:ImageVector=Icons.Default.Settings,tag:String="",content:@Composable ColumnScope.()->Unit){
    var open by rememberSaveable{mutableStateOf(false)}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainer),
        modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){
        Row(Modifier.fillMaxWidth().heightIn(min=56.dp).testTag(tag).clickable(role=Role.Button){open=!open}.padding(horizontal=16.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Icon(icon,null,tint=MaterialTheme.colorScheme.primary)
            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
            Icon(if(open)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,null)
        }
        if(open)Column(Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    }
}
/** The project's own page; ways to donate stand there, so the app names no payment service. Same address in every app. */
private const val SUPPORT_PAGE="https://github.com/onassau/StreamCore/blob/develop/SUPPORT.md"
/** A personal note at the end of the overview. It never appears elsewhere, counts nothing and unlocks nothing. */
@Composable private fun SupportNote(t:Copy,busy:Boolean,a:CompanionActions){
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Image(painterResource(R.drawable.coffee_cup),null,Modifier.size(40.dp))
            Text(t("Met veel plezier gemaakt","Made with joy"),style=MaterialTheme.typography.titleMedium)
        }
        Text(t("Ik heb Metadata Companion met veel plezier ontwikkeld en hoop dat jij er net zoveel plezier van hebt. Geen reclame, geen abonnement, geen gedoe. Heeft het je avond een beetje leuker gemaakt? Dan mag je me trakteren op een koffie.","I had a lot of fun building Metadata Companion and hope you have just as much fun using it. No ads, no subscription, no nonsense. Did it make your evening a little better? Then you are welcome to buy me a coffee."),style=MaterialTheme.typography.bodyMedium)
        Text("— oNassau",style=MaterialTheme.typography.bodyMedium,fontStyle=FontStyle.Italic)
        Button(onClick={a.openOfficial(SUPPORT_PAGE)},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("support-open")){Icon(Icons.Default.Favorite,null,Modifier.size(18.dp));Spacer(Modifier.width(8.dp));Text(t("Trakteer op een koffie","Buy me a coffee"))}
        Text(t("Opent de steunpagina in je browser. Helemaal vrijwillig: de app blijft compleet, ook zonder.","Opens the support page in your browser. Entirely voluntary: the app stays complete without it."),style=MaterialTheme.typography.bodySmall)
    }
}
@Composable private fun Dashboard(s:CompanionSnapshot,t:Copy,busy:Boolean,a:CompanionActions){
    Heading(t("Overzicht","Overview"),t("Beheer je verbindingen en mogelijkheden.","Manage your connections and capabilities."))
    ElevatedCard(colors=CardDefaults.elevatedCardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(when{
                s.metadataReady->t("Metadata gekoppeld","Metadata paired")
                s.metadataPaired || s.metadataConfigured || s.trailerPaired->t("Gedeeltelijk ingesteld","Partially configured")
                else->t("Niet gekoppeld","Not paired")
            },style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onPrimaryContainer)
            Text(if(s.trailersReady)t("Trailers ingeschakeld","Trailers enabled") else t("Trailers niet ingesteld","Trailers not set up"),color=MaterialTheme.colorScheme.onPrimaryContainer)
            Button(onClick=a.launchCore,enabled=!busy){Text(t("Open StreamCore","Open StreamCore"))}
        }
    }
    Readiness(s,t)
    DemoPanel(s,t,busy,a)
    Section(t("Verbindingen & API-token","Connections & API token")){Credentials(s,t,busy,a)}
    Section(t("Beoordelingen","Ratings"),Icons.Default.Star,tag="section-ratings"){ImdbScores(s,t,busy,a)}
    Section(t("Trailerbronnen","Trailer sources"),Icons.Default.PlayArrow){Sources(s,t,busy,a)}
    Section(t("Ondertitelbronnen","Subtitle sources"),Icons.Default.Info,tag="section-subtitles"){Subtitles(s,t,busy,a)}
    Section(t("Filmreeksen","Film series"),tag="section-series"){SeriesUpdates(s,t,busy,a)}
    Section(t("Voorkeuren","Preferences")){
        Text(t("Taal van de app","App language"),fontWeight=FontWeight.SemiBold)
        listOf("nl" to "🇳🇱 Nederlands","en" to "🇬🇧 English").forEach{(id,label)->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=!busy,role=Role.RadioButton){a.language(id)}.testTag("language-"+id),verticalAlignment=Alignment.CenterVertically){
                RadioButton(selected=t.dutch==(id=="nl"),onClick=null,enabled=!busy,modifier=Modifier.padding(horizontal=12.dp));Text(label)
            }
        }
        Text(t("Weergave","Appearance"),fontWeight=FontWeight.SemiBold)
        listOf("system" to t("Systeem","System"),"light" to t("Licht","Light"),"dark" to t("Donker","Dark")).forEach{(id,label)->
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=!busy,role=Role.RadioButton){a.theme(id)},verticalAlignment=Alignment.CenterVertically){
                RadioButton(selected=s.theme==id,onClick=null,enabled=!busy,modifier=Modifier.padding(horizontal=12.dp));Text(label)
            }
        }
        Text(t("Taal van de metadata, bronvolgorde, kwaliteit en achtergrondzoeken beheer je in StreamCore.","Manage metadata language, source order, quality and background discovery in StreamCore."),style=MaterialTheme.typography.bodySmall)
        Action(t("Onboarding opnieuw bekijken","Review onboarding"),!busy){a.step(0)}
    }
    Section(t("Activiteit & diagnostiek","Activity & diagnostics"),Icons.Default.Info){
        Text(t("Gemeten API-aanroepen dit proces: ","Observed API attempts this process: ")+s.traffic.attempts)
        Text(t("Resterend (indien gemeld): ","Remaining (when reported): ")+(s.traffic.remaining?.toString()?:"—"))
        Text(t("Laatste HTTP-status: ","Last HTTP status: ")+(s.traffic.lastStatus?.toString()?:"—"))
        Text(t("Wachttijd: ","Cooldown: ")+s.traffic.cooldown+" s")
        Text(t("Core beheert de metadatacache.","Core manages the metadata cache."),style=MaterialTheme.typography.bodySmall)
        Action(t("Vernieuwen","Refresh"),!busy,a.refresh)
    }
    Section(t("Gekoppelde apps","Paired applications")){
        Line("Metadata / Artwork",s.metadataHost?:t("Niet gekoppeld","Not paired"),s.metadataPaired)
        if(s.metadataHost!=null)ConfirmAction(t("Metadata-toegang intrekken","Revoke metadata access"),t("De app moet opnieuw koppelen.","The app must pair again."),!busy){a.revoke(false)}
        Line(t("Trailers & extra's","Trailers & extras"),s.trailerHost?:t("Niet gekoppeld","Not paired"),s.trailerPaired)
        if(s.trailerHost!=null)ConfirmAction(t("Trailer-toegang intrekken","Revoke trailer access"),t("De app moet opnieuw koppelen.","The app must pair again."),!busy){a.revoke(true)}
        Action(t("Open StreamCore om te koppelen","Open StreamCore to pair"),!busy,a.launchCore)
    }
    Section(t("Over & bronvermelding","About & attribution"),Icons.Default.Info){
        Text("Metadata Companion · "+s.version,style=MaterialTheme.typography.labelMedium)
        Attribution(s,t,busy,a)
    }
    SupportNote(t,busy,a)
}
@Composable private fun ConfirmAction(label:String,detail:String,enabled:Boolean,confirm:()->Unit){
    var show by remember{mutableStateOf(false)}
    TextButton(onClick={show=true},enabled=enabled,modifier=Modifier.heightIn(min=48.dp)){Text(label,color=MaterialTheme.colorScheme.error)}
    if(show)AlertDialog(onDismissRequest={show=false},title={Text(label)},text={Text(detail)},
        confirmButton={TextButton(onClick={show=false;confirm()}){Text(label)}},
        dismissButton={TextButton(onClick={show=false}){Icon(Icons.Default.Close,contentDescription=null)}})
}

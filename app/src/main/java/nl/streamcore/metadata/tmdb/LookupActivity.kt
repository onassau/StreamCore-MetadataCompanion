package nl.streamcore.metadata.tmdb

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.io.File
import nl.streamcore.ipc.MetadataWire
import nl.streamcore.ipc.SigningIdentity
import java.util.concurrent.Executors

/** Private owner-acceptance companion. Every network operation requires explicit user interaction. */
class LookupActivity:ComponentActivity(){
    private companion object{
        const val EXTRA_LANGUAGE="nl.streamcore.extra.APP_LANGUAGE"
        const val EXTRA_ONBOARDING="nl.streamcore.extra.ONBOARDING"
        const val EXTRA_DEMO="nl.streamcore.extra.DEMO_CATALOG"
        val LANGUAGES=setOf("nl","en")
    }
    private lateinit var column:LinearLayout
    private lateinit var status:TextView
    private lateinit var credentials:CredentialStore
    private val api=TmdbClient()
    private val artwork=ArtworkClient()
    private val trailers by lazy{TrailerEngine(applicationContext)}
    private val executor=Executors.newSingleThreadExecutor()
    private var busy by mutableStateOf(false)
    private var destroyed=false
    private var query:Lookup?=null
    private var nonce=""
    private var selected:EnrichedMatch?=null
    private var poster:ByteArray?=null
    private var backdrop:ByteArray?=null
    private val policy by lazy{getSharedPreferences("acceptance_policy",MODE_PRIVATE)}
    private val logo by lazy{File(filesDir,"approved_logo.png")}
    private val importCode=42
    private val experience by lazy{getSharedPreferences("companion_experience",MODE_PRIVATE)}
    private var revision by mutableStateOf(0)
    private var modernShown=false
    private var modernStatus by mutableStateOf("")
    /** The choice made in StreamCore or here; without one the language of the device. */
    private val nl get()=(experience.getString("language",null) ?: resources.configuration.locales[0].language)=="nl"
    /** StreamCore sets up everything in one go: one page, both permissions, every choice still explicit. */
    private val together get()=intent.action==MetadataWire.SETUP && intent.getBooleanExtra(EXTRA_ONBOARDING,false) && !intent.getBooleanExtra("extrasOnly",false)
    private fun tr(n:String,e:String)=if(nl)n else e
    private fun message(value:String){
        if(query==null)modernStatus=value else if(::status.isInitialized)status.text=value
    }
    private fun refresh(){revision++}
    private fun renderModern(){
        if(modernShown){refresh();return}
        modernShown=true
        // Previously configured installs land on the dashboard without altering existing stores.
        if(!experience.contains("step")){
            val existing=credentials.read()!=null || logo.isFile || HostPairing(this).pairedName()!=null ||
                TrailerSources(this).pairedName()!=null || TrailerSources.registry.any{TrailerSources(this).enabled(it.id)}
            experience.edit().putInt("step",if(existing)5 else 0).apply()
        }
        setContent{
            val observedRevision=revision
            val snapshot=androidx.compose.runtime.remember(observedRevision){
                val hostPair=HostPairing(this)
                val trailers=TrailerSources(this)
                val caller=callingPackage.takeIf{intent.action==MetadataWire.SETUP}
                val pin=caller?.let{SigningIdentity.fingerprint(this,it)}
                fun valid(name:String?,check:(Int)->Boolean)=name?.let{SigningIdentity.uid(this,it)}?.let(check)==true
                CompanionSnapshot(
                    step=experience.getInt("step",0).coerceIn(0,5),
                    token=credentials.read()!=null, logo=logo.takeIf{it.isFile},
                    reviewed=policy.getBoolean("reviewed",false),
                    metadataHost=hostPair.pairedName(),metadataPaired=valid(hostPair.pairedName(),hostPair::authorized),
                    trailerHost=trailers.pairedName(),trailerPaired=valid(trailers.pairedName(),trailers::authorized),
                    sources=TrailerSources.registry.map{it to trailers.enabled(it.id)},
                    route=Triple(trailers.routed(),trailers.routeHost(),trailers.routePort()),
                    caller=caller, pin=pin, extrasOnly=intent.getBooleanExtra("extrasOnly",false),
                    lastCheck=experience.getLong("last_check",0L), traffic=api.snapshot(),
                    theme=experience.getString("theme","system") ?: "system",together=together,
                    series=SeriesList(this).state(),imdb=ImdbRatings(this).state(),version=packageManager.getPackageInfo(packageName,0).let{it.versionName+" · build "+it.longVersionCode},demo=DemoMode.on,subtitles=SubtitleSources(this).states())
            }
            CompanionExperience(snapshot,nl,busy,modernStatus,
                CompanionActions(
                    step={experience.edit().putInt("step",it.coerceIn(0,5)).apply();modernStatus="";refresh()},
                    token={editToken()},
                    removeToken={runCatching{credentials.clear()}.onSuccess{
                        experience.edit().remove("last_check").apply();refresh();message(tr("Token verwijderd.","Token removed."))
                    }.onFailure{message(tr("Verwijderen mislukt.","Deletion failed."))}},
                    checkToken={checkToken()},
                    importLogo={pickLogo()},
                    removeLogo={if(!logo.exists() || logo.delete()){policy.edit().clear().apply();refresh()}else message(tr("Logo verwijderen mislukt.","Logo removal failed."))},
                    review={if(logo.isFile){policy.edit().putBoolean("reviewed",it).apply();refresh()}},
                    openOfficial={openOfficial(it)},
                    testSource={testSource(it)},
                    route={enabled,host,port->
                        if(TrailerSources(this).setRoute(enabled,host,port)){TrailerEngine.retry();refresh();message("")}
                        else message(tr("Ongeldig proxyadres.","Invalid proxy address."))
                    },
                    enableSource={id,enabled->TrailerSources(this).setEnabled(id,enabled);refresh()},
                    authorize={extras->authorizeModern(extras,snapshot.caller,snapshot.pin)},
                    revoke={extras->
                        val ok=if(extras)TrailerSources(this).revoke() else HostPairing(this).clear()
                        if(ok){refresh();message(tr("Toegang ingetrokken.","Access revoked."))}else message(tr("Intrekken mislukt.","Revocation failed."))
                    },
                    demo={DemoMode.set(this,it);modernStatus="";refresh()},
                    launchCore={openCore()},
                    theme={experience.edit().putString("theme",it).apply();refresh()},
                    refresh={refresh()},
                    close={finish()},
                    updateSeries={SeriesList(this).enabled=it;refresh()},
                    checkSeries={checkSeries()},
                    imdb={on->ImdbRatings(this).enabled=on;refresh();if(on)fetchImdb() else message(tr("IMDb-cijfers verwijderd van dit toestel.","IMDb scores removed from this device."))},
                    fetchImdb={fetchImdb()},
                    subtitle={id,on->SubtitleSources(this).setEnabled(id,on);refresh();if(on && SubtitleSources(this).states().none{it.id==id && it.key})editSubtitleAccount(id)},
                    subtitleAccount={editSubtitleAccount(it)},
                    forgetSubtitle={id->runCatching{SubtitleSources(this).accounts.let{if(id=="subdl")it.forgetSubdl() else it.forgetOpen()}}.onSuccess{refresh();message(tr("Sleutel verwijderd.","Key removed."))}.onFailure{message(tr("Verwijderen mislukt.","Deletion failed."))}},
                    testSubtitle={testSubtitle(it)},
                    allSources={SubtitleSources(this).setEnabled("gestdown",true);TrailerSources.registry.forEach{TrailerSources(this).setEnabled(it.id,true)};SeriesList(this).enabled=true;val more=!ImdbRatings(this).enabled;ImdbRatings(this).enabled=true;refresh();if(more)fetchImdb()},
                    language={experience.edit().putString("language",it).apply();modernStatus="";refresh()}
                ))
        }
    }
    private fun pickLogo(){
        try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
            addCategory(Intent.CATEGORY_OPENABLE);type="image/png"
        },importCode)}catch(_:Exception){message(tr("Geen bestandskiezer beschikbaar.","No file picker available."))}
    }
    private fun checkToken(){
        val token=credentials.read() ?: return
        if(!configured()){message(tr("Rond eerst de logobeoordeling af.","Complete logo and terms review first."));return}
        work(tr("Verbinding testen…","Testing connection…"),{api.checkConnection(token)}){result->
            val ok=result is ApiOutcome.Data && result.json.optBoolean("success",false)
            if(ok)experience.edit().putLong("last_check",System.currentTimeMillis()).apply()
            else experience.edit().remove("last_check").apply()
            refresh()
            message(when{
                ok->tr("Verbinding geslaagd.","Connection verified.")
                result is ApiOutcome.Rejected->tr("Token of toegang geweigerd.","Token or access rejected.")
                result is ApiOutcome.Backoff->tr("Limiet bereikt. Probeer over ","Rate limited. Retry in ")+result.seconds+" s."
                else->tr("Verbinding mislukt. Controleer internet en probeer opnieuw.","Connection failed. Check internet and retry.")
            })
        }
    }
    private fun checkSeries(){
        work(tr("Lijst controleren…","Checking list…"),{SeriesList(applicationContext).refresh(true)}){result->
            refresh()
            message(when(result){
                SeriesListResult.UPDATED->tr("Nieuwe lijst opgehaald. StreamCore neemt hem binnen een dag over.","New list fetched. StreamCore takes it over within a day.")
                SeriesListResult.CURRENT->tr("De lijst is actueel.","The list is up to date.")
                SeriesListResult.FAILED->tr("Geen nieuwe lijst kunnen ophalen. De huidige lijst blijft werken.","Could not fetch a new list. The current list keeps working.")
            })
        }
    }
    private fun fetchImdb(){
        work(tr("IMDb-cijfers ophalen…","Fetching IMDb scores…"),{ImdbRatings(applicationContext).refresh()}){ok->
            refresh()
            message(if(ok)tr("IMDb-cijfers opgehaald. StreamCore neemt ze vanzelf over.","IMDb scores fetched. StreamCore takes them over by itself.")
                else tr("IMDb-cijfers nu niet op te halen. Het wordt later vanzelf opnieuw geprobeerd; tot dan gelden de cijfers van TMDB.","Could not fetch IMDb scores now. It is tried again later by itself; until then the scores of TMDB count."))
        }
    }
    private fun testSource(id:String){
        TrailerSources.links.firstOrNull{it.id==id}?.let{source->
            work(tr("Linkformaat ophalen…","Fetching link format…"),{runCatching{trailers.checkLinks(source)}.isSuccess}){ok->
                refresh()
                message(if(ok)tr("Links werken. Trailers van deze dienst openen buiten StreamCore.","Links work. Trailers of this service open outside StreamCore.")
                    else tr("Linkformaat niet opgehaald. Controleer internet of de proxy.","Link format not fetched. Check internet or the proxy."))
            }
            return
        }
        val provider=TrailerSources.providers.first{it.id==id}
        work(tr("Trailerlijst ophalen…","Fetching trailer list…"),{runCatching{trailers.index(provider,true).size}.getOrNull()}){count->
            refresh()
            message(if(count!=null)tr("Bron werkt: ","Source works: ")+count+tr(" trailers in de lokale lijst."," trailers in the local list.")
                else tr("Bron niet bereikbaar. Controleer internet of de proxy.","Source unavailable. Check internet or the proxy."))
        }
    }
    private fun authorizeModern(extras:Boolean,displayedCaller:String?,displayedPin:String?){
        if(intent.action!=MetadataWire.SETUP || extras!=intent.getBooleanExtra("extrasOnly",false))return
        val caller=callingPackage ?: return
        val pin=SigningIdentity.fingerprint(this,caller) ?: return
        if(caller!=displayedCaller || pin!=displayedPin){refresh();message(tr("Identiteit gewijzigd. Controleer opnieuw.","Identity changed. Verify again."));return}
        if(!extras && !allowed()){message(tr("Configureer eerst token, logo en voorwaarden.","Configure token, logo and terms first."));return}
        val ok=when{
            extras->TrailerSources(this).authorize(caller,pin)
            together->HostPairing(this).pair(caller,pin) && TrailerSources(this).authorize(caller,pin)
            else->HostPairing(this).pair(caller,pin)
        }
        // Whoever came through here has seen the choices; the own introduction would only repeat them.
        if(ok && together)experience.edit().putInt("step",5).apply()
        if(ok){setResult(RESULT_OK);finish()}else message(tr("Identiteit kon niet worden bevestigd.","Host identity could not be verified."))
    }
    private fun openCore(){
        // A test build belongs to StreamCore Test first, the release to StreamCore.
        val hosts=listOf("nl.streamcore","nl.streamcore.uat").let{if(packageName.endsWith(".uat"))it.reversed() else it}
        val launch=hosts.firstNotNullOfOrNull{packageManager.getLaunchIntentForPackage(it)}
        if(launch==null){message(tr("StreamCore is niet geïnstalleerd.","StreamCore is not installed."));return}
        runCatching{startActivity(launch)}.onFailure{message(tr("StreamCore kon niet worden geopend.","Could not open StreamCore."))}
    }
    override fun onResume(){super.onResume();if(modernShown)refresh()}


    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        credentials=CredentialStore(this)
        if(intent.action=="nl.streamcore.action.METADATA_LOOKUP"){
            query=runCatching{
                require(intent.getIntExtra("version",0)==1)
                nonce=intent.getStringExtra("nonce").orEmpty()
                require(nonce.matches(Regex("[a-fA-F0-9-]{36}")))
                Lookup(intent.getStringExtra("title").orEmpty(),intent.getStringExtra("kind").orEmpty(),
                    intent.getIntExtra("year",0).takeIf{it!=0},intent.getStringExtra("language").orEmpty()).also{require(it.valid())}
            }.getOrNull()
            if(query==null){finish();return}
        }else if(intent.action==MetadataWire.SETUP){
            val caller=callingPackage
            if(caller==null || SigningIdentity.fingerprint(this,caller)==null){finish();return}
            intent.getStringExtra(EXTRA_LANGUAGE)?.takeIf{it in LANGUAGES}?.let{experience.edit().putString("language",it).apply()}
            // The demo is bundled and sends nothing, so it needs no permission to be ready for use.
            if(savedInstanceState==null && together && intent.getBooleanExtra(EXTRA_DEMO,false) && !allowed())DemoMode.set(this,true)
        }else if(intent.action!=null && intent.action!=Intent.ACTION_MAIN){finish();return}
        showHome()
    }
    private fun label(text:String,size:Float=16f)=TextView(this).apply{
        this.text=text;textSize=size;setPadding(0,8,0,8)
    }
    private fun button(text:String,action:()->Unit){
        column.addView(Button(this).apply{this.text=text;setOnClickListener{if(!busy)action()}})
    }
    private fun screen(title:String){
        column=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            val p=(20*resources.displayMetrics.density).toInt();setPadding(p,p,p,p)
        }
        setContentView(ScrollView(this).apply{addView(column)})
        column.addView(label(title,24f))
        status=label("")
        column.addView(status)
    }
    private fun attribution(){
        column.addView(label(tr("Over en bronvermelding","About / Credits"),20f))
        if(logo.isFile){
            BitmapFactory.decodeFile(logo.absolutePath)?.let{bitmap->
                column.addView(ImageView(this).apply{
                    setImageBitmap(bitmap);contentDescription="TMDB official logo";adjustViewBounds=true
                    maxWidth=(128*resources.displayMetrics.density).toInt()
                    maxHeight=(96*resources.displayMetrics.density).toInt()
                    layoutParams=LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT)
                })
            }
        }
        column.addView(label(TMDB_NOTICE))
        column.addView(label(tr("Bron van gegevens en afbeeldingen: The Movie Database (TMDB). Alleen voor privégebruik.","Data and artwork source: The Movie Database (TMDB). Private acceptance only.")))
        button(tr("Officiële logo's en bronvermelding","Official logos and attribution")){openOfficial("https://www.themoviedb.org/about/logos-attribution")}
        button(tr("API-voorwaarden en aanmelden","API terms and registration")){openOfficial("https://developer.themoviedb.org/docs/getting-started")}
    }
    private fun openOfficial(url:String){
        try{startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))}
        catch(_:Exception){message(tr("Geen browser beschikbaar.","No browser available."))}
    }
    private fun showHome(){
        if(query==null){renderModern();return}
        selected=null;poster=null;backdrop=null
        screen("Metadata Companion")
        val q=query
        column.addView(label(if(q==null)tr("Stel deze add-on in en start daarna een zoekopdracht in StreamCore.","Configure the independent add-on, then start a lookup in StreamCore.") else
            q.title+(q.year?.let{" ($it)"} ?: "")+" · "+q.kind+" · "+q.language))
        column.addView(label(if(credentials.read()!=null)tr("API Read Access Token staat op dit toestel.","API Read Access Token stored locally.") else tr("Geen API-token ingesteld.","No API token configured.")))
        button(tr("API Read Access Token instellen of vervangen","Set / replace API Read Access Token")){editToken()}
        button(tr("API-token verwijderen","Delete API token")){runCatching{credentials.clear()}.onSuccess{showHome()}.onFailure{status.text=tr("Token verwijderen mislukt.","Credential deletion failed.")}}
        attribution()
        button(if(logo.isFile)tr("Goedgekeurd PNG-logo vervangen","Replace approved logo PNG") else tr("Goedgekeurd PNG-logo importeren","Import approved logo PNG")){
            try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
                addCategory(Intent.CATEGORY_OPENABLE);type="image/png"
            },importCode)}catch(_:Exception){status.text=tr("Geen bestandskiezer beschikbaar.","No file picker available.")}
        }
        if(logo.isFile)button(tr("Logo en beoordeling verwijderen","Remove logo and review confirmation")){
            logo.delete();policy.edit().clear().apply();showHome()
        }
        val confirm=CheckBox(this).apply{
            text=tr("Ik heb de API-voorwaarden en het goedgekeurde logo beoordeeld en bevestigd dat mijn privégebruik, lokale opslag en doorgifte aan StreamCore met bronvermelding in deze add-on zijn toegestaan. Is bronvermelding in StreamCore zelf verplicht, dan zet ik dit niet aan.","I have reviewed the API terms and approved logo, and confirmed that my private use, local caching and return of data to the Core app are permitted with attribution in this add-on. If host-side attribution is required, I will not enable this integration.")
            isChecked=policy.getBoolean("reviewed",false) && logo.isFile
            isEnabled=logo.isFile
            setOnCheckedChangeListener{_,checked->policy.edit().putBoolean("reviewed",checked).apply()}
        }
        column.addView(confirm)
        column.addView(label(tr("Alleen titel, soort, jaar en taal gaan naar TMDB wanneer je op Zoeken drukt. Geen IPTV-account, bronadres of kijkgeschiedenis. Afbeeldingen worden apart opgehaald, zonder token.","Only the selected title, type, year and language are sent to TMDB when you press Search. No IPTV account, source URL or watch history is sent. Artwork is downloaded separately without the token.")))
        HostPairing(this).pairedName()?.let{host->
            column.addView(label(tr("Gekoppelde app: ","Authorized host: ")+host))
            button(tr("Toegang intrekken","Revoke headless access")){
                if(HostPairing(this).clear())showHome() else status.text=tr("Intrekken mislukt.","Revocation failed.")
            }
        }
        if(q!=null)button(tr("Zoeken bij TMDB","Search TMDB")){
            if(!allowed()){status.text=tr("Rond eerst token, logo en voorwaarden af.","Complete token, approved logo and terms review first.");return@button}
            val token=access() ?: return@button
            work(tr("Zoeken…","Searching…"),{api.search(q,token)}){result->
                when(result){
                    is SearchOutcome.Results->showResults(result.matches)
                    is SearchOutcome.Backoff->status.text=tr("Limiet bereikt. Probeer over ","Rate limit. Retry in ")+result.seconds+" s."
                    SearchOutcome.Rejected->status.text=tr("Verzoek geweigerd. Controleer je API-token.","Request rejected. Check API token and access.")
                    SearchOutcome.Failed->status.text=tr("Zoeken mislukt. Controleer internet en probeer opnieuw.","Search failed. Check connectivity and retry.")
                }
            }
        }
        button(tr("Sluiten","Close")){finish()}
    }
    private fun configured()=logo.isFile && policy.getBoolean("reviewed",false) && credentials.read()!=null
    private fun access()=DemoMode.access(if(configured())credentials.read() else null)
    private fun allowed()=access()!=null
    private fun editToken(){
        val input=EditText(this).apply{
            hint="API Read Access Token";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
            setSingleLine(true)
        }
        val dialog=AlertDialog.Builder(this).setTitle(tr("Token versleuteld opslaan","Store token on this device"))
            .setMessage(tr("Kopieer je Read Access Token uit de TMDB API-instellingen. Deel het nooit in chat of op GitHub.","Copy the Read Access Token from your TMDB API settings. Never send it in chat or commit it to GitHub."))
            .setView(input).setNegativeButton(tr("Annuleren","Cancel"),null).setPositiveButton(tr("Opslaan","Save"),null).create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.setOnShowListener{
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                val token=input.text.toString().trim()
                if(!tokenValid(token)){input.error=tr("Ongeldig token","Invalid token");return@setOnClickListener}
                try{credentials.save(token);experience.edit().remove("last_check").apply();input.text.clear();dialog.dismiss();showHome();if(query==null)message(tr("Token versleuteld opgeslagen.","Token encrypted and stored."))}
                catch(_:Exception){input.error=tr("Veilig opslaan mislukt","Secure storage failed")}
            }
        }
        dialog.show()
    }
    @Deprecated("Activity result used for the native document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=importCode || resultCode!=RESULT_OK)return
        val uri=data?.data ?: return
        work(tr("Goedgekeurde PNG importeren…","Importing approved PNG…"),{
            runCatching{
                val bytes=contentResolver.openInputStream(uri)?.use{input->
                    val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                    while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=512*1024);out.write(buffer,0,n)}
                    out.toByteArray()
                } ?: error("No image")
                val opt=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,opt)
                require(opt.outMimeType=="image/png" && opt.outWidth in 1..1600 && opt.outHeight in 1..1600)
                val bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: error("Invalid PNG")
                bitmap.recycle()
                val tmp=File(filesDir,"logo.tmp");tmp.writeBytes(bytes);check(tmp.renameTo(logo))
                policy.edit().putBoolean("reviewed",false).commit()
                true
            }.getOrDefault(false)
        }){ok->showHome();message(if(ok)tr("Logo geïmporteerd. Bevestig de beoordeling.","Logo imported. Confirm the review.") else tr("Import mislukt. Gebruik een goedgekeurde PNG van maximaal 512 KiB.","Import failed. Use an approved PNG, maximum 512 KiB."))}
    }
    /** One window for the key and, where it helps, the login. What was stored is never shown again. */
    private fun editSubtitleAccount(id:String){
        val open=id=="opensubtitles"
        fun field(label:String,secret:Boolean)=EditText(this).apply{
            hint=label;setSingleLine(true);importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
            inputType=InputType.TYPE_CLASS_TEXT or if(secret)InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
        val key=field(tr("API-sleutel","API key"),true);val user=field(tr("Gebruikersnaam (mag leeg)","User name (optional)"),false);val password=field(tr("Wachtwoord (mag leeg)","Password (optional)"),true)
        val fields=if(open)listOf(key,user,password) else listOf(key)
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;val p=(20*resources.displayMetrics.density).toInt();setPadding(p,0,p,0);fields.forEach(::addView)}
        val dialog=AlertDialog.Builder(this).setTitle(SubtitleSources.LABELS.getValue(id)).setView(ScrollView(this).apply{addView(box)})
            .setMessage(if(open)tr("Maak in je gratis account bij API consumers een sleutel aan. Met je gebruikersnaam en wachtwoord erbij mag je meer ondertitels per dag ophalen. Alles blijft versleuteld op dit toestel en gaat alleen naar OpenSubtitles.com.","Create a key under API consumers in your free account. With your user name and password you may fetch more subtitles a day. Everything stays encrypted on this device and only goes to OpenSubtitles.com.")
                else tr("Kopieer de sleutel uit je gratis account bij SubDL. Hij blijft versleuteld op dit toestel en gaat alleen naar SubDL.","Copy the key from your free SubDL account. It stays encrypted on this device and only goes to SubDL."))
            .setNegativeButton(tr("Annuleren","Cancel"),null).setPositiveButton(tr("Opslaan","Save"),null).create()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            val k=key.text.toString().trim();val u=user.text.toString().trim();val p=password.text.toString()
            when{
                !tokenValid(k)->{key.error=tr("Ongeldige sleutel","Invalid key");return@setOnClickListener}
                u.isEmpty()!=p.isEmpty()->{(if(u.isEmpty())user else password).error=tr("Vul beide in of laat beide leeg","Fill in both or leave both empty");return@setOnClickListener}
                u.length>200 || p.length>200->{password.error=tr("Te lang","Too long");return@setOnClickListener}
            }
            runCatching{SubtitleSources(this).accounts.let{if(open)it.saveOpen(k,u,p) else it.saveSubdl(k)}}
                .onSuccess{fields.forEach{it.text.clear()};dialog.dismiss();refresh();testSubtitle(id)}.onFailure{key.error=tr("Veilig opslaan mislukt","Secure storage failed")}
        }}
        dialog.show()
    }
    private fun testSubtitle(id:String){
        work(tr("Bron testen…","Testing source…"),{
            val http=SubtitleHttp("StreamCore Metadata Companion v"+packageManager.getPackageInfo(packageName,0).versionName)
            // Asking on purpose is a new try, also after a refused login.
            val accounts=SubtitleSources(applicationContext).accounts.also{it.refused=false}
            runCatching{SubtitleEngine.providers(http,accounts).first{it.id==id}.check()}
        }){result->
            refresh()
            message(result.fold({q->tr("Bron werkt.","Source works.")+(q?.let{tr(" Vandaag nog "," Left today: ")+it.remaining+(it.allowed?.let{n->tr(" van "," of ")+n}.orEmpty())+"."}.orEmpty())},{e->when(e){
                is SubtitleAccount->tr("De bron weigert deze sleutel of login. Controleer wat je hebt ingevuld.","The source refuses this key or login. Check what you filled in.")
                is SubtitleLimit->tr("De bron geeft nu even niets. Probeer het later opnieuw.","The source gives nothing for now. Try again later.")
                else->tr("Bron niet bereikbaar. Controleer internet en probeer opnieuw.","Source unavailable. Check internet and try again.")
            }}))
        }
    }
    private fun showResults(results:List<Match>){
        screen(tr("Kies de juiste titel","Choose TMDB match"))
        attribution()
        if(results.isEmpty())column.addView(label(tr("Niets gevonden. Ga terug naar StreamCore en pas titel of jaar aan.","No matches. Return to Core and adjust title or year.")))
        results.forEach{m->
            column.addView(label(m.title+" · "+(m.year?.toString() ?: tr("Jaar onbekend","Unknown year"))+
                (m.rating?.let{" · "+it+"/10"} ?: ""),19f))
            if(m.overview.isNotBlank())column.addView(label(m.overview.take(240)))
            button(tr("Kies ","Choose ")+m.title){
                if(!allowed()){showHome();return@button}
                val token=access() ?: return@button
                val q=query ?: return@button
                work(tr("Details ophalen…","Retrieving selected details…"),{
                    when(val result=api.details(m,q.language,token)){
                        is ApiOutcome.Data->runCatching{mapDetails(m,result.json,q.language)}.getOrNull()
                        else->null
                    }
                }){detail->
                    if(detail==null){status.text=tr("Details niet beschikbaar of limiet bereikt. Er is niets teruggegeven.","Details unavailable or rate limited. No match returned.")}
                    else showDetail(detail)
                }
            }
        }
        button(tr("Terug","Back")){showHome()}
        button(tr("Annuleren","Cancel")){finish()}
    }
    private fun showDetail(detail:EnrichedMatch){
        selected=detail;poster=null;backdrop=null
        renderDetail()
    }
    private fun renderDetail(){
        val detail=selected ?: return
        val m=detail.match
        screen(tr("Gekozen titel controleren","Review selected match"))
        column.addView(label(m.title+" · "+(m.year?.toString() ?: tr("Jaar onbekend","Unknown year")),22f))
        column.addView(label(m.overview))
        m.rating?.let{column.addView(label(tr("Waardering: ","Rating: ")+it+"/10 · "+(m.votes?.toString() ?: tr("onbekend","unknown"))+tr(" stemmen"," votes")))}
        val preview=poster
        if(preview!=null)BitmapFactory.decodeByteArray(preview,0,preview.size)?.let{bitmap->
            column.addView(ImageView(this).apply{setImageBitmap(bitmap);adjustViewBounds=true;maxHeight=(220*resources.displayMetrics.density).toInt();contentDescription=tr("Gekozen poster","Selected poster")})
        }
        attribution()
        if(detail.posterPath!=null || detail.backdropPath!=null)button(tr("Afbeeldingen ophalen","Download optional artwork")){
            if(!allowed()){showHome();return@button}
            work(tr("Afbeeldingen ophalen…","Downloading bounded artwork…"),{
                artwork.fetch(detail.posterPath,false) to artwork.fetch(detail.backdropPath,true)
            }){images->poster=images.first;backdrop=images.second;renderDetail()
                status.text=if(poster==null && backdrop==null)tr("Afbeeldingen niet beschikbaar; de tekst is wel bruikbaar.","Artwork unavailable; text metadata still usable.") else tr("Afbeeldingen klaar.","Artwork ready.")}
        }
        column.addView(label(tr("Deze gegevens teruggeven aan StreamCore? StreamCore vraagt je de match te bevestigen voordat die wordt opgeslagen.","Return this selected metadata to Core? Core will ask you to approve the match before storing it.")))
        button(tr("Gekozen titel teruggeven","Return selected match")){
            if(!allowed()){showHome();return@button}
            val result=Intent().putExtra("version",1).putExtra("nonce",nonce)
                .putExtra("provider",DemoMetadata.namespaceOf(m.id)).putExtra("externalId",m.id).putExtra("title",m.title)
                .putExtra("kind",m.kind).putExtra("year",m.year ?: 0).putExtra("overview",m.overview)
                .putExtra("details",detail.details).putExtra("extended",detail.extended)
            m.rating?.let{result.putExtra("rating",it)};m.votes?.let{result.putExtra("votes",it)}
            poster?.let{result.putExtra("poster",it)};backdrop?.let{result.putExtra("backdrop",it)}
            setResult(RESULT_OK,result);finish()
        }
        button(tr("Annuleren","Cancel")){finish()}
    }
    private fun <T> work(message:String,task:()->T,done:(T)->Unit){
        if(busy)return
        busy=true;this.message(message)
        executor.execute{
            val result=runCatching(task)
            runOnUiThread{
                if(destroyed || isFinishing)return@runOnUiThread
                busy=false
                result.onSuccess(done).onFailure{this.message(tr("Bewerking mislukt. Geen gegevens ontvangen.","Operation failed. No data was returned."))}
            }
        }
    }
    override fun onDestroy(){
        destroyed=true;api.cancel();trailers.cancel();artwork.cancel();executor.shutdownNow();super.onDestroy()
    }
}

package nl.streamcore.metadata.tmdb

import android.app.Activity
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
class LookupActivity:Activity(){
    private lateinit var column:LinearLayout
    private lateinit var status:TextView
    private lateinit var credentials:CredentialStore
    private val api=TmdbClient()
    private val artwork=ArtworkClient()
    private val executor=Executors.newSingleThreadExecutor()
    private var busy=false
    private var destroyed=false
    private var query:Lookup?=null
    private var nonce=""
    private var selected:EnrichedMatch?=null
    private var poster:ByteArray?=null
    private var backdrop:ByteArray?=null
    private val policy by lazy{getSharedPreferences("acceptance_policy",MODE_PRIVATE)}
    private val logo by lazy{File(filesDir,"approved_logo.png")}
    private val importCode=42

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
        }else if(intent.action!=Intent.ACTION_MAIN){finish();return}
        if(intent.action==MetadataWire.SETUP && intent.getBooleanExtra("extrasOnly",false))showTrailerSources() else showHome()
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
        column.addView(label("About / Credits",20f))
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
        column.addView(label("This product uses the TMDB API but is not endorsed or certified by TMDB."))
        column.addView(label("Data and artwork source: The Movie Database (TMDB). Private acceptance only."))
        button("Official logos and attribution"){openOfficial("https://www.themoviedb.org/about/logos-attribution")}
        button("API terms and registration"){openOfficial("https://developer.themoviedb.org/docs/getting-started")}
    }
    private fun openOfficial(url:String){
        try{startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))}
        catch(_:Exception){status.text="No browser available."}
    }
    private fun showHome(){
        selected=null;poster=null;backdrop=null
        screen("Metadata Companion")
        val q=query
        column.addView(label(if(q==null)"Configure the independent add-on, then start a lookup in StreamCore." else
            q.title+(q.year?.let{" ($it)"} ?: "")+" · "+q.kind+" · "+q.language))
        column.addView(label(if(credentials.read()!=null)"API Read Access Token stored locally." else "No API token configured."))
        button("Set / replace API Read Access Token"){editToken()}
        button("Delete API token"){runCatching{credentials.clear()}.onSuccess{showHome()}.onFailure{status.text="Credential deletion failed."}}
        if(q==null)button("Trailer sources"){showTrailerSources()}
        attribution()
        button(if(logo.isFile)"Replace approved logo PNG" else "Import approved logo PNG"){
            try{startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
                addCategory(Intent.CATEGORY_OPENABLE);type="image/png"
            },importCode)}catch(_:Exception){status.text="No file picker available."}
        }
        if(logo.isFile)button("Remove logo and review confirmation"){
            logo.delete();policy.edit().clear().apply();showHome()
        }
        val confirm=CheckBox(this).apply{
            text="I have reviewed the API terms and approved logo, and confirmed that my private use, local caching and return of data to the Core app are permitted with attribution in this add-on. If host-side attribution is required, I will not enable this integration."
            isChecked=policy.getBoolean("reviewed",false) && logo.isFile
            isEnabled=logo.isFile
            setOnCheckedChangeListener{_,checked->policy.edit().putBoolean("reviewed",checked).apply()}
        }
        column.addView(confirm)
        column.addView(label("Only the selected title, type, year and language are sent to TMDB when you press Search. No IPTV account, source URL or watch history is sent. Artwork is downloaded separately without the token."))
        if(intent.action==MetadataWire.SETUP){
            val caller=callingPackage
            val pin=caller?.let{SigningIdentity.fingerprint(this,it)}
            if(caller!=null && pin!=null){
                column.addView(label("Authorize headless access",20f))
                column.addView(label("Host: "+caller+"\nSigning SHA-256: "+pin))
                column.addView(label("Allow this installed app to request metadata and artwork without reopening this screen. You can revoke access here at any time."))
                button("Authorize and return"){
                    if(!allowed()){status.text="Complete token, approved logo and review first.";return@button}
                    if(HostPairing(this).pair(caller,pin)){setResult(RESULT_OK);finish()}
                    else status.text="Host identity changed or could not be verified."
                }
            }
        }
        HostPairing(this).pairedName()?.let{host->
            column.addView(label("Authorized host: "+host))
            button("Revoke headless access"){
                if(HostPairing(this).clear())showHome() else status.text="Revocation failed."
            }
        }
        if(q!=null)button("Search TMDB"){
            if(!allowed()){status.text="Complete token, approved logo and terms review first.";return@button}
            val token=credentials.read() ?: return@button
            work("Searching…",{api.search(q,token)}){result->
                when(result){
                    is SearchOutcome.Results->showResults(result.matches)
                    is SearchOutcome.Backoff->status.text="Rate limit. Retry after "+result.seconds+" seconds."
                    SearchOutcome.Rejected->status.text="Request rejected. Check API token and access."
                    SearchOutcome.Failed->status.text="Search failed. Check connectivity and retry."
                }
            }
        }
        button("Close"){finish()}
    }
    private fun showTrailerSources(){
        screen("Trailers & Extras")
        val sources=TrailerSources(this)
        column.addView(label("Optional sources, disabled by default. When discovery becomes available, the selected server receives your IP address and title query. No external video app or fallback."))
        TrailerSources.registry.forEach{source->
            column.addView(label(source.label,20f))
            column.addView(label(source.description))
            column.addView(Switch(this).apply{
                text="Enable source"
                isChecked=sources.enabled(source.id)
                setOnCheckedChangeListener{_,checked->sources.setEnabled(source.id,checked)}
            })
        }
        column.addView(label("Provider configuration is available; network discovery and playback are not yet enabled in this build."))
        if(intent.action==MetadataWire.SETUP){
            val caller=callingPackage
            val pin=caller?.let{SigningIdentity.fingerprint(this,it)}
            if(caller!=null && pin!=null){
                column.addView(label("Authorize trailer capability for "+caller+"\nSigning SHA-256: "+pin))
                button("Authorize trailers and return"){
                    if(sources.authorize(caller,pin)){setResult(RESULT_OK);finish()}else status.text="Host identity could not be verified."
                }
            }
        }
        sources.pairedName()?.let{host->
            column.addView(label("Authorized trailer host: "+host))
            button("Revoke trailer access"){if(sources.revoke())showTrailerSources()else status.text="Revocation failed."}
        }
        button("Back"){if(intent.getBooleanExtra("extrasOnly",false))finish() else showHome()}
    }
    private fun allowed()=logo.isFile && policy.getBoolean("reviewed",false) && credentials.read()!=null
    private fun editToken(){
        val input=EditText(this).apply{
            hint="API Read Access Token";inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
            setSingleLine(true)
        }
        val dialog=AlertDialog.Builder(this).setTitle("Store token on this device")
            .setMessage("Copy the Read Access Token from your TMDB API settings. Never send it in chat or commit it to GitHub.")
            .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create()
        dialog.setOnShowListener{
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                val token=input.text.toString().trim()
                if(!tokenValid(token)){input.error="Invalid token";return@setOnClickListener}
                try{credentials.save(token);input.text.clear();dialog.dismiss();showHome()}
                catch(_:Exception){input.error="Secure storage failed"}
            }
        }
        dialog.show()
    }
    @Deprecated("Activity result used for the native document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=importCode || resultCode!=RESULT_OK)return
        val uri=data?.data ?: return
        work("Importing approved PNG…",{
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
        }){ok->showHome();if(!ok)status.text="Import failed. Use an approved PNG, maximum 512 KiB."}
    }
    private fun showResults(results:List<Match>){
        screen("Choose TMDB match")
        attribution()
        if(results.isEmpty())column.addView(label("No matches. Return to Core and adjust title or year."))
        results.forEach{m->
            column.addView(label(m.title+" · "+(m.year?.toString() ?: "Unknown year")+
                (m.rating?.let{" · "+it+"/10"} ?: ""),19f))
            if(m.overview.isNotBlank())column.addView(label(m.overview.take(240)))
            button("Choose "+m.title){
                if(!allowed()){showHome();return@button}
                val token=credentials.read() ?: return@button
                val q=query ?: return@button
                work("Retrieving selected details…",{
                    when(val result=api.details(m,q.language,token)){
                        is ApiOutcome.Data->runCatching{mapDetails(m,result.json,q.language)}.getOrNull()
                        else->null
                    }
                }){detail->
                    if(detail==null){status.text="Details unavailable or rate limited. No match returned."}
                    else showDetail(detail)
                }
            }
        }
        button("Back"){showHome()}
        button("Cancel"){finish()}
    }
    private fun showDetail(detail:EnrichedMatch){
        selected=detail;poster=null;backdrop=null
        renderDetail()
    }
    private fun renderDetail(){
        val detail=selected ?: return
        val m=detail.match
        screen("Review selected match")
        column.addView(label(m.title+" · "+(m.year?.toString() ?: "Unknown year"),22f))
        column.addView(label(m.overview))
        m.rating?.let{column.addView(label("Rating: "+it+"/10 · "+(m.votes?.toString() ?: "unknown")+" votes"))}
        val preview=poster
        if(preview!=null)BitmapFactory.decodeByteArray(preview,0,preview.size)?.let{bitmap->
            column.addView(ImageView(this).apply{setImageBitmap(bitmap);adjustViewBounds=true;maxHeight=(220*resources.displayMetrics.density).toInt();contentDescription="Selected poster"})
        }
        attribution()
        if(detail.posterPath!=null || detail.backdropPath!=null)button("Download optional artwork"){
            if(!allowed()){showHome();return@button}
            work("Downloading bounded artwork…",{
                artwork.fetch(detail.posterPath,false) to artwork.fetch(detail.backdropPath,true)
            }){images->poster=images.first;backdrop=images.second;renderDetail()
                status.text=if(poster==null && backdrop==null)"Artwork unavailable; text metadata still usable." else "Artwork ready."}
        }
        column.addView(label("Return this selected metadata to Core? Core will ask you to approve the match before storing it."))
        button("Return selected match"){
            if(!allowed()){showHome();return@button}
            val result=Intent().putExtra("version",1).putExtra("nonce",nonce)
                .putExtra("provider","TMDB").putExtra("externalId",m.id).putExtra("title",m.title)
                .putExtra("kind",m.kind).putExtra("year",m.year ?: 0).putExtra("overview",m.overview)
                .putExtra("details",detail.details).putExtra("extended",detail.extended)
            m.rating?.let{result.putExtra("rating",it)};m.votes?.let{result.putExtra("votes",it)}
            poster?.let{result.putExtra("poster",it)};backdrop?.let{result.putExtra("backdrop",it)}
            setResult(RESULT_OK,result);finish()
        }
        button("Cancel"){finish()}
    }
    private fun <T> work(message:String,task:()->T,done:(T)->Unit){
        if(busy)return
        busy=true;status.text=message
        executor.execute{
            val result=runCatching(task)
            runOnUiThread{
                if(destroyed || isFinishing)return@runOnUiThread
                busy=false
                result.onSuccess(done).onFailure{status.text="Operation failed. No data was returned."}
            }
        }
    }
    override fun onDestroy(){
        destroyed=true;api.cancel();artwork.cancel();executor.shutdownNow();super.onDestroy()
    }
}

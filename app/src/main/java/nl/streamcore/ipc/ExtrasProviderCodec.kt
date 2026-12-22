package nl.streamcore.ipc

import org.json.JSONArray
import org.json.JSONObject

/** Data only. No link, URL, credentials or media locator in a provider descriptor. */
data class ExtrasProviderDescriptor(val id:String,val label:String,val enabled:Boolean,val ready:Boolean){
    fun valid()=id.matches(Regex("[a-z0-9][a-z0-9._-]{0,63}")) && label.isNotBlank() &&
        label.length<=80 && !label.any{it.isISOControl()} && (!ready || enabled)
}
object ExtrasProviderCodec{
    const val MAX_PROVIDERS=16
    const val MAX_JSON=8192
    fun encode(values:List<ExtrasProviderDescriptor>):String{
        require(values.size<=MAX_PROVIDERS && values.all{it.valid()} && values.distinctBy{it.id}.size==values.size)
        return JSONArray(values.map{JSONObject().put("id",it.id).put("label",it.label).put("enabled",it.enabled).put("ready",it.ready)}).toString().also{require(it.length<=MAX_JSON)}
    }
    fun decode(raw:String):List<ExtrasProviderDescriptor>{
        require(raw.length<=MAX_JSON)
        val rows=JSONArray(raw)
        require(rows.length()<=MAX_PROVIDERS)
        return (0 until rows.length()).map{i->
            val row=rows.getJSONObject(i)
            require(row.length()==4 && row.has("id") && row.has("label") && row.has("enabled") && row.has("ready"))
            ExtrasProviderDescriptor(row.get("id") as String,row.get("label") as String,row.get("enabled") as Boolean,row.get("ready") as Boolean).also{require(it.valid())}
        }.also{require(it.distinctBy{row->row.id}.size==it.size)}
    }
}

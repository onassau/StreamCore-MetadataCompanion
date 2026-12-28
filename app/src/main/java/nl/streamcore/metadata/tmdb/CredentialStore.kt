package nl.streamcore.metadata.tmdb

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Installation-local secrets, one key per [file]. No backup, logging, shared UID, or plaintext preference. */
internal class SealedStore(context:Context,file:String,private val alias:String){
    private val prefs=context.applicationContext.getSharedPreferences(file,Context.MODE_PRIVATE)
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    private fun bind(name:String)=(if(name.isEmpty())alias else "$alias:$name").toByteArray(Charsets.UTF_8)
    fun save(name:String,value:String){
        require(value.length in 1..MAX)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(bind(name))
        val encrypted=cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("iv$name",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .putString("sealed$name",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())
    }
    fun has(name:String)=prefs.contains("sealed$name")
    fun read(name:String):String?=runCatching{
        val iv=Base64.decode(prefs.getString("iv$name",null) ?: return null,Base64.NO_WRAP)
        val data=Base64.decode(prefs.getString("sealed$name",null) ?: return null,Base64.NO_WRAP)
        require(iv.size==12 && data.size<=4*MAX+16)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
        cipher.updateAAD(bind(name))
        cipher.doFinal(data).toString(Charsets.UTF_8)
    }.getOrNull()
    fun remove(vararg names:String){check(prefs.edit().apply{names.forEach{remove("iv$it");remove("sealed$it")}}.commit())}
    fun clear(){
        check(prefs.edit().clear().commit())
        KeyStore.getInstance("AndroidKeyStore").apply{load(null);deleteEntry(alias)}
    }
    private companion object{const val MAX=4096}
}
/** The token of the metadata service. */
internal class CredentialStore(context:Context){
    private val store=SealedStore(context,"private_credentials","streamcore.metadata.tmdb.token.v1")
    fun save(token:String){require(tokenValid(token));store.save("",token)}
    fun read():String?=store.read("")?.takeIf(::tokenValid)
    fun clear()=store.clear()
}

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

/** Installation-local credentials. No backup, logging, shared UID, or plaintext preference. */
internal class CredentialStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("private_credentials",Context.MODE_PRIVATE)
    private val alias="streamcore.metadata.tmdb.token.v1"
    private fun key():SecretKey{
        val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (ks.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }
    fun save(token:String){
        require(tokenValid(token))
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(alias.toByteArray(Charsets.UTF_8))
        val encrypted=cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .putString("sealed",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())
    }
    fun read():String?=runCatching{
        val iv=Base64.decode(prefs.getString("iv",null) ?: return null,Base64.NO_WRAP)
        val data=Base64.decode(prefs.getString("sealed",null) ?: return null,Base64.NO_WRAP)
        require(iv.size==12 && data.size<=4112)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv))
        cipher.updateAAD(alias.toByteArray(Charsets.UTF_8))
        cipher.doFinal(data).toString(Charsets.UTF_8).takeIf{tokenValid(it)}
    }.getOrNull()
    fun clear(){
        check(prefs.edit().clear().commit())
        KeyStore.getInstance("AndroidKeyStore").apply{load(null);deleteEntry(alias)}
    }
}

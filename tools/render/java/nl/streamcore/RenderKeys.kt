package nl.streamcore

import java.io.InputStream
import java.io.OutputStream
import java.security.*
import java.security.spec.AlgorithmParameterSpec
import java.util.*
import javax.crypto.*
import javax.crypto.spec.SecretKeySpec

/** A key store in memory: the real one is part of a device. */
class RenderKeys:java.security.Provider("AndroidKeyStore",1.0,"render"){
    init{put("KeyStore.AndroidKeyStore",Store::class.java.name);put("KeyGenerator.AES",Generator::class.java.name)}
    class Generator:KeyGeneratorSpi(){
        private var alias=""
        override fun engineInit(random:SecureRandom?){}
        override fun engineInit(size:Int,random:SecureRandom?){}
        override fun engineInit(p:AlgorithmParameterSpec?,random:SecureRandom?){alias=(p as android.security.keystore.KeyGenParameterSpec).keystoreAlias}
        override fun engineGenerateKey():SecretKey=SecretKeySpec(ByteArray(32).also{SecureRandom().nextBytes(it)},"AES").also{keys[alias]=it}
    }
    class Store:KeyStoreSpi(){
        override fun engineGetKey(alias:String,password:CharArray?)=keys[alias]
        override fun engineContainsAlias(alias:String)=keys.containsKey(alias)
        override fun engineDeleteEntry(alias:String){keys.remove(alias)}
        override fun engineAliases():Enumeration<String> =java.util.Collections.enumeration(keys.keys)
        override fun engineSize()=keys.size
        override fun engineIsKeyEntry(alias:String)=keys.containsKey(alias)
        override fun engineLoad(s:InputStream?,p:CharArray?){}
        override fun engineStore(s:OutputStream?,p:CharArray?){}
        override fun engineGetCertificateChain(alias:String?)=null
        override fun engineGetCertificate(alias:String?)=null
        override fun engineGetCreationDate(alias:String?)=Date(0)
        override fun engineSetKeyEntry(alias:String?,key:Key?,password:CharArray?,chain:Array<out java.security.cert.Certificate>?){}
        override fun engineSetKeyEntry(alias:String?,key:ByteArray?,chain:Array<out java.security.cert.Certificate>?){}
        override fun engineSetCertificateEntry(alias:String?,cert:java.security.cert.Certificate?){}
        override fun engineIsCertificateEntry(alias:String?)=false
        override fun engineGetCertificateAlias(cert:java.security.cert.Certificate?)=null
    }
    companion object{private val keys=java.util.concurrent.ConcurrentHashMap<String,SecretKey>()}
}

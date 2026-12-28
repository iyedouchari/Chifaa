package com.example.chifaa.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

data class Session(val area:String,val token:String) {
    val expires get()=JSONObject(String(Base64.decode(token.split('.')[1],Base64.URL_SAFE))).getLong("exp")*1000L
}

class SessionStore(context:Context) {
    private val prefs=context.getSharedPreferences("session",Context.MODE_PRIVATE)
    private val alias="chifaa-session"
    private val slot= com.example.chifaa.BuildConfig.CHIFAA_API_URL
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
        }.generateKey()
    }
    fun clear(){ prefs.edit().remove(slot).commit() }
    fun save(session:Session){
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(slot.toByteArray())
        val bytes=cipher.iv+cipher.doFinal((session.area+"|"+session.token).toByteArray())
        prefs.edit().putString(slot,Base64.encodeToString(bytes,Base64.NO_WRAP)).commit()
    }
    fun read():Session? {
        val saved=prefs.getString(slot,null)?:return null
        return runCatching {
            val bytes=Base64.decode(saved,Base64.DEFAULT)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
            cipher.updateAAD(slot.toByteArray())
            val (area,token)=String(cipher.doFinal(bytes,12,bytes.size-12)).split('|')
            Session(area,token).also { require(it.expires>System.currentTimeMillis()) }
        }.getOrElse { clear();null }
    }
}
package com.bspblueprint.aihelper.web

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keeps the key for Tickertape on this phone only. */
class TokenBox(context: Context) : KeyBox {
    private val file = LockedFile(context, "tickertape")
    override fun load(): Access? = file.load()?.let { runCatching { Access.fromJson(JSONObject(it)) }.getOrNull() }
    override fun save(a: Access?) = file.save(a?.toJson()?.toString())
}

/** A text in a file that only this phone can read: it is locked with a key that Android's key store holds and never gives out, and is in no backup. */
class LockedFile(context: Context, name: String) {
    private val file = File(context.noBackupFilesDir, name)
    private fun lock(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(NAME, null) as? SecretKey)?.let { return it }
        val wish = KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(wish) }.generateKey()
    }

    val there get() = file.isFile

    /** Null as well when the file can't be opened any more. */
    fun load(): String? = if (!file.isFile) null else runCatching {
        val all = file.readBytes(); val c = Cipher.getInstance(HOW).apply { init(Cipher.DECRYPT_MODE, lock(), GCMParameterSpec(128, all, 0, 12)) }
        String(c.doFinal(all, 12, all.size - 12))
    }.getOrNull()

    fun save(text: String?) {
        if (text == null) { file.delete(); return }
        val c = Cipher.getInstance(HOW).apply { init(Cipher.ENCRYPT_MODE, lock()) }
        val part = File(file.path + ".part"); part.writeBytes(c.iv + c.doFinal(text.toByteArray())); part.renameTo(file)
    }

    private companion object { const val NAME = "tickertape"; const val HOW = "AES/GCM/NoPadding" }
}

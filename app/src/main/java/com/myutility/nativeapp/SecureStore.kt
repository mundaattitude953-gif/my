package com.myutility.nativeapp

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.security.SecureRandom

object SecureStore {
    private const val PREF = "myutility_secure"
    private const val DATA = "ciphertext"
    private const val KEY_ALIAS = "myutility_aes_key"

    private fun prefs(ctx: android.content.Context) =
        ctx.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)

    private fun aesKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(KeyGenParameterSpec.Builder(KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return kg.generateKey()
    }

    fun saveMessages(ctx: android.content.Context, messages: JSONArray) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, aesKey())
            val encrypted = cipher.doFinal(messages.toString().toByteArray(Charsets.UTF_8))
            val packed = cipher.iv + encrypted
            prefs(ctx).edit().putString(DATA, Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        } catch (_: Exception) { }
    }

    fun loadMessages(ctx: android.content.Context): JSONArray {
        return try {
            val packed = Base64.decode(prefs(ctx).getString(DATA, null), Base64.NO_WRAP)
            val iv = packed.copyOfRange(0, 12)
            val payload = packed.copyOfRange(12, packed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, aesKey(), GCMParameterSpec(128, iv))
            JSONArray(String(cipher.doFinal(payload), Charsets.UTF_8))
        } catch (_: Exception) { JSONArray() }
    }

    fun setSetting(ctx: android.content.Context, key: String, value: String) {
        prefs(ctx).edit().putString(key, value).apply()
    }
    fun getSetting(ctx: android.content.Context, key: String, fallback: String = ""): String =
        prefs(ctx).getString(key, fallback) ?: fallback

    fun hashCredential(value: String, salt: String): String {
        val spec = PBEKeySpec(value.toCharArray(), salt.toByteArray(), 160_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
    fun randomSalt(): String {
        val b = ByteArray(24); SecureRandom().nextBytes(b)
        return Base64.encodeToString(b, Base64.NO_WRAP)
    }
    fun credentialMatches(ctx: android.content.Context, kind: String, value: String): Boolean {
        val salt = getSetting(ctx, "${kind}_salt")
        val expected = getSetting(ctx, "${kind}_hash")
        return salt.isNotEmpty() && expected.isNotEmpty() && hashCredential(value, salt) == expected
    }
    fun setCredential(ctx: android.content.Context, kind: String, value: String) {
        val salt = randomSalt()
        setSetting(ctx, "${kind}_salt", salt)
        setSetting(ctx, "${kind}_hash", hashCredential(value, salt))
    }
}

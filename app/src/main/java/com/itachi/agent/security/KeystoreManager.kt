package com.itachi.agent.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreManager(context: Context) {
    private val prefs = context.getSharedPreferences("itachi_secure_prefs", Context.MODE_PRIVATE)
    private val keyAlias = "itachi_gemini_api_key_v1"

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove("api_key_enc").remove("api_key_iv").apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        prefs.edit()
            .putString("api_key_enc", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("api_key_iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    fun getApiKey(): String? {
        val encB64 = prefs.getString("api_key_enc", null) ?: return null
        val ivB64 = prefs.getString("api_key_iv", null) ?: return null
        return try {
            val enc = Base64.decode(encB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(enc), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    var selectedModel: String
        get() = prefs.getString("gemini_model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(value) = prefs.edit().putString("gemini_model", value).apply()

    var liveModel: String
        get() = prefs.getString("gemini_live_model", "gemini-2.5-flash-native-audio-preview-12-2025")
            ?: "gemini-2.5-flash-native-audio-preview-12-2025"
        set(value) = prefs.edit().putString("gemini_live_model", value).apply()

    var liveVoice: String
        get() = prefs.getString("gemini_live_voice", "Aoede") ?: "Aoede"
        set(value) = prefs.edit().putString("gemini_live_voice", value).apply()

    var voiceLanguage: String
        get() = prefs.getString("voice_lang", "auto") ?: "auto" // "auto", "bn-BD", "en-US"
        set(value) = prefs.edit().putString("voice_lang", value).apply()

    var voiceOutputEnabled: Boolean
        get() = prefs.getBoolean("voice_output", true)
        set(value) = prefs.edit().putBoolean("voice_output", value).apply()

    var capsuleEnabled: Boolean
        get() = prefs.getBoolean("capsule_enabled", true)
        set(value) = prefs.edit().putBoolean("capsule_enabled", value).apply()
}

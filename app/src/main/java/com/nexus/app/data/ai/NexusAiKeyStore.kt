package com.nexus.app.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface AiApiKeyStore {
    fun hasKey(): Boolean
    fun getKey(): String?
    fun saveKey(apiKey: String)
    fun clearKey()
    fun maskedPreview(): String?
}

/**
 * Armazena a Gemini API Key localmente criptografada com AES-256/GCM no Android Keystore.
 * Migra automaticamente e apaga qualquer chave antiga salva em texto puro (nexus_ai_prefs).
 */
class AndroidKeystoreAiKeyStore(context: Context) : AiApiKeyStore {
    private val appContext = context.applicationContext
    private val secretPrefs = appContext.getSharedPreferences(SECRET_PREFS_NAME, Context.MODE_PRIVATE)
    private val legacyPrefs = appContext.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    override fun hasKey(): Boolean {
        migrateLegacyPlaintextIfNeeded()
        return !secretPrefs.getString(KEY_CIPHERTEXT, null).isNullOrBlank()
    }

    @Synchronized
    override fun getKey(): String? {
        migrateLegacyPlaintextIfNeeded()
        val ivEncoded = secretPrefs.getString(KEY_IV, null) ?: return null
        val cipherEncoded = secretPrefs.getString(KEY_CIPHERTEXT, null) ?: return null
        return try {
            val secretKey = getOrCreateSecretKey()
            val iv = Base64.getDecoder().decode(ivEncoded)
            val cipherBytes = Base64.getDecoder().decode(cipherEncoded)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            clearKey()
            null
        }
    }

    @Synchronized
    override fun saveKey(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            clearKey()
            return
        }
        require(!clean.any { it.isWhitespace() }) {
            "A chave da API não pode conter espaços ou quebras de linha."
        }
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        val ivEncoded = Base64.getEncoder().encodeToString(cipher.iv)
        val cipherEncoded = Base64.getEncoder().encodeToString(encrypted)
        secretPrefs.edit()
            .putString(KEY_IV, ivEncoded)
            .putString(KEY_CIPHERTEXT, cipherEncoded)
            .apply()
        clearLegacyPlaintext()
    }

    @Synchronized
    override fun clearKey() {
        secretPrefs.edit()
            .remove(KEY_IV)
            .remove(KEY_CIPHERTEXT)
            .apply()
        clearLegacyPlaintext()
    }

    @Synchronized
    override fun maskedPreview(): String? {
        val raw = getKey() ?: return null
        if (raw.length <= 8) return "••••••••"
        return "${raw.take(4)}••••••••${raw.takeLast(4)}"
    }

    private fun migrateLegacyPlaintextIfNeeded() {
        val legacyKey = legacyPrefs.getString(LEGACY_KEY_GEMINI_API, null)?.trim().orEmpty()
        if (legacyKey.isEmpty()) return
        val hasEncrypted = !secretPrefs.getString(KEY_CIPHERTEXT, null).isNullOrBlank()
        if (!hasEncrypted) {
            runCatching { saveKey(legacyKey) }
        } else {
            clearLegacyPlaintext()
        }
    }

    private fun clearLegacyPlaintext() {
        if (legacyPrefs.contains(LEGACY_KEY_GEMINI_API)) {
            legacyPrefs.edit().remove(LEGACY_KEY_GEMINI_API).apply()
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val SECRET_PREFS_NAME = "nexus_ai_secret_prefs"
        private const val KEY_IV = "gemini_key_iv"
        private const val KEY_CIPHERTEXT = "gemini_key_ciphertext"
        private const val LEGACY_PREFS_NAME = "nexus_ai_prefs"
        private const val LEGACY_KEY_GEMINI_API = "gemini_api_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexus_gemini_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}

/**
 * Fachada de compatibilidade delegando para o armazenamento criptografado no Android Keystore.
 */
object GeminiApiKeyStore {
    fun load(context: Context): String =
        AndroidKeystoreAiKeyStore(context).getKey().orEmpty()

    fun save(context: Context, apiKey: String) {
        val store = AndroidKeystoreAiKeyStore(context)
        if (apiKey.isBlank()) store.clearKey() else store.saveKey(apiKey)
    }
}

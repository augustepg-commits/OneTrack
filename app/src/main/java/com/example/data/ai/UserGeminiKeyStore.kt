package com.example.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object UserGeminiKeyStore {

    // Preserve prefs filename so previously saved user keys migrate cleanly on upgrade.
    private const val PREFS_NAME = "repuestotrack_user_gemini_prefs"
    private const val KEY_PREFIX = "gemini_api_key_"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "onestock_gemini_key_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val ENC_PREFIX = "enc:v1:"

    fun getApiKey(context: Context, userId: String): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_PREFIX$userId", null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        return if (raw.startsWith(ENC_PREFIX)) {
            val decrypted = decrypt(raw.removePrefix(ENC_PREFIX))
            if (decrypted == null) {
                prefs.edit().remove("$KEY_PREFIX$userId").apply()
            }
            decrypted?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            // Transparently upgrade legacy plaintext key into encrypted Keystore-backed storage.
            saveApiKey(context, userId, raw)
            raw
        }
    }

    fun saveApiKey(context: Context, userId: String, apiKey: String) {
        val cleaned = apiKey.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (cleaned.isEmpty()) {
            prefs.edit().remove("$KEY_PREFIX$userId").apply()
            return
        }
        val encrypted = encrypt(cleaned)
        if (encrypted != null) {
            prefs.edit().putString("$KEY_PREFIX$userId", "$ENC_PREFIX$encrypted").apply()
        } else {
            // Avoid persisting secrets in plaintext if Keystore is unavailable.
            prefs.edit().remove("$KEY_PREFIX$userId").apply()
        }
    }

    fun clearApiKey(context: Context, userId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("$KEY_PREFIX$userId").apply()
    }

    fun maskKey(apiKey: String?): String? {
        val trimmed = apiKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (trimmed.length <= 10) {
            "••••${trimmed.takeLast(4)}"
        } else {
            "${trimmed.take(6)}••••${trimmed.takeLast(4)}"
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH) return@runCatching null
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }.getOrNull()
}

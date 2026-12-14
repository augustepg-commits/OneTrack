package com.example.data.ai

import android.content.Context

object UserGeminiKeyStore {

    private const val PREFS_NAME = "repuestotrack_user_gemini_prefs"
    private const val KEY_PREFIX = "gemini_api_key_"

    fun getApiKey(context: Context, userId: String): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scoped = prefs.getString("$KEY_PREFIX$userId", null)?.trim()
        return scoped?.takeIf { it.isNotEmpty() }
    }

    fun saveApiKey(context: Context, userId: String, apiKey: String) {
        val cleaned = apiKey.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_PREFIX$userId", cleaned).apply()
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
}

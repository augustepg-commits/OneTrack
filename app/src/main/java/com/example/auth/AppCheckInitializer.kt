package com.example.auth

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val isAppCheckInstalled = AtomicBoolean(false)

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugTokenFromIntent = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

        if (BuildConfig.DEBUG && !debugTokenFromIntent.isNullOrEmpty()) {
            val debugFactory = debugAppCheckProviderFactoryOrNull()
            if (debugFactory != null) {
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugTokenFromIntent)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(debugFactory)
                isAppCheckInstalled.set(true)
                Log.d(TAG, "DebugAppCheckProviderFactory installed with intent debug token.")
                return
            }
        }

        if (!isAppCheckInstalled.compareAndSet(false, true)) {
            return
        }

        // On physical devices running a debug APK (or release builds) without a harness debug
        // token extra, prefer reCAPTCHA Enterprise so Firebase AI Logic receives a valid attested token.
        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        val siteKey = if (resId != 0) context.getString(resId).trim() else ""

        if (siteKey.isNotEmpty()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else if (BuildConfig.DEBUG) {
            val debugFactory = debugAppCheckProviderFactoryOrNull()
            if (debugFactory != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(debugFactory)
                Log.w(TAG, "recaptcha_site_key missing; falling back to DebugAppCheckProviderFactory.")
            } else {
                isAppCheckInstalled.set(false)
            }
        } else {
            isAppCheckInstalled.set(false)
            Log.e(TAG, "recaptcha_site_key string resource not found or blank.")
        }
    } catch (e: Exception) {
        isAppCheckInstalled.set(false)
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Probes App Check token acquisition when an opaque AI error occurs,
 * returning a short diagnostic string if App Check / reCAPTCHA failed, or null if token succeeded.
 */
suspend fun diagnoseAppCheckFailure(): String? = try {
    withTimeout(4_000L) {
        val result = FirebaseAppCheck.getInstance().getAppCheckToken(false).await()
        if (result.token.isBlank()) "App Check devolvió un token vacío." else null
    }
} catch (e: Exception) {
    val root = generateSequence<Throwable>(e) { it.cause }.last()
    "App Check/reCAPTCHA (${root.javaClass.simpleName}): ${root.message ?: e.message ?: "error de verificación"}"
}

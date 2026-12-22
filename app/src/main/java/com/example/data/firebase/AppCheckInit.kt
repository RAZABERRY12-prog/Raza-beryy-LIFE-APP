package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private val PLACEHOLDER_RECAPTCHA_KEYS = setOf(
    "YOUR_RECAPTCHA_ENTERPRISE_SITE_KEY",
    "recaptcha-site-key-pending-publish"
)

fun isPlaceholderRecaptchaKey(siteKey: String): Boolean {
    val trimmed = siteKey.trim()
    return trimmed.isEmpty() || trimmed in PLACEHOLDER_RECAPTCHA_KEYS
}

fun isAppCheckError(error: Throwable?): Boolean {
    var cursor = error
    var depth = 0
    while (cursor != null && depth < 5) {
        val msg = cursor.message.orEmpty().lowercase()
        val className = cursor.javaClass.simpleName.lowercase()
        if ("app check" in msg || "appcheck" in msg || "appcheck" in className ||
            "attestation" in msg || "firebaseappcheck" in msg ||
            ("403" in msg && ("token" in msg || "app" in msg))
        ) {
            return true
        }
        cursor = cursor.cause
        depth++
    }
    return false
}

fun formatFirebaseAiError(
    error: Throwable,
    isDebug: Boolean = BuildConfig.DEBUG
): String {
    if (isAppCheckError(error)) {
        return if (isDebug) {
            "Firebase App Check token is invalid. For debug builds outside Google AI Studio, register the device debug secret printed in Logcat under Firebase Console → App Check, or launch with the FIREBASE_APPCHECK_DEBUG_TOKEN intent extra."
        } else {
            "Firebase App Check token is invalid. Verify that this release build's signing certificate and reCAPTCHA Enterprise Android site key are configured in Firebase App Check."
        }
    }
    return error.localizedMessage?.takeIf { it.isNotBlank() }
        ?: "AI request failed. Please check your connection and try again."
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }
        if (app == null) {
            Log.e(TAG, "FirebaseApp failed to initialize; App Check cannot be configured.")
            return
        }

        val appCheck = FirebaseAppCheck.getInstance(app)

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            if (!debugToken.isNullOrBlank()) {
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX${app.persistenceKey}",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required before DebugAppCheckProviderFactory reads it.
                val committed = prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                if (committed) {
                    Log.d(TAG, "App Check debug secret configured from launch intent.")
                } else {
                    Log.w(TAG, "Failed to persist App Check debug secret synchronously.")
                }
            } else {
                Log.w(
                    TAG,
                    "No $DEBUG_TOKEN_EXTRA intent extra provided. DebugAppCheckProviderFactory will use the local device debug secret (must be allowlisted in Firebase App Check)."
                )
            }

            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed for debug build.")
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId).trim()
                if (!isPlaceholderRecaptchaKey(siteKey)) {
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for release build.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource is blank or still set to a placeholder.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

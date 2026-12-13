package com.example.firebase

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

/**
 * Configures Firebase App Check using Google AI Studio's auto-managed debug token in debug builds
 * (passed via launch Intent extra FIREBASE_APPCHECK_DEBUG_TOKEN and persisted synchronously via
 * commit()), and prevents DebugAppCheckProviderFactory from ever generating a random unregistered
 * per-device secret on sideloaded builds by falling back to the provisioned reCAPTCHA Enterprise
 * site key from firebase_applet_config.xml when no auto-managed debug token is present.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )

        if (BuildConfig.DEBUG) {
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            if (!intentDebugToken.isNullOrEmpty()) {
                // Synchronous commit() is mandatory before DebugAppCheckProviderFactory initializes.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .commit()
                Log.d(TAG, "AI Studio auto-managed App Check debug token stored synchronously.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                return
            }

            val existingAutoManagedToken = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim()
            if (!existingAutoManagedToken.isNullOrEmpty()) {
                Log.d(TAG, "Reusing persisted AI Studio App Check debug token.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                return
            }

            // No auto-managed debug token was supplied (e.g., standalone APK install outside emulator).
            // Use the project's provisioned reCAPTCHA Enterprise site key instead of generating
            // an unregistered random per-device debug secret that fails with HTTP 403.
            if (installRecaptchaProvider(context)) {
                Log.d(TAG, "Installed RecaptchaAppCheckProviderFactory fallback (no unregistered random debug token generated).")
                return
            }

            Log.w(TAG, "No auto-managed debug token or recaptcha_site_key found; App Check may require attestation.")
        } else {
            installRecaptchaProvider(context)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installRecaptchaProvider(context: Context): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId).trim()
    if (siteKey.isEmpty()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}

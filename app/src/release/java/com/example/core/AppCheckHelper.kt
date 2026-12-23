package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val resId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        if (resId != 0) {
            val siteKey = context.getString(resId).trim()
            val isPlaceholder = siteKey.contains("YOUR_", ignoreCase = true) ||
                siteKey.contains("PLACEHOLDER", ignoreCase = true) ||
                siteKey.contains("REPLACE_", ignoreCase = true) ||
                siteKey.contains("TODO", ignoreCase = true) ||
                siteKey.startsWith("<")
            when {
                siteKey.isBlank() -> {
                    Log.e(TAG, "recaptcha_site_key resource string is blank. App Check NOT installed.")
                }
                isPlaceholder -> {
                    Log.e(TAG, "recaptcha_site_key contains a placeholder value. App Check NOT installed.")
                }
                else -> {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                }
            }
        } else {
            Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check (release)", e)
    }
}

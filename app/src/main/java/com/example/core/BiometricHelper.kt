package com.example.core

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Zero-dependency platform BiometricPrompt hook (API 28+) for quick Owner/Manager
 * counter unlocks and overrides alongside the 4-digit Shift PIN.
 */
object BiometricHelper {

    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        }
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        return manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun prompt(
        context: Context,
        title: String = "Unlock Counter",
        subtitle: String = "Verify with fingerprint or face",
        negativeLabel: String = "Use PIN",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometric unlock requires Android 9 or newer.")
            return
        }
        val cancellationSignal = CancellationSignal()
        val executor = ContextCompat.getMainExecutor(context)
        try {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(negativeLabel, executor) { _, _ -> }
            builder.build().authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationFailed() {
                        onError("Biometric not recognized. Try again or use PIN.")
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED) {
                            onError(errString?.toString() ?: "Biometric unavailable.")
                        }
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.message ?: "Unable to start biometric prompt.")
        }
    }
}

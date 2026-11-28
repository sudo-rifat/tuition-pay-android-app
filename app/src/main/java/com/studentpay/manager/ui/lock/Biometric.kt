package com.studentpay.manager.ui.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Fingerprint/face unlock through the PLATFORM BiometricPrompt (no library). It is a convenience next to the PIN,
 * not a replacement: the PIN always works, and the PIN reset ("Forgot PIN") still erases everything.
 * Available from Android 11 (API 30) with a strong biometric enrolled; on older versions the option is hidden.
 */
object Biometric {
    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val manager = context.getSystemService(BiometricManager::class.java) ?: return false
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Shows the system prompt. [onSuccess] runs only when the biometric was accepted; anything else calls [onFailure]. */
    fun prompt(
        context: Context,
        title: String,
        negativeText: String,
        onSuccess: () -> Unit,
        onFailure: () -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) { onFailure(); return }
        try {
            val executor = context.mainExecutor
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .setNegativeButton(negativeText, executor) { _, _ -> onFailure() }
                .build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onFailure()
                    // onAuthenticationFailed: a rejected attempt; the system prompt stays open for another try.
                },
            )
        } catch (e: Exception) {
            onFailure()
        }
    }
}

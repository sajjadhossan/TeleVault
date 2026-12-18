package com.example.ui.auth

import androidx.fragment.app.FragmentActivity

object BiometricAuthHelper {
    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        // Biometric prompt simulation or authentication success for local vault
        onSuccess()
    }
}

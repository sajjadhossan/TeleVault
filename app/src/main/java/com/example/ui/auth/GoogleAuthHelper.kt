package com.example.ui.auth

import android.content.Context
import androidx.fragment.app.FragmentActivity
import androidx.credentials.CredentialManager
import kotlinx.coroutines.CoroutineScope

fun onGoogleSignInClicked(
    activity: FragmentActivity,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (String) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    onAuthSuccess("user@gmail.com")
}

fun signOutFromVault(
    context: Context,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit
) {
    onSignOutComplete()
}

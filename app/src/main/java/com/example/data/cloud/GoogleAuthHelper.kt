package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "GoogleAuthHelper"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun resolveFirebaseAuthOrNull(context: Context): FirebaseAuth? {
    val appContext = context.applicationContext
    return try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            null
        } else {
            Firebase.auth
        }
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Firebase initialization unavailable; opening in local mode", e)
        null
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

private fun resolveServerClientId(context: Context): String? {
    val resId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun getAppSigningSha1(context: Context): String? = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val signatureBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo ?: return@runCatching null
        val certs = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        certs?.firstOrNull()?.toByteArray()
    } else {
        @Suppress("DEPRECATION")
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        @Suppress("DEPRECATION")
        info.signatures?.firstOrNull()?.toByteArray()
    } ?: return@runCatching null
    val digest = MessageDigest.getInstance("SHA-1").digest(signatureBytes)
    digest.joinToString(":") { byte -> "%02X".format(byte) }
}.getOrNull()

suspend fun attemptAutoSignIn(
    context: Context,
    auth: FirebaseAuth = Firebase.auth,
    onDiagnosticError: (String) -> Unit = {}
): FirebaseUser? {
    auth.currentUser?.let { return it }
    val activity = context.findActivity() ?: return null
    val serverClientId = resolveServerClientId(activity) ?: return null

    return try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(serverClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            auth.signInWithCredential(firebaseCredential).await().user
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Silent Google sign-in cancelled: ${e.message}", e)
        null
    } catch (e: NoCredentialException) {
        Log.d(AUTH_TAG, "Silent Google sign-in skipped (no authorized account): ${e.message}")
        null
    } catch (e: GetCredentialException) {
        val sha1 = getAppSigningSha1(activity) ?: "unknown"
        val detail = "${e.type}: ${e.message ?: "no details"} (SHA-1: $sha1)"
        Log.w(AUTH_TAG, "Silent Google sign-in credential error: $detail", e)
        onDiagnosticError("Auto sign-in failed — $detail")
        null
    } catch (e: Exception) {
        val sha1 = getAppSigningSha1(activity) ?: "unknown"
        val detail = "${e.javaClass.simpleName}: ${e.message ?: "no details"} (SHA-1: $sha1)"
        Log.w(AUTH_TAG, "Silent Google sign-in failed: $detail", e)
        onDiagnosticError("Auto sign-in failed — $detail")
        null
    }
}

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data class Cancelled(val diagnosticNote: String? = null) : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

suspend fun signInWithGoogleButton(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
): GoogleSignInResult {
    val activity = context.findActivity()
        ?: return GoogleSignInResult.Error("Unable to open sign-in screen from this context.")
    val serverClientId = resolveServerClientId(activity)
        ?: return GoogleSignInResult.Error(
            "Google Sign-In is not configured yet for this build."
        )

    return try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val result = credentialManager.getCredential(activity, request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            val user = auth.signInWithCredential(firebaseCredential).await().user
            if (user != null) {
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("Sign-in succeeded but no user profile was returned.")
            }
        } else {
            GoogleSignInResult.Error("Unexpected credential type returned by Google.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        val rawMessage = e.message.orEmpty().trim()
        val sha1 = getAppSigningSha1(activity) ?: "unknown"
        Log.w(AUTH_TAG, "Google sign-in interrupted: $rawMessage (SHA-1: $sha1)", e)
        val isUserCancel = rawMessage.isBlank() ||
            rawMessage.contains("cancel", ignoreCase = true) ||
            rawMessage.contains("dismiss", ignoreCase = true)
        if (isUserCancel) {
            val reason = rawMessage.ifBlank { "No error details returned" }
            GoogleSignInResult.Cancelled(
                diagnosticNote = "Sign-in cancelled ($reason). APK SHA-1: $sha1"
            )
        } else {
            GoogleSignInResult.Error(
                "Google Sign-In failed: $rawMessage\nAPK SHA-1: $sha1"
            )
        }
    } catch (e: GetCredentialException) {
        val sha1 = getAppSigningSha1(activity) ?: "unknown"
        Log.w(AUTH_TAG, "Google sign-in credential error (${e.type})", e)
        GoogleSignInResult.Error(
            "${e.message ?: "Google Sign-In failed."}\n(${e.type} · SHA-1: $sha1)"
        )
    } catch (e: Exception) {
        val sha1 = getAppSigningSha1(activity) ?: "unknown"
        Log.e(AUTH_TAG, "Google sign-in failed", e)
        GoogleSignInResult.Error(
            "${e.message ?: "Could not complete Google Sign-In."}\n(${e.javaClass.simpleName} · SHA-1: $sha1)"
        )
    }
}

suspend fun signOutGoogle(
    context: Context,
    auth: FirebaseAuth = Firebase.auth,
    beforeFirebaseSignOut: suspend () -> Unit = {}
) {
    withContext(NonCancellable) {
        try {
            beforeFirebaseSignOut()
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Pre-sign-out cleanup failed", e)
        }
        try {
            CredentialManager.create(context.applicationContext)
                .clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Clearing Credential Manager state failed", e)
        }
        auth.signOut()
    }
}

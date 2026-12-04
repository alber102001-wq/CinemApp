package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.example.R
import com.example.data.awaitTask
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface GoogleAuthOutcome {
    data object Success : GoogleAuthOutcome
    data object Cancelled : GoogleAuthOutcome
    data class Error(val message: String) : GoogleAuthOutcome
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object GoogleAuthHelper {
    private const val TAG = "GoogleAuthHelper"

    suspend fun attemptAutoSignIn(context: Context): Boolean {
        val credentialManager = CredentialManager.create(context)
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return false
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return withTimeoutOrNull(4_500L) {
            try {
                val result = credentialManager.getCredential(context, request)
                val cred = result.credential
                if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)
                    Firebase.auth.signInWithCredential(firebaseCred).awaitTask()
                    true
                } else {
                    false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoCredentialException) {
                Log.d(TAG, "No saved Google credentials for auto sign-in.")
                false
            } catch (e: Exception) {
                Log.d(TAG, "Auto sign-in skipped: ${e.message}")
                false
            }
        } ?: false
    }

    suspend fun signInWithGoogle(activityContext: Context): GoogleAuthOutcome {
        val credentialManager = CredentialManager.create(activityContext)
        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Missing default_web_client_id resource", e)
            return GoogleAuthOutcome.Error("Falta la configuración de Google Sign-In en la app.")
        }
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()
        val startMs = System.currentTimeMillis()
        return try {
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).awaitTask()
                GoogleAuthOutcome.Success
            } else {
                GoogleAuthOutcome.Error("Credencial de Google no reconocida.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val elapsedMs = System.currentTimeMillis() - startMs
            Log.w(TAG, "Google Sign-In cancelled or dismissed after ${elapsedMs}ms: ${e.message}", e)
            if (elapsedMs < 500L) {
                GoogleAuthOutcome.Error(
                    if (BuildConfig.DEBUG) {
                        "Google Play Services cerró o rechazó el inicio de sesión (${e.message ?: "error de configuración o firma"}). " +
                            "Si estás probando un APK exportado/Release en tu teléfono, la firma de ese APK no está autorizada en Firebase."
                    } else {
                        "No se pudo completar el inicio de sesión con Google. Inténtalo de nuevo."
                    }
                )
            } else {
                GoogleAuthOutcome.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials found on device", e)
            GoogleAuthOutcome.Error(
                "No se encontró ninguna cuenta de Google disponible en este dispositivo."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during Google Sign-In: ${e.type} / ${e.message}", e)
            GoogleAuthOutcome.Error(
                "Error de Google Sign-In (${e.type.substringAfterLast('.')}): ${e.localizedMessage ?: "revisa Google Play Services y la firma del APK"}."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google signInWithCredential failed", e)
            GoogleAuthOutcome.Error(e.localizedMessage ?: "Error al iniciar sesión con Google.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }.onFailure {
                Log.w(TAG, "Failed to clear credential state on sign out", it)
            }
            Firebase.auth.signOut()
        }
    }
}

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
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleSignInHelper"

class GoogleSignInHelper(private val activityContext: Context) {

    private val credentialManager = CredentialManager.create(activityContext)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun webClientId(): String = activityContext.getString(R.string.default_web_client_id)

    suspend fun attemptAutoSignIn(): Result<FirebaseUser?> {
        auth.currentUser?.let { return Result.success(it) }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId())
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            handleCredential(result.credential)
        } catch (_: NoCredentialException) {
            if (BuildConfig.DEBUG) Log.d(TAG, "No previously authorized Google credential found for silent sign-in.")
            Result.success(null)
        } catch (_: GetCredentialCancellationException) {
            Result.success(null)
        } catch (e: GetCredentialException) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Auto sign-in unavailable: ${e.type}")
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Auto sign-in skipped: ${e.javaClass.simpleName}")
            Result.success(null)
        }
    }

    suspend fun signInWithGoogle(): Result<FirebaseUser> {
        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId())
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val user = handleCredential(result.credential).getOrThrow()
                ?: return Result.failure(IllegalStateException("Google Sign-In did not return a Firebase user."))
            Result.success(user)
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Sign-in cancelled."))
        } catch (e: GetCredentialException) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Google Sign-In failed: ${e.type}", e)
            Result.failure(IllegalStateException("Google Sign-In failed. Please verify your Google account and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "Unexpected sign-in error", e)
            Result.failure(IllegalStateException("Unable to complete Google Sign-In. Please try again."))
        }
    }

    private suspend fun handleCredential(credential: androidx.credentials.Credential): Result<FirebaseUser?> {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCred).await()
            return Result.success(authResult.user)
        }
        return Result.failure(IllegalStateException("Unsupported credential type returned."))
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                auth.signOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Sign-out cleanup warning: ${e.message}")
            }
        }
    }
}

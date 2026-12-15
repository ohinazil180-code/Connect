package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val roomDb: AppDatabase,
    private val prefsRepo: PreferencesRepository,
    private val rtdbRepo: RealtimePresenceRepository? = null
) {
    private val auth = Firebase.auth
    val currentUser: FirebaseUser? get() = auth.currentUser

    fun checkPendingOAuthResult(
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        val pending = auth.pendingAuthResult ?: return
        scope.launch {
            try {
                pending.await()
                if (auth.currentUser != null) {
                    onAuthSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Pending OAuth result failed: ${e.message}", e)
                onAuthError(formatAuthError(e))
            }
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onShowGoogleBrowserFallback: () -> Unit = {}
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            startGoogleWebOAuth(activity, onAuthSuccess, onAuthError, scope)
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    // Unexpected credential shape: fall back cleanly to Firebase Web OAuth
                    startGoogleWebOAuth(activity, onAuthSuccess, onAuthError, scope)
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Credential Manager Google Sign-In cancelled or rejected: ${e.message}", e)
                // On APKs built in CI with a different debug keystore SHA-1, Play Services often cancels
                // immediately after account selection. Surface a 1-tap Web OAuth fallback instead of failing silently.
                onShowGoogleBrowserFallback()
            } catch (e: GetCredentialException) {
                Log.w("Auth", "Credential Manager failed (${e.type}), falling back to Google Web OAuth", e)
                startGoogleWebOAuth(activity, onAuthSuccess, onAuthError, scope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(formatAuthError(e))
            }
        }
    }

    fun startGoogleWebOAuth(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        startOAuthProviderSignIn(
            context = context,
            providerId = "google.com",
            scopes = listOf("email", "profile"),
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            scope = scope
        )
    }

    fun signInWithGitHub(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        startOAuthProviderSignIn(
            context = context,
            providerId = "github.com",
            scopes = listOf("user:email", "read:user"),
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            scope = scope
        )
    }

    private fun startOAuthProviderSignIn(
        context: Context,
        providerId: String,
        scopes: List<String>,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to open sign-in screen without an Activity context.")
            return
        }
        scope.launch {
            try {
                val pending = auth.pendingAuthResult
                if (pending != null) {
                    pending.await()
                    if (auth.currentUser != null) {
                        onAuthSuccess()
                        return@launch
                    }
                }
                val provider = OAuthProvider.newBuilder(providerId)
                    .setScopes(scopes)
                    .build()
                auth.startActivityForSignInWithProvider(activity, provider).await()
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("Sign-in did not complete. Please try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "OAuth ($providerId) sign-in error", e)
                onAuthError(formatAuthError(e, providerId))
            }
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        return try {
            auth.signInWithEmailAndPassword(cleanEmail, password).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Email sign-in error", e)
            Result.failure(IllegalStateException(formatAuthError(e)))
        }
    }

    suspend fun signUpWithEmail(displayName: String, email: String, password: String): Result<Unit> {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Display name must be at least 2 characters."))
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        return try {
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: auth.currentUser
            if (user != null) {
                try {
                    val profileUpdates = userProfileChangeRequest {
                        this.displayName = cleanName.take(40)
                    }
                    user.updateProfile(profileUpdates).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Email sign-up error", e)
            Result.failure(IllegalStateException(formatAuthError(e)))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please enter your email address first."))
        }
        return try {
            auth.sendPasswordResetEmail(cleanEmail).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(formatAuthError(e)))
        }
    }

    private fun formatAuthError(e: Exception, providerId: String? = null): String {
        return when (e) {
            is FirebaseNetworkException -> "No internet connection. Check your network and try again."
            is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
            is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
            is FirebaseAuthInvalidUserException -> "No account found with this email."
            is FirebaseAuthUserCollisionException -> "An account already exists with this email. Sign in using your existing method."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> if (providerId == "github.com") {
                    "GitHub sign-in is not yet enabled in Firebase Authentication Console."
                } else {
                    "This sign-in method is not enabled in Firebase Authentication Console."
                }
                "ERROR_WEB_CONTEXT_CANCELED" -> "Sign-in browser tab was closed before finishing."
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    "This email is already linked with another sign-in method. Use that method to log in."
                else -> e.localizedMessage ?: "Authentication failed. Please try again."
            }
            else -> e.localizedMessage ?: "Authentication failed. Please try again."
        }
    }

    suspend fun signOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            val uid = auth.currentUser?.uid
            rtdbRepo?.stopPresenceTracking()
            if (!uid.isNullOrBlank()) {
                try {
                    rtdbRepo?.setOnlineState(uid, false)
                } catch (_: Exception) {
                }
                try {
                    db.collection("users").document(uid).update("online", false).await()
                    db.collection("userDirectory").document(uid).update("online", false).await()
                } catch (_: Exception) {
                }
            }
            try {
                roomDb.clearUserSessionData()
            } catch (_: Exception) {
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun deleteAccount(credentialManager: CredentialManager): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return withContext(NonCancellable) {
            try {
                rtdbRepo?.stopPresenceTracking()
                try {
                    db.collection("userDirectory").document(uid).delete().await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, "userDirectory/$uid")
                }
                try {
                    db.collection("users").document(uid).delete().await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, "users/$uid")
                }
                roomDb.clearUserSessionData()
                prefsRepo.clearAll()
                user.delete().await()
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (_: Exception) {
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}

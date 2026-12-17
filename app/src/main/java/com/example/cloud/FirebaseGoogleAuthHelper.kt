package com.example.cloud

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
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

tailrec fun Context?.findComponentActivity(): ComponentActivity? = when (this) {
  is ComponentActivity -> this
  is ContextWrapper -> baseContext.findComponentActivity()
  else -> null
}

object FirebaseGoogleAuthHelper {
  private fun ensureFirebaseInitialized(context: Context?) {
    if (context != null) {
      val appCtx = context.applicationContext ?: context
      if (com.google.firebase.FirebaseApp.getApps(appCtx).isEmpty()) {
        runCatching { com.google.firebase.FirebaseApp.initializeApp(appCtx) }
      }
    }
  }

  private fun getWebClientId(context: Context): String {
    return runCatching {
      val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
      if (resId != 0) context.getString(resId) else "1063857312-gng6uk068srg6qf9n5ijefmistni8ajc.apps.googleusercontent.com"
    }.getOrElse {
      "1063857312-gng6uk068srg6qf9n5ijefmistni8ajc.apps.googleusercontent.com"
    }
  }

  fun currentUser(context: Context? = null): FirebaseUser? {
    ensureFirebaseInitialized(context)
    return runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
  }

  suspend fun signInInteractiveWithGoogle(context: Context): Result<FirebaseUser> {
    ensureFirebaseInitialized(context)
    val activity = context.findComponentActivity()
      ?: return Result.failure(IllegalStateException("Google Sign-In requires an active screen context."))

    return try {
      val webClientId = getWebClientId(context)
      val option = GetSignInWithGoogleOption.Builder(webClientId).build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

      val credentialManager = CredentialManager.create(activity)
      val result = credentialManager.getCredential(activity, request)
      val credential = result.credential

      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleId = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(googleId.idToken, null)
        val authResult = FirebaseAuth.getInstance().signInWithCredential(authCredential).await()
        val user = authResult.user
        if (user != null) {
          Result.success(user)
        } else {
          Result.failure(IllegalStateException("Firebase returned a null user after Google credential sign-in."))
        }
      } else {
        Result.failure(IllegalStateException("Unsupported credential type returned from Credential Manager."))
      }
    } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
      android.util.Log.w("Auth", "Interactive Google Sign-In cancelled or unavailable.", e)
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      android.util.Log.w("Auth", "Interactive Google Sign-In failed.", e)
      Result.failure(e)
    }
  }

  suspend fun trySilentGoogleSignIn(context: Context): Result<FirebaseUser> {
    ensureFirebaseInitialized(context)
    val existing = currentUser(context)
    if (existing != null) return Result.success(existing)

    val activity = context.findComponentActivity()
      ?: return Result.failure(IllegalStateException("No activity context available."))

    return try {
      val webClientId = getWebClientId(context)
      val option = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

      val result = CredentialManager.create(activity).getCredential(activity, request)
      val credential = result.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleId = GoogleIdTokenCredential.createFrom(credential.data)
        val authCredential = GoogleAuthProvider.getCredential(googleId.idToken, null)
        val user = FirebaseAuth.getInstance().signInWithCredential(authCredential).await().user
        if (user != null) Result.success(user) else Result.failure(IllegalStateException("No Firebase user"))
      } else {
        Result.failure(IllegalStateException("No Google ID credential available"))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun signOutSafely(context: Context) {
    ensureFirebaseInitialized(context)
    withContext(NonCancellable) {
      try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
      } catch (_: Exception) {
      }
      try {
        FirebaseAuth.getInstance().signOut()
      } catch (_: Exception) {
      }
    }
  }
}

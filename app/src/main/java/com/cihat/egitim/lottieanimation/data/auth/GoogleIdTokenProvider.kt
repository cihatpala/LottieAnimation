package com.cihat.egitim.lottieanimation.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.withTimeoutOrNull

/** Shows the Google account picker. [webClientId] is generated from google-services.json. */
class GoogleIdTokenProvider(
    private val appContext: Context,
    private val webClientId: String
) {
    /** @param activityContext the picker is drawn over this activity */
    suspend fun requestToken(activityContext: Context): String {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val credential = try {
            CredentialManager.create(appContext).getCredential(activityContext, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw AppError.Cancelled(e)
        } catch (e: NoCredentialException) {
            throw AppError.NoGoogleAccount(e)
        } catch (e: GetCredentialException) {
            throw AppError.Unknown(e)
        }
        if (credential !is CustomCredential ||
            credential.type !in setOf(
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL
            )
        ) throw AppError.Unknown()
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Must never hold up signing out, so it gives up quickly on a phone that does not answer. */
    suspend fun clear() {
        try {
            withTimeoutOrNull(CLEAR_TIMEOUT_MS) {
                CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
            }
        } catch (_: ClearCredentialException) {
            // Only affects which account is suggested next time.
        }
    }

    private companion object {
        const val CLEAR_TIMEOUT_MS = 3_000L
    }
}

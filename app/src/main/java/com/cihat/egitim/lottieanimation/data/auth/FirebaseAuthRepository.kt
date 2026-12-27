package com.cihat.egitim.lottieanimation.data.auth

import android.content.Context
import com.cihat.egitim.lottieanimation.data.remote.firebaseCall
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val google: GoogleIdTokenProvider
) : AuthRepository {

    private val _user = MutableStateFlow(auth.currentUser?.toAccount())
    override val user: StateFlow<UserAccount?> = _user

    init {
        auth.addAuthStateListener { _user.value = it.currentUser?.toAccount() }
    }

    override suspend fun signInWithGoogle(activityContext: Context) = firebaseCall {
        val token = google.requestToken(activityContext)
        auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        Unit
    }

    override suspend fun signIn(email: String, password: String) = firebaseCall {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Unit
    }

    override suspend fun register(name: String, email: String, password: String) = firebaseCall {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
        updateName(name)
    }

    override suspend fun sendPasswordReset(email: String) = firebaseCall {
        auth.setLanguageCode("tr")
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    override suspend fun updateName(name: String) = firebaseCall {
        val current = auth.currentUser ?: throw AppError.NotSignedIn()
        current.updateProfile(userProfileChangeRequest { displayName = name.trim().take(Limits.NAME) }).await()
        // The state listener does not fire for profile changes.
        _user.value = auth.currentUser?.toAccount()
    }

    override suspend fun signOut() {
        auth.signOut()
        google.clear()
    }

    override suspend fun requireRecentLogin() {
        val last = auth.currentUser?.metadata?.lastSignInTimestamp ?: throw AppError.NotSignedIn()
        if (System.currentTimeMillis() - last > RECENT_LOGIN_MS) throw AppError.RecentLoginRequired()
    }

    override suspend fun deleteAccount() = firebaseCall {
        auth.currentUser?.delete()?.await()
        google.clear()
    }

    private fun FirebaseUser.toAccount() = UserAccount(
        uid = uid,
        name = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@').orEmpty(),
        email = email,
        photoUrl = photoUrl?.toString()
    )

    private companion object {
        /** Firebase refuses to delete an account after about five minutes. */
        const val RECENT_LOGIN_MS = 4 * 60 * 1000L
    }
}

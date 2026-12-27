package com.cihat.egitim.lottieanimation.data.remote

import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code

fun Throwable.toAppError(): AppError = when (this) {
    is AppError -> this
    is FirebaseNetworkException -> AppError.Offline(this)
    // Subclass of FirebaseAuthInvalidCredentialsException, so it has to come first.
    is FirebaseAuthWeakPasswordException -> AppError.WeakPassword(this)
    is FirebaseAuthInvalidCredentialsException ->
        if (errorCode == "ERROR_INVALID_EMAIL") AppError.InvalidEmail(this) else AppError.InvalidCredentials(this)
    is FirebaseAuthInvalidUserException -> AppError.InvalidCredentials(this)
    is FirebaseAuthUserCollisionException -> AppError.EmailInUse(this)
    is FirebaseAuthRecentLoginRequiredException -> AppError.RecentLoginRequired(this)
    is FirebaseFirestoreException -> when (code) {
        Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> AppError.Offline(this)
        Code.PERMISSION_DENIED, Code.UNAUTHENTICATED -> AppError.PermissionDenied(this)
        // The database, or an index it needs, has not been created in the Firebase console yet.
        Code.NOT_FOUND, Code.FAILED_PRECONDITION -> AppError.ServiceNotReady(this)
        else -> AppError.Unknown(this)
    }
    else -> AppError.Unknown(this)
}

/** Runs a Firebase call and turns its failures into [AppError]. Cancellation passes through. */
suspend inline fun <T> firebaseCall(block: () -> T): T = try {
    block()
} catch (e: kotlin.coroutines.cancellation.CancellationException) {
    throw e
} catch (e: Exception) {
    throw e.toAppError()
}

package com.cihat.egitim.lottieanimation.domain.model

/** Failures the user can understand and act on. The UI maps each one to a message. */
sealed class AppError(cause: Throwable? = null) : Exception(cause) {
    class Offline(cause: Throwable? = null) : AppError(cause)
    class NotSignedIn : AppError()
    class InvalidCredentials(cause: Throwable? = null) : AppError(cause)
    class EmailInUse(cause: Throwable? = null) : AppError(cause)
    class WeakPassword(cause: Throwable? = null) : AppError(cause)
    class InvalidEmail(cause: Throwable? = null) : AppError(cause)
    class RecentLoginRequired(cause: Throwable? = null) : AppError(cause)
    class NoGoogleAccount(cause: Throwable? = null) : AppError(cause)
    class Cancelled(cause: Throwable? = null) : AppError(cause)
    class PermissionDenied(cause: Throwable? = null) : AppError(cause)
    class NotFound(cause: Throwable? = null) : AppError(cause)
    class ServiceNotReady(cause: Throwable? = null) : AppError(cause)
    class TooLarge : AppError()
    class NothingToShare : AppError()
    class Unknown(cause: Throwable? = null) : AppError(cause)
}

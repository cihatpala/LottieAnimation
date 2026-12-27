package com.cihat.egitim.lottieanimation.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.AppError
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** One line messages for the snackbar. Shared by all screens so they survive navigation. */
class Messages {
    private val channel = Channel<String>(Channel.BUFFERED)
    val flow = channel.receiveAsFlow()

    fun show(text: String) {
        channel.trySend(text)
    }

    fun show(error: AppError) {
        if (error !is AppError.Cancelled) show(error.userMessage())
    }
}

fun Throwable.asAppError(): AppError = this as? AppError ?: AppError.Unknown(this)

fun AppError.userMessage(): String = when (this) {
    is AppError.Offline -> "İnternet bağlantını kontrol et"
    is AppError.NotSignedIn -> "Bunun için giriş yapmalısın"
    is AppError.InvalidCredentials -> "E-posta veya şifre hatalı"
    is AppError.EmailInUse -> "Bu e-posta ile zaten bir hesap var"
    is AppError.WeakPassword -> "Şifre en az 6 karakter olmalı"
    is AppError.InvalidEmail -> "Geçerli bir e-posta yaz"
    is AppError.RecentLoginRequired -> "Güvenlik için çıkış yapıp yeniden giriş yap, sonra tekrar dene"
    is AppError.NoGoogleAccount -> "Bu cihazda kullanılabilir bir Google hesabı yok"
    is AppError.Cancelled -> "İptal edildi"
    is AppError.PermissionDenied -> "Bu işlem için iznin yok"
    is AppError.NotFound -> "Bu içerik artık yok"
    is AppError.ServiceNotReady -> "Paylaşım sunucusu henüz hazır değil"
    is AppError.TooLarge -> "İçerik çok büyük, daha küçük quizlere böl"
    is AppError.NothingToShare -> "Paylaşmak için en az bir soru gerekli"
    is AppError.Unknown -> "Bir şeyler ters gitti, tekrar dene"
}

/** Runs [block] and shows its failure. [onError] is for resetting loading flags. */
fun ViewModel.launchWithMessages(
    messages: Messages,
    onError: (AppError) -> Unit = {},
    block: suspend () -> Unit
): Job = viewModelScope.launch {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = e.asAppError()
        messages.show(error)
        onError(error)
    }
}

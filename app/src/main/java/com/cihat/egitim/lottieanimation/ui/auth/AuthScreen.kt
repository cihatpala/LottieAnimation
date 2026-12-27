package com.cihat.egitim.lottieanimation.ui.auth

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.cihat.egitim.lottieanimation.R
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

enum class AuthMode { SIGN_IN, REGISTER, RESET }

data class AuthState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val isBusy: Boolean = false
) {
    val canSubmit: Boolean
        get() = !isBusy && email.isNotBlank() && when (mode) {
            AuthMode.SIGN_IN -> password.isNotEmpty()
            AuthMode.REGISTER -> password.isNotEmpty() && name.isNotBlank()
            AuthMode.RESET -> true
        }
}

class AuthViewModel(private val auth: AuthRepository, private val messages: Messages) : ViewModel() {
    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state

    fun edit(change: (AuthState) -> AuthState) = _state.update(change)

    fun signInWithGoogle(activity: Context, onDone: () -> Unit) = run {
        auth.signInWithGoogle(activity)
        onDone()
    }

    fun submit(onDone: () -> Unit) {
        val s = _state.value
        if (!s.canSubmit) return
        run {
            when (s.mode) {
                AuthMode.SIGN_IN -> { auth.signIn(s.email, s.password); onDone() }
                AuthMode.REGISTER -> { auth.register(s.name, s.email, s.password); onDone() }
                AuthMode.RESET -> {
                    auth.sendPasswordReset(s.email)
                    messages.show("Bu adresle bir hesap varsa şifre yenileme bağlantısı gönderildi")
                    _state.update { it.copy(mode = AuthMode.SIGN_IN) }
                }
            }
        }
    }

    private fun run(block: suspend () -> Unit) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true) }
        launchWithMessages(messages) {
            try {
                block()
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }
}

@Composable
fun AuthScreen(
    state: AuthState,
    onEdit: ((AuthState) -> AuthState) -> Unit,
    onGoogle: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val title = when (state.mode) {
        AuthMode.SIGN_IN -> "Giriş yap"
        AuthMode.REGISTER -> "Kaydol"
        AuthMode.RESET -> "Şifreni yenile"
    }
    AppScaffold(title = title, onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.knowledge_logo),
                contentDescription = null,
                modifier = Modifier.size(120.dp),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground)
            )
            Text(
                if (state.mode == AuthMode.RESET) "E-posta adresini yaz, sana yeni şifre belirleyebileceğin bir bağlantı gönderelim."
                else "Giriş yapınca quizlerin yedeklenir ve başka cihazlarda kaldığın yerden devam edersin.",
                textAlign = TextAlign.Center
            )
            if (state.mode != AuthMode.RESET) {
                OutlinedButton(onClick = onGoogle, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(painterResource(R.drawable.ic_google_logo), contentDescription = null, tint = Color.Unspecified)
                    Spacer(Modifier.width(8.dp))
                    Text("Google ile devam et")
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(Modifier.weight(1f))
                    Text("veya")
                    HorizontalDivider(Modifier.weight(1f))
                }
            }
            if (state.mode == AuthMode.REGISTER) {
                Field("Ad", state.name, Icons.Default.Person, KeyboardType.Text) { v -> onEdit { it.copy(name = v.take(Limits.NAME)) } }
            }
            Field("E-posta", state.email, Icons.Default.Email, KeyboardType.Email) { v -> onEdit { it.copy(email = v) } }
            if (state.mode != AuthMode.RESET) PasswordField(state.password) { v -> onEdit { it.copy(password = v) } }

            Button(onClick = onSubmit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                if (state.isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (state.mode == AuthMode.RESET) "Bağlantı gönder" else title)
            }
            when (state.mode) {
                AuthMode.SIGN_IN -> {
                    ModeLink("Şifremi unuttum") { onEdit { it.copy(mode = AuthMode.RESET) } }
                    ModeLink("Hesabın yok mu? Kaydol") { onEdit { it.copy(mode = AuthMode.REGISTER) } }
                }
                AuthMode.REGISTER -> ModeLink("Hesabın var mı? Giriş yap") { onEdit { it.copy(mode = AuthMode.SIGN_IN) } }
                AuthMode.RESET -> ModeLink("Girişe dön") { onEdit { it.copy(mode = AuthMode.SIGN_IN) } }
            }
        }
    }
}

@Composable
private fun ModeLink(text: String, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text) }

@Composable
private fun Field(label: String, value: String, icon: ImageVector, type: KeyboardType, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text("Şifre") },
        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Şifreyi gizle" else "Şifreyi göster"
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )
}

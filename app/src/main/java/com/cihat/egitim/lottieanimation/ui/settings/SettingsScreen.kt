package com.cihat.egitim.lottieanimation.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.data.repository.AccountManager
import com.cihat.egitim.lottieanimation.domain.model.Profile
import com.cihat.egitim.lottieanimation.domain.model.ThemeMode
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.SettingsRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.domain.repository.SyncStatus
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.common.userMessage
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.Avatar
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.relativeTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class SettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val user: UserAccount? = null,
    val sync: SyncStatus = SyncStatus.SignedOut,
    val isBusy: Boolean = false
)

class SettingsViewModel(
    auth: AuthRepository,
    private val settings: SettingsRepository,
    private val account: AccountManager,
    private val messages: Messages
) : ViewModel() {
    private val busy = MutableStateFlow(false)

    val state: StateFlow<SettingsState> = combine(settings.themeMode, auth.user, account.status, busy, ::SettingsState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    fun setTheme(mode: ThemeMode) = launchWithMessages(messages) { settings.setThemeMode(mode) }
    fun sync() = launchWithMessages(messages) { account.syncNow() }
    fun signOut() = whileBusy { account.signOut() }
    fun deleteAccount() = whileBusy {
        account.deleteAccount()
        messages.show("Hesabın silindi")
    }

    private fun whileBusy(block: suspend () -> Unit) {
        if (busy.value) return
        busy.value = true
        launchWithMessages(messages) {
            try {
                block()
            } finally {
                busy.value = false
            }
        }
    }
}

data class SettingsActions(
    val onBack: () -> Unit,
    val onTheme: (ThemeMode) -> Unit,
    val onSync: () -> Unit,
    val onBlockedUsers: () -> Unit,
    val onSignOut: () -> Unit,
    val onDeleteAccount: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: SettingsState, actions: SettingsActions) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    AppScaffold(title = "Ayarlar", onBack = actions.onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = state.themeMode == mode,
                            onClick = { actions.onTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size)
                        ) {
                            Text(
                                when (mode) {
                                    ThemeMode.LIGHT -> "Açık"
                                    ThemeMode.DARK -> "Koyu"
                                    ThemeMode.SYSTEM -> "Sistem"
                                }
                            )
                        }
                    }
                }
            }
            if (state.user != null) {
                HorizontalDivider()
                SettingRow(Icons.Default.Sync, "Şimdi eşitle", syncText(state.sync), !state.isBusy, onClick = actions.onSync)
                SettingRow(Icons.Default.Block, "Engellenen kişiler", null, !state.isBusy, onClick = actions.onBlockedUsers)
                SettingRow(Icons.AutoMirrored.Filled.Logout, "Çıkış yap", state.user.email, !state.isBusy) { confirmSignOut = true }
                SettingRow(Icons.Default.DeleteForever, "Hesabımı sil", "Quizlerin ve paylaşımların dahil", !state.isBusy) { confirmDelete = true }
            }
        }
    }
    if (confirmSignOut) SignOutDialog(actions.onSignOut) { confirmSignOut = false }
    if (confirmDelete) {
        ConfirmDialog(
            "Hesabını sil",
            "Hesabın, quizlerin, ilerlemen, paylaşımların ve yorumların kalıcı olarak silinir. Bu işlem geri alınamaz.",
            "Kalıcı olarak sil",
            onConfirm = actions.onDeleteAccount,
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun SignOutDialog(onSignOut: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    "Çıkış yap", "Quizlerin hesabında kalır, aynı hesapla girince geri gelir.", "Çıkış yap",
    onConfirm = onSignOut, onDismiss = onDismiss
)

private fun syncText(status: SyncStatus): String = when (status) {
    SyncStatus.SignedOut -> "Giriş yapılmadı"
    SyncStatus.Running -> "Eşitleniyor…"
    is SyncStatus.Synced -> "Son eşitleme: ${relativeTime(status.at)}"
    is SyncStatus.Failed -> "Eşitlenemedi: ${status.error.userMessage()}"
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, detail: String?, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = detail?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    )
}

class BlockedUsersViewModel(private val social: SocialRepository, private val messages: Messages) : ViewModel() {
    private val _users = MutableStateFlow<List<Profile>?>(null)
    val users: StateFlow<List<Profile>?> = _users

    init {
        launchWithMessages(messages, onError = { _users.value = emptyList() }) { _users.value = social.blockedUsers() }
    }

    fun unblock(uid: String) = launchWithMessages(messages) {
        social.setBlocked(uid, false)
        _users.update { list -> list?.filter { it.uid != uid } }
    }
}

@Composable
fun BlockedUsersScreen(users: List<Profile>?, onUnblock: (String) -> Unit, onBack: () -> Unit) {
    AppScaffold(title = "Engellenen kişiler", onBack = onBack) {
        when {
            users == null -> LoadingBox()
            users.isEmpty() -> EmptyState(Icons.Default.Block, "Kimseyi engellemedin", "Engellediğin kişiler burada görünür.")
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(users, key = { it.uid }) { user ->
                    val name = user.name.ifBlank { "Silinmiş hesap" }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name, user.photoUrl, 40.dp)
                        Text(name, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        TextButton(onClick = { onUnblock(user.uid) }) { Text("Engeli kaldır") }
                    }
                }
            }
        }
    }
}

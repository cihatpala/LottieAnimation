package com.cihat.egitim.lottieanimation.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.LibraryStats
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.Profile
import com.cihat.egitim.lottieanimation.ui.common.userMessage
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.Avatar
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.OverflowMenu
import com.cihat.egitim.lottieanimation.ui.components.PostActions
import com.cihat.egitim.lottieanimation.ui.components.ReportDialog
import com.cihat.egitim.lottieanimation.ui.components.postItems

data class ProfileActions(
    val onBack: (() -> Unit)?,
    val onMenu: (() -> Unit)?,
    val onSignIn: () -> Unit,
    val onRetry: () -> Unit,
    val onFollow: () -> Unit,
    val onBlock: (Boolean) -> Unit,
    val onReport: (String) -> Unit,
    val onSave: (String, String) -> Unit,
    val onLoadMore: () -> Unit
)

@Composable
fun ProfileScreen(state: ProfileState, posts: PostActions, actions: ProfileActions) {
    var editing by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val details = state.details
    // One's own page is useful offline too, so it falls back to what the phone knows.
    val profile = details.profile ?: state.me?.takeIf { state.isMine }?.let { Profile(it.uid, it.name, it.photoUrl) }

    AppScaffold(
        title = if (state.isMine) "Profilim" else profile?.name.orEmpty(),
        onBack = actions.onBack,
        onMenu = actions.onMenu,
        actions = {
            if (!state.isMine && state.me != null && profile != null) {
                OverflowMenu(
                    listOf(
                        if (details.isBlocked) "Engeli kaldır" to { actions.onBlock(false) } else "Engelle" to { blocking = true },
                        "Bildir" to { reporting = true }
                    )
                )
            }
        }
    ) {
        when {
            state.isMine && state.me == null -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { StatsCard(state.stats) }
                item {
                    EmptyState(
                        Icons.Default.AccountCircle, "Giriş yapmadın",
                        "Hesap açınca quizlerin yedeklenir, diğer cihazlarında da görünür ve paylaşım yapabilirsin.",
                        modifier = Modifier.fillParentMaxHeight(0.6f), actionLabel = "Giriş yap veya kaydol", onAction = actions.onSignIn
                    )
                }
            }
            profile == null && details.error != null -> EmptyState(
                Icons.Default.CloudOff, "Profil açılamadı", details.error.userMessage(),
                actionLabel = "Tekrar dene", onAction = actions.onRetry
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    if (profile != null) Header(profile, state, actions, onEdit = { editing = true })
                }
                if (state.isMine) item(key = "stats") { StatsCard(state.stats) }
                item(key = "title") { Text("Paylaşımlar", style = MaterialTheme.typography.titleMedium) }
                val feed = state.feed
                when {
                    feed.posts.isNotEmpty() -> postItems(feed, posts, actions.onLoadMore)
                    feed.isLoading -> item(key = "loading") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                    }
                    else -> item(key = "none") {
                        Text(feed.error?.userMessage() ?: "Henüz paylaşım yok.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (editing && profile != null) EditDialog(profile, actions.onSave) { editing = false }
    if (blocking) {
        ConfirmDialog(
            "Kişiyi engelle", "Paylaşımlarını ve yorumlarını görmezsin. Seni takip edemez, paylaşımlarına yorum yazamaz.", "Engelle",
            onConfirm = { actions.onBlock(true) }, onDismiss = { blocking = false }
        )
    }
    if (reporting) ReportDialog(onReport = actions.onReport, onDismiss = { reporting = false })
}

@Composable
private fun Header(profile: Profile, state: ProfileState, actions: ProfileActions, onEdit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Avatar(profile.name, profile.photoUrl, 96.dp)
        Text(profile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (profile.bio.isNotBlank()) Text(profile.bio, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Number(profile.postCount, "paylaşım", Modifier.weight(1f))
            Number(profile.followerCount, "takipçi", Modifier.weight(1f))
            Number(profile.followingCount, "takip", Modifier.weight(1f))
        }
        when {
            state.isMine -> OutlinedButton(onClick = onEdit, enabled = state.details.profile != null) { Text("Profili düzenle") }
            state.me == null -> Button(onClick = actions.onSignIn) { Text("Takip et") }
            state.details.isBlocked -> OutlinedButton(onClick = { actions.onBlock(false) }) { Text("Engeli kaldır") }
            state.details.isFollowing -> OutlinedButton(onClick = actions.onFollow, enabled = !state.details.isBusy) { Text("Takip ediliyor") }
            else -> Button(onClick = actions.onFollow, enabled = !state.details.isBusy) { Text("Takip et") }
        }
    }
}

@Composable
private fun StatsCard(stats: LibraryStats) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Number(stats.quizCount, "quiz", Modifier.weight(1f))
            Number(stats.questionCount, "soru", Modifier.weight(1f))
            Number(stats.learnedCount, "ezberlendi", Modifier.weight(1f))
            Number(stats.dueCount, "tekrar", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Number(value: Int, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun EditDialog(profile: Profile, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var bio by rememberSaveable { mutableStateOf(profile.bio) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profili düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(Limits.NAME) }, label = { Text("Ad") }, singleLine = true)
                OutlinedTextField(bio, { bio = it.take(Limits.BIO) }, label = { Text("Hakkında") }, minLines = 3)
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onDismiss(); onSave(name, bio) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

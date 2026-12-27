package com.cihat.egitim.lottieanimation.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.domain.model.ShareDraft
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.icon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class ShareState(
    val type: PostType = PostType.QUIZ,
    val content: SharedContent? = null,
    val title: String = "",
    val description: String = "",
    val isPublishing: Boolean = false
) {
    /** Quizzes without questions are left out of a post. */
    val quizzes get() = content?.quizzes.orEmpty().filter { it.questions.isNotEmpty() }
    val questionCount get() = quizzes.sumOf { it.questions.size }
}

class ShareViewModel(
    private val library: LibraryRepository,
    private val social: SocialRepository,
    private val messages: Messages,
    type: PostType,
    id: String
) : ViewModel() {
    private val _state = MutableStateFlow(ShareState(type))
    val state: StateFlow<ShareState> = _state

    init {
        launchWithMessages(messages) {
            val content = if (type == PostType.QUIZ) library.quizContent(id) else library.categoryContent(id)
            val name = if (type == PostType.QUIZ) content.quizzes.firstOrNull()?.name
            else content.categories.firstOrNull { it.id == id }?.name
            _state.update { it.copy(content = content, title = name.orEmpty()) }
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value.take(Limits.NAME)) }
    fun setDescription(value: String) = _state.update { it.copy(description = value.take(Limits.DESCRIPTION)) }

    fun publish(onPublished: (String) -> Unit) {
        val current = _state.value
        val content = current.content ?: return
        if (current.isPublishing || current.title.isBlank()) return
        _state.update { it.copy(isPublishing = true) }
        launchWithMessages(messages, onError = { _state.update { it.copy(isPublishing = false) } }) {
            val id = social.publish(ShareDraft(current.type, current.title, current.description, content))
            messages.show("Paylaşıldı")
            onPublished(id)
        }
    }
}

@Composable
fun ShareScreen(
    state: ShareState,
    isSignedIn: Boolean,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onPublish: () -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit
) {
    AppScaffold(title = if (state.type == PostType.QUIZ) "Quizi paylaş" else "Kategoriyi paylaş", onBack = onBack) {
        when {
            !isSignedIn -> EmptyState(
                icon = Icons.Default.AccountCircle,
                title = "Paylaşmak için giriş yap",
                text = "Paylaşımların adınla Keşfet'te görünür.",
                actionLabel = "Giriş yap",
                onAction = onSignIn
            )
            state.content == null -> LoadingBox()
            state.questionCount == 0 -> EmptyState(
                icon = Icons.Default.Inbox,
                title = "Paylaşılacak soru yok",
                text = "Paylaşmak için en az bir soru ekle.",
                actionLabel = "Geri dön",
                onAction = onBack
            )
            else -> Column(
                modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(state.type.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("${state.quizzes.size} quiz, ${state.questionCount} soru", fontWeight = FontWeight.Bold)
                            if (state.type == PostType.CATEGORY) {
                                Text("${(state.content.categories.size - 1).coerceAtLeast(0)} alt kategori dahil")
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = state.title,
                    onValueChange = onTitle,
                    label = { Text("Başlık") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = onDescription,
                    label = { Text("Açıklama (isteğe bağlı)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Herkes görebilir ve kendi hesabına alabilir. Kutuların ve ilerlemen paylaşılmaz.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = onPublish,
                    enabled = !state.isPublishing && state.title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isPublishing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Paylaş")
                }
            }
        }
    }
}

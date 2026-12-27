package com.cihat.egitim.lottieanimation.ui.questions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.components.ActionTone
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.SwipeAction
import com.cihat.egitim.lottieanimation.ui.components.SwipeActions
import com.cihat.egitim.lottieanimation.ui.components.SwipeGroup
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class QuestionListState(
    val isLoading: Boolean = true,
    val quizName: String = "",
    val box: Int = 0,
    val questions: List<Question> = emptyList()
)

class QuestionListViewModel(
    private val library: LibraryRepository,
    private val messages: Messages,
    quizId: String,
    box: Int
) : ViewModel() {
    val state: StateFlow<QuestionListState> = combine(library.quiz(quizId), library.questions(quizId)) { quiz, questions ->
        QuestionListState(false, quiz?.name.orEmpty(), box, questions.filter { it.box == box })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuestionListState(box = box))

    fun delete(id: String) = launchWithMessages(messages) { library.deleteQuestion(id) }
}

@Composable
fun QuestionListScreen(
    state: QuestionListState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var deleting by remember { mutableStateOf<Question?>(null) }
    val group = remember { SwipeGroup() }
    AppScaffold(
        title = "${state.quizName} · Kutu ${state.box + 1}",
        onBack = onBack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Default.Add, contentDescription = "Soru ekle") },
                text = { Text("Soru ekle") }
            )
        }
    ) {
        when {
            state.isLoading -> LoadingBox()
            state.questions.isEmpty() -> EmptyState(
                icon = Icons.Default.Inbox,
                title = "Bu kutu boş",
                text = "Yeni soru ekleyebilir veya önceki kutudaki soruları bilerek buraya taşıyabilirsin."
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.questions, key = { it.id }) { question ->
                    Card(
                        modifier = Modifier.animateItem(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        SwipeActions(
                            key = question.id,
                            group = group,
                            endActions = listOf(
                                SwipeAction(Icons.Default.Edit, "Düzenle", ActionTone.TERTIARY) { onEdit(question.id) },
                                SwipeAction(Icons.Default.Delete, "Sil", ActionTone.ERROR) { deleting = question }
                            )
                        ) { QuestionContent(question, Modifier.clickable { onEdit(question.id) }) }
                    }
                }
            }
        }
    }
    deleting?.let { question ->
        ConfirmDialog(
            title = "Soruyu sil",
            text = question.text,
            confirmLabel = "Sil",
            onConfirm = { onDelete(question.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun QuestionContent(question: Question, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (question.topic.isNotBlank()) {
            Text(question.topic, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(question.text, fontWeight = FontWeight.Medium)
        if (question.isMultipleChoice) {
            question.options.forEachIndexed { i, option ->
                val correct = i == question.correctOption
                Text(
                    "${optionLetter(i)}) $option",
                    color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (correct) FontWeight.Bold else null
                )
            }
        } else {
            Text(question.answer, color = MaterialTheme.colorScheme.primary)
        }
    }
}

fun optionLetter(index: Int): Char = 'A' + index

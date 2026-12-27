package com.cihat.egitim.lottieanimation.ui.questions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.study.BulkCardParser
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EditorMode { CARD, MULTIPLE_CHOICE, BULK }

data class EditorState(
    val isNew: Boolean = true,
    val quizName: String = "",
    val boxCount: Int = 1,
    val questionCount: Int = 0,
    val topicSuggestions: List<String> = emptyList(),
    val mode: EditorMode = EditorMode.CARD,
    val text: String = "",
    val answer: String = "",
    val options: List<String> = listOf("", ""),
    val correctOption: Int = 0,
    val explanation: String = "",
    val topic: String = "",
    val box: Int = 0,
    val bulkText: String = "",
    val isSaving: Boolean = false
) {
    val drafts: List<QuestionDraft>
        get() = when (mode) {
            EditorMode.CARD -> listOf(QuestionDraft.card(text, answer, explanation, topic))
            EditorMode.MULTIPLE_CHOICE ->
                listOf(QuestionDraft.multipleChoice(text, options, correctOption, explanation, topic))
            EditorMode.BULK -> BulkCardParser.parse(bulkText).cards.map { it.copy(topic = topic.trim()) }
        }
    val hasRoom: Boolean get() = !isNew || questionCount + drafts.size <= Limits.QUESTIONS_PER_QUIZ
    val canSave: Boolean get() = !isSaving && drafts.isNotEmpty() && drafts.all { it.isValid } && hasRoom
}

class QuestionEditorViewModel(
    private val library: LibraryRepository,
    private val messages: Messages,
    private val quizId: String,
    private val questionId: String?,
    box: Int
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState(isNew = questionId == null, box = box))
    val state: StateFlow<EditorState> = _state

    init {
        viewModelScope.launch {
            questionId?.let { library.question(it) }?.let { q ->
                _state.update {
                    it.copy(
                        mode = if (q.isMultipleChoice) EditorMode.MULTIPLE_CHOICE else EditorMode.CARD,
                        text = q.text,
                        answer = q.answer,
                        options = q.options.ifEmpty { listOf("", "") },
                        correctOption = q.correctOption ?: 0,
                        explanation = q.explanation,
                        topic = q.topic,
                        box = q.box
                    )
                }
            }
            combine(library.quiz(quizId), library.categories, library.questions(quizId)) { quiz, categories, questions ->
                val children = CategoryTree.flatten(CategoryTree.build(categories))
                    .firstOrNull { it.first.id == quiz?.categoryId }?.first?.children.orEmpty()
                val topics = questions.map { it.topic }.filter { it.isNotBlank() } + children.map { it.name }
                Triple(quiz, questions.size, topics.distinct().take(MAX_SUGGESTIONS))
            }.collect { (quiz, count, topics) ->
                _state.update {
                    it.copy(
                        quizName = quiz?.name.orEmpty(),
                        boxCount = quiz?.boxCount ?: 1,
                        questionCount = count,
                        topicSuggestions = topics
                    )
                }
            }
        }
    }

    fun edit(change: (EditorState) -> EditorState) = _state.update(change)

    fun removeOption(index: Int) = _state.update { s ->
        val options = s.options.filterIndexed { i, _ -> i != index }
        val correct = if (s.correctOption > index) s.correctOption - 1 else s.correctOption
        s.copy(options = options, correctOption = correct.coerceIn(options.indices))
    }

    /** Saves and either leaves or clears the form for the next question. */
    fun save(onDone: (() -> Unit)?) {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isSaving = true) }
        launchWithMessages(messages, onError = { _state.update { it.copy(isSaving = false) } }) {
            val drafts = current.drafts
            if (questionId != null) library.updateQuestion(questionId, drafts.first())
            else library.addQuestions(quizId, drafts, current.box)
            if (onDone != null) {
                onDone()
            } else {
                messages.show(if (drafts.size == 1) "Soru eklendi" else "${drafts.size} soru eklendi")
                _state.update {
                    it.copy(
                        text = "", answer = "", options = it.options.map { "" }, correctOption = 0,
                        explanation = "", bulkText = "", isSaving = false
                    )
                }
            }
        }
    }

    private companion object {
        const val MAX_SUGGESTIONS = 12
    }
}

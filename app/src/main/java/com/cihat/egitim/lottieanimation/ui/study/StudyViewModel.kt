package com.cihat.egitim.lottieanimation.ui.study

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.study.StudySession
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class StudyState(
    val isLoading: Boolean = true,
    val question: Question? = null,
    val reversed: Boolean = false,
    val isAnswerVisible: Boolean = false,
    val chosenOption: Int? = null,
    val position: Int = 0,
    val total: Int = 0,
    val correct: Int = 0,
    val wrong: Int = 0,
    val isFinished: Boolean = false
) {
    /** Only cards can be asked backwards. */
    val prompt: String get() = question?.let { if (reversed && !it.isMultipleChoice) it.answer else it.text }.orEmpty()
    val solution: String get() = question?.let { if (reversed && !it.isMultipleChoice) it.text else it.answer }.orEmpty()
}

/** @param quizId null to study everything that is due, from all quizzes */
class StudyViewModel(
    private val library: LibraryRepository,
    private val messages: Messages,
    private val saved: SavedStateHandle,
    private val quizId: String?,
    private val box: Int?,
    reversed: Boolean
) : ViewModel() {

    private val _state = MutableStateFlow(StudyState(reversed = reversed))
    val state: StateFlow<StudyState> = _state

    private var session = StudySession(emptyList())

    init {
        launchWithMessages(messages) {
            begin(restore() ?: StudySession(loadIds().shuffled()))
        }
    }

    private suspend fun loadIds(): List<String> =
        if (quizId != null) library.questionIds(quizId, box) else library.dueQuestionIds(DUE_LIMIT)

    private suspend fun begin(next: StudySession) {
        session = next
        showCurrent()
    }

    private suspend fun showCurrent() {
        var question: Question? = null
        while (!session.isFinished) {
            question = session.currentId?.let { library.question(it) }
            if (question != null) break
            session = session.dropCurrent()
        }
        store()
        _state.update {
            StudyState(
                isLoading = false,
                question = question,
                reversed = it.reversed,
                position = session.index,
                total = session.total,
                correct = session.correct,
                wrong = session.wrongIds.size,
                isFinished = question == null
            )
        }
    }

    fun reveal() = _state.update { if (it.question?.isMultipleChoice == false) it.copy(isAnswerVisible = true) else it }

    /** The person judges a card themselves. */
    fun answerCard(correct: Boolean) {
        val current = _state.value
        val question = current.question ?: return
        if (!current.isAnswerVisible || question.isMultipleChoice) return
        // Hiding the buttons first makes a double tap harmless.
        _state.update { it.copy(isAnswerVisible = false, question = null, isLoading = true) }
        record(question, correct) { showCurrent() }
    }

    fun chooseOption(index: Int) {
        val current = _state.value
        val question = current.question ?: return
        if (current.chosenOption != null || !question.isMultipleChoice) return
        _state.update { it.copy(chosenOption = index, isAnswerVisible = true) }
        record(question, index == question.correctOption) {}
    }

    fun next() = launchWithMessages(messages) { if (_state.value.chosenOption != null) showCurrent() }

    fun retryWrong() = launchWithMessages(messages) { begin(session.retryWrong()) }

    /** The answer is in the database before the next question appears, so closing the app loses nothing. */
    private fun record(question: Question, correct: Boolean, then: suspend () -> Unit) {
        session = session.answer(correct)
        store()
        launchWithMessages(messages) {
            library.recordAnswer(question.id, correct)
            then()
        }
    }

    private fun store() {
        saved[IDS] = ArrayList(session.questionIds)
        saved[INDEX] = session.index
        saved[CORRECT] = session.correct
        saved[WRONG] = ArrayList(session.wrongIds)
    }

    private fun restore(): StudySession? {
        val ids: ArrayList<String> = saved[IDS] ?: return null
        return StudySession(ids, saved[INDEX] ?: 0, saved[CORRECT] ?: 0, saved.get<ArrayList<String>>(WRONG).orEmpty())
    }

    private companion object {
        const val DUE_LIMIT = 50
        const val IDS = "ids"
        const val INDEX = "index"
        const val CORRECT = "correct"
        const val WRONG = "wrong"
    }
}

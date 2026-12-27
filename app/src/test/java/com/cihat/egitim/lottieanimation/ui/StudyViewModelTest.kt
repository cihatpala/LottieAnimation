package com.cihat.egitim.lottieanimation.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.repository.OfflineLibraryRepository
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.study.StudyState
import com.cihat.egitim.lottieanimation.ui.study.StudyViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StudyViewModelTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    private val repo = OfflineLibraryRepository(db, MutableStateFlow(""))

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
    }

    private suspend fun quiz(): String {
        val quiz = repo.createQuiz("Q", 4, null)
        repo.addQuestions(
            quiz,
            listOf(QuestionDraft.card("apple", "elma"), QuestionDraft.multipleChoice("2+2?", listOf("3", "4"), 1))
        )
        return quiz
    }

    private fun viewModel(quiz: String, saved: SavedStateHandle = SavedStateHandle()) =
        StudyViewModel(repo, Messages(), saved, quiz, null, reversed = true)

    private suspend fun StudyViewModel.await(condition: (StudyState) -> Boolean) =
        withTimeout(5_000) { state.first(condition) }

    @Test
    fun `a whole session, with the wrong ones repeated`() = runBlocking {
        val quiz = quiz()
        val vm = viewModel(quiz)
        repeat(2) { step ->
            val s = vm.await { !it.isLoading && it.position == step && it.question != null }
            if (s.question!!.isMultipleChoice) {
                assertEquals("2+2?", s.prompt)
                vm.chooseOption(0)
                vm.chooseOption(1) // too late, the first choice counts
                vm.next()
            } else {
                assertEquals("elma", s.prompt) // reversed
                assertEquals("apple", s.solution)
                vm.reveal()
                vm.answerCard(true)
                vm.answerCard(true) // a double tap must not answer the next question
            }
        }
        val end = vm.await { it.isFinished }
        assertEquals(1 to 1, end.correct to end.wrong)
        val boxes = repo.questions(quiz).first().associate { it.text to it.box }
        assertEquals(mapOf("apple" to 1, "2+2?" to 0), boxes)

        vm.retryWrong()
        assertEquals("2+2?", vm.await { !it.isFinished && it.question != null }.prompt)
    }

    @Test
    fun `a session continues where it was after the system closed the app`() = runBlocking {
        val quiz = quiz()
        val saved = SavedStateHandle()
        val first = viewModel(quiz, saved)
        val s = first.await { it.question != null }
        if (s.question!!.isMultipleChoice) first.chooseOption(1) else { first.reveal(); first.answerCard(true) }
        val restored = viewModel(quiz, saved).await { it.question != null }
        assertEquals(1, restored.position)
        assertEquals(1, restored.correct)
        assertEquals(2, restored.total)
    }
}

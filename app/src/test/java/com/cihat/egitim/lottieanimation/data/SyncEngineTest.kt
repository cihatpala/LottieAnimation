package com.cihat.egitim.lottieanimation.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.local.CategoryEntity
import com.cihat.egitim.lottieanimation.data.repository.OfflineLibraryRepository
import com.cihat.egitim.lottieanimation.data.sync.LibraryMerger
import com.cihat.egitim.lottieanimation.data.sync.LibraryRemote
import com.cihat.egitim.lottieanimation.data.sync.QuizBundle
import com.cihat.egitim.lottieanimation.data.sync.RemoteBatch
import com.cihat.egitim.lottieanimation.data.sync.SyncEngine
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Two phones with one account, and a server that lives in memory. */
@RunWith(RobolectricTestRunner::class)
class SyncEngineTest {
    private var time = 1_000L

    private class FakeRemote : LibraryRemote {
        val categories = LinkedHashMap<String, Pair<Long, CategoryEntity>>()
        val quizzes = LinkedHashMap<String, Pair<Long, QuizBundle>>()
        var version = 0L
        /** Runs between reading the local rows and storing the answer of the server. */
        var duringPush: suspend () -> Unit = {}

        override suspend fun categoriesSince(uid: String, cursor: Long) =
            RemoteBatch(categories.values.filter { it.first > cursor }.map { it.second }, version)

        override suspend fun quizzesSince(uid: String, cursor: Long) =
            RemoteBatch(quizzes.values.filter { it.first > cursor }.map { it.second }, version)

        override suspend fun pushCategory(uid: String, category: CategoryEntity): CategoryEntity {
            val merged = (categories[category.id]?.second?.let { LibraryMerger.merge(category, it) } ?: category).copy(dirty = false)
            categories[category.id] = ++version to merged
            return merged
        }

        override suspend fun pushQuiz(uid: String, bundle: QuizBundle): QuizBundle {
            val merged = quizzes[bundle.quiz.id]?.second?.let { LibraryMerger.merge(bundle, it) } ?: bundle
            val clean = QuizBundle(merged.quiz.copy(dirty = false), merged.questions.map { it.copy(dirty = false) })
            quizzes[bundle.quiz.id] = ++version to clean
            duringPush()
            return clean
        }
    }

    private inner class Phone(remote: LibraryRemote) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
        val owner = MutableStateFlow(UID)
        val repo = OfflineLibraryRepository(db, owner, now = { time++ })
        val engine = SyncEngine(db, remote)
        suspend fun sync() = engine.sync(UID)
        suspend fun dirty() = db.libraryDao().observeDirtyCount(UID).first()
        suspend fun boxes(quizId: String) = repo.questions(quizId).first().associate { it.text to it.box }
    }

    private val remote = FakeRemote()
    private val a = Phone(remote)
    private val b = Phone(remote)

    @After
    fun close() {
        a.db.close()
        b.db.close()
    }

    private suspend fun quizOnBoth(): String {
        val quiz = a.repo.createQuiz("Kelimeler", 4, a.repo.createCategory("İngilizce", null))
        a.repo.addQuestions(quiz, listOf(QuestionDraft.card("one", "bir"), QuestionDraft.card("two", "iki")))
        a.sync()
        b.sync()
        return quiz
    }

    private suspend fun Phone.answer(quiz: String, text: String, correct: Boolean) =
        repo.recordAnswer(repo.questions(quiz).first().first { it.text == text }.id, correct)

    @Test
    fun `a library reaches the second phone`() = runBlocking {
        val quiz = quizOnBoth()
        assertEquals(mapOf("one" to 0, "two" to 0), b.boxes(quiz))
        assertEquals("İngilizce", b.repo.categories.first().single().name)
        assertEquals(0, a.dirty())
        assertEquals(0, b.dirty())
    }

    @Test
    fun `answers given on both phones are combined`() = runBlocking {
        val quiz = quizOnBoth()
        a.answer(quiz, "one", true)
        b.answer(quiz, "two", true)
        a.sync(); b.sync(); a.sync()
        val expected = mapOf("one" to 1, "two" to 1)
        assertEquals(expected, a.boxes(quiz))
        assertEquals(expected, b.boxes(quiz))
    }

    @Test
    fun `an answer given while syncing is not lost`() = runBlocking {
        val quiz = quizOnBoth()
        a.answer(quiz, "one", true)
        remote.duringPush = {
            remote.duringPush = {}
            a.answer(quiz, "one", true)
        }
        a.sync()
        assertEquals(2, a.boxes(quiz)["one"])
        assertEquals(1, a.dirty())
        a.sync(); b.sync()
        assertEquals(2, b.boxes(quiz)["one"])
    }

    @Test
    fun `deletions reach the other phone and stay deleted`() = runBlocking {
        val quiz = quizOnBoth()
        a.repo.deleteQuestion(a.repo.questions(quiz).first().first { it.text == "one" }.id)
        a.sync(); b.sync()
        assertEquals(setOf("two"), b.boxes(quiz).keys)

        a.repo.deleteQuiz(quiz)
        b.answer(quiz, "two", true)
        a.sync(); b.sync(); a.sync()
        assertTrue(a.repo.quizzes.first().isEmpty())
        assertTrue(b.repo.quizzes.first().isEmpty())
        assertEquals(0, b.dirty())
    }

    @Test
    fun `what was made before signing in moves to the account`() = runBlocking {
        a.owner.value = ""
        val quiz = a.repo.createQuiz("Misafir", 4, null)
        a.repo.addQuestions(quiz, listOf(QuestionDraft.card("x", "y")))
        a.owner.value = UID
        assertTrue(a.repo.quizzes.first().isEmpty())
        a.sync(); b.sync()
        assertEquals("Misafir", a.repo.quizzes.first().single().quiz.name)
        assertEquals(mapOf("x" to 0), b.boxes(quiz))
    }

    private companion object {
        const val UID = "ali"
    }
}

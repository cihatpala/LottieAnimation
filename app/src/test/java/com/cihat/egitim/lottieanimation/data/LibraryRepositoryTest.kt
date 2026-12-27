package com.cihat.egitim.lottieanimation.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.repository.OfflineLibraryRepository
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val owner = MutableStateFlow("")
    private var time = 1_000L
    private val repo = OfflineLibraryRepository(db, owner, now = { time })

    @After
    fun close() = db.close()

    private suspend fun quizNames() = repo.quizzes.first().map { it.quiz.name }

    @Test
    fun `an answer is saved at once and survives a restart`() = runBlocking {
        val file = "restart.db"
        val first = AppDatabase.create(context, file)
        val before = OfflineLibraryRepository(first, owner, now = { time })
        val quiz = before.createQuiz("Kelimeler", 4, null)
        before.addQuestions(quiz, listOf(QuestionDraft.card("apple", "elma")))
        before.recordAnswer(before.questionIds(quiz, null).single(), correct = true)
        first.close()

        val second = AppDatabase.create(context, file)
        val summary = OfflineLibraryRepository(second, owner, now = { time }).quizzes.first().single()
        assertEquals(listOf(0, 1, 0, 0), summary.boxSizes)
        assertEquals(0, summary.dueCount)
        second.close()
    }

    @Test
    fun `questions become due again after their interval`() = runBlocking {
        val quiz = repo.createQuiz("Q", 4, null)
        repo.addQuestions(quiz, listOf(QuestionDraft.card("a", "1"), QuestionDraft.card("b", "2")))
        val (a, b) = repo.questionIds(quiz, null)
        repo.recordAnswer(a, true)
        assertEquals(listOf(b), repo.dueQuestionIds(10))
        time += 3L * 24 * 60 * 60 * 1000
        assertEquals(setOf(a, b), repo.dueQuestionIds(10).toSet())
    }

    @Test
    fun `deleting a category keeps its quizzes`() = runBlocking {
        val root = repo.createCategory("İngilizce", null)
        val child = repo.createCategory("Fiiller", root)
        val other = repo.createCategory("Tarih", null)
        repo.createQuiz("İçerideki", 4, child)
        repo.createQuiz("Diğer", 4, other)
        repo.deleteCategory(root)
        assertEquals(listOf("Tarih"), repo.categories.first().map { it.name })
        val quizzes = repo.quizzes.first().associate { it.quiz.name to it.quiz.categoryId }
        assertNull(quizzes["İçerideki"])
        assertEquals(other, quizzes["Diğer"])
    }

    @Test
    fun `reordering a filtered list leaves the others in place`() = runBlocking {
        val ids = listOf("a", "b", "c", "d").associateWith { repo.createQuiz(it, 4, null) }
        repo.reorderQuizzes(listOf(ids.getValue("d"), ids.getValue("b")))
        assertEquals(listOf("a", "d", "c", "b"), quizNames())
    }

    @Test
    fun `each account sees only its own library`() = runBlocking {
        owner.value = "ali"
        repo.createQuiz("Ali'nin", 4, null)
        owner.value = "veli"
        assertTrue(quizNames().isEmpty())
        owner.value = "ali"
        assertEquals(listOf("Ali'nin"), quizNames())
    }

    @Test
    fun `a shared category is copied with its tree and without progress`() = runBlocking {
        val root = repo.createCategory("Tarih", repo.createCategory("Dersler", null))
        val child = repo.createCategory("Osmanlı", root)
        val quiz = repo.createQuiz("Savaşlar", 3, child)
        repo.addQuestions(quiz, listOf(QuestionDraft.multipleChoice("Kosova?", listOf("1389", "1396"), 0, "I. Murat")))
        repo.recordAnswer(repo.questionIds(quiz, null).single(), true)
        val content = repo.categoryContent(root)
        assertEquals(listOf("Tarih", "Osmanlı"), content.categories.sortedBy { it.parentId != null }.map { it.name })

        owner.value = "veli"
        val post = Post("p", PostType.CATEGORY, "Tarih", "", "ali", "Ali", null, null, 1, 1)
        repo.importContent(post, content)
        repo.importContent(post, content)

        val quizzes = repo.quizzes.first()
        assertEquals(2, quizzes.size)
        val copy = quizzes.first()
        assertNotEquals(quiz, copy.quiz.id)
        assertEquals(listOf(1, 0, 0), copy.boxSizes)
        assertEquals("Ali", copy.quiz.source?.authorName)
        val categories = repo.categories.first().associateBy { it.id }
        val parent = categories.getValue(copy.quiz.categoryId!!)
        assertEquals("Osmanlı", parent.name)
        assertEquals("Tarih", categories.getValue(parent.parentId!!).name)
        val question = repo.questions(copy.quiz.id).first().single()
        assertEquals(0, question.correctOption)
        assertEquals(listOf("1389", "1396"), question.options)
        assertNull(question.nextReviewAt)
    }

    @Test
    fun `re-sharing keeps the first author`() = runBlocking {
        val quiz = repo.createQuiz("Q", 4, null)
        repo.addQuestions(quiz, listOf(QuestionDraft.card("a", "b")))
        val ali = Post("p", PostType.QUIZ, "Q", "", "ali", "Ali", null, null, 1, 1)
        owner.value = "veli"
        repo.importContent(ali, repo.quizContent(quiz))
        val reshared = repo.quizContent(repo.quizzes.first().single().quiz.id)
        owner.value = "can"
        repo.importContent(ali.copy(id = "p2", authorId = "veli", authorName = "Veli"), reshared)
        assertEquals("Ali", repo.quizzes.first().single().quiz.source?.authorName)
    }
}

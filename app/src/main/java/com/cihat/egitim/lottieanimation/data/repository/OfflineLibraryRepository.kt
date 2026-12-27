package com.cihat.egitim.lottieanimation.data.repository

import androidx.room.withTransaction
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.local.CategoryEntity
import com.cihat.egitim.lottieanimation.data.local.QuestionEntity
import com.cihat.egitim.lottieanimation.data.local.QuizEntity
import com.cihat.egitim.lottieanimation.data.local.toDomain
import com.cihat.egitim.lottieanimation.data.local.toDraft
import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.LibraryStats
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.model.Quiz
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.model.SharedQuiz
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.study.LeitnerScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.max

/**
 * @param owner uid of the signed in user, or an empty string. Each account only sees its own
 * rows, so switching accounts on one phone never mixes or loses libraries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineLibraryRepository(
    private val db: AppDatabase,
    private val owner: StateFlow<String>,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : LibraryRepository {

    private val dao = db.libraryDao()

    /** Ticks so questions show up as due while the app stays open. */
    private val clock: Flow<Long> = flow {
        while (true) {
            emit(now())
            delay(CLOCK_STEP_MS)
        }
    }

    override val categories: Flow<List<Category>> =
        owner.flatMapLatest { dao.observeCategories(it) }.map { list -> list.map { it.toDomain() } }

    override val quizzes: Flow<List<QuizSummary>> = owner.flatMapLatest { uid ->
        combine(
            dao.observeQuizzes(uid),
            clock.flatMapLatest { dao.observeBoxCounts(uid, it) }
        ) { quizzes, counts ->
            val byQuiz = counts.groupBy { it.quizId }
            quizzes.map { quiz ->
                val rows = byQuiz[quiz.id].orEmpty()
                val sizes = IntArray(max(quiz.boxCount, (rows.maxOfOrNull { it.box } ?: 0) + 1))
                rows.forEach { sizes[it.box] = it.total }
                QuizSummary(quiz.toDomain(), sizes.toList(), rows.sumOf { it.due })
            }
        }
    }

    override val stats: Flow<LibraryStats> = owner.flatMapLatest { uid ->
        combine(
            dao.observeQuizzes(uid),
            clock.flatMapLatest { dao.observeStats(uid, it) }
        ) { quizzes, row -> LibraryStats(quizzes.size, row.questions, row.learned, row.due) }
    }

    override fun quiz(quizId: String): Flow<Quiz?> = dao.observeQuiz(quizId).map { it?.toDomain() }

    override fun questions(quizId: String): Flow<List<Question>> =
        dao.observeQuestions(quizId).map { list -> list.map { it.toDomain() } }

    // Categories

    override suspend fun createCategory(name: String, parentId: String?): String {
        val id = newId()
        db.withTransaction {
            val siblings = dao.categories(owner.value).filter { it.parentId == parentId }
            dao.upsertCategories(
                listOf(newCategory(id, parentId, name.clean(), siblings.nextPosition { it.position }))
            )
        }
        return id
    }

    override suspend fun renameCategory(id: String, name: String) = db.withTransaction {
        val category = dao.category(id) ?: return@withTransaction
        dao.upsertCategories(listOf(category.changed().copy(name = name.clean())))
    }

    override suspend fun deleteCategory(id: String) = db.withTransaction {
        val all = dao.categories(owner.value)
        val removed = CategoryTree.subtreeIds(all.map { it.toDomain() }, id)
        dao.upsertCategories(all.filter { it.id in removed }.map { it.changed().copy(deleted = true) })
        dao.upsertQuizzes(
            dao.quizzes(owner.value).filter { it.categoryId in removed }.map { it.changed().copy(categoryId = null) }
        )
    }

    // Quizzes

    override suspend fun createQuiz(name: String, boxCount: Int, categoryId: String?): String {
        val id = newId()
        db.withTransaction {
            dao.upsertQuizzes(
                listOf(
                    QuizEntity(
                        id = id,
                        ownerId = owner.value,
                        categoryId = categoryId,
                        name = name.clean(),
                        boxCount = boxCount.coerceIn(1, Limits.BOXES),
                        position = dao.quizzes(owner.value).nextPosition { it.position },
                        sourcePostId = null,
                        sourceAuthorId = null,
                        sourceAuthorName = null,
                        sourceAuthorPhotoUrl = null,
                        updatedAt = now(),
                        deleted = false,
                        dirty = true
                    )
                )
            )
        }
        return id
    }

    override suspend fun updateQuiz(id: String, name: String, categoryId: String?) = db.withTransaction {
        val quiz = dao.quiz(id) ?: return@withTransaction
        dao.upsertQuizzes(listOf(quiz.changed().copy(name = name.clean(), categoryId = categoryId)))
    }

    /** [orderedIds] may be a filtered part of the list; only the places it occupies are reused. */
    override suspend fun reorderQuizzes(orderedIds: List<String>) = db.withTransaction {
        val all = dao.quizzes(owner.value)
        val byId = all.associateBy { it.id }
        val moving = orderedIds.filter { it in byId }.toSet()
        val queue = ArrayDeque(moving.toList())
        val order = all.map { if (it.id in moving) queue.removeFirst() else it.id }
        val changed = order.mapIndexedNotNull { index, id ->
            byId.getValue(id).takeIf { it.position != index }?.changed()?.copy(position = index)
        }
        dao.upsertQuizzes(changed)
    }

    override suspend fun deleteQuiz(id: String) = db.withTransaction {
        val quiz = dao.quiz(id) ?: return@withTransaction
        dao.upsertQuizzes(listOf(quiz.changed().copy(deleted = true)))
        dao.removeQuestions(id)
    }

    // Questions

    override suspend fun addQuestions(quizId: String, drafts: List<QuestionDraft>, box: Int) = db.withTransaction {
        val quiz = dao.quiz(quizId)?.takeIf { !it.deleted } ?: return@withTransaction
        val start = dao.allQuestions(quizId).nextPosition { it.position }
        dao.upsertQuestions(
            drafts.filter { it.isValid }.mapIndexed { i, draft ->
                newQuestion(quizId, draft, box.coerceIn(0, quiz.boxCount - 1), start + i)
            }
        )
    }

    override suspend fun updateQuestion(id: String, draft: QuestionDraft) = db.withTransaction {
        val question = dao.question(id)?.takeIf { draft.isValid } ?: return@withTransaction
        dao.upsertQuestions(
            listOf(
                question.changed().copy(
                    text = draft.text,
                    answer = draft.answer,
                    options = draft.options,
                    correctOption = draft.correctOption,
                    explanation = draft.explanation,
                    topic = draft.topic
                )
            )
        )
    }

    override suspend fun deleteQuestion(id: String) = db.withTransaction {
        val question = dao.question(id) ?: return@withTransaction
        dao.upsertQuestions(listOf(question.changed().copy(deleted = true)))
    }

    // Studying

    override suspend fun question(id: String): Question? = dao.questionWithBoxCount(id)?.question?.toDomain()

    override suspend fun questionIds(quizId: String, box: Int?): List<String> = dao.questionIds(quizId, box)

    override suspend fun dueQuestionIds(limit: Int): List<String> = dao.dueQuestionIds(owner.value, now(), limit)

    override suspend fun recordAnswer(questionId: String, correct: Boolean) = db.withTransaction {
        val row = dao.questionWithBoxCount(questionId) ?: return@withTransaction
        val result = LeitnerScheduler.review(row.question.box, row.boxCount, correct, now())
        dao.upsertQuestions(
            listOf(row.question.changed().copy(box = result.box, nextReviewAt = result.nextReviewAt))
        )
    }

    // Sharing

    override suspend fun quizContent(quizId: String): SharedContent = db.withTransaction {
        val quiz = dao.quiz(quizId)?.takeIf { !it.deleted }
        SharedContent(emptyList(), listOfNotNull(quiz?.let { shared(it).copy(categoryId = null) }))
    }

    override suspend fun categoryContent(categoryId: String): SharedContent = db.withTransaction {
        val all = dao.categories(owner.value).map { it.toDomain() }
        val ids = CategoryTree.subtreeIds(all, categoryId)
        SharedContent(
            categories = all.filter { it.id in ids }
                .map { if (it.id == categoryId) it.copy(parentId = null) else it },
            quizzes = dao.quizzes(owner.value).filter { it.categoryId in ids }.map { shared(it) }
        )
    }

    private suspend fun shared(quiz: QuizEntity) = SharedQuiz(
        id = quiz.id,
        categoryId = quiz.categoryId,
        name = quiz.name,
        boxCount = quiz.boxCount,
        questions = dao.allQuestions(quiz.id).filter { !it.deleted }.map { it.toDraft() },
        originalAuthorName = quiz.sourceAuthorName
    )

    override suspend fun importContent(post: Post, content: SharedContent) = db.withTransaction {
        val categoryIds = content.categories.associate { it.id to newId() }
        val firstRoot = dao.categories(owner.value).filter { it.parentId == null }.nextPosition { it.position }
        dao.upsertCategories(
            content.categories.map {
                val parent = it.parentId?.let(categoryIds::get)
                newCategory(categoryIds.getValue(it.id), parent, it.name.clean(), if (parent == null) firstRoot else it.position)
            }
        )
        val firstQuiz = dao.quizzes(owner.value).nextPosition { it.position }
        content.quizzes.forEachIndexed { index, quiz ->
            val id = newId()
            val boxes = quiz.boxCount.coerceIn(1, Limits.BOXES)
            dao.upsertQuizzes(
                listOf(
                    QuizEntity(
                        id = id,
                        ownerId = owner.value,
                        categoryId = quiz.categoryId?.let(categoryIds::get),
                        name = quiz.name.clean(),
                        boxCount = boxes,
                        position = firstQuiz + index,
                        sourcePostId = post.id,
                        sourceAuthorId = post.authorId,
                        sourceAuthorName = quiz.originalAuthorName ?: post.authorName,
                        sourceAuthorPhotoUrl = post.authorPhotoUrl.takeIf { quiz.originalAuthorName == null },
                        updatedAt = now(),
                        deleted = false,
                        dirty = true
                    )
                )
            )
            dao.upsertQuestions(
                quiz.questions.filter { it.isValid }.mapIndexed { i, draft -> newQuestion(id, draft, 0, i) }
            )
        }
    }

    // Helpers

    private fun newCategory(id: String, parentId: String?, name: String, position: Int) = CategoryEntity(
        id = id,
        ownerId = owner.value,
        parentId = parentId,
        name = name,
        position = position,
        updatedAt = now(),
        deleted = false,
        dirty = true
    )

    private fun newQuestion(quizId: String, draft: QuestionDraft, box: Int, position: Int) = QuestionEntity(
        id = newId(),
        quizId = quizId,
        text = draft.text,
        answer = draft.answer,
        options = draft.options,
        correctOption = draft.correctOption,
        explanation = draft.explanation,
        topic = draft.topic,
        box = box,
        nextReviewAt = null,
        position = position,
        updatedAt = now(),
        deleted = false,
        dirty = true
    )

    /** Later than the previous change even if the phone's clock was set back. */
    private fun stamp(previous: Long) = max(now(), previous + 1)

    private fun CategoryEntity.changed() = copy(updatedAt = stamp(updatedAt), dirty = true)
    private fun QuizEntity.changed() = copy(updatedAt = stamp(updatedAt), dirty = true)
    private fun QuestionEntity.changed() = copy(updatedAt = stamp(updatedAt), dirty = true)

    private fun String.clean() = trim().take(Limits.NAME)

    private inline fun <T> List<T>.nextPosition(position: (T) -> Int): Int = (maxOfOrNull(position) ?: -1) + 1

    private companion object {
        const val CLOCK_STEP_MS = 60_000L
    }
}

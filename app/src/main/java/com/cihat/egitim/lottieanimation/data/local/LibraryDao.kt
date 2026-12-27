package com.cihat.egitim.lottieanimation.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class BoxCountRow(val quizId: String, val box: Int, val total: Int, val due: Int)

data class QuestionWithBoxCount(@Embedded val question: QuestionEntity, val boxCount: Int)

data class StatsRow(val questions: Int, val learned: Int, val due: Int)

@Dao
interface LibraryDao {

    // Observing

    @Query("SELECT * FROM categories WHERE ownerId = :owner AND deleted = 0 ORDER BY position, name")
    fun observeCategories(owner: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM quizzes WHERE ownerId = :owner AND deleted = 0 ORDER BY position, name")
    fun observeQuizzes(owner: String): Flow<List<QuizEntity>>

    @Query("SELECT * FROM quizzes WHERE id = :id AND deleted = 0")
    fun observeQuiz(id: String): Flow<QuizEntity?>

    @Query("SELECT * FROM questions WHERE quizId = :quizId AND deleted = 0 ORDER BY position, id")
    fun observeQuestions(quizId: String): Flow<List<QuestionEntity>>

    @Query(
        """
        SELECT q.quizId AS quizId, q.box AS box, COUNT(*) AS total,
            SUM(CASE WHEN q.nextReviewAt IS NULL OR q.nextReviewAt <= :now THEN 1 ELSE 0 END) AS due
        FROM questions q JOIN quizzes z ON z.id = q.quizId
        WHERE z.ownerId = :owner AND z.deleted = 0 AND q.deleted = 0
        GROUP BY q.quizId, q.box
        """
    )
    fun observeBoxCounts(owner: String, now: Long): Flow<List<BoxCountRow>>

    @Query(
        """
        SELECT COUNT(*) AS questions,
            COALESCE(SUM(CASE WHEN q.box >= z.boxCount - 1 AND z.boxCount > 1 THEN 1 ELSE 0 END), 0) AS learned,
            COALESCE(SUM(CASE WHEN q.nextReviewAt IS NULL OR q.nextReviewAt <= :now THEN 1 ELSE 0 END), 0) AS due
        FROM questions q JOIN quizzes z ON z.id = q.quizId
        WHERE z.ownerId = :owner AND z.deleted = 0 AND q.deleted = 0
        """
    )
    fun observeStats(owner: String, now: Long): Flow<StatsRow>

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM categories WHERE ownerId = :owner AND dirty = 1)
            + (SELECT COUNT(*) FROM quizzes WHERE ownerId = :owner AND dirty = 1)
            + (SELECT COUNT(*) FROM questions q JOIN quizzes z ON z.id = q.quizId
               WHERE z.ownerId = :owner AND q.dirty = 1)
        """
    )
    fun observeDirtyCount(owner: String): Flow<Int>

    // Reading, deleted rows included where the caller has to see them

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun category(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE ownerId = :owner AND deleted = 0 ORDER BY position, name")
    suspend fun categories(owner: String): List<CategoryEntity>

    @Query("SELECT * FROM quizzes WHERE id = :id")
    suspend fun quiz(id: String): QuizEntity?

    @Query("SELECT * FROM quizzes WHERE ownerId = :owner AND deleted = 0 ORDER BY position, name")
    suspend fun quizzes(owner: String): List<QuizEntity>

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun question(id: String): QuestionEntity?

    @Query(
        """
        SELECT q.*, z.boxCount AS boxCount FROM questions q JOIN quizzes z ON z.id = q.quizId
        WHERE q.id = :id AND q.deleted = 0 AND z.deleted = 0
        """
    )
    suspend fun questionWithBoxCount(id: String): QuestionWithBoxCount?

    @Query("SELECT * FROM questions WHERE quizId = :quizId ORDER BY position, id")
    suspend fun allQuestions(quizId: String): List<QuestionEntity>

    @Query("SELECT id FROM questions WHERE quizId = :quizId AND deleted = 0 AND (:box IS NULL OR box = :box) ORDER BY position, id")
    suspend fun questionIds(quizId: String, box: Int?): List<String>

    @Query(
        """
        SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quizId
        WHERE z.ownerId = :owner AND z.deleted = 0 AND q.deleted = 0
            AND (q.nextReviewAt IS NULL OR q.nextReviewAt <= :now)
        ORDER BY q.nextReviewAt IS NULL, q.nextReviewAt, q.position
        LIMIT :limit
        """
    )
    suspend fun dueQuestionIds(owner: String, now: Long, limit: Int): List<String>

    // Writing

    @Upsert
    suspend fun upsertCategories(items: List<CategoryEntity>)

    @Upsert
    suspend fun upsertQuizzes(items: List<QuizEntity>)

    @Upsert
    suspend fun upsertQuestions(items: List<QuestionEntity>)

    @Query("DELETE FROM questions WHERE quizId = :quizId")
    suspend fun removeQuestions(quizId: String)

    // Accounts and sync

    @Query("SELECT * FROM categories WHERE ownerId = :owner AND dirty = 1")
    suspend fun dirtyCategories(owner: String): List<CategoryEntity>

    @Query(
        """
        SELECT * FROM quizzes WHERE ownerId = :owner AND (dirty = 1
            OR id IN (SELECT quizId FROM questions WHERE dirty = 1))
        """
    )
    suspend fun dirtyQuizzes(owner: String): List<QuizEntity>

    @Query("UPDATE categories SET ownerId = :owner, dirty = 1 WHERE ownerId = ''")
    suspend fun claimCategories(owner: String)

    @Query("UPDATE quizzes SET ownerId = :owner, dirty = 1 WHERE ownerId = ''")
    suspend fun claimQuizzes(owner: String)

    /** Gives everything made before signing in to the account that just signed in. */
    @Transaction
    suspend fun claimLocalData(owner: String) {
        claimCategories(owner)
        claimQuizzes(owner)
    }

    @Query("DELETE FROM categories WHERE ownerId = :owner")
    suspend fun removeCategoriesOf(owner: String)

    @Query("DELETE FROM quizzes WHERE ownerId = :owner")
    suspend fun removeQuizzesOf(owner: String)

    @Transaction
    suspend fun removeAllOf(owner: String) {
        removeCategoriesOf(owner)
        removeQuizzesOf(owner)
    }
}

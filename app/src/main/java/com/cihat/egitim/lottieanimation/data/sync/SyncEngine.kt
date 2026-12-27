package com.cihat.egitim.lottieanimation.data.sync

import androidx.room.withTransaction
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.local.CategoryEntity
import com.cihat.egitim.lottieanimation.data.local.SettingEntity
import com.cihat.egitim.lottieanimation.domain.model.AppError

/** One round of sync for one account: first take changes from the server, then send ours. */
class SyncEngine(
    private val db: AppDatabase,
    private val remote: LibraryRemote
) {
    private val dao = db.libraryDao()
    private val settings = db.settingsDao()

    suspend fun sync(uid: String) {
        dao.claimLocalData(uid)
        pull(uid)
        push(uid)
    }

    private suspend fun pull(uid: String) {
        val categoryKey = "sync.categories.$uid"
        val categories = remote.categoriesSince(uid, cursor(categoryKey))
        categories.items.forEach { apply(it) }
        settings.set(SettingEntity(categoryKey, categories.cursor.toString()))

        val quizKey = "sync.quizzes.$uid"
        val quizzes = remote.quizzesSince(uid, cursor(quizKey))
        quizzes.items.forEach { apply(it) }
        settings.set(SettingEntity(quizKey, quizzes.cursor.toString()))
    }

    private suspend fun push(uid: String) {
        dao.dirtyCategories(uid).forEach { apply(remote.pushCategory(uid, it)) }

        // One quiz that is too big must not keep the others from being saved.
        var tooLarge: AppError.TooLarge? = null
        dao.dirtyQuizzes(uid).forEach { quiz ->
            try {
                apply(remote.pushQuiz(uid, QuizBundle(quiz, dao.allQuestions(quiz.id))))
            } catch (e: AppError.TooLarge) {
                tooLarge = e
            }
        }
        tooLarge?.let { throw it }
    }

    private suspend fun cursor(key: String): Long = settings.get(key)?.toLongOrNull() ?: 0L

    /*
     * Both functions read the local rows again inside the transaction, so answers given
     * meanwhile are kept, and write only what changed, so an idle sync does not wake observers.
     */

    private suspend fun apply(incoming: CategoryEntity) = db.withTransaction {
        val local = dao.category(incoming.id)
        val merged = LibraryMerger.merge(local, incoming)
        if (merged != local) dao.upsertCategories(listOf(merged))
    }

    private suspend fun apply(incoming: QuizBundle) = db.withTransaction {
        val local = dao.quiz(incoming.quiz.id)?.let { QuizBundle(it, dao.allQuestions(it.id)) }
        val merged = LibraryMerger.merge(local, incoming)
        if (merged.quiz != local?.quiz) dao.upsertQuizzes(listOf(merged.quiz))
        if (merged.quiz.deleted) {
            if (!local?.questions.isNullOrEmpty()) dao.removeQuestions(merged.quiz.id)
        } else {
            val known = local?.questions.orEmpty().toHashSet()
            val changed = merged.questions.filterNot { it in known }
            if (changed.isNotEmpty()) dao.upsertQuestions(changed)
        }
    }
}

package com.cihat.egitim.lottieanimation.data.sync

import com.cihat.egitim.lottieanimation.data.local.CategoryEntity
import com.cihat.egitim.lottieanimation.data.local.QuestionEntity
import com.cihat.egitim.lottieanimation.data.local.QuizEntity

data class QuizBundle(val quiz: QuizEntity, val questions: List<QuestionEntity>)

/**
 * Last writer wins, decided separately for each category, quiz and question. Studying
 * different questions of the same quiz on two phones therefore loses nothing.
 */
object LibraryMerger {

    /** On a tie the remote copy is kept, which is what clears the dirty flag after a push. */
    fun merge(local: CategoryEntity?, remote: CategoryEntity): CategoryEntity =
        if (local != null && local.updatedAt > remote.updatedAt) local else remote

    fun merge(local: QuizBundle?, remote: QuizBundle): QuizBundle {
        if (local == null) return remote.withoutQuestionsIfDeleted()
        val quiz = if (local.quiz.updatedAt > remote.quiz.updatedAt) local.quiz else remote.quiz
        val byId = LinkedHashMap<String, QuestionEntity>()
        remote.questions.forEach { byId[it.id] = it }
        local.questions.forEach { mine ->
            val theirs = byId[mine.id]
            if (theirs == null || mine.updatedAt > theirs.updatedAt) byId[mine.id] = mine
        }
        return QuizBundle(quiz, byId.values.toList()).withoutQuestionsIfDeleted()
    }

    private fun QuizBundle.withoutQuestionsIfDeleted() =
        if (quiz.deleted) copy(questions = emptyList()) else this
}

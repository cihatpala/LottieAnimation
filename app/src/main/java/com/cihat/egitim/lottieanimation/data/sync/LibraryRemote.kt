package com.cihat.egitim.lottieanimation.data.sync

import com.cihat.egitim.lottieanimation.data.local.CategoryEntity

data class RemoteBatch<T>(val items: List<T>, val cursor: Long)

/** The user's private copy of the library on the server. */
interface LibraryRemote {
    suspend fun categoriesSince(uid: String, cursor: Long): RemoteBatch<CategoryEntity>
    suspend fun quizzesSince(uid: String, cursor: Long): RemoteBatch<QuizBundle>

    /** Merges with the stored copy in one transaction and returns the result. */
    suspend fun pushCategory(uid: String, category: CategoryEntity): CategoryEntity
    suspend fun pushQuiz(uid: String, bundle: QuizBundle): QuizBundle
}

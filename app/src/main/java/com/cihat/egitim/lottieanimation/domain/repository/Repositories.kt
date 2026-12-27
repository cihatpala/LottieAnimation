package com.cihat.egitim.lottieanimation.domain.repository

import android.content.Context
import com.cihat.egitim.lottieanimation.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The user's own categories, quizzes and questions. Works offline; the phone is the source of truth. */
interface LibraryRepository {
    val categories: Flow<List<Category>>
    val quizzes: Flow<List<QuizSummary>>
    val stats: Flow<LibraryStats>
    fun quiz(quizId: String): Flow<Quiz?>
    fun questions(quizId: String): Flow<List<Question>>

    suspend fun createCategory(name: String, parentId: String?): String
    suspend fun renameCategory(id: String, name: String)
    /** Deletes the category and its sub categories. Quizzes inside are kept without a category. */
    suspend fun deleteCategory(id: String)

    suspend fun createQuiz(name: String, boxCount: Int, categoryId: String?): String
    suspend fun updateQuiz(id: String, name: String, categoryId: String?)
    suspend fun reorderQuizzes(orderedIds: List<String>)
    suspend fun deleteQuiz(id: String)

    suspend fun addQuestions(quizId: String, drafts: List<QuestionDraft>, box: Int = 0)
    suspend fun updateQuestion(id: String, draft: QuestionDraft)
    suspend fun deleteQuestion(id: String)

    suspend fun question(id: String): Question?
    suspend fun questionIds(quizId: String, box: Int?): List<String>
    suspend fun dueQuestionIds(limit: Int): List<String>
    /** Moves the question to its next box and saves it before returning. */
    suspend fun recordAnswer(questionId: String, correct: Boolean)

    suspend fun quizContent(quizId: String): SharedContent
    suspend fun categoryContent(categoryId: String): SharedContent
    /** Copies shared content into the library with new ids and no progress. */
    suspend fun importContent(post: Post, content: SharedContent)
}

interface AuthRepository {
    val user: StateFlow<UserAccount?>
    suspend fun signInWithGoogle(activityContext: Context)
    suspend fun signIn(email: String, password: String)
    suspend fun register(name: String, email: String, password: String)
    suspend fun sendPasswordReset(email: String)
    suspend fun updateName(name: String)
    suspend fun signOut()
    /** Fails with [AppError.RecentLoginRequired] when the last sign-in is too old to delete the account. */
    suspend fun requireRecentLogin()
    suspend fun deleteAccount()
}

data class PostPage(val posts: List<Post>, val cursor: Any?)

interface SocialRepository {
    suspend fun ensureProfile(user: UserAccount)
    suspend fun profile(uid: String): Profile
    suspend fun updateProfile(name: String, bio: String)

    suspend fun feed(sort: FeedSort, query: String, cursor: Any?): PostPage
    suspend fun postsBy(uid: String, cursor: Any?): PostPage
    suspend fun post(id: String): Post
    suspend fun content(post: Post): SharedContent
    suspend fun publish(draft: ShareDraft): String
    suspend fun deletePost(id: String)

    suspend fun likedPostIds(postIds: List<String>): Set<String>
    suspend fun setLiked(postId: String, liked: Boolean)
    suspend fun markImported(postId: String)

    suspend fun comments(postId: String): List<Comment>
    suspend fun addComment(postId: String, text: String): Comment
    suspend fun deleteComment(postId: String, commentId: String)

    suspend fun isFollowing(uid: String): Boolean
    suspend fun setFollowing(uid: String, following: Boolean)

    suspend fun blockedUsers(): List<Profile>
    suspend fun setBlocked(uid: String, blocked: Boolean)
    suspend fun report(target: ReportTarget, targetId: String, reason: String)

    /** Removes everything the signed in user has on the server. */
    suspend fun deleteAllUserData()
}

interface SettingsRepository {
    val themeMode: Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
}

sealed interface SyncStatus {
    data object SignedOut : SyncStatus
    data object Running : SyncStatus
    data class Synced(val at: Long) : SyncStatus
    data class Failed(val error: AppError) : SyncStatus
}

interface SyncRepository {
    val status: StateFlow<SyncStatus>
    suspend fun syncNow()
}

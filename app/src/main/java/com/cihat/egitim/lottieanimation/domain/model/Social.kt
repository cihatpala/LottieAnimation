package com.cihat.egitim.lottieanimation.domain.model

data class UserAccount(
    val uid: String,
    val name: String,
    val email: String?,
    val photoUrl: String?
)

data class Profile(
    val uid: String,
    val name: String,
    val photoUrl: String? = null,
    val bio: String = "",
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val postCount: Int = 0
)

enum class PostType { QUIZ, CATEGORY }

enum class FeedSort { NEWEST, POPULAR, FOLLOWING }

/** A quiz or a category tree somebody shared. The questions live in [SharedContent]. */
data class Post(
    val id: String,
    val type: PostType,
    val title: String,
    val description: String,
    val authorId: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    /** Set when the shared quiz was itself imported from someone else. */
    val originalAuthorName: String?,
    val quizCount: Int,
    val questionCount: Int,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val importCount: Int = 0,
    val createdAt: Long = 0
)

data class Comment(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    val text: String,
    val createdAt: Long
)

/** What a post carries: a category tree and the quizzes inside it. No study progress. */
data class SharedContent(
    val categories: List<Category>,
    val quizzes: List<SharedQuiz>
)

data class SharedQuiz(
    val id: String,
    val categoryId: String?,
    val name: String,
    val boxCount: Int,
    val questions: List<QuestionDraft>,
    val originalAuthorName: String? = null
)

data class ShareDraft(
    val type: PostType,
    val title: String,
    val description: String,
    val content: SharedContent
)

enum class ReportTarget { POST, COMMENT, PROFILE }

package com.cihat.egitim.lottieanimation.domain.model

/** A category in the user's library. [parentId] is null for top level categories. */
data class Category(
    val id: String,
    val parentId: String?,
    val name: String,
    val position: Int = 0
)

/** A [Category] with its nested sub categories. */
data class CategoryNode(
    val category: Category,
    val children: List<CategoryNode>
) {
    val id: String get() = category.id
    val name: String get() = category.name
}

/** Where an imported quiz came from, so its author is always credited. */
data class QuizSource(
    val postId: String?,
    val authorId: String?,
    val authorName: String,
    val authorPhotoUrl: String?
)

data class Quiz(
    val id: String,
    val categoryId: String?,
    val name: String,
    val boxCount: Int,
    val position: Int = 0,
    val source: QuizSource? = null
)

/**
 * Something to memorize. Without [options] it is a two sided card ([text] / [answer]);
 * with options it is a multiple choice question and [answer] is the correct option.
 */
data class Question(
    val id: String,
    val quizId: String,
    val text: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val correctOption: Int? = null,
    val explanation: String = "",
    val topic: String = "",
    val box: Int = 0,
    val nextReviewAt: Long? = null,
    val position: Int = 0
) {
    val isMultipleChoice: Boolean get() = options.isNotEmpty()
}

/** Editable part of a question, used when creating or changing one. */
data class QuestionDraft(
    val text: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val correctOption: Int? = null,
    val explanation: String = "",
    val topic: String = ""
) {
    val isValid: Boolean
        get() = text.isNotBlank() && answer.isNotBlank() &&
            text.length <= Limits.TEXT && answer.length <= Limits.TEXT &&
            explanation.length <= Limits.TEXT &&
            (options.isEmpty() || (options.size in 2..Limits.OPTIONS &&
                options.all { it.isNotBlank() && it.length <= Limits.TEXT } &&
                correctOption != null && correctOption in options.indices))

    companion object {
        fun card(front: String, back: String, explanation: String = "", topic: String = "") =
            QuestionDraft(front.trim(), back.trim(), explanation = explanation.trim(), topic = topic.trim())

        fun multipleChoice(
            text: String,
            options: List<String>,
            correctOption: Int,
            explanation: String = "",
            topic: String = ""
        ): QuestionDraft {
            val trimmed = options.map { it.trim() }
            return QuestionDraft(
                text = text.trim(),
                answer = trimmed.getOrElse(correctOption) { "" },
                options = trimmed,
                correctOption = correctOption,
                explanation = explanation.trim(),
                topic = topic.trim()
            )
        }
    }
}

/** A quiz with the number of questions in each of its boxes. */
data class QuizSummary(
    val quiz: Quiz,
    val boxSizes: List<Int>,
    val dueCount: Int
) {
    val questionCount: Int get() = boxSizes.sum()
}

data class LibraryStats(
    val quizCount: Int = 0,
    val questionCount: Int = 0,
    /** Questions that reached the last box of their quiz. */
    val learnedCount: Int = 0,
    val dueCount: Int = 0
)

object Limits {
    const val NAME = 80
    const val TEXT = 1000
    const val OPTIONS = 5
    const val BOXES = 10
    const val QUESTIONS_PER_QUIZ = 500
    const val QUIZZES_PER_POST = 50
    const val COMMENT = 500
    const val DESCRIPTION = 500
    const val BIO = 200
}

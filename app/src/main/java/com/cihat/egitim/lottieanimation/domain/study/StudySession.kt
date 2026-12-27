package com.cihat.egitim.lottieanimation.domain.study

/** Progress through a fixed list of questions. Every question is asked exactly once. */
data class StudySession(
    val questionIds: List<String>,
    val index: Int = 0,
    val correct: Int = 0,
    val wrongIds: List<String> = emptyList()
) {
    val total: Int get() = questionIds.size
    val currentId: String? get() = questionIds.getOrNull(index)
    val isFinished: Boolean get() = index >= questionIds.size

    fun answer(isCorrect: Boolean): StudySession {
        val id = currentId ?: return this
        return copy(
            index = index + 1,
            correct = if (isCorrect) correct + 1 else correct,
            wrongIds = if (isCorrect) wrongIds else wrongIds + id
        )
    }

    /** Skips a question that no longer exists. */
    fun dropCurrent(): StudySession =
        if (isFinished) this else copy(questionIds = questionIds.filterIndexed { i, _ -> i != index })

    fun retryWrong(): StudySession = StudySession(wrongIds)
}

package com.cihat.egitim.lottieanimation.data.local

import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.model.Quiz
import com.cihat.egitim.lottieanimation.domain.model.QuizSource

fun CategoryEntity.toDomain() = Category(id, parentId, name, position)

fun QuizEntity.toDomain() = Quiz(
    id = id,
    categoryId = categoryId,
    name = name,
    boxCount = boxCount,
    position = position,
    source = sourceAuthorName?.let { QuizSource(sourcePostId, sourceAuthorId, it, sourceAuthorPhotoUrl) }
)

fun QuestionEntity.toDomain() = Question(
    id = id,
    quizId = quizId,
    text = text,
    answer = answer,
    options = options,
    correctOption = correctOption,
    explanation = explanation,
    topic = topic,
    box = box,
    nextReviewAt = nextReviewAt,
    position = position
)

fun QuestionEntity.toDraft() = QuestionDraft(text, answer, options, correctOption, explanation, topic)

package com.cihat.egitim.lottieanimation.ui.navigation

import android.net.Uri
import com.cihat.egitim.lottieanimation.domain.model.PostType

/** Route patterns and the functions that fill them in. */
object Routes {
    const val LIBRARY = "library"
    const val EXPLORE = "explore"
    const val PROFILE = "profile"
    const val CATEGORIES = "categories"
    const val AUTH = "auth"
    const val SETTINGS = "settings"
    const val BLOCKED = "blocked"

    const val QUIZ_ID = "quizId"
    const val QUESTION_ID = "questionId"
    const val BOX = "box"
    const val REVERSED = "reversed"
    const val UID = "uid"
    const val POST_ID = "postId"
    const val TYPE = "type"
    const val ID = "id"

    /** Navigation arguments have no null for numbers, so -1 stands for "all boxes". */
    const val ALL_BOXES = -1

    const val STUDY = "study?$QUIZ_ID={$QUIZ_ID}&$BOX={$BOX}&$REVERSED={$REVERSED}"
    const val QUESTIONS = "questions/{$QUIZ_ID}/{$BOX}"
    const val EDITOR = "editor/{$QUIZ_ID}?$QUESTION_ID={$QUESTION_ID}&$BOX={$BOX}"
    const val SHARE = "share/{$TYPE}/{$ID}"
    const val POST = "post/{$POST_ID}"
    const val USER = "user/{$UID}"

    fun study(quizId: String, box: Int?, reversed: Boolean) =
        "study?$QUIZ_ID=${Uri.encode(quizId)}&$BOX=${box ?: ALL_BOXES}&$REVERSED=$reversed"
    fun studyDue() = "study"
    fun questions(quizId: String, box: Int) = "questions/${Uri.encode(quizId)}/$box"
    fun newQuestion(quizId: String, box: Int = 0) = "editor/${Uri.encode(quizId)}?$BOX=$box"
    fun editQuestion(quizId: String, questionId: String) = "editor/${Uri.encode(quizId)}?$QUESTION_ID=${Uri.encode(questionId)}"
    fun share(type: PostType, id: String) = "share/${type.name}/${Uri.encode(id)}"
    fun post(id: String) = "post/${Uri.encode(id)}"
    fun user(uid: String) = "user/${Uri.encode(uid)}"
}

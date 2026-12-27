package com.cihat.egitim.lottieanimation.data.remote

import com.cihat.egitim.lottieanimation.data.local.CategoryEntity
import com.cihat.egitim.lottieanimation.data.local.QuestionEntity
import com.cihat.egitim.lottieanimation.data.local.QuizEntity
import com.cihat.egitim.lottieanimation.data.sync.LibraryMerger
import com.cihat.egitim.lottieanimation.data.sync.LibraryRemote
import com.cihat.egitim.lottieanimation.data.sync.QuizBundle
import com.cihat.egitim.lottieanimation.data.sync.RemoteBatch
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.Date
import kotlin.math.max

/**
 * users/{uid}/categories/{id} and users/{uid}/quizzes/{id}. A quiz document contains its
 * questions, so studying costs one write per quiz and not one per answer.
 */
class FirestoreLibraryRemote(private val firestore: FirebaseFirestore) : LibraryRemote {

    private fun categories(uid: String) = firestore.collection("users").document(uid).collection("categories")
    private fun quizzes(uid: String) = firestore.collection("users").document(uid).collection("quizzes")

    override suspend fun categoriesSince(uid: String, cursor: Long) =
        changesSince(categories(uid), cursor) { it.toCategory(uid) }

    override suspend fun quizzesSince(uid: String, cursor: Long) =
        changesSince(quizzes(uid), cursor) { it.toBundle(uid) }

    private suspend fun <T> changesSince(
        collection: CollectionReference,
        cursor: Long,
        map: (DocumentSnapshot) -> T
    ): RemoteBatch<T> = firebaseCall {
        val items = mutableListOf<T>()
        var newest = cursor
        var last: DocumentSnapshot? = null
        do {
            // Reads slightly into the past: writes can become visible out of order.
            var query = collection.orderBy(SYNCED_AT, Query.Direction.ASCENDING)
                .whereGreaterThan(SYNCED_AT, Timestamp(Date(max(0L, cursor - OVERLAP_MS))))
                .limit(PAGE)
            last?.let { query = query.startAfter(it) }
            val page = query.get(Source.SERVER).await().documents
            page.forEach { doc ->
                items += map(doc)
                newest = max(newest, doc.getTimestamp(SYNCED_AT)?.toDate()?.time ?: 0L)
            }
            last = page.lastOrNull()
        } while (page.size.toLong() == PAGE)
        RemoteBatch(items, newest)
    }

    override suspend fun pushCategory(uid: String, category: CategoryEntity): CategoryEntity = firebaseCall {
        val ref = categories(uid).document(category.id)
        firestore.runTransaction { tx ->
            val stored = tx.get(ref).takeIf { it.exists() }?.toCategory(uid)
            val merged = stored?.let { LibraryMerger.merge(category, it) } ?: category
            tx.set(ref, merged.toMap())
            merged.copy(dirty = false)
        }.await()
    }

    override suspend fun pushQuiz(uid: String, bundle: QuizBundle): QuizBundle = firebaseCall {
        val ref = quizzes(uid).document(bundle.quiz.id)
        firestore.runTransaction { tx ->
            val stored = tx.get(ref).takeIf { it.exists() }?.toBundle(uid)
            val merged = stored?.let { LibraryMerger.merge(bundle, it) } ?: bundle
            if (merged.approximateSize() > MAX_DOCUMENT_BYTES) return@runTransaction null
            tx.set(ref, merged.toMap())
            QuizBundle(merged.quiz.copy(dirty = false), merged.questions.map { it.copy(dirty = false) })
        }.await() ?: throw AppError.TooLarge()
    }

    private fun CategoryEntity.toMap() = mapOf(
        "parentId" to parentId,
        "name" to name,
        "position" to position,
        "updatedAt" to updatedAt,
        "deleted" to deleted,
        SYNCED_AT to FieldValue.serverTimestamp()
    )

    private fun DocumentSnapshot.toCategory(uid: String) = CategoryEntity(
        id = id,
        ownerId = uid,
        parentId = getString("parentId"),
        name = getString("name").orEmpty(),
        position = int("position"),
        updatedAt = getLong("updatedAt") ?: 0L,
        deleted = getBoolean("deleted") ?: false,
        dirty = false
    )

    private fun QuizBundle.toMap() = mapOf(
        "categoryId" to quiz.categoryId,
        "name" to quiz.name,
        "boxCount" to quiz.boxCount,
        "position" to quiz.position,
        "sourcePostId" to quiz.sourcePostId,
        "sourceAuthorId" to quiz.sourceAuthorId,
        "sourceAuthorName" to quiz.sourceAuthorName,
        "sourceAuthorPhotoUrl" to quiz.sourceAuthorPhotoUrl,
        "updatedAt" to quiz.updatedAt,
        "deleted" to quiz.deleted,
        "questions" to questions.associate { it.id to it.toMap() },
        SYNCED_AT to FieldValue.serverTimestamp()
    )

    private fun QuestionEntity.toMap(): Map<String, Any?> =
        if (deleted) {
            mapOf("deleted" to true, "updatedAt" to updatedAt)
        } else {
            mapOf(
                "text" to text,
                "answer" to answer,
                "options" to options,
                "correctOption" to correctOption,
                "explanation" to explanation,
                "topic" to topic,
                "box" to box,
                "nextReviewAt" to nextReviewAt,
                "position" to position,
                "updatedAt" to updatedAt,
                "deleted" to false
            )
        }

    private fun DocumentSnapshot.toBundle(uid: String): QuizBundle {
        val quiz = QuizEntity(
            id = id,
            ownerId = uid,
            categoryId = getString("categoryId"),
            name = getString("name").orEmpty(),
            boxCount = int("boxCount").coerceAtLeast(1),
            position = int("position"),
            sourcePostId = getString("sourcePostId"),
            sourceAuthorId = getString("sourceAuthorId"),
            sourceAuthorName = getString("sourceAuthorName"),
            sourceAuthorPhotoUrl = getString("sourceAuthorPhotoUrl"),
            updatedAt = getLong("updatedAt") ?: 0L,
            deleted = getBoolean("deleted") ?: false,
            dirty = false
        )
        val questions = (get("questions") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
            (value as? Map<*, *>)?.let { questionFrom(key.toString(), quiz.id, it) }
        }
        return QuizBundle(quiz, questions)
    }

    private fun questionFrom(id: String, quizId: String, map: Map<*, *>) = QuestionEntity(
        id = id,
        quizId = quizId,
        text = map.string("text"),
        answer = map.string("answer"),
        options = map.strings("options"),
        correctOption = map.intOrNull("correctOption"),
        explanation = map.string("explanation"),
        topic = map.string("topic"),
        box = map.intOrNull("box") ?: 0,
        nextReviewAt = (map["nextReviewAt"] as? Number)?.toLong(),
        position = map.intOrNull("position") ?: 0,
        updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: 0L,
        deleted = map["deleted"] as? Boolean ?: false,
        dirty = false
    )

    private fun QuizBundle.approximateSize(): Int = questions.filter { !it.deleted }.sumOf { q ->
        QUESTION_OVERHEAD_BYTES + utf8Size(q.text, q.answer, q.explanation, q.topic) + q.options.sumOf { utf8Size(it) }
    } + questions.count { it.deleted } * TOMBSTONE_BYTES

    private companion object {
        const val SYNCED_AT = "syncedAt"
        const val PAGE = 100L
        const val OVERLAP_MS = 60_000L
        const val TOMBSTONE_BYTES = 80
    }
}

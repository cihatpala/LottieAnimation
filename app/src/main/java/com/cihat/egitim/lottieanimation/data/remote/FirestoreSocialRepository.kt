package com.cihat.egitim.lottieanimation.data.remote

import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.Comment
import com.cihat.egitim.lottieanimation.domain.model.FeedSort
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.domain.model.Profile
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.model.ReportTarget
import com.cihat.egitim.lottieanimation.domain.model.ShareDraft
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.model.SharedQuiz
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.PostPage
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

/** Profiles, shared posts and everything people do with them. Rules are in firestore.rules. */
class FirestoreSocialRepository(
    private val firestore: FirebaseFirestore,
    private val user: StateFlow<UserAccount?>
) : SocialRepository {

    private val profiles = firestore.collection("profiles")
    private val posts = firestore.collection("posts")
    private val reports = firestore.collection("reports")
    private fun blocks(uid: String) = firestore.collection("users").document(uid).collection("blocks")

    /** Owner uid and the people they blocked, read once per account. */
    @Volatile
    private var blockedCache: Pair<String, Set<String>>? = null

    private fun me(): UserAccount = user.value ?: throw AppError.NotSignedIn()

    // Profiles

    override suspend fun ensureProfile(user: UserAccount) = firebaseCall {
        val ref = profiles.document(user.uid)
        if (ref.get(Source.SERVER).await().exists()) return@firebaseCall
        ref.set(
            mapOf(
                "name" to user.name.take(Limits.NAME),
                "photoUrl" to user.photoUrl,
                "bio" to "",
                "followerCount" to 0,
                "followingCount" to 0,
                "postCount" to 0,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    override suspend fun profile(uid: String): Profile = firebaseCall {
        profiles.document(uid).get().await().takeIf { it.exists() }?.toProfile() ?: throw AppError.NotFound()
    }

    override suspend fun updateProfile(name: String, bio: String) = firebaseCall {
        val uid = me().uid
        val cleanName = name.trim().take(Limits.NAME)
        profiles.document(uid).update("name", cleanName, "bio", bio.trim().take(Limits.BIO)).await()
        // Posts carry the author's name so the feed needs no extra reads.
        val mine = posts.whereEqualTo("authorId", uid).get().await().documents
        mine.chunked(BATCH).forEach { chunk ->
            firestore.runBatch { b -> chunk.forEach { b.update(it.reference, "authorName", cleanName) } }.await()
        }
    }

    // Feed

    override suspend fun feed(sort: FeedSort, query: String, cursor: Any?): PostPage = firebaseCall {
        if (sort == FeedSort.FOLLOWING) return@firebaseCall followingFeed(cursor as? Timestamp)
        val token = SearchKeywords.serverToken(query)
        var request: Query = posts
        if (token != null) request = request.whereArrayContains("keywords", token)
        request = when (sort) {
            FeedSort.POPULAR -> request.orderBy("likeCount", Query.Direction.DESCENDING)
                .orderBy(CREATED_AT, Query.Direction.DESCENDING)
            else -> request.orderBy(CREATED_AT, Query.Direction.DESCENDING)
        }
        page(request, cursor) { token == null || SearchKeywords.matches(query, "${it.title} ${it.authorName}") }
    }

    override suspend fun postsBy(uid: String, cursor: Any?): PostPage = firebaseCall {
        page(posts.whereEqualTo("authorId", uid).orderBy(CREATED_AT, Query.Direction.DESCENDING), cursor) { true }
    }

    private suspend fun page(query: Query, cursor: Any?, keep: (Post) -> Boolean): PostPage {
        val paged = (cursor as? DocumentSnapshot)?.let { query.startAfter(it) } ?: query
        val docs = paged.limit(PAGE.toLong()).get().await().documents
        val blocked = blockedIds()
        return PostPage(
            posts = docs.map { it.toPost() }.filter { it.authorId !in blocked && keep(it) },
            cursor = docs.lastOrNull().takeIf { docs.size == PAGE }
        )
    }

    /** Firestore accepts at most 30 values in one "in" filter, so the authors are split up. */
    private suspend fun followingFeed(before: Timestamp?): PostPage = coroutineScope {
        val ids = profiles.document(me().uid).collection("following").limit(MAX_FOLLOWING).get().await()
            .documents.map { it.id }
        val docs = ids.chunked(IN_LIMIT).map { chunk ->
            async {
                var q = posts.whereIn("authorId", chunk).orderBy(CREATED_AT, Query.Direction.DESCENDING)
                before?.let { q = q.whereLessThan(CREATED_AT, it) }
                q.limit(PAGE.toLong()).get().await().documents
            }
        }.awaitAll().flatten().sortedByDescending { it.getTimestamp(CREATED_AT) }.take(PAGE)
        val blocked = blockedIds()
        PostPage(
            posts = docs.map { it.toPost() }.filter { it.authorId !in blocked },
            cursor = docs.lastOrNull()?.getTimestamp(CREATED_AT).takeIf { docs.size == PAGE }
        )
    }

    override suspend fun post(id: String): Post = firebaseCall {
        posts.document(id).get().await().takeIf { it.exists() }?.toPost() ?: throw AppError.NotFound()
    }

    override suspend fun content(post: Post): SharedContent = firebaseCall {
        val docs = posts.document(post.id).collection("content").get().await().documents
            .filter { it.getString("authorId") == post.authorId }
        val tree = docs.find { it.id == TREE }
        SharedContent(
            categories = tree.maps("categories").map {
                Category(it.string("id"), it["parentId"] as? String, it.string("name"), it.intOrNull("position") ?: 0)
            },
            quizzes = docs.filter { it.id != TREE }.sortedBy { it.int("order") }.map { doc ->
                SharedQuiz(
                    id = doc.id,
                    categoryId = doc.getString("categoryId"),
                    name = doc.getString("name").orEmpty(),
                    boxCount = doc.int("boxCount").coerceIn(1, Limits.BOXES),
                    questions = doc.maps("questions").map { it.toDraft() },
                    originalAuthorName = doc.getString("originalAuthorName")
                )
            }
        )
    }

    /**
     * Uploads the content first and creates the post last. The post is what makes the content
     * visible, so a dropped connection never leaves a half shared category in the feed.
     */
    override suspend fun publish(draft: ShareDraft): String = firebaseCall {
        val account = me()
        val quizzes = draft.content.quizzes.filter { it.questions.isNotEmpty() }
        if (quizzes.isEmpty()) throw AppError.NothingToShare()
        if (quizzes.size > Limits.QUIZZES_PER_POST || quizzes.any { it.approximateSize() > MAX_DOCUMENT_BYTES }) {
            throw AppError.TooLarge()
        }
        ensureProfile(account)
        val ref = posts.document()
        val content = ref.collection("content")
        try {
            content.document(TREE).set(
                mapOf(
                    "authorId" to account.uid,
                    "categories" to draft.content.categories.map {
                        mapOf("id" to it.id, "parentId" to it.parentId, "name" to it.name, "position" to it.position)
                    }
                )
            ).await()
            quizzes.forEachIndexed { order, quiz -> content.document(quiz.id).set(quiz.toMap(account.uid, order)).await() }
            val profile = profiles.document(account.uid).get(Source.SERVER).await()
            val authorName = profile.getString("name") ?: account.name
            firestore.runBatch { batch ->
                batch.set(
                    ref,
                    mapOf(
                        "type" to draft.type.name,
                        "title" to draft.title.trim().take(Limits.NAME),
                        "description" to draft.description.trim().take(Limits.DESCRIPTION),
                        "authorId" to account.uid,
                        "authorName" to authorName,
                        "authorPhotoUrl" to account.photoUrl,
                        "originalAuthorName" to quizzes.mapNotNull { it.originalAuthorName }.distinct()
                            .joinToString(", ").take(Limits.NAME).ifEmpty { null },
                        "quizCount" to quizzes.size,
                        "questionCount" to quizzes.sumOf { it.questions.size },
                        "keywords" to SearchKeywords.index(draft.title, authorName),
                        "likeCount" to 0,
                        "commentCount" to 0,
                        "importCount" to 0,
                        CREATED_AT to FieldValue.serverTimestamp()
                    )
                )
                batch.update(profiles.document(account.uid), "postCount", FieldValue.increment(1))
            }.await()
        } catch (e: Exception) {
            // Best effort, the leftovers are not reachable from anywhere.
            quizzes.map { content.document(it.id) }.plus(content.document(TREE)).forEach { it.delete() }
            throw e
        }
        ref.id
    }

    override suspend fun deletePost(id: String) = firebaseCall {
        val ref = posts.document(id)
        firestore.runBatch { batch ->
            batch.delete(ref)
            batch.update(profiles.document(me().uid), "postCount", FieldValue.increment(-1))
        }.await()
        listOf("content", "comments", "likes", "imports").forEach { deleteAll(ref.collection(it)) }
    }

    // Likes and imports

    override suspend fun likedPostIds(postIds: List<String>): Set<String> = firebaseCall {
        val uid = user.value?.uid ?: return@firebaseCall emptySet()
        coroutineScope {
            postIds.map { id ->
                async { id.takeIf { posts.document(id).collection("likes").document(uid).get().await().exists() } }
            }.awaitAll().filterNotNull().toSet()
        }
    }

    override suspend fun setLiked(postId: String, liked: Boolean) = firebaseCall {
        val uid = me().uid
        val post = posts.document(postId)
        val like = post.collection("likes").document(uid)
        firestore.runTransaction { tx ->
            if (tx.get(like).exists() != liked) {
                if (liked) tx.set(like, mark(uid)) else tx.delete(like)
                tx.update(post, "likeCount", FieldValue.increment(if (liked) 1L else -1L))
            }
        }.await()
        Unit
    }

    override suspend fun markImported(postId: String) = firebaseCall {
        val uid = me().uid
        val post = posts.document(postId)
        val mark = post.collection("imports").document(uid)
        firestore.runTransaction { tx ->
            if (!tx.get(mark).exists()) {
                tx.set(mark, mark(uid))
                tx.update(post, "importCount", FieldValue.increment(1L))
            }
        }.await()
        Unit
    }

    // Comments

    override suspend fun comments(postId: String): List<Comment> = firebaseCall {
        val blocked = blockedIds()
        posts.document(postId).collection("comments")
            .orderBy(CREATED_AT, Query.Direction.DESCENDING).limit(MAX_COMMENTS).get().await()
            .documents.map { it.toComment() }.filter { it.authorId !in blocked }
    }

    override suspend fun addComment(postId: String, text: String): Comment = firebaseCall {
        val account = me()
        ensureProfile(account)
        val name = profiles.document(account.uid).get().await().getString("name") ?: account.name
        val post = posts.document(postId)
        val ref = post.collection("comments").document()
        val clean = text.trim().take(Limits.COMMENT)
        firestore.runBatch { batch ->
            batch.set(
                ref,
                mapOf(
                    "authorId" to account.uid,
                    "authorName" to name,
                    "authorPhotoUrl" to account.photoUrl,
                    "text" to clean,
                    CREATED_AT to FieldValue.serverTimestamp()
                )
            )
            // The rules use lastCommentId to check that the counter moves with a real comment.
            batch.update(post, "commentCount", FieldValue.increment(1), "lastCommentId", ref.id)
        }.await()
        Comment(ref.id, account.uid, name, account.photoUrl, clean, System.currentTimeMillis())
    }

    override suspend fun deleteComment(postId: String, commentId: String) = firebaseCall {
        val post = posts.document(postId)
        val comment = post.collection("comments").document(commentId)
        firestore.runTransaction { tx ->
            val postExists = tx.get(post).exists()
            if (tx.get(comment).exists()) {
                tx.delete(comment)
                if (postExists) {
                    tx.update(post, "commentCount", FieldValue.increment(-1), "lastCommentId", commentId)
                }
            }
        }.await()
        Unit
    }

    // Following

    override suspend fun isFollowing(uid: String): Boolean = firebaseCall {
        val mine = user.value?.uid ?: return@firebaseCall false
        profiles.document(mine).collection("following").document(uid).get().await().exists()
    }

    override suspend fun setFollowing(uid: String, following: Boolean) = firebaseCall {
        val mine = me().uid
        if (following) ensureProfile(me())
        val target = profiles.document(uid)
        val follower = target.collection("followers").document(mine)
        val entry = profiles.document(mine).collection("following").document(uid)
        firestore.runTransaction { tx ->
            val targetExists = tx.get(target).exists()
            val step = FieldValue.increment(if (following) 1L else -1L)
            if (tx.get(entry).exists() != following && (targetExists || !following)) {
                if (following) {
                    tx.set(follower, mark(mine))
                    tx.set(entry, mark(uid))
                } else {
                    tx.delete(follower)
                    tx.delete(entry)
                }
                if (targetExists) tx.update(target, "followerCount", step)
                tx.update(profiles.document(mine), "followingCount", step)
            }
        }.await()
        Unit
    }

    // Safety

    override suspend fun blockedUsers(): List<Profile> = firebaseCall {
        val ids = blocks(me().uid).get().await().documents.map { it.id }
        coroutineScope {
            ids.map { id ->
                async { profiles.document(id).get().await().takeIf { it.exists() }?.toProfile() ?: Profile(id, "") }
            }.awaitAll()
        }
    }

    override suspend fun setBlocked(uid: String, blocked: Boolean) = firebaseCall {
        val mine = me().uid
        if (blocked) setFollowing(uid, false)
        val ref = blocks(mine).document(uid)
        if (blocked) ref.set(mark(uid)).await() else ref.delete().await()
        blockedCache = null
    }

    private suspend fun blockedIds(): Set<String> {
        val uid = user.value?.uid ?: return emptySet()
        blockedCache?.let { (owner, ids) -> if (owner == uid) return ids }
        val ids = blocks(uid).get().await().documents.mapTo(HashSet()) { it.id }
        blockedCache = uid to ids
        return ids
    }

    override suspend fun report(target: ReportTarget, targetId: String, reason: String) = firebaseCall {
        reports.add(
            mapOf(
                "target" to target.name,
                "targetId" to targetId,
                "reason" to reason.take(Limits.COMMENT),
                "reporterId" to me().uid,
                CREATED_AT to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    // Account removal

    override suspend fun deleteAllUserData() = firebaseCall {
        val uid = me().uid
        posts.whereEqualTo("authorId", uid).get(Source.SERVER).await().documents.forEach { deletePost(it.id) }
        firestore.collectionGroup("comments").whereEqualTo("authorId", uid).get(Source.SERVER).await()
            .documents.forEach { deleteComment(it.postId(), it.id) }
        firestore.collectionGroup("likes").whereEqualTo("uid", uid).get(Source.SERVER).await()
            .documents.forEach { setLiked(it.postId(), false) }
        firestore.collectionGroup("imports").whereEqualTo("uid", uid).get(Source.SERVER).await()
            .documents.forEach { it.reference.delete().await() }

        val profile = profiles.document(uid)
        profile.collection("following").get(Source.SERVER).await().documents.forEach { setFollowing(it.id, false) }
        deleteAll(profile.collection("followers"))
        val library = firestore.collection("users").document(uid)
        listOf("categories", "quizzes", "blocks").forEach { deleteAll(library.collection(it)) }
        profile.delete().await()
        blockedCache = null
    }

    private fun DocumentSnapshot.postId(): String = reference.parent.parent!!.id

    private suspend fun deleteAll(collection: CollectionReference) {
        do {
            val docs = collection.limit(BATCH.toLong()).get(Source.SERVER).await().documents
            if (docs.isNotEmpty()) firestore.runBatch { b -> docs.forEach { b.delete(it.reference) } }.await()
        } while (docs.size == BATCH)
    }

    // Mapping

    private fun mark(uid: String) = mapOf("uid" to uid, CREATED_AT to FieldValue.serverTimestamp())

    private fun DocumentSnapshot.toProfile() = Profile(
        uid = id,
        name = getString("name").orEmpty(),
        photoUrl = getString("photoUrl"),
        bio = getString("bio").orEmpty(),
        followerCount = int("followerCount"),
        followingCount = int("followingCount"),
        postCount = int("postCount")
    )

    private fun DocumentSnapshot.toPost() = Post(
        id = id,
        type = PostType.entries.find { it.name == getString("type") } ?: PostType.QUIZ,
        title = getString("title").orEmpty(),
        description = getString("description").orEmpty(),
        authorId = getString("authorId").orEmpty(),
        authorName = getString("authorName").orEmpty(),
        authorPhotoUrl = getString("authorPhotoUrl"),
        originalAuthorName = getString("originalAuthorName"),
        quizCount = int("quizCount"),
        questionCount = int("questionCount"),
        likeCount = int("likeCount"),
        commentCount = int("commentCount"),
        importCount = int("importCount"),
        createdAt = getTimestamp(CREATED_AT)?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toComment() = Comment(
        id = id,
        authorId = getString("authorId").orEmpty(),
        authorName = getString("authorName").orEmpty(),
        authorPhotoUrl = getString("authorPhotoUrl"),
        text = getString("text").orEmpty(),
        createdAt = getTimestamp(CREATED_AT)?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun DocumentSnapshot?.maps(field: String): List<Map<*, *>> =
        (this?.get(field) as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()

    private fun SharedQuiz.toMap(uid: String, order: Int) = mapOf(
        "authorId" to uid,
        "order" to order,
        "categoryId" to categoryId,
        "name" to name,
        "boxCount" to boxCount,
        "originalAuthorName" to originalAuthorName,
        "questions" to questions.map {
            mapOf(
                "text" to it.text,
                "answer" to it.answer,
                "options" to it.options,
                "correctOption" to it.correctOption,
                "explanation" to it.explanation,
                "topic" to it.topic
            )
        }
    )

    private fun Map<*, *>.toDraft() = QuestionDraft(
        text = string("text"),
        answer = string("answer"),
        options = strings("options"),
        correctOption = intOrNull("correctOption"),
        explanation = string("explanation"),
        topic = string("topic")
    )

    private fun SharedQuiz.approximateSize(): Int = questions.sumOf { q ->
        QUESTION_OVERHEAD_BYTES + utf8Size(q.text, q.answer, q.explanation, q.topic) + q.options.sumOf { utf8Size(it) }
    }

    private companion object {
        const val CREATED_AT = "createdAt"
        const val TREE = "tree"
        const val PAGE = 20
        const val IN_LIMIT = 30
        const val BATCH = 200
        const val MAX_FOLLOWING = 300L
        const val MAX_COMMENTS = 200L
    }
}

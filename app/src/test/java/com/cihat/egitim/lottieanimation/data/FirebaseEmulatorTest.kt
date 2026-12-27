package com.cihat.egitim.lottieanimation.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.cihat.egitim.lottieanimation.data.auth.FirebaseAuthRepository
import com.cihat.egitim.lottieanimation.data.auth.GoogleIdTokenProvider
import com.cihat.egitim.lottieanimation.data.local.AppDatabase
import com.cihat.egitim.lottieanimation.data.remote.FirestoreLibraryRemote
import com.cihat.egitim.lottieanimation.data.remote.FirestoreSocialRepository
import com.cihat.egitim.lottieanimation.data.repository.OfflineLibraryRepository
import com.cihat.egitim.lottieanimation.data.sync.SyncEngine
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.FeedSort
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.model.ShareDraft
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.LooperMode

/**
 * The real Firebase code against the local emulators and the real security rules.
 * Skipped in a normal run, start it with: cd firestore-tests && npm run test:app
 */
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class FirebaseEmulatorTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val stamp = System.nanoTime()

    private inner class Person(val name: String, firestoreHost: String, authHost: String) {
        private val app = FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder().setProjectId("demo-app").setApplicationId("1:1:android:1").setApiKey("fake").build(),
            "$name-$stamp"
        )
        private val firestore = FirebaseFirestore.getInstance(app).apply { useEmulator(firestoreHost) }
        val auth = FirebaseAuthRepository(
            FirebaseAuth.getInstance(app).apply { useEmulator(authHost) }, GoogleIdTokenProvider(context, "unused")
        )
        val social = FirestoreSocialRepository(firestore, auth.user)
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val owner = MutableStateFlow("")
        val library = OfflineLibraryRepository(db, owner)
        private val engine = SyncEngine(db, FirestoreLibraryRemote(firestore))
        val uid get() = auth.user.value!!.uid
        suspend fun sync() = engine.sync(uid)

        suspend fun register() {
            auth.register(name, "$name$stamp@example.com", "secret1")
            owner.value = uid
            social.ensureProfile(auth.user.value!!)
        }

        private fun FirebaseFirestore.useEmulator(host: String) = useEmulator(host.substringBefore(':'), host.substringAfter(':').toInt())
        private fun FirebaseAuth.useEmulator(host: String) = useEmulator(host.substringBefore(':'), host.substringAfter(':').toInt())
    }

    @Test
    fun `share, find, take, like, comment, follow, sync and delete`() {
        val firestoreHost = System.getenv("FIRESTORE_EMULATOR_HOST")
        val authHost = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
        assumeNotNull(firestoreHost, authHost)
        runBlocking { withTimeout(60_000) { withContext(Dispatchers.IO) { scenario(firestoreHost!!, authHost!!) } } }
    }

    private suspend fun CoroutineScope.scenario(firestoreHost: String, authHost: String) {
        val ali = Person("Ali", firestoreHost, authHost)
        val veli = Person("Veli", firestoreHost, authHost)
        ali.register()
        veli.register()
        assertEquals("Ali", ali.auth.user.value!!.name)

        // Sharing a category
        val root = ali.library.createCategory("İngilizce", null)
        val quiz = ali.library.createQuiz("Fiiller", 4, ali.library.createCategory("Temel", root))
        ali.library.addQuestions(quiz, listOf(QuestionDraft.card("go", "gitmek"), QuestionDraft.multipleChoice("be?", listOf("olmak", "almak"), 0)))
        val postId = ali.social.publish(ShareDraft(PostType.CATEGORY, "İngilizce $stamp", "Temel fiiller", ali.library.categoryContent(root)))

        // Finding and taking it
        val found = veli.social.feed(FeedSort.NEWEST, "ingilizce $stamp", null).posts.single()
        assertEquals(postId, found.id)
        assertEquals("Ali", found.authorName)
        assertTrue(veli.social.feed(FeedSort.POPULAR, "", null).posts.any { it.id == postId })
        val content = veli.social.content(found)
        assertEquals(listOf("go", "be?"), content.quizzes.single().questions.map { it.text })
        veli.library.importContent(found, content)
        veli.social.markImported(postId)
        veli.social.markImported(postId)

        // Likes, comments and follows
        veli.social.setLiked(postId, true)
        veli.social.setLiked(postId, true)
        assertEquals(setOf(postId), veli.social.likedPostIds(listOf(postId)))
        val comment = veli.social.addComment(postId, "Teşekkürler")
        ali.social.addComment(postId, "Rica ederim")
        assertEquals(setOf("Teşekkürler", "Rica ederim"), ali.social.comments(postId).map { it.text }.toSet())
        veli.social.setFollowing(ali.uid, true)
        assertTrue(veli.social.isFollowing(ali.uid))
        assertEquals(listOf(postId), veli.social.feed(FeedSort.FOLLOWING, "", null).posts.map { it.id })
        val counted = ali.social.post(postId)
        assertEquals(listOf(1, 2, 1), listOf(counted.likeCount, counted.commentCount, counted.importCount))
        val profile = veli.social.profile(ali.uid)
        assertEquals(listOf(1, 1), listOf(profile.followerCount, profile.postCount))

        // Renaming reaches the post
        ali.social.updateProfile("Ali Can", "Merhaba")
        assertEquals("Ali Can", veli.social.post(postId).authorName)

        // Blocking
        ali.social.setBlocked(veli.uid, true)
        assertEquals(listOf("Rica ederim"), ali.social.comments(postId).map { it.text })
        try {
            veli.social.addComment(postId, "hâlâ buradayım")
            fail("a blocked person could comment")
        } catch (e: AppError.PermissionDenied) {
            // expected
        }
        ali.social.setBlocked(veli.uid, false)

        // The author removes a comment
        ali.social.deleteComment(postId, comment.id)
        assertEquals(1, ali.social.post(postId).commentCount)

        // A second phone of the same account gets the library and the progress
        val question = ali.library.questionIds(quiz, null).first()
        ali.library.recordAnswer(question, true)
        ali.sync()
        val phone = Person("Tablet", firestoreHost, authHost)
        phone.auth.signIn("Ali$stamp@example.com", "secret1")
        phone.owner.value = phone.uid
        phone.sync()
        assertEquals(listOf(1, 1, 0, 0), phone.library.quizzes.first().single().boxSizes)
        assertEquals(ali.library.categories.first().toSet(), phone.library.categories.first().toSet())
        phone.library.deleteQuestion(question)
        phone.sync()
        ali.sync()
        assertEquals(1, ali.library.questionIds(quiz, null).size)
        assertEquals(0, ali.db.libraryDao().observeDirtyCount(ali.uid).first())

        // Deleting the accounts leaves nothing behind
        veli.social.addComment(postId, "Son yorum")
        veli.social.deleteAllUserData()
        veli.auth.deleteAccount()
        val after = ali.social.post(postId)
        assertEquals(listOf(0, 1), listOf(after.likeCount, after.commentCount))
        assertEquals(0, ali.social.profile(ali.uid).followerCount)
        ali.social.deleteAllUserData()
        assertFalse(phone.social.feed(FeedSort.NEWEST, "", null).posts.any { it.id == postId })
        ali.auth.deleteAccount()
    }
}

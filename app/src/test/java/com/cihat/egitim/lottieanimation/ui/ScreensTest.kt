package com.cihat.egitim.lottieanimation.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import com.airbnb.lottie.LottieCompositionFactory
import com.cihat.egitim.lottieanimation.R
import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.Comment
import com.cihat.egitim.lottieanimation.domain.model.FeedSort
import com.cihat.egitim.lottieanimation.domain.model.LibraryStats
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.domain.model.Profile
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.model.Quiz
import com.cihat.egitim.lottieanimation.domain.model.QuizSource
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.model.SharedQuiz
import com.cihat.egitim.lottieanimation.domain.model.ThemeMode
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.SyncStatus
import com.cihat.egitim.lottieanimation.ui.auth.AuthScreen
import com.cihat.egitim.lottieanimation.ui.auth.AuthState
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesActions
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesScreen
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesState
import com.cihat.egitim.lottieanimation.ui.common.FeedState
import com.cihat.egitim.lottieanimation.ui.components.PostActions
import com.cihat.egitim.lottieanimation.ui.explore.ExploreScreen
import com.cihat.egitim.lottieanimation.ui.explore.ExploreState
import com.cihat.egitim.lottieanimation.ui.library.LibraryActions
import com.cihat.egitim.lottieanimation.ui.library.LibraryScreen
import com.cihat.egitim.lottieanimation.ui.library.LibraryState
import com.cihat.egitim.lottieanimation.ui.post.PostScreen
import com.cihat.egitim.lottieanimation.ui.post.PostScreenActions
import com.cihat.egitim.lottieanimation.ui.post.PostState
import com.cihat.egitim.lottieanimation.ui.profile.ProfileActions
import com.cihat.egitim.lottieanimation.ui.profile.ProfileDetails
import com.cihat.egitim.lottieanimation.ui.profile.ProfileScreen
import com.cihat.egitim.lottieanimation.ui.profile.ProfileState
import com.cihat.egitim.lottieanimation.ui.questions.EditorMode
import com.cihat.egitim.lottieanimation.ui.questions.EditorState
import com.cihat.egitim.lottieanimation.ui.questions.QuestionEditorScreen
import com.cihat.egitim.lottieanimation.ui.settings.SettingsActions
import com.cihat.egitim.lottieanimation.ui.settings.SettingsScreen
import com.cihat.egitim.lottieanimation.ui.settings.SettingsState
import com.cihat.egitim.lottieanimation.ui.share.ShareScreen
import com.cihat.egitim.lottieanimation.ui.share.ShareState
import com.cihat.egitim.lottieanimation.ui.study.StudyActions
import com.cihat.egitim.lottieanimation.ui.study.StudyScreen
import com.cihat.egitim.lottieanimation.ui.study.StudyState
import com.cihat.egitim.lottieanimation.ui.theme.LottieAnimationTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws every screen with sample data. The pictures are written to app/build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "tr-w400dp-h850dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()

    /** Loads the box animation up front, so that it is already in Lottie's cache when a screen asks for it. */
    @Before
    fun loadAnimation() {
        LottieCompositionFactory.fromRawResSync(RuntimeEnvironment.getApplication(), R.raw.animation_box_no_circle)
    }

    private val me = UserAccount("me", "Deniz", "deniz@example.com", null)
    private val english = Category("en", null, "İngilizce")
    private val verbs = Category("verbs", "en", "Fiiller")
    private val history = Category("tr", null, "Tarih", 1)
    private val categories = listOf(english, verbs, history)
    private val quizzes = listOf(
        QuizSummary(Quiz("q1", "verbs", "Düzensiz fiiller", 4), listOf(12, 5, 3, 8), 9),
        QuizSummary(Quiz("q2", "tr", "Osmanlı padişahları", 4, source = QuizSource("p", "ayse", "Ayşe Demir", null)), listOf(36, 0, 0, 0), 0),
        QuizSummary(Quiz("q3", null, "Kimya formülleri", 3), listOf(0, 0, 0), 0)
    )
    private val posts = listOf(
        Post("p1", PostType.CATEGORY, "Osmanlı tarihi", "Kuruluştan yıkılışa bütün konular, alt kategorileriyle.", "ayse", "Ayşe Demir", null, null, 6, 184, 42, 7, 31, System.currentTimeMillis() - 7_200_000),
        Post("p2", PostType.QUIZ, "En sık kullanılan 100 kelime", "", "me", "Deniz", null, null, 1, 100, 12, 0, 5, System.currentTimeMillis() - 86_400_000)
    )
    private val postActions = PostActions({}, {}, {})

    private fun show(name: String, dark: Boolean = false, animated: Boolean = false, content: @Composable () -> Unit) {
        if (animated) compose.mainClock.autoAdvance = false
        compose.setContent { LottieAnimationTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT) { content() } }
        if (animated) {
            // The animation file is read in the background.
            repeat(10) { Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeBy(200) }
        }
        save(name)
    }

    private fun save(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val view = (compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun libraryActions(onShare: (String) -> Unit = {}, onStudy: (String, Int?, Boolean) -> Unit = { _, _, _ -> }) =
        LibraryActions({}, {}, { _, _, _ -> }, { _, _, _ -> }, {}, {}, onStudy, {}, { _, _ -> }, {}, onShare, {})

    @Test
    fun library() {
        var started: Triple<String, Int?, Boolean>? = null
        show("library") {
            LibraryScreen(LibraryState(false, me, categories, quizzes, 3, null, 9), libraryActions(onStudy = { q, b, r -> started = Triple(q, b, r) }))
        }
        compose.onNodeWithText("9 soru seni bekliyor").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Başlat").onFirst().performClick()
        compose.onNodeWithText("Hepsini sor").performClick()
        assertEquals(Triple("q1", null, false), started)
    }

    @Test
    fun librarySwipe() {
        var shared: String? = null
        show("library-dark", dark = true) {
            LibraryScreen(LibraryState(false, me, categories, quizzes, 3, null, 9), libraryActions(onShare = { shared = it }))
        }
        compose.onNodeWithText("Düzensiz fiiller").performTouchInput { swipeRight() }
        compose.waitForIdle()
        save("library-swipe")
        compose.onNodeWithContentDescription("Paylaş").performClick()
        assertEquals("q1", shared)
    }

    @Test
    fun libraryEmpty() = show("library-empty") { LibraryScreen(LibraryState(isLoading = false), libraryActions()) }

    @Test
    fun categories() {
        val shown = mutableListOf<String>()
        show("categories") {
            CategoriesScreen(
                CategoriesState(false, CategoryTree.build(categories), mapOf("verbs" to 1, "tr" to 1)),
                CategoriesActions({}, { _, _ -> }, { _, _ -> }, {}, {}, { shown += it })
            )
        }
        compose.onNodeWithText("İngilizce").performClick()
        compose.onNodeWithText("Fiiller").assertIsDisplayed()
        save("categories-open")
    }

    private val card = Question("1", "q1", "go", "went · gone", topic = "Fiiller", explanation = "I went home.")
    private val choice = Question(
        "2", "q2", "İstanbul hangi yılda fethedildi?", "1453", listOf("1389", "1402", "1453", "1517", "1526"), 2, "II. Mehmed döneminde.", "Tarih"
    )
    private val studyActions = StudyActions({}, {}, {}, {}, {}, {})

    @Test
    fun studyCard() = show("study-card", animated = true) {
        StudyScreen(StudyState(false, card, position = 2, total = 12), studyActions)
    }

    @Test
    fun studyCardOpen() {
        show("study-card-open", animated = true) {
            StudyScreen(StudyState(false, card, isAnswerVisible = true, position = 2, total = 12), studyActions)
        }
        compose.onNodeWithText("went · gone").assertIsDisplayed()
    }

    @Test
    fun studyChoice() = show("study-choice") {
        StudyScreen(StudyState(false, choice, isAnswerVisible = true, chosenOption = 1, position = 3, total = 12), studyActions)
    }

    @Test
    fun studyResult() = show("study-result") {
        StudyScreen(StudyState(false, total = 12, correct = 9, wrong = 3, isFinished = true), studyActions)
    }

    @Test
    fun editorChoice() = show("editor-choice") {
        QuestionEditorScreen(
            EditorState(
                quizName = "Osmanlı padişahları", boxCount = 4, mode = EditorMode.MULTIPLE_CHOICE, text = choice.text,
                options = choice.options, correctOption = 2, topicSuggestions = listOf("Kuruluş", "Yükselme")
            ), {}, {}, {}, {}, {}
        )
    }

    @Test
    fun editorBulk() {
        show("editor-bulk") {
            QuestionEditorScreen(
                EditorState(quizName = "Kelimeler", boxCount = 4, mode = EditorMode.BULK, bulkText = "apple - elma\nbook - kitap\nbozuk satır"),
                {}, {}, {}, {}, {}
            )
        }
        compose.onNodeWithText("2 kart hazır").assertIsDisplayed()
    }

    @Test
    fun editorNeedsBothSides() {
        show("editor-card") { QuestionEditorScreen(EditorState(quizName = "Kelimeler", boxCount = 4, text = "apple"), {}, {}, {}, {}, {}) }
        compose.onNodeWithText("Kaydet").assertIsNotEnabled()
    }

    @Test
    fun explore() = show("explore") {
        ExploreScreen(ExploreState(FeedSort.NEWEST, "", FeedState(posts, setOf("p1"))), postActions, {}, {}, {}, {}, {}, {})
    }

    @Test
    fun post() = show("post") {
        val content = SharedContent(
            listOf(Category("a", null, "Osmanlı tarihi"), Category("b", "a", "Kuruluş")),
            listOf(SharedQuiz("x", "b", "Savaşlar", 4, List(5) { QuestionDraft.card("Soru ${it + 1}", "Cevap") }))
        )
        val comments = listOf(Comment("c", "me", "Deniz", null, "Çok işime yaradı, teşekkürler!", System.currentTimeMillis() - 600_000))
        PostScreen(
            PostState(posts[0].copy(commentCount = 1), content, comments, liked = true, myId = "me"),
            PostScreenActions({}, {}, {}, {}, {}, { _, _ -> }, {}, {}, { _, _, _ -> }, {})
        )
    }

    @Test
    fun profile() = show("profile") {
        ProfileScreen(
            ProfileState(me, true, ProfileDetails(Profile("me", "Deniz", bio = "Her gün 20 kelime.", followerCount = 18, followingCount = 7, postCount = 1)), LibraryStats(3, 64, 8, 9), FeedState(posts.drop(1))),
            postActions, ProfileActions(null, {}, {}, {}, {}, {}, {}, { _, _ -> }, {})
        )
    }

    @Test
    fun profileSignedOut() = show("profile-signed-out") {
        ProfileScreen(ProfileState(isMine = true, stats = LibraryStats(3, 64, 8, 9)), postActions, ProfileActions(null, {}, {}, {}, {}, {}, {}, { _, _ -> }, {}))
    }

    @Test
    fun auth() = show("auth") { AuthScreen(AuthState(), {}, {}, {}, {}) }

    @Test
    fun share() = show("share") {
        val content = SharedContent(listOf(english, verbs), listOf(SharedQuiz("x", "verbs", "Düzensiz fiiller", 4, List(28) { QuestionDraft.card("a", "b") })))
        ShareScreen(ShareState(PostType.CATEGORY, content, "İngilizce"), true, {}, {}, {}, {}, {})
    }

    @Test
    fun settings() = show("settings", dark = true) {
        SettingsScreen(SettingsState(ThemeMode.DARK, me, SyncStatus.Synced(System.currentTimeMillis())), SettingsActions({}, {}, {}, {}, {}, {}))
    }
}

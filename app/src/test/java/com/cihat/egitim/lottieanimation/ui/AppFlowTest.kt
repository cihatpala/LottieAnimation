package com.cihat.egitim.lottieanimation.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.cihat.egitim.lottieanimation.LottieApplication
import com.cihat.egitim.lottieanimation.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The real app, from an empty start to a studied question, without an account.
 *
 * The window is small on purpose: under Robolectric any text field in an AlertDialog, even a bare
 * one, never becomes idle in a tall window.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = LottieApplication::class, qualifiers = "w320dp-h470dp-mdpi")
class AppFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) =
        compose.waitUntilAtLeastOneExists(hasText(text) or hasContentDescription(text), 10_000)

    private fun type(label: String, text: String) =
        compose.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(text)

    @Test
    fun `create a quiz, add a choice question, study it`() {
        waitFor("İlk quizini oluştur")
        compose.onNodeWithText("İlk quizini oluştur").performClick()
        compose.onNode(hasText("Ad") and hasSetTextAction()).performTextInput("Matematik")
        compose.onNodeWithText("Oluştur").performClick()
        waitFor("Matematik")

        compose.onNodeWithContentDescription("Başlat").performClick()
        compose.onNodeWithText("Soru ekle").performClick()
        waitFor("Çoktan seçmeli")
        compose.onNodeWithText("Çoktan seçmeli").performClick()
        type("Soru", "2 + 2 kaçtır?")
        type("A", "3")
        type("B", "4")
        compose.onNodeWithContentDescription("B doğru cevap").performClick()
        compose.onNodeWithText("Kaydet").performScrollTo().performClick()

        waitFor("1 soru seni bekliyor")
        compose.onNodeWithContentDescription("Tekrara başla").performClick()
        waitFor("2 + 2 kaçtır?")
        compose.onNodeWithText("4").performClick()
        waitFor("Devam")
        compose.onNodeWithText("Devam").performScrollTo().performClick()
        waitFor("1 sorudan 1 doğru, 0 yanlış")
        compose.onNodeWithText("Bitir").performClick()

        waitFor("1 soru")
        compose.onAllNodesWithContentDescription("Kutuları göster").onFirst().performClick()
        waitFor("Kutu 2")
        compose.onNodeWithText("Kutu 2").performScrollTo().performClick()
        waitFor("Matematik · Kutu 2")
        waitFor("2 + 2 kaçtır?")
    }

    @Test
    fun `every tab and menu entry opens`() {
        waitFor("Profil")
        compose.onNodeWithText("Profil").performClick()
        waitFor("Giriş yapmadın")
        compose.onNodeWithText("Keşfet").performClick()
        waitFor("Popüler")
        compose.onNodeWithText("Quizlerim").performClick()
        waitFor("Quiz ekle")
        listOf("Kategorilerim" to "Henüz kategorin yok", "Ayarlar" to "Tema", "Giriş yap veya kaydol" to "Şifremi unuttum").forEach { (entry, expected) ->
            compose.onNodeWithContentDescription("Menü").performClick()
            compose.waitForIdle()
            // Not a touch: under Robolectric touches do not reach the items of a Material drawer, even a bare one.
            compose.onNodeWithText(entry).performSemanticsAction(SemanticsActions.OnClick)
            waitFor(expected)
            compose.onNodeWithContentDescription("Geri").performClick()
            waitFor("Quiz ekle")
        }
    }
}

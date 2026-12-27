package com.cihat.egitim.lottieanimation.domain

import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft
import com.cihat.egitim.lottieanimation.domain.study.BulkCardParser
import com.cihat.egitim.lottieanimation.domain.study.LeitnerScheduler
import com.cihat.egitim.lottieanimation.domain.study.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyLogicTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `a right answer moves up and waits longer, a wrong one goes back to the start`() {
        val up = LeitnerScheduler.review(box = 1, boxCount = 4, correct = true, now = 1000)
        assertEquals(2, up.box)
        assertEquals(1000 + 4 * day, up.nextReviewAt)
        val down = LeitnerScheduler.review(box = 3, boxCount = 4, correct = false, now = 1000)
        assertEquals(0, down.box)
        assertEquals(1000, down.nextReviewAt)
    }

    @Test
    fun `the last box is the limit, also with a single box`() {
        assertEquals(3, LeitnerScheduler.review(3, 4, true, 0).box)
        assertEquals(0, LeitnerScheduler.review(0, 1, true, 0).box)
    }

    @Test
    fun `a session asks every question once and can repeat the wrong ones`() {
        var session = StudySession(listOf("a", "b", "c")).answer(true).answer(false)
        assertEquals("c", session.currentId)
        session = session.answer(false)
        assertTrue(session.isFinished)
        assertNull(session.currentId)
        assertEquals(1, session.correct)
        assertEquals(listOf("b", "c"), session.retryWrong().questionIds)
    }

    @Test
    fun `a question deleted during a session is skipped`() {
        val session = StudySession(listOf("a", "b")).answer(true).dropCurrent()
        assertTrue(session.isFinished)
        assertEquals(1, session.total)
    }

    @Test
    fun `pasted lines become cards`() {
        val result = BulkCardParser.parse("apple - elma\n\nwell-known;tanınmış\n1453 = İstanbul'un fethi\nbozuk satır\ncat\tkedi")
        assertEquals(
            listOf("apple" to "elma", "well-known" to "tanınmış", "1453" to "İstanbul'un fethi", "cat" to "kedi"),
            result.cards.map { it.text to it.answer }
        )
        assertEquals(listOf(5), result.rejectedLines)
    }

    @Test
    fun `drafts are checked`() {
        assertTrue(QuestionDraft.card("a", "b").isValid)
        assertFalse(QuestionDraft.card("a", " ").isValid)
        val choice = QuestionDraft.multipleChoice("2+2?", listOf("3", " 4 "), 1)
        assertTrue(choice.isValid)
        assertEquals("4", choice.answer)
        assertFalse(QuestionDraft.multipleChoice("2+2?", listOf("3", ""), 0).isValid)
        assertFalse(QuestionDraft.multipleChoice("2+2?", listOf("3", "4"), 5).isValid)
    }

    @Test
    fun `the category tree survives missing parents and cycles`() {
        val categories = listOf(
            Category("root", null, "İngilizce", 1), Category("child", "root", "Fiiller"), Category("leaf", "child", "Düzensiz"),
            Category("orphan", "gone", "Yetim", 0), Category("x", "y", "X"), Category("y", "x", "Y")
        )
        val tree = CategoryTree.build(categories)
        assertEquals(categories.map { it.id }.toSet(), CategoryTree.flatten(tree).map { it.first.id }.toSet())
        assertEquals(categories.size, CategoryTree.flatten(tree).size)
        assertEquals(setOf("root", "child", "leaf"), CategoryTree.subtreeIds(categories, "root"))
        assertEquals(setOf("x", "y"), CategoryTree.subtreeIds(categories, "x"))
        assertEquals(listOf("İngilizce", "Fiiller", "Düzensiz"), CategoryTree.path(categories, "leaf"))
        assertEquals(2, CategoryTree.path(categories, "x").size)
    }
}

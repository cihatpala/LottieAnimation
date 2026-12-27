package com.cihat.egitim.lottieanimation.domain.study

import kotlin.math.min

/** Where a question goes after an answer and when it should come back. */
data class ReviewResult(val box: Int, val nextReviewAt: Long)

/**
 * Leitner boxes: a right answer moves a question one box up, a wrong one sends it back
 * to the first box. The higher the box, the longer until the next review.
 */
object LeitnerScheduler {
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private val intervalDays = intArrayOf(1, 2, 4, 8, 16, 30, 60, 90, 120, 180)

    fun review(box: Int, boxCount: Int, correct: Boolean, now: Long): ReviewResult {
        val last = (boxCount - 1).coerceAtLeast(0)
        val next = if (correct) min(box + 1, last) else 0
        // A wrong answer is due right away so it can be repeated in the same day.
        val delay = if (correct) intervalDays[next.coerceIn(intervalDays.indices)] * DAY_MS else 0L
        return ReviewResult(next, now + delay)
    }
}

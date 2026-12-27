package com.cihat.egitim.lottieanimation.domain.study

import com.cihat.egitim.lottieanimation.domain.model.QuestionDraft

data class BulkParseResult(val cards: List<QuestionDraft>, val rejectedLines: List<Int>)

/**
 * Turns pasted lines such as "apple - elma" into cards. Accepts tab, ";", "=", ":" or a
 * dash surrounded by spaces, so words that contain a hyphen are not split.
 */
object BulkCardParser {
    private val separators = listOf("\t", ";", "=", " - ", " – ", " — ", ":")

    fun parse(input: String): BulkParseResult {
        val cards = mutableListOf<QuestionDraft>()
        val rejected = mutableListOf<Int>()
        input.lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val separator = separators.firstOrNull { it in line }
            val card = separator?.let {
                QuestionDraft.card(line.substringBefore(it), line.substringAfter(it))
            }
            if (card != null && card.isValid) cards += card else rejected += index + 1
        }
        return BulkParseResult(cards, rejected)
    }
}

package com.cihat.egitim.lottieanimation.data.remote

import java.util.Locale

/** Word prefixes stored with each post, because Firestore has no text search of its own. */
object SearchKeywords {
    private const val MIN = 2
    private const val MAX = 12
    private const val MAX_WORDS = 12
    private val turkish = Locale.forLanguageTag("tr")
    private val folding = mapOf('ı' to 'i', 'ş' to 's', 'ğ' to 'g', 'ü' to 'u', 'ö' to 'o', 'ç' to 'c', 'â' to 'a', 'î' to 'i', 'û' to 'u')

    /** Lower case words without Turkish accents, so "Ingilizce" finds "İngilizce". */
    fun words(text: String): List<String> = text.lowercase(turkish)
        .map { folding[it] ?: it }.joinToString("")
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= MIN }

    fun index(vararg texts: String): List<String> = texts.flatMap { words(it) }
        .distinct().take(MAX_WORDS)
        .flatMap { word -> (MIN..minOf(MAX, word.length)).map { word.take(it) } }
        .distinct()

    /** The most selective word goes to the server, the rest is checked with [matches]. */
    fun serverToken(query: String): String? = words(query).maxByOrNull { it.length }?.take(MAX)

    fun matches(query: String, text: String): Boolean {
        val words = words(text)
        return words(query).all { q -> words.any { it.startsWith(q) } }
    }
}

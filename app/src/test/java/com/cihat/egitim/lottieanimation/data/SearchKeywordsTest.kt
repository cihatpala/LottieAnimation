package com.cihat.egitim.lottieanimation.data

import com.cihat.egitim.lottieanimation.data.remote.SearchKeywords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchKeywordsTest {
    @Test
    fun `turkish letters do not get in the way`() {
        assertEquals(listOf("ingilizce", "calisma"), SearchKeywords.words("İngilizce ÇALIŞMA!"))
        assertTrue("ingil" in SearchKeywords.index("İngilizce fiiller"))
        assertTrue(SearchKeywords.matches("fiil ingilizce", "İngilizce Fiiller"))
        assertFalse(SearchKeywords.matches("almanca", "İngilizce Fiiller"))
    }

    @Test
    fun `every token sent to the server is in the index`() {
        val title = "Osmanlı kuruluşdönemipadişahları"
        assertTrue(SearchKeywords.serverToken("kuruluşdönemipadişahları")!! in SearchKeywords.index(title))
        assertNull(SearchKeywords.serverToken(" a "))
    }

    @Test
    fun `the index stays within the limit of the security rules`() {
        val long = List(40) { "uzunkelimeler$it" }.joinToString(" ")
        assertTrue(SearchKeywords.index(long).size <= 200)
    }
}

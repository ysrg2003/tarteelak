package com.example.quranoffline

import com.example.quranoffline.data.PhonemeText
import org.junit.Assert.assertEquals
import org.junit.Test

class PhonemeTextTest {
    @Test fun basmalaSampleTokensBecomeSpokenForms() {
        // The sample take on sdk.quranlab.ai: Al-Fatiha 1, token by token,
        // split here at the word bars of بسم الله الرحمن الرحيم.
        val words = listOf(
            listOf("ب", "i", "س", "م", "i"),
            listOf("ل", "aa", "ه", "i"),
            listOf("ر", "a", "ح", "م", "aa", "ن", "i"),
            listOf("ر", "a", "ح", "ii", "م"),
        )
        assertEquals("بسم لاه رحمان رحيم", PhonemeText.fromWords(words))
    }

    @Test fun shortVowelsDropAndLongVowelsCarry() {
        assertEquals("قال", PhonemeText.fromTokenNames(listOf("ق", "aa", "ل", "a")))
        assertEquals("قيل", PhonemeText.fromTokenNames(listOf("ق", "ii", "ل", "a")))
        assertEquals("قول", PhonemeText.fromTokenNames(listOf("ق", "uu", "ل", "u")))
        assertEquals("كتب", PhonemeText.fromTokenNames(listOf("ك", "a", "ت", "a", "ب", "a")))
    }

    @Test fun nonLetterTokensCarryNothing() {
        // Blank, word bar, ikhfa nasal and foreign-sound names are not single
        // Arabic letters; none of them may leak into the judged text.
        assertEquals("من", PhonemeText.fromTokenNames(listOf("م", "a", "ng", "ن", "|", "<blank>")))
        assertEquals("", PhonemeText.fromWords(listOf(emptyList(), listOf("a", "i"))))
    }
}

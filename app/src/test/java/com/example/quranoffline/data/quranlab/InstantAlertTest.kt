package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The experimental per-word alert changes when a take ends, and nothing else: off means the ayah's last word, on means
 * after every word.
 */
class InstantAlertTest {

    @Test
    fun offKeepsTheAyahRule() {
        assertFalse(TakeWindow.endsAfterThisWord(perWord = false, heard = 1, ayahWords = 4))
        assertFalse(TakeWindow.endsAfterThisWord(perWord = false, heard = 3, ayahWords = 4))
        assertTrue(TakeWindow.endsAfterThisWord(perWord = false, heard = 4, ayahWords = 4))
    }

    @Test
    fun onEndsAfterEveryWord() {
        assertTrue(TakeWindow.endsAfterThisWord(perWord = true, heard = 1, ayahWords = 4))
        assertTrue(TakeWindow.endsAfterThisWord(perWord = true, heard = 2, ayahWords = 4))
        assertTrue(TakeWindow.endsAfterThisWord(perWord = true, heard = 4, ayahWords = 4))
    }

    @Test
    fun nothingHeardNeverEndsATake() {
        assertFalse(TakeWindow.endsAfterThisWord(perWord = true, heard = 0, ayahWords = 4))
    }
}

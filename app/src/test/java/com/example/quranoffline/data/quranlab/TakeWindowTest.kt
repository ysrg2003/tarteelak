package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One ayah per take, and the rules that keep the accusation on the word that was actually wrong.
 */
class TakeWindowTest {

    @Test
    fun theTakeEndsWhenTheAyahsLastWordIsHeardWithoutAnySilence() {
        // Al-Fatiha ayah 2 has four words: the fourth word ends the take and the next one starts on ayah 3, whether or
        // not he paused. No silence is required to move on.
        assertFalse(TakeWindow.completed(heard = 3, ayahWords = 4))
        assertTrue(TakeWindow.completed(heard = 4, ayahWords = 4))
        assertTrue(TakeWindow.completed(heard = 5, ayahWords = 4))
        assertFalse(TakeWindow.completed(heard = 0, ayahWords = 0))
    }

    @Test
    fun onlyWordsHeActuallySaidCanBeFindings() {
        // The user's case: ayah 1 finished, two words into ayah 2, the mistake on the second of them.
        assertTrue(TakeWindow.counts(1, heard = 2))
        // The rest of ayah 2 was never said: no accusation there, and nothing on the screen.
        assertFalse(TakeWindow.counts(2, heard = 2))
        assertFalse(TakeWindow.counts(0, heard = 0))
    }
}

/** The take also ends at the first word the recitation never matched. */
class TakeEndsAtFailureTest {
    @org.junit.Test
    fun aSkippedWordEndsTheTake() {
        org.junit.Assert.assertTrue(TakeWindow.endsAtFailure(2))
        org.junit.Assert.assertFalse(TakeWindow.endsAtFailure(null))
    }
}

/** The text moving past the expected word is the failure signal that needs no timing. */
class TakeEndsWhenTextMovesPastTest {
    @org.junit.Test
    fun aWordTheTextMovedPastHasFailed() {
        // The expected word is 2 and the recitation has reached word 3: word 2 failed.
        org.junit.Assert.assertTrue(TakeWindow.textMovedPast(2, setOf(0, 1, 3)))
        // Nothing beyond it: still being spoken, or the take is at its end.
        org.junit.Assert.assertFalse(TakeWindow.textMovedPast(2, setOf(0, 1)))
        org.junit.Assert.assertFalse(TakeWindow.textMovedPast(0, emptySet()))
    }
}

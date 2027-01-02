package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cut signal is the follower's own failure state, not a word heard later and not silence: the alignment has reached
 * a word past the run that matched from the start.
 */
class ExpectedWordFailedTest {

    @Test
    fun theExpectedWordFailedWhenTheAlignmentWentPastIt() {
        assertTrue(TakeWindow.expectedWordFailed(heardWords = 2, reachedWord = 3))
        assertTrue(TakeWindow.expectedWordFailed(heardWords = 0, reachedWord = 1))
    }

    @Test
    fun stillBeingSpokenIsNotAFailure() {
        // The word being spoken is held back until it completes, so reachedWord equal to the run is normal.
        assertFalse(TakeWindow.expectedWordFailed(heardWords = 2, reachedWord = 2))
        assertFalse(TakeWindow.expectedWordFailed(heardWords = 2, reachedWord = 1))
        assertFalse(TakeWindow.expectedWordFailed(heardWords = 0, reachedWord = -1))
    }

    @Test
    fun aFollowerThatHeardNothingHasFailedNothing() {
        assertFalse(TakeWindow.expectedWordFailed(0, 0))
    }
}

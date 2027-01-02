package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.VoiceStartRestarter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The restart that follows a start-from-an-earlier-word by voice. The failure it exists to prevent is a restart that
 * runs inside the engine's own callback and leaves the microphone with no consumer, which the reciter would feel as the
 * app going deaf, so the property under test is when it runs, not only that it runs.
 */
class VoiceStartRestarterTest {

    private class Posted {
        val blocks = ArrayDeque<() -> Unit>()
        var restarts = 0
        val restarter = VoiceStartRestarter(post = { blocks.addLast(it) }, restart = { restarts++ })
        fun runPosted() {
            while (blocks.isNotEmpty()) blocks.removeFirst()()
        }
    }

    @Test
    fun theRestartDoesNotRunInsideTheCallback() {
        val posted = Posted()
        posted.restarter.onHeard(freshStart = true)
        assertEquals("nothing restarted while the update is still being handled", 0, posted.restarts)
        assertEquals("one restart is waiting", 1, posted.blocks.size)
        posted.runPosted()
        assertEquals("and it runs once the callback has returned", 1, posted.restarts)
    }

    @Test
    fun aSecondUpdateBeforeThePostRunsRestartsOnce() {
        val posted = Posted()
        posted.restarter.onHeard(true)
        posted.restarter.onHeard(true)
        assertEquals("the second update does not queue a second restart", 1, posted.blocks.size)
        posted.runPosted()
        assertEquals(1, posted.restarts)
    }

    @Test
    fun anOrdinaryUpdateRestartsNothing() {
        val posted = Posted()
        posted.restarter.onHeard(false)
        assertTrue("nothing is posted", posted.blocks.isEmpty())
        assertEquals(0, posted.restarts)
    }

    @Test
    fun aFreshStartAfterTheFirstOneRunsAgain() {
        val posted = Posted()
        posted.restarter.onHeard(true)
        posted.runPosted()
        posted.restarter.onHeard(true)
        posted.runPosted()
        assertEquals(2, posted.restarts)
    }
}

/** The signal the tracker gives the view model: one ask per voice fresh start, and none for an ordinary publish. */
class VoiceFreshStartSignalTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "أ", "ب", "ت", "ث", "ج", "ح", "خ", "د")))

    @Test
    fun anOpeningAtAnEarlierWordAsksForARestartOnce() {
        val t = tracker()
        for (i in 0..6) t.acceptHeard(0, i)
        assertTrue(t.acceptHeard(0, 3, opening = true))
        assertTrue("the tracker asks for the engine to be reopened", t.consumeVoiceFreshStart())
        assertFalse("and only once", t.consumeVoiceFreshStart())
    }

    @Test
    fun anOrdinaryPublishDoesNotAskForARestart() {
        val t = tracker()
        t.acceptHeard(0, 0)
        t.acceptHeard(0, 1)
        assertFalse(t.consumeVoiceFreshStart())
    }
}

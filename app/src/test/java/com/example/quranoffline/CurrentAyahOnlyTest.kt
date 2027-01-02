package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The owner's rule for 89: the app listens only to the words of the ayah he is in, expects the word he has reached, and
 * never passes a word that was not heard. Every test here drives the tracker the way the engine drives it.
 */
class CurrentAyahOnlyTest {
    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(
        listOf(ayah(1, "قل", "هو", "الله", "أحد"), ayah(2, "الله", "الصمد")),
    )

    /** Word [local] of the first ayah, which is where every test below works. */
    private fun RecitationProgressTracker.status(local: Int) =
        currentResult().evaluation.words[local].status

    /** A word skipped in the audio must not be passed, even on a take that began at a boundary. */
    @Test
    fun `a word heard after a skipped one does not pass the skipped word`() {
        val t = tracker()
        assert(t.acceptHeard(0, 0, adoptGap = true))
        assert(t.acceptHeard(0, 1, adoptGap = true))
        // The alignment skipped word 2 and heard word 3. The old adoption door marked it and moved the cursor to 4.
        assertFalse("word 3 must not be accepted while word 2 is unheard", t.acceptHeard(0, 3, adoptGap = true))
        assertEquals("the cursor waits at the word that was not heard", 2, t.currentWordInAyah)
        assertEquals(WordStatus.UNCERTAIN, t.status(3))
    }

    /** Nothing of another ayah may move the cursor: the ayah changes only when this one is finished. */
    @Test
    fun `a word of the next ayah never moves the cursor`() {
        val t = tracker()
        assert(t.acceptHeard(0, 0))
        assertFalse(t.acceptHeard(1, 0))
        assertEquals("the cursor stays where he is inside this ayah", 1, t.currentWordInAyah)
        assertEquals(0, t.currentResult().currentAyahIndex)
    }

    /** The ayah does change when he finishes it: the rule above must not strand him. */
    @Test
    fun `finishing the ayah moves to the next one`() {
        val t = tracker()
        (0..3).forEach { assert(t.acceptHeard(0, it)) }
        assertEquals(1, t.currentResult().currentAyahIndex)
        assertEquals(0, t.currentWordInAyah)
    }

    /** A word convicted and then said again correctly is cleared, and an older verdict cannot put the red back. */
    @Test
    fun `a correct word does not keep a red mark from an earlier attempt`() {
        val t = tracker()
        // Convicted without being marked first, which is the real order: the judge convicts a word the alignment did
        // not hear.
        val first = t.applyFinding(0, 0, "غلط", alwaysShow = true)
        assertNotNull("the first verdict convicts the word", first)
        // He says it again, correctly.
        assert(t.acceptHeard(0, 0))
        assertEquals(WordStatus.MATCHED, t.status(0))
        // A later verdict from a take whose audio still holds the mistake must not convict it again.
        assertNull("a word said correctly cannot be convicted by an older attempt", t.applyFinding(0, 0, "غلط", alwaysShow = true))
        assertEquals(WordStatus.MATCHED, t.status(0))
    }

    /** A finding for a previous ayah must never step the cursor back an ayah. */
    @Test
    fun `a finding for another ayah does not move the cursor`() {
        val t = tracker()
        (0..3).forEach { assert(t.acceptHeard(0, it)) }
        assertEquals(1, t.currentResult().currentAyahIndex)
        assertNull("a verdict for the ayah he has left is history", t.applyFinding(0, 0, "غلط", alwaysShow = true))
        assertEquals("the cursor stays in the ayah he is in", 1, t.currentResult().currentAyahIndex)
    }

    /** A verdict from the audio the word was cleared in cannot convict it again, even after a fresh start. */
    @Test
    fun `the take that cleared a word cannot convict it again`() {
        val t = tracker()
        assertNotNull(t.applyFinding(0, 0, "غلط", alwaysShow = true, takeId = 1))
        assert(t.acceptHeard(0, 0, takeId = 1))
        assertEquals(WordStatus.MATCHED, t.status(0))
        t.startFreshFrom(0, 0)
        assertEquals(WordStatus.UNCERTAIN, t.status(0))
        assertNull(
            "the same take's audio still holds the earlier attempt",
            t.applyFinding(0, 0, "غلط", alwaysShow = true, takeId = 1),
        )
    }

    /** A later take is a new attempt, so a genuine error in it is still marked: the protection is scoped to one take. */
    @Test
    fun `a later take can still convict the word`() {
        val t = tracker()
        assertNotNull(t.applyFinding(0, 0, "غلط", alwaysShow = true, takeId = 1))
        assert(t.acceptHeard(0, 0, takeId = 1))
        t.startFreshFrom(0, 0)
        assertNotNull(
            "a new take is a new attempt",
            t.applyFinding(0, 0, "غلط", alwaysShow = true, takeId = 2),
        )
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.status(0))
    }

    /** A verdict may not paint a word ahead of the cursor: a red word in front of the page is the app losing his place. */
    @Test
    fun `a finding ahead of the cursor marks nothing`() {
        val t = tracker()
        assert(t.acceptHeard(0, 0))
        assert(t.acceptHeard(0, 1))
        assertEquals("the cursor is on word 2", 2, t.currentWordInAyah)
        assertNull("a word ahead of the cursor is dropped", t.applyFinding(0, 3, "غلط", alwaysShow = true))
        assertEquals(WordStatus.UNCERTAIN, t.status(3))
        assertEquals("and the cursor does not move", 2, t.currentWordInAyah)
    }
}

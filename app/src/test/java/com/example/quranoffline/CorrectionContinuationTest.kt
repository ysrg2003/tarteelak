package com.example.quranoffline

import com.example.quranoffline.data.CorrectionRequest
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import com.example.quranoffline.data.correctionCanPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A mistake is a mark, not a stop.
 *
 * The recitation must keep going when a word is wrong, whether or not there is a sound to play for it. These are the
 * pieces below the screen: the decision that says whether a correction can play, and the tracker's rule that after it
 * he may start from that word or from any word before it in the same ayah.
 */
class CorrectionContinuationTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(
        listOf(ayah(1, "قل", "هو", "الله", "أحد"), ayah(2, "الله", "الصمد")),
    )

    /** The four situations he named, as four cases of one decision. */
    @Test
    fun theDecisionSaysWhenACorrectionHasASound() {
        assertTrue(
            "a recording on the device, the timings and the word's segment: it plays",
            correctionCanPlay(timingsSettled = true, hasWordSegment = true, hasPlayableSource = true),
        )
        assertFalse(
            "no recording and no connection: the red stays, the sound does not come",
            correctionCanPlay(timingsSettled = true, hasWordSegment = true, hasPlayableSource = false),
        )
        assertFalse(
            "no timings for the surah on the device: no segment, no sound",
            correctionCanPlay(timingsSettled = false, hasWordSegment = true, hasPlayableSource = true),
        )
        assertFalse(
            "timings but no segment for this word: no sound",
            correctionCanPlay(timingsSettled = true, hasWordSegment = false, hasPlayableSource = true),
        )
    }

    /**
     * With no sound the word is still marked, and the take is still his: he continues from the word he got wrong.
     */
    @Test
    fun aWrongWordWithNoSoundKeepsTheTakeGoing() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        val request: CorrectionRequest? = t.applyTextMismatch(0, 1)
        assertNotNull("the wrong word is marked whether or not it can be played", request)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[1].status)

        assertFalse(
            "nothing on the device can play it",
            correctionCanPlay(timingsSettled = true, hasWordSegment = true, hasPlayableSource = false),
        )
        // What the app does when there is no sound: no pause, the barrier opens at that word.
        t.resumeFrom(request!!.ayahIndex, request.localWordIndex)

        assertTrue("he continues from the wrong word", t.acceptHeard(0, 1))
        assertTrue("and carries on past it", t.acceptHeard(0, 2))
    }

    /**
     * With a sound the correction pauses the mic and plays, and when it ends the take is his again. The pause itself is
     * in the view model, which has no unit test here; what this pins is that the decision allows it and that the resume
     * leaves the tracker able to accept the next word.
     */
    @Test
    fun aWrongWordWithSoundIsPlayableAndTheTakeResumesAfterIt() {
        assertTrue(correctionCanPlay(timingsSettled = true, hasWordSegment = true, hasPlayableSource = true))
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        val request = t.applyTextMismatch(0, 1)
        assertNotNull(request)
        t.resumeFrom(request!!.ayahIndex, request.localWordIndex)
        assertTrue("the take is his again after the sound", t.acceptHeard(0, 1))
    }

    /** He may restart from the wrong word or from any word before it in the same ayah, and never past it. */
    @Test
    fun heCanRestartFromThatWordOrFromAnEarlierWordInTheSameAyah() {
        val fromTheWord = tracker()
        fromTheWord.acceptHeard(0, 0); fromTheWord.acceptHeard(0, 1)
        val request = fromTheWord.applyTextMismatch(0, 2)
        assertNotNull(request)
        fromTheWord.resumeFrom(0, 2)
        assertTrue("from the wrong word itself", fromTheWord.acceptHeard(0, 2))

        val fromEarlier = tracker()
        fromEarlier.acceptHeard(0, 0); fromEarlier.acceptHeard(0, 1); fromEarlier.acceptHeard(0, 2)
        assertNotNull(fromEarlier.applyTextMismatch(0, 3))
        fromEarlier.resumeFrom(0, 3)
        assertTrue("from a word before it in the same ayah", fromEarlier.acceptHeard(0, 1))
        assertTrue("and on from there", fromEarlier.acceptHeard(0, 2))

        val pastTheAnchor = tracker()
        pastTheAnchor.acceptHeard(0, 0)
        assertNotNull(pastTheAnchor.applyTextMismatch(0, 1))
        pastTheAnchor.resumeFrom(0, 1)
        assertFalse("a word after the anchor is still refused", pastTheAnchor.acceptHeard(0, 3))
    }
}

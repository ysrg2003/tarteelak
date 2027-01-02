package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.CorrectionSettings
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The owner's request for the wrong word: shade it, write its correction, and play the right word when audio is there.
 * The correction is not a setting on the on-device path, so these hold with automatic correction switched off.
 */
class WrongWordInteractionTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(
        listOf(ayah(1, "قل", "هو", "الله", "أحد")),
        correctionSettings = CorrectionSettings(automaticCorrectionEnabled = false, correctWrongWords = false),
    )

    @Test
    fun aConvictedWordIsShadedEvenWhenAutomaticCorrectionIsOff() {
        val t = tracker()
        assertNull("nothing is shaded before the judge speaks", t.currentResult().evaluation.words.firstOrNull { it.status != WordStatus.UNCERTAIN })
        t.acceptHeard(0, 0)
        t.acceptHeard(0, 1) // the cursor has reached the word the verdict is about
        t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[2].status)
    }

    @Test
    fun theCorrectionIsShownAndPlayedWhateverTheSettingsSay() {
        val t = tracker()
        t.acceptHeard(0, 0)
        t.acceptHeard(0, 1) // the cursor has reached the word the verdict is about
        val correction = t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        assertNotNull("the owner asked for the correction to appear, so it is not gated by a setting", correction)
        assertEquals(2, correction!!.localWordIndex)
    }

    @Test
    fun withoutTheRequestTheSettingStillDecides() {
        val t = tracker()
        t.acceptHeard(0, 0)
        assertNull(t.applyFinding(0, 2, "خطأ"))
    }
}

/**
 * The user's report on release 24: the wrong word was marked as the first word of the take instead of the word he was
 * on. These pin the position, across two ayat, so a mark can only land on the word the engine actually convicted.
 */
class WrongWordPositionTest {
    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(
        listOf(ayah(1, "قل", "هو", "الله", "أحد"), ayah(2, "الله", "الصمد", "لم", "يلد")),
    )

    @Test
    fun aWrongWordInTheSecondAyahIsMarkedThereAndNotAtTheStart() {
        val t = tracker()
        // The whole first ayah recited correctly, and its verdict has arrived.
        for (word in 0 until 4) assertTrue(t.acceptHeard(0, word))
        // Then the first two words of the second ayah, and the third is convicted.
        assertTrue(t.acceptHeard(1, 0))
        assertTrue(t.acceptHeard(1, 1))
        t.applyFinding(1, 2, "خطأ", alwaysShow = true)
        val words = t.currentResult().evaluation.words
        assertEquals(WordStatus.MATCHED, words[0].status)
        assertEquals(WordStatus.MATCHED, words[4].status)
        assertEquals(WordStatus.MATCHED, words[5].status)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, words[6].status)
    }

    @Test
    fun aWrongWordInTheMiddleOfTheFirstAyahIsMarkedThere() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        assertTrue(t.acceptHeard(0, 1))
        val correction = t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        val words = t.currentResult().evaluation.words
        assertEquals(WordStatus.MATCHED, words[0].status)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, words[2].status)
        // The correction, and so the audio, names the same word the mark is on.
        assertEquals(2, correction?.localWordIndex)
    }
}

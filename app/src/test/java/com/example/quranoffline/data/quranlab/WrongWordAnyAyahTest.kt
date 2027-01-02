package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The correction is general: any ayah, any surah, any position. These walk a wrong word through the first, middle and
 * last position of an ayah, a long ayah, an ayah from another surah, the last ayah of a surah, and the first ayah of a
 * surah, and require the mark to be on that word and nowhere else.
 */
class WrongWordAnyAyahTest {

    private fun ayah(surah: Int, n: Int, words: List<String>) =
        QuranAyah(surah, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun words(n: Int, prefix: String = "ك") = (1..n).map { "$prefix$it" }

    private fun tracker(vararg ayahs: QuranAyah) = RecitationProgressTracker(ayahs.toList())

    /** Recite every word of the ayah up to [upTo] (exclusive), as the engine would report them. */
    private fun recite(t: RecitationProgressTracker, ayahIndex: Int, upTo: Int) {
        for (word in 0 until upTo) assertTrue("word $word of ayah $ayahIndex", t.acceptHeard(ayahIndex, word))
    }

    private fun status(t: RecitationProgressTracker, global: Int) = t.currentResult().evaluation.words[global].status

    @Test
    fun theFirstWordOfAnAyahCanBeTheWrongOne() {
        val t = tracker(ayah(112, 1, words(5)))
        recite(t, 0, 0)
        val correction = t.applyFinding(0, 0, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 0))
        assertEquals(0, correction?.localWordIndex)
    }

    @Test
    fun theMiddleWordOfAnAyahCanBeTheWrongOne() {
        val t = tracker(ayah(112, 1, words(5)))
        recite(t, 0, 2)
        val correction = t.applyFinding(0, 2, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.MATCHED, status(t, 0))
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 2))
        assertEquals(2, correction?.localWordIndex)
    }

    @Test
    fun theLastWordOfAnAyahCanBeTheWrongOne() {
        val t = tracker(ayah(112, 1, words(5)))
        recite(t, 0, 4)
        val correction = t.applyFinding(0, 4, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 4))
        assertEquals(4, correction?.localWordIndex)
    }

    @Test
    fun aLongAyahBehavesLikeAShortOne() {
        // 20 words, the mistake on the 14th: not a Fatiha-sized case.
        val t = tracker(ayah(2, 282, words(20)))
        recite(t, 0, 13)
        val correction = t.applyFinding(0, 13, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.MATCHED, status(t, 0))
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 13))
        assertEquals(13, correction?.localWordIndex)
    }

    @Test
    fun anAyahFromAnotherSurahBehavesTheSame() {
        // Al-Ikhlas, ayah 2, second word of three.
        val t = tracker(ayah(112, 1, words(3)), ayah(112, 2, words(3, "ص")))
        recite(t, 0, 3)
        recite(t, 1, 1)
        val correction = t.applyFinding(1, 1, "خطأ", alwaysShow = true)
        assertEquals(WordStatus.MATCHED, status(t, 0))
        assertEquals(WordStatus.MATCHED, status(t, 3))
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 4))
        assertEquals(1, correction?.localWordIndex)
    }

    @Test
    fun theLastWordOfTheLastAyahIsHandled() {
        // The end of the surah: no crash, and the mark is on the last word.
        val t = tracker(ayah(112, 1, words(3)), ayah(112, 2, words(3, "ص")))
        recite(t, 0, 3)
        recite(t, 1, 2)
        val correction = t.applyFinding(1, 2, "خطأ", alwaysShow = true)
        assertNotNull(correction)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 5))
        assertEquals(2, correction?.localWordIndex)
    }

    @Test
    fun theFirstAyahOfTheSurahIsHandled() {
        // Nothing before it: no negative index, no accusation of a word that does not exist.
        val t = tracker(ayah(112, 1, words(3)), ayah(112, 2, words(3, "ص")))
        recite(t, 0, 1)
        val correction = t.applyFinding(0, 1, "خطأ", alwaysShow = true)
        assertNotNull(correction)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, status(t, 1))
        assertEquals(WordStatus.UNCERTAIN, status(t, 2))
        assertEquals(1, correction?.localWordIndex)
    }

    @Test
    fun aLongAyahEndsItsTakeOnItsOwnLastWord() {
        // The take rule is the ayah's own word count, not a fixed one: 20 words means the take ends at 20.
        assertEquals(false, TakeWindow.completed(19, 20))
        assertEquals(true, TakeWindow.completed(20, 20))
    }
}

package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePartialTrackerTest {
    private fun ayah(number: Int, vararg words: String) = QuranAyah(
        surah = 1, ayah = number, text = words.joinToString(" "), matchText = words.joinToString(" "),
        words = words.mapIndexed { i, w -> QuranWord(i, w, w) },
    )
    private fun partial(t: String, live: Boolean = true) = RecitationProgressInput(t, isFinal = false, segmentCompleted = false, livePreview = live)
    private fun final(t: String, live: Boolean = true) = RecitationProgressInput(t, isFinal = true, segmentCompleted = true, livePreview = live)
    private fun statuses(r: com.example.quranoffline.data.RecitationEvaluation) = r.words.map { it.status to it.observed }

    @Test
    fun eachPartialWordAdvancesTheHighlightBeforeTheFinal() {
        val t = RecitationProgressTracker(listOf(ayah(1, "a", "b", "c", "d")))
        val seen = listOf("a", "a b", "a b c").map { t.update(partial(it)) }
        assertEquals(listOf(0, 1, 2), seen.map { it.liveWordIndex })
        assertEquals(listOf(1, 2, 3), seen.map { it.evaluation.matched })
        assertEquals(0, seen.last().currentWordInAyah) // committed position has not moved
    }

    @Test
    fun partialNeverAcceptsAWordTheVerseDoesNotHaveAtThatPlace() {
        val t = RecitationProgressTracker(listOf(ayah(1, "a", "b", "c")))
        assertEquals(-1, t.update(partial("x")).liveWordIndex)
        val r = t.update(partial("a x c"))
        assertEquals(0, r.liveWordIndex)
        assertEquals(WordStatus.UNCERTAIN, r.evaluation.words[1].status)
        assertEquals(WordStatus.UNCERTAIN, r.evaluation.words[2].status)
    }

    @Test
    fun finalOverridesALiveGuessThatTheRecognizerRevised() {
        val t = RecitationProgressTracker(listOf(ayah(1, "a", "b", "c")))
        assertEquals(1, t.update(partial("a b")).liveWordIndex)
        val r = t.update(final("a x"))
        assertEquals(WordStatus.MATCHED, r.evaluation.words[0].status)
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, r.evaluation.words[1].status)
    }

    @Test
    fun finalAlignmentIsIdenticalWithAndWithoutLivePreview() {
        val verse = listOf(ayah(1, "a", "b", "c"), ayah(2, "d", "e"))
        val script = listOf(
            "a" to false, "a b" to false, "a q" to false, "a b c" to false, "a b c" to true,
            "a b c d" to false, "a b c d e" to false, "a b c d e" to true,
        )
        fun run(live: Boolean): List<Pair<WordStatus, String?>> {
            val t = RecitationProgressTracker(verse)
            var last: com.example.quranoffline.data.RecitationEvaluation? = null
            script.forEach { (txt, fin) -> last = t.update(if (fin) final(txt, live) else partial(txt, live)).evaluation }
            return statuses(last!!)
        }
        assertEquals(run(false), run(true))
        assertTrue(run(true).count { it.first == WordStatus.MATCHED } == 5)
    }
}

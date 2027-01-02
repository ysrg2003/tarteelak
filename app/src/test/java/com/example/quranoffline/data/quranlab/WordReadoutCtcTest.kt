package com.example.quranoffline.data.quranlab

import kotlin.math.ln
import kotlin.math.exp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-word readout through its own CTC path, on a head built for the purpose.
 *
 * The vectors cannot do this: they carry log-likelihood ratios, not heads, so the arithmetic that turns a take's heads
 * into a word's score is never exercised by them. This builds a head that follows one ayah's units, then spoils the
 * frames of a single word, and asserts that the readout convicts that word and only that word.
 */
class WordReadoutCtcTest {

    private fun ayah(): AyahUnits {
        // 1:1, bars between words: 4 words, 24 units with bars.
        val ref = intArrayOf(3, 32, 13, 25, 32, 1, 24, 34, 27, 32, 1, 11, 31, 7, 25, 34, 26, 32, 1, 11, 31, 7, 35, 25)
        return AyahUnits.from(ref, 4)
    }

    /** A head that walks the path, with one word's units replaced by another consonant. */
    private fun head(ayah: AyahUnits, frames: Int, spoiltWord: Int): Head {
        val values = FloatArray(frames * 38)
        val units = ayah.units
        for (t in 0 until frames) {
            val k = (t * units.size / frames).coerceAtMost(units.size - 1)
            // One unit of the spoilt word, not all of them: a word is convicted by a single edit it is one edit away
            // from, and spoiling every unit of it is not what a learner does or what the readout is meant to catch.
            val firstOfWord = ayah.wordOf.indexOf(spoiltWord)
            val expected = if (spoiltWord >= 0 && k == firstOfWord) 21 else units[k]
            for (c in 0 until 38) {
                val logit = if (c == expected) 6.0 else if (c == Tok.BLANK) 2.0 else 0.0
                values[t * 38 + c] = logit.toFloat()
            }
            // normalise the row into log-probabilities
            var sum = 0.0
            for (c in 0 until 38) sum += exp(values[t * 38 + c].toDouble())
            val lse = ln(sum)
            for (c in 0 until 38) values[t * 38 + c] = (values[t * 38 + c] - lse).toFloat()
        }
        return Head(frames, 38, values)
    }

    private fun calibration(tau: Double) = Calibration(
        alpha = { cls -> if (cls == SiteClass.CONS_SUB || cls == SiteClass.CONS_DEL) 0.5 else 0.8 },
        clip = -30.0..30.0,
        threshold = { 2.0 },
        status = { CheckStatus.VALIDATED },
        maddStatus = CheckStatus.OFF,
        minShortVowels = 3,
        maddCut = { _, _ -> null },
        wordTau = { if (it == "strict") tau else null },
        wordFloor = 2.0,
    )

    @Test
    fun theSpoiltWordIsTheOneConvicted() {
        val ayah = ayah()
        val frames = 200
        val final = head(ayah, frames, spoiltWord = 1)
        val inter = head(ayah, frames, spoiltWord = 1)
        val scores = FeedbackEngine.words(ayah, final, inter, calibration(tau = 2.0), "strict", experimental = false)
        assertTrue("a word readout came back", scores.isNotEmpty())
        val spoilt = scores.first { it.word == 1 }
        val others = scores.filter { it.word != 1 }
        assertTrue("the spoilt word must score highest: $scores", others.all { it.score < spoilt.score })
        assertTrue("the spoilt word must be flagged: ${spoilt.score}", spoilt.flagged)
        assertTrue("the correct words must not be flagged: $scores", others.none { it.flagged })
    }

    @Test
    fun noWordBlockMeansNoReadout() {
        val ayah = ayah()
        val h = head(ayah, 120, spoiltWord = -1)
        val noWord = calibration(tau = 2.0).let { c ->
            Calibration(c.alpha, c.clip, c.threshold, c.status, c.maddStatus, c.minShortVowels, c.maddCut)
        }
        assertEquals(emptyList<FeedbackEngine.WordScore>(), FeedbackEngine.words(ayah, h, h, noWord, "strict", false))
    }
}

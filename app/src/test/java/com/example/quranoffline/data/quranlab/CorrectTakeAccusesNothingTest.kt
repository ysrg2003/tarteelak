package com.example.quranoffline.data.quranlab

import kotlin.math.exp
import kotlin.math.ln
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A correct take must produce no finding and no flagged word.
 *
 * This is the behaviour he rejected three times when it was wrong, and the on-device judge replaces the layer that
 * produced it. The test builds a head that follows one ayah's units exactly — nothing is spoilt — and asserts that the
 * calibrated check finds nothing at any site and flags no word at any preset. It is the engine half of the promise; the
 * screen half (no red reaches the recitation screen from a correct take) is asserted where the wiring lands.
 */
class CorrectTakeAccusesNothingTest {

    private fun ayah(): AyahUnits {
        val ref = intArrayOf(3, 32, 13, 25, 32, 1, 24, 34, 27, 32, 1, 11, 31, 7, 25, 34, 26, 32, 1, 11, 31, 7, 35, 25)
        return AyahUnits.from(ref, 4)
    }

    /** A head that follows the path, with ordinary uncertainty and nothing else. */
    private fun head(ayah: AyahUnits, frames: Int, noise: Double): Head {
        val units = ayah.units
        val values = FloatArray(frames * 38)
        val rnd = java.util.Random(7)
        for (t in 0 until frames) {
            val k = (t * units.size / frames).coerceAtMost(units.size - 1)
            for (c in 0 until 38) {
                var v = rnd.nextDouble() * noise
                if (c == units[k]) v += 6.0
                if (c == Tok.BLANK) v += 1.0
                values[t * 38 + c] = v.toFloat()
            }
            var sum = 0.0
            for (c in 0 until 38) sum += exp(values[t * 38 + c].toDouble())
            val lse = ln(sum)
            for (c in 0 until 38) values[t * 38 + c] = (values[t * 38 + c] - lse).toFloat()
        }
        return Head(frames, 38, values)
    }

    private fun calibration() = Calibration(
        alpha = { cls -> if (cls == SiteClass.CONS_SUB || cls == SiteClass.CONS_DEL) 0.5 else 0.8 },
        clip = -30.0..30.0,
        threshold = { 0.0 },
        status = { CheckStatus.VALIDATED },
        maddStatus = CheckStatus.OFF,
        minShortVowels = 3,
        maddCut = { _, _ -> null },
        wordTau = { 2.0 },
        wordFloor = 2.0,
    )

    @Test
    fun aCorrectTakeFindsNothingAndFlagsNothing() {
        val ayah = ayah()
        for (frames in listOf(160, 240)) {
            val h = head(ayah, frames, noise = 0.4)
            val findings = FeedbackEngine.sounds(ayah, h, h, calibration(), experimental = false)
            assertEquals("a correct take produced findings: ${findings.map { "${it.cls.key}@${it.word}" }}", 0, findings.size)
            val words = FeedbackEngine.words(ayah, h, h, calibration(), "strict", experimental = false)
            assertTrue("no word readout came back", words.isNotEmpty())
            assertTrue("a correct take flagged a word: $words", words.none { it.flagged })
        }
    }
}

package com.example.quranoffline.data.quranlab

import kotlin.math.ln
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackEngineTest {
    private fun randomHead(r: Random, frames: Int): Head {
        val v = FloatArray(frames * 38)
        for (t in 0 until frames) {
            val raw = DoubleArray(38) { r.nextDouble(0.01, 1.0) }
            val sum = raw.sum()
            for (c in 0 until 38) v[t * 38 + c] = ln(raw[c] / sum).toFloat()
        }
        return Head(frames, 38, v)
    }

    /** A head that hears exactly [ids], each for [frames] frames with a blank between. */
    private fun spoken(ids: IntArray, frames: Int = 3): Head {
        val path = ids.flatMap { id -> List(frames) { id } + Tok.BLANK }
        val v = FloatArray(path.size * 38) { ln(0.001f) }
        path.forEachIndexed { t, id -> v[t * 38 + id] = ln(0.96f) }
        return Head(path.size, 38, v)
    }

    private val cal = Calibration(
        alpha = { 0.5 }, clip = -30.0..30.0, threshold = { 0.0 }, status = { CheckStatus.VALIDATED },
        order = SiteClass.entries.toList(), maddStatus = CheckStatus.VALIDATED, lazimStatus = CheckStatus.VALIDATED, minShortVowels = 1, maddCut = { _, c -> if (c == "2|4") 2.0 else 3.5 },
    )

    @Test fun rescoringEqualsFullForward() {
        val r = Random(7)
        repeat(300) {
            val u = IntArray(r.nextInt(1, 7)) { listOf(2, 3, 31, 34)[r.nextInt(4)] }
            val head = randomHead(r, r.nextInt(14, 24))
            val s = r.nextInt(u.size + 1)
            val e = r.nextInt(s, u.size + 1)
            val w = IntArray(r.nextInt(0, 3)) { listOf(2, 3, 31)[r.nextInt(3)] }
            val alt = u.copyOfRange(0, s) + w + u.copyOfRange(e, u.size)
            if (alt.isEmpty()) return@repeat
            assertEquals(Ctc(head, alt).logLikelihood, Ctc(head, u).replaced(s, e, w), 1e-7)
        }
    }

    private val ayah = AyahUnits.from(intArrayOf(3, 31, 6, 33, 1, 24, 31), appWordCount = 2)

    @Test fun correctRecitationIsNotFlagged() {
        val h = spoken(ayah.units)
        assertTrue(FeedbackEngine.sounds(ayah, h, h, cal).isEmpty())
    }

    @Test fun wrongVowelIsFoundOnItsWord() {
        val h = spoken(intArrayOf(3, 31, 6, 31, 24, 31))
        val found = FeedbackEngine.sounds(ayah, h, h, cal).single()
        assertEquals(SiteClass.VOWEL_SUB, found.cls)
        assertEquals(0, found.word)
        assertEquals(listOf(6, 31), found.heard)
    }

    @Test fun skippedWordIsFoundAndSpokenWordsAreNot() {
        val a = AyahUnits.from(intArrayOf(3, 31, 6, 33, 1, 24, 31, 25, 32, 1, 27, 31, 28, 31), appWordCount = 3)
        val h = spoken(intArrayOf(3, 31, 6, 33, 27, 31, 28, 31))
        assertEquals(listOf(1), FeedbackEngine.skipped(a, h, listOf(0, 1, 2)).map { it.word })
    }

    private val three = AyahUnits.from(intArrayOf(3, 31, 6, 33, 1, 24, 31, 25, 32, 1, 27, 31, 28, 31), appWordCount = 3)

    private fun judge(said: IntArray, startWord: Int = 0): TakeJudge.AyahVerdict {
        val p = PhonemeFollower.follow(three, said, true, fromWord = startWord)
        val h = spoken(said)
        return TakeJudge.judge(listOf(three), p.heard, p.silent, startWord, h, h, cal)!!.single()
    }

    @Test fun aCorrectTakePasses() {
        val v = judge(three.units)
        assertEquals(listOf(0, 1, 2), v.accepted)
        assertTrue(v.findings.isEmpty())
    }

    @Test fun aWrongVowelStopsAtItsWord() {
        val v = judge(intArrayOf(3, 31, 6, 33, 24, 31, 25, 31, 27, 31, 28, 31))
        assertEquals(listOf(0), v.accepted)
        assertEquals(1, v.findings.first().word)
    }

    @Test fun aSkippedWordIsReported() {
        val v = judge(intArrayOf(3, 31, 6, 33, 27, 31, 28, 31))
        assertTrue(v.findings.first() is Finding.Skipped)
        assertEquals(1, v.findings.first().word)
    }

    @Test fun aTakeResumedMidAyahIsJudged() {
        assertTrue(judge(intArrayOf(24, 31, 25, 32, 27, 31, 28, 31), startWord = 1).findings.isEmpty())
    }

    private fun live(said: IntArray, paused: Boolean = false, startWord: Int = 0): List<Finding> {
        val p = PhonemeFollower.follow(three, said, false, fromWord = startWord)
        val h = spoken(said)
        return LiveJudge.check(three, p, startWord, startWord, h, h, cal, paused)
    }

    @Test fun aWordIsCheckedAsSoonAsTheNextOneStarts() {
        // Word 0 said with a wrong vowel, then the first two sounds of word 1.
        assertEquals(0, live(intArrayOf(3, 31, 6, 31, 24, 31)).first().word)
    }

    @Test fun theWordBeingSpokenIsNotJudged() {
        assertTrue(live(intArrayOf(3, 31, 6, 33, 24, 31)).isEmpty())
        assertTrue(live(intArrayOf(3, 31, 6, 31)).isEmpty())
    }

    @Test fun aPauseChecksTheLastWordToo() {
        assertEquals(0, live(intArrayOf(3, 31, 6, 31), paused = true).first().word)
    }

    @Test fun onlyRepeatedFindingsAreConfirmed() {
        val once = live(intArrayOf(3, 31, 6, 31, 24, 31))
        assertTrue(LiveJudge.confirmed(emptyList(), once).isEmpty())
        assertEquals(once.size, LiveJudge.confirmed(once, once).size)
    }

    @Test fun chunkHeadsAreJoinedAndAGapStopsLiveChecks() {
        val b = HeadBuffer()
        b.put(0, 2, 38, FloatArray(76) { 1f }); b.put(2, 1, 38, FloatArray(38) { 2f })
        assertEquals(3, b.head().frames)
        b.put(5, 1, 38, FloatArray(38))
        assertTrue(b.broken)
    }

    @Test fun openingLettersMergeIntoOneAppWord() {
        val a = AyahUnits.from(intArrayOf(2, 1, 3, 1, 4, 1, 5), appWordCount = 2)
        assertEquals(listOf(0, 0, 0, 1), a.wordOf.toList())
    }

    @Test fun followerRevealsOnlyHeardWords() {
        val a = AyahUnits.from(intArrayOf(3, 31, 6, 33, 1, 24, 31, 25, 32, 1, 27, 31, 28, 31), appWordCount = 3)
        assertEquals(1, PhonemeFollower.follow(a, intArrayOf(3, 31, 6, 33, 24), false).heardWords)
        assertEquals(3, PhonemeFollower.follow(a, a.units, true).heardWords)
        assertEquals(0, PhonemeFollower.follow(a, intArrayOf(9, 9, 9), false).heardWords)
    }

    @Test fun followerResumesMidAyah() {
        val a = AyahUnits.from(intArrayOf(3, 31, 6, 33, 1, 24, 31, 25, 32, 1, 27, 31, 28, 31), appWordCount = 3)
        assertEquals(3, PhonemeFollower.follow(a, intArrayOf(24, 31, 25, 32, 27, 31, 28, 31), true, fromWord = 1).heardWords)
    }

    @Test fun calibrationIsReadFromJson() {
        val json = """{"contexts":{"320ms":{"fusion":{"a":{"default":0.5},"clip":[-30,30]},
            "sites":{"vowel_sub":{"status":"validated","thresholds":{"strict":4.5}}},
            "madd":{"status":"validated","min_short_vowels":2,"cuts":{"free":{"2|4":2.5,"4|6":4.0}}}}}}"""
        val c = CalibrationJson.parse(json, "320ms")!!
        assertEquals(4.5, c.threshold(SiteClass.VOWEL_SUB)!!, 0.0)
        assertEquals(CheckStatus.OFF, c.status(SiteClass.CONS_DEL))
        assertEquals(2.5, c.maddCut(MaddClass.FREE, "2|4")!!, 0.0)
    }
}

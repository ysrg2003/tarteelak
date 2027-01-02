package com.example.quranoffline

import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The audio that crosses a boundary into the next take. The boundary is an estimate, and the first word of the next
 * ayah can begin before it, so the chunk that straddles it travels whole and the alignment discards the tail in front
 * of word 0. These tests use the same buffer entries the session builds, and the same alignment the take runs.
 */
class OverlapCarryTest {
    private fun chunk(start: Int, size: Int) = TakeWindow.BufferedAudio(start, FloatArray(size) { start + it.toFloat() })

    /** The chunk that straddles the boundary is carried whole, so word 0's onset is inside the next take. */
    @Test
    fun `the chunk that straddles the boundary is carried whole`() {
        val buffer = listOf(chunk(0, 100), chunk(100, 100), chunk(200, 100))
        val carried = TakeWindow.carryAfter(buffer, boundarySample = 150)
        assertEquals(2, carried.size)
        assertEquals("the straddling chunk starts at its own beginning", 100f, carried[0][0], 0f)
        assertEquals(100, carried[0].size)
    }

    /** A boundary that falls exactly on a chunk start needs no overlap: nothing before it is carried. */
    @Test
    fun `a boundary on a chunk start carries nothing extra`() {
        val buffer = listOf(chunk(0, 100), chunk(100, 100), chunk(200, 100))
        val carried = TakeWindow.carryAfter(buffer, boundarySample = 200)
        assertEquals(1, carried.size)
        assertEquals(200f, carried[0][0], 0f)
    }

    private fun ayah(words: Int = 4) = AyahUnits(
        units = IntArray(words * 2) { 2 + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    /**
     * The previous ayah's tail in front of word 0. It is an insertion, and an insertion never counts as a word heard,
     * so word 0 is still heard from its own audio and nothing else is marked.
     */
    @Test
    fun `a tail in front of word zero does not stop word zero being heard`() {
        val full = ayah()
        val tail = intArrayOf(60, 61, 62) // the finished ayah's last units, which this ayah's reference does not contain
        val tokens = tail + full.unitsFor(0).toList().toIntArray()
        val position = PhonemeFollower.follow(full, tokens)
        assertTrue("word 0 is heard from its own audio", 0 in position.heard)
        assertEquals("nothing else is heard", setOf(0), position.heard)
    }

    /** With no tail at all, the same audio gives the same word: the overlap changes nothing when it is not needed. */
    @Test
    fun `audio that begins at word zero hears the same word`() {
        val full = ayah()
        val position = PhonemeFollower.follow(full, full.unitsFor(0))
        assertEquals(setOf(0), position.heard)
    }

    private fun unitsOf(words: Int, base: Int) = AyahUnits(
        units = IntArray(words * 2) { base + it },
        wordOf = IntArray(words * 2) { it / 2 },
    )

    /** The chunk as the session hands it over: one id and one end per token, at 8 kHz. */
    private fun ids(n: Int) = IntArray(n) { 100 + it }

    private fun own(position: PhonemeFollower.Position, ends: LongArray, preRollSamples: Int) =
        TakeWindow.ownAudio(position, ids(position.alignedWord.size), ends, preRollSamples, 8000)

    /** 1600 samples at 8 kHz is the 200 ms boundary the rest of these numbers are written against. */
    private val carry = 1600

    /** The aligner matches a carried tail to word 0 for free. A word heard only from that tail was not said here. */
    @Test
    fun `a word heard only from the carry is not heard`() {
        val full = unitsOf(3, 2)
        val tokens = full.unitsFor(0)
        val raw = PhonemeFollower.follow(full, tokens)
        assertTrue(0 in raw.heard)
        val filtered = own(raw, LongArray(tokens.size) { 40L }, carry)
        assertEquals("every token ended before the take's own audio", emptySet<Int>(), filtered.heard)
        assertEquals("and nothing is left to judge", 0, filtered.heardTokens.size)
        assertNull(TakeWindow.failure(full, filtered))
    }

    /** One token of the word inside the take's own audio is enough: he did say it here. */
    @Test
    fun `a word with any token of its own audio is heard`() {
        val full = unitsOf(3, 2)
        val tokens = full.unitsFor(0)
        val raw = PhonemeFollower.follow(full, tokens)
        val filtered = own(raw, LongArray(tokens.size) { 400L }, carry)
        assertEquals(setOf(0), filtered.heard)
        assertEquals(0, filtered.reachedWord)
    }

    /**
     * The grace: engine times are quantised to 40 ms frames, so the first token of a word he said just after the
     * boundary can end a frame before it. The test is on the token's END, and one surviving token keeps the word.
     */
    @Test
    fun `a token that ends after the boundary keeps its word`() {
        val full = unitsOf(3, 2)
        val tokens = full.unitsFor(0)
        val raw = PhonemeFollower.follow(full, tokens)
        // The first token is entirely inside the carry (it ends at 190 ms), the second ends at 300 ms.
        val filtered = own(raw, longArrayOf(190L, 300L), carry)
        assertEquals("the word survives on its one token of own audio", setOf(0), filtered.heard)
    }

    /** No carry at all: the rule changes nothing. */
    @Test
    fun `without a carry every heard word stays heard`() {
        val full = unitsOf(3, 2)
        val tokens = full.unitsFor(0)
        val raw = PhonemeFollower.follow(full, tokens)
        val filtered = own(raw, LongArray(tokens.size) { 0L }, preRollSamples = 0)
        assertEquals(raw.heard, filtered.heard)
        assertEquals(raw.reachedWord, filtered.reachedWord)
        assertEquals(raw.heardWords, filtered.heardWords)
    }

    /**
     * The discard is complete: the words the carry supplied are gone from the heard set, from the run heard from the
     * start, and from the word the alignment reached - so nothing downstream can find them again.
     */
    @Test
    fun `a carried word leaves no trace in the position`() {
        val full = unitsOf(4, 2)
        val carried = full.unitsFor(0) + full.unitsFor(1)
        val mine = full.unitsFor(2)
        val raw = PhonemeFollower.follow(full, carried + mine)
        assertEquals("the raw alignment hears all three", setOf(0, 1, 2), raw.heard)
        assertEquals("and reaches word 2", 2, raw.reachedWord)
        val ends = LongArray(carried.size) { 40L } + LongArray(mine.size) { 500L }
        val filtered = own(raw, ends, carry)
        assertEquals("only the word he said in this take is heard", setOf(2), filtered.heard)
        assertEquals("the run from the start is reset", 0, filtered.heardWords)
        assertEquals("the reach is his own", 2, filtered.reachedWord)
    }

    /**
     * The false red the auditor found, at the word that matters: the carry supplies word 0 and he says word 1. Word 0's
     * text is the carry's, so the comparison convicts it; with the opening marked as the carry's, it cannot.
     */
    @Test
    fun `a word the carry supplied cannot be convicted`() {
        val full = unitsOf(3, 2)
        val carried = full.unitsFor(0)
        val mine = full.unitsFor(1)
        val raw = PhonemeFollower.follow(full, carried + mine)
        val ends = LongArray(carried.size) { 40L } + LongArray(mine.size) { 500L }
        val filtered = own(raw, ends, carry)
        assertEquals("word 0 is not heard", setOf(1), filtered.heard)
        assertEquals("and the run from the start is still 0", 0, filtered.heardWords)
        assertFalse("so the take has not heard its opening", filtered.heardWords > 0)
        assertNull(
            "with the opening marked as the carry's, nothing is convicted",
            TakeWindow.failure(full, filtered, openingOnlyFromCarry = true),
        )
        assertEquals(
            "and without that mark the same position convicts word 0",
            0,
            TakeWindow.failure(full, filtered, openingOnlyFromCarry = false),
        )
    }

    /**
     * The symptom he reported on 93: the first word of the next ayah came back red. The carry's tail matched word 0,
     * his own audio went to the word after it, and the text comparison then convicted word 0 on the carried tokens.
     * A take that opened with a carry judges that word on his own audio alone, and with nothing of his on it there is
     * nothing to judge.
     */
    @Test
    fun `a word zero the carry supplied and he did not say is not convicted`() {
        val full = unitsOf(3, 2)
        // The finished ayah's tail: it is not this ayah's first word, which is why the comparison convicted it.
        val carried = intArrayOf(60, 61)
        val his = full.unitsFor(1)
        // The carried tail on word 0, his own audio on word 1: the move that starts a verdict.
        val raw = PhonemeFollower.Position(setOf(1), 0, null, 1, carried + his, intArrayOf(0, 0, 1, 1))
        val masked = PhonemeFollower.Position(setOf(1), 0, null, 1, carried + his, intArrayOf(-1, -1, 1, 1))
        assertEquals("the raw position convicts word 0 on the carry", 0, TakeWindow.failure(full, raw))
        assertNull(
            "the masked one has nothing of his on word 0 to judge",
            TakeWindow.failure(full, masked, openingOnOwnAudioOnly = true),
        )
        assertEquals(
            "and without that rule the same masked position convicts word 0",
            0,
            TakeWindow.failure(full, masked),
        )
    }

    /**
     * And the other side, so the rule is not a mute button: when his own audio on word 0 is there and wrong, and the
     * take moves past it, the word is convicted.
     */
    @Test
    fun `a word zero he said wrong is still convicted`() {
        val full = unitsOf(3, 2)
        val want = full.unitsFor(0)
        val wrong = intArrayOf(91, 92)
        val position = PhonemeFollower.Position(setOf(0, 1), 2, null, 1, wrong + full.unitsFor(1), intArrayOf(0, 0, 1, 1))
        assertEquals("his own audio on word 0 is not the word", 0, TakeWindow.failure(full, position, openingOnOwnAudioOnly = true))
        assertFalse("and the expected word is not what he said", wrong.contentEquals(want))
    }

    /** His own audio is the end of the word and the carry supplied its beginning: the word was said, and it is not red. */
    @Test
    fun `his own audio as the end of word zero is not a failure`() {
        val full = AyahUnits(units = intArrayOf(2, 3, 4, 5), wordOf = intArrayOf(0, 0, 0, 0))
        val own = intArrayOf(4, 5)
        val position = PhonemeFollower.Position(setOf(0), 1, null, 0, own, intArrayOf(0, 0))
        assertNull(TakeWindow.failure(full, position, openingOnOwnAudioOnly = true))
    }

    /**
     * A take that closes while he is still inside the first word: what he said is the BEGINNING of it, not the end, and
     * a correct partial word is not a failure. The rule accepts any contiguous run of the word's units.
     */
    @Test
    fun `a correct partial first word at its start is not a failure`() {
        val full = AyahUnits(units = intArrayOf(2, 3, 4, 5), wordOf = intArrayOf(0, 0, 0, 0))
        val start = PhonemeFollower.Position(setOf(0), 1, null, 0, intArrayOf(2, 3), intArrayOf(0, 0))
        assertNull(TakeWindow.failure(full, start, openingOnOwnAudioOnly = true))
        val middle = PhonemeFollower.Position(setOf(0), 1, null, 0, intArrayOf(3, 4), intArrayOf(0, 0))
        assertNull(TakeWindow.failure(full, middle, openingOnOwnAudioOnly = true))
        val wrong = PhonemeFollower.Position(setOf(0), 1, null, 0, intArrayOf(91, 92), intArrayOf(0, 0))
        assertEquals("units that are in no part of the word are a failure", 0, TakeWindow.failure(full, wrong, openingOnOwnAudioOnly = true))
    }
}

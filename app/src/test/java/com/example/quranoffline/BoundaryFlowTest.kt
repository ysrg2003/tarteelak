package com.example.quranoffline

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import com.example.quranoffline.data.quranlab.TakeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Recitation flows from ayah to ayah without a pause.
 *
 * The take ends where the text ends, not where the reciter does: crossing into the next ayah is a boundary, the cursor
 * follows him, and a word he got wrong in the ayah he left is still red when he comes back to it.
 */
class BoundaryFlowTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(
        listOf(ayah(1, "قل", "هو", "الله", "أحد"), ayah(2, "الله", "الصمد")),
    )

    /** The boundary is where the alignment has consumed the ayah's last unit, and only there. */
    @Test
    fun theBoundaryIsTheEndOfTheReferenceAndNothingBeforeIt() {
        assertFalse("inside the ayah", TakeWindow.crossedTheBoundary(reachedWord = 2, ayahWords = 4))
        assertFalse("the last word itself is still this ayah", TakeWindow.crossedTheBoundary(reachedWord = 3, ayahWords = 4))
        assertTrue("through the whole reference", TakeWindow.crossedTheBoundary(reachedWord = 4, ayahWords = 4))
        assertTrue("past it", TakeWindow.crossedTheBoundary(reachedWord = 6, ayahWords = 4))
        assertFalse("an empty ayah has no boundary", TakeWindow.crossedTheBoundary(reachedWord = 0, ayahWords = 0))
    }

    /**
     * The word the next take starts at, which is where a boundary could quietly lose words: after a crossing it is the
     * new ayah's first word whatever the tracker holds, and after a silence it is where he stopped.
     */
    @Test
    fun theNextTakeStartsAtTheFirstWordAfterABoundaryAndWhereHeStoppedOtherwise() {
        assertEquals("a crossing always starts the new ayah at its first word", 0, TakeWindow.startWordForTake(crossed = true, trackerWord = 5))
        assertEquals(0, TakeWindow.startWordForTake(crossed = true, trackerWord = 0))
        assertEquals("a silence keeps him where he stopped", 3, TakeWindow.startWordForTake(crossed = false, trackerWord = 3))
        assertEquals("a negative word is not a start", 0, TakeWindow.startWordForTake(crossed = false, trackerWord = -1))
    }

    

    

    

    

    

    
}

/**
 * What a boundary is allowed to cost, at the level below the screen.
 *
 * The audio of the first word of the new ayah can have gone to the take that was finishing. That may leave the word
 * uncertain; it may never make it red, and it may never make the words after it shift into its place.
 */
class BoundaryOpeningTest {

    /** Three words of two units each, all distinct, so an alignment has something to get wrong. */
    private fun ayah() = com.example.quranoffline.data.quranlab.AyahUnits(
        intArrayOf(2, 3, 4, 5, 6, 7),
        intArrayOf(0, 0, 1, 1, 2, 2),
    )

    private fun position(tokens: IntArray, heardWords: Int, reachedWord: Int) =
        com.example.quranoffline.data.quranlab.PhonemeFollower.Position(
            heard = emptySet(),
            heardWords = heardWords,
            skippedWord = null,
            reachedWord = reachedWord,
            heardTokens = tokens,
            alignedWord = IntArray(tokens.size) { -1 },
        )

    /** Crossing between two words: every word of the ayah was heard, nothing is accused. */
    @Test
    fun aBoundaryBetweenWordsAccusesNothing() {
        val crossed = position(tokens = intArrayOf(2, 3, 4, 5, 6, 7), heardWords = 3, reachedWord = 3)
        assertEquals(null, TakeWindow.failure(ayah(), crossed, judgeFirstWord = true))
        assertEquals(null, TakeWindow.failure(ayah(), crossed, judgeFirstWord = false))
    }

    /**
     * Crossing inside a word, with the first word's audio lost to the take before it: what the take heard first is the
     * beginning of a later word that runs longer than what was heard. The first word must not be convicted on that.
     */
    @Test
    fun aBoundaryMidWordCannotConvictedTheFirstWord() {
        // A second word of three units, of which the take heard the first two: it opened inside that word.
        val longerSecondWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7, 8),
            intArrayOf(0, 0, 1, 1, 1, 2, 2),
        )
        val insideTheSecondWord = position(tokens = intArrayOf(4, 5), heardWords = 0, reachedWord = 3)
        assertEquals(
            "without the boundary rule this is a red on the new ayah's first word",
            0,
            TakeWindow.failure(longerSecondWord, insideTheSecondWord, judgeFirstWord = true),
        )
        assertEquals(
            "with it, the first word is uncertain and nothing is accused",
            null,
            TakeWindow.failure(longerSecondWord, insideTheSecondWord, judgeFirstWord = false),
        )
    }

    /**
     * Repetition inside the ayah must not excuse a wrong first word: when the first word is repeated later, the later
     * copy is the same length as what was heard, so it is not evidence of a lost opening.
     */
    @Test
    fun aRepeatedLaterWordDoesNotExcuseAWrongFirstWord() {
        val repeated = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 2, 3),
            intArrayOf(0, 0, 1, 1, 2, 2),
        )
        // He opened with the third word's text (which is the first word's text, said wrongly here as its own copy),
        // and the rest of the ayah follows.
        val wrongFirstWord = position(tokens = intArrayOf(2, 3, 4, 5, 2, 3), heardWords = 0, reachedWord = 3)
        assertEquals(
            "a later word the same length as the opening is not evidence of a lost opening",
            false,
            TakeWindow.openingIsALaterWord(repeated, wrongFirstWord),
        )
        assertEquals(0, TakeWindow.failure(repeated, wrongFirstWord, judgeFirstWord = false))
    }

    /**
     * A boundary between two words, with the first word heard and wrong. Nothing was lost, so nothing is excused: the
     * word is red even on a take that began at a boundary.
     */
    @Test
    fun aWrongFirstWordAfterACleanBoundaryIsStillRed() {
        // Heard as something that is not any word of this ayah: a wrong word, not a missing one.
        val wrongFirstWord = position(tokens = intArrayOf(9, 9, 4, 5, 6, 7), heardWords = 0, reachedWord = 3)
        assertEquals(
            "a wrong word at a clean boundary is still a wrong word",
            0,
            TakeWindow.failure(ayah(), wrongFirstWord, judgeFirstWord = false),
        )
        assertEquals("and it is red without the boundary rule too", 0, TakeWindow.failure(ayah(), wrongFirstWord, judgeFirstWord = true))
    }

    /**
     * The common shape: the boundary fell inside the first word, so the take opens with that word's tail. It must be
     * uncertain, not red, and that has to hold whether or not the follower advanced.
     */
    @Test
    fun aBoundaryInsideTheFirstWordLeavesItUncertainAndNotRed() {
        // Word 0 is [2,3,4]; the take heard only [3,4], its tail.
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        val tail = position(tokens = intArrayOf(3, 4), heardWords = 0, reachedWord = 0)
        assertTrue(TakeWindow.openingWasLost(threeUnitFirstWord, tail))
        assertEquals(
            "not red, on the first-word branch",
            null,
            TakeWindow.failure(threeUnitFirstWord, tail, judgeFirstWord = false),
        )
        // The moved variant: the follower advanced past the first word on the partial match.
        val advanced = position(tokens = intArrayOf(3, 4), heardWords = 0, reachedWord = 1)
        assertEquals(
            "not red, on the moved branch either",
            null,
            TakeWindow.failure(threeUnitFirstWord, advanced, judgeFirstWord = false),
        )
        assertEquals("without the rule the moved branch convicts it", 0, TakeWindow.failure(threeUnitFirstWord, advanced, judgeFirstWord = true))
    }

    /**
     * A take that ran to the end of the ayah: its last tokens say nothing about how it opened, so the evidence has to
     * come from the opening position. The two must disagree, which is why the session captures the first one.
     */
    @Test
    fun theOpeningEvidenceComesFromTheOpeningNotTheEnd() {
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        val opening = position(tokens = intArrayOf(3, 4), heardWords = 0, reachedWord = 0)
        val end = position(tokens = intArrayOf(5, 6, 7), heardWords = 1, reachedWord = 2)
        assertTrue("the take opened inside the first word", TakeWindow.openingWasLost(threeUnitFirstWord, opening))
        assertFalse("and by the end of the ayah that is invisible", TakeWindow.openingWasLost(threeUnitFirstWord, end))
    }

    /**
     * The tokens that actually arrive at a boundary: a third-of-a-second chunk carrying the tail of the first word and
     * the word after it. That is longer than the first word, which is what the earlier guard missed, and it must not be
     * convicted.
     */
    @Test
    fun theRealBoundaryTokensAreNotConvicted() {
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        // Tail of word 0 (3, 4) and all of word 1 (5, 6), with nothing after it heard yet.
        val realChunk = position(tokens = intArrayOf(3, 4, 5, 6), heardWords = 0, reachedWord = 1)
        assertTrue("the guard sees the shape", TakeWindow.openingWasLost(threeUnitFirstWord, realChunk))
        assertEquals("and nothing is convicted", null, TakeWindow.failure(threeUnitFirstWord, realChunk, judgeFirstWord = false))
        assertEquals("without the guard it is a red on the first word", 0, TakeWindow.failure(threeUnitFirstWord, realChunk, judgeFirstWord = true))
    }

    /** A word that was never heard is never a finding, even when the words around it were. */
    @Test
    fun onlyWordsActuallyHeardCanBeFindings() {
        assertFalse(TakeWindow.counts(0, emptySet<Int>()))
        assertTrue(TakeWindow.counts(1, setOf(1, 2)))
        assertFalse(TakeWindow.counts(0, setOf(1, 2)))
    }

    /** The rule is only about the opening word: a real mismatch later in the new ayah is still a mismatch. */
    @Test
    fun theBoundaryRuleDoesNotProtectAnyOtherWord() {
        // First word heard and matched, second word heard as something else entirely.
        val secondWrong = position(tokens = intArrayOf(2, 3, 9, 9, 6, 7), heardWords = 1, reachedWord = 3)
        assertEquals(1, TakeWindow.failure(ayah(), secondWrong, judgeFirstWord = false))
    }

    /**
     * The error the widened guard let through: the first word said with a wrong opening phoneme and the right ending.
     * That is a learner's everyday mistake on the first word of every new ayah and it has to come back red, so the
     * guard may not accept a chunk merely because it contains the word's last unit.
     */
    @Test
    fun aWrongOpeningWithTheRightEndingIsRed() {
        // Word 0 is [2,3,4]; what he said is [9,3,4]: wrong opening, right ending.
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        val wrongOpening = position(tokens = intArrayOf(9, 3, 4), heardWords = 0, reachedWord = 0)
        assertFalse("a wrong opening with the right ending is not a lost opening", TakeWindow.openingWasLost(threeUnitFirstWord, wrongOpening))
        assertEquals(
            "and the first word is convicted",
            0,
            TakeWindow.failure(threeUnitFirstWord, wrongOpening, judgeFirstWord = false),
        )
    }

    /**
     * The other half of the guard, on the same units: a different word of the same ayah said where the first word was
     * expected is not a lost opening and comes back red. Word 0 is [2,3,4], word 1 is [5,6]; heard [5,6] matches no
     * suffix of word 0.
     */
    @Test
    fun aDifferentWordsOpeningIsNotExcused() {
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        // Nothing of word 0 was matched and the alignment went on to word 1: heardWords 0, reachedWord 1.
        val secondWordInstead = position(tokens = intArrayOf(5, 6), heardWords = 0, reachedWord = 1)
        assertFalse(
            "the opening of another word is not a truncated first word",
            TakeWindow.openingWasLost(threeUnitFirstWord, secondWordInstead),
        )
        assertEquals(
            "and the first word is convicted",
            0,
            TakeWindow.failure(threeUnitFirstWord, secondWordInstead, judgeFirstWord = false),
        )
    }

    /** A chunk that began inside the first word and ran on into the next one is exactly a lost opening. */
    @Test
    fun aChunkThatRunsOnIntoTheNextWordIsExcused() {
        // Word 0 is [2,3,4]; the chunk carries its tail [3,4] and the first unit of the next word [5].
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        val tailAndNext = position(tokens = intArrayOf(3, 4, 5), heardWords = 0, reachedWord = 0)
        assertTrue("the chunk begins with a proper suffix of the word", TakeWindow.openingWasLost(threeUnitFirstWord, tailAndNext))
        assertEquals(null, TakeWindow.failure(threeUnitFirstWord, tailAndNext, judgeFirstWord = false))
    }

    /** The same shape when the follower has already moved on: still not red. */
    @Test
    fun aChunkThatRunsOnIsExcusedOnTheMovedBranchToo() {
        val threeUnitFirstWord = com.example.quranoffline.data.quranlab.AyahUnits(
            intArrayOf(2, 3, 4, 5, 6, 7),
            intArrayOf(0, 0, 0, 1, 1, 2),
        )
        val moved = position(tokens = intArrayOf(3, 4, 5), heardWords = 0, reachedWord = 1)
        assertEquals(null, TakeWindow.failure(threeUnitFirstWord, moved, judgeFirstWord = false))
    }
}

/**
 * The carry across a boundary, driven through the same window the take uses: a take opens with the audio the previous
 * take handed it, pushes live chunks, and the boundary falls inside one of them. The crossing chunk is pushed before
 * its decode is seen, so it is always in the window; that chunk is what supplies the carry.
 */
/**
 * Whether a take can ever be seen crossing its ayah's end, which is the premise of the carry, of startedAtBoundary and
 * of the opening guard on a handover. The follower aligns against the take's own ayah only, so the highest word the
 * alignment can reach is the ayah's last.
 */
class CrossingReachabilityTest {

    private fun threeWords() = com.example.quranoffline.data.quranlab.AyahUnits.from(
        intArrayOf(2, 3, 1, 4, 5, 1, 6, 7),
        3,
    )

    @Test
    fun theFollowerCannotReachPastTheAyahsLastWord() {
        val units = threeWords()
        // Everything the ayah has, then two units that belong to the next ayah.
        val tokens = intArrayOf(2, 3, 4, 5, 6, 7, 9, 9)
        val position = com.example.quranoffline.data.quranlab.PhonemeFollower.follow(units, tokens)
        assertTrue(
            "the highest word the alignment reaches is inside the ayah: ${position.reachedWord}",
            position.reachedWord <= units.wordCount - 1,
        )
        assertFalse(
            "so a crossing is never detected from this alignment",
            TakeWindow.crossedTheBoundary(position.reachedWord, units.wordCount),
        )
    }
}

/** The two ways out of a wrong word after a correction. */
class CorrectionReEntryTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو", "الله", "أحد", "الصمد")))

    /** He says the wrong word again, correctly: that is the anchor and it is accepted, as it always was. */
    @Test
    fun theWrongWordSaidAgainIsAccepted() {
        val t = tracker()
        t.acceptHeard(0, 0)
        assertNotNull(t.applyTextMismatch(0, 1))
        t.resumeFrom(0, 1)
        assertTrue("the anchor word is taken", t.acceptHeard(0, 1))
    }

    /** He starts the ayah again from an earlier word instead: that is a fresh start there, not a refusal. */
    @Test
    fun startingAgainFromAnEarlierWordIsAcceptedAsAFreshStart() {
        val t = tracker()
        t.acceptHeard(0, 0)
        assertNotNull(t.applyTextMismatch(0, 1))
        t.resumeFrom(0, 1)
        assertTrue("an earlier word is a re-entry, not an out-of-order word", t.acceptHeard(0, 0))
        val result = t.currentResult()
        assertEquals("the cursor is where he started again", 1, result.currentWordInAyah)
        assertEquals("and everything after it is unmarked again", WordStatus.UNCERTAIN, result.evaluation.words[1].status)
    }

    /** Past the anchor is still refused: those words he has not said yet. */
    @Test
    fun aWordPastTheAnchorIsStillRefused() {
        val t = tracker()
        t.acceptHeard(0, 0)
        assertNotNull(t.applyTextMismatch(0, 1))
        t.resumeFrom(0, 1)
        assertFalse(t.acceptHeard(0, 3))
    }
}

/** The publish split: a take that hears past its ayah's end hands those words to the next ayah. */
class PublishSplitTest {

    @Test
    fun theNextAyahsWordsAreRenumberedForTheNextAyah() {
        val (own, next) = TakeWindow.splitHeard(listOf(0, 1, 2, 3), ownWords = 2)
        assertEquals(listOf(0, 1), own)
        assertEquals("past the boundary, numbered from the next ayah's first word", listOf(0, 1), next)
    }

    @Test
    fun withNothingPastTheBoundaryNothingMoves() {
        val (own, next) = TakeWindow.splitHeard(listOf(0, 1), ownWords = 2)
        assertEquals(listOf(0, 1), own)
        assertTrue(next.isEmpty())
    }

    @Test
    fun anEmptyAyahSplitsNothing() {
        val (own, next) = TakeWindow.splitHeard(listOf(0), ownWords = 0)
        assertTrue(own.isEmpty())
        assertEquals(listOf(0), next)
    }
}

/** The tracker takes the next ayah's words when a take crosses into it, word 0 included. */
class CrossAyahAcceptanceTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو"), ayah(2, "الله", "أحد")))

    @Test
    fun theNextAyahsFirstWordIsAcceptedAndMarked() {
        val t = tracker()
        assertTrue(t.acceptHeard(0, 0))
        assertTrue(t.acceptHeard(0, 1))
        assertTrue("the first word of the next ayah is taken as he crosses", t.acceptHeard(1, 0))
        val result = t.currentResult()
        assertEquals("the page is in the next ayah", 1, result.currentAyahIndex)
        assertEquals("and its first word is heard", WordStatus.MATCHED, result.evaluation.words[0].status)
        assertTrue("the word after it follows", t.acceptHeard(1, 1))
    }
}

/** A word he got wrong at the opening of a handover take keeps its mark when the take adopts the gap. */
class OpeningWordMarkSurvivesTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو", "الله", "أحد")))

    

    
}

class CarryAcrossTheBoundaryTest {

    private val rate = 16000

    /** Samples whose values are their own absolute index, so a carry can be checked sample by sample. */
    private fun chunk(start: Int, size: Int) = FloatArray(size) { start + it.toFloat() }

    /** The real sequence: a take opens with a carry, pushes two live chunks, and the boundary falls inside the first. */
    @Test
    fun theNewTakeBeginsExactlyAtTheBoundary() {
        val carry = 3000
        val window = TakeWindow.AudioWindow(originSamples = carry, maxSamples = 32000)
        window.add(chunk(3000, 1600)) // 3000 until 4600
        window.add(chunk(4600, 1600)) // 4600 until 6200
        assertEquals("the window counts the carry it opened with", 6200, window.pushed)

        val boundary = TakeWindow.sampleForMs(250, rate) // 4000, inside the first live chunk
        val out = window.carryAfter(boundary)

        // 91: the straddling chunk travels whole, so word 0's onset is inside the next take even when it falls before
        // the boundary. The finished ayah's tail in front of it is an insertion to the alignment and marks nothing.
        assertEquals("the carry begins at the start of the chunk that straddles the boundary", 3000f, out.first().first())
        assertEquals("the whole straddling chunk and the whole next one", 1600 + 1600, out.sumOf { it.size })
        assertTrue("and nothing from a chunk that ended before it", out.all { it.last() >= 4000f })
    }

    /** A take that opened with a carry measures its boundary from that carry, not from zero, or the offset compounds. */
    @Test
    fun theTimelineStartsAtTheCarryTheTakeOpenedWith() {
        val window = TakeWindow.AudioWindow(originSamples = 2800, maxSamples = 32000)
        window.add(chunk(2800, 1600)) // 2800 until 4400
        assertTrue("the boundary is past everything pushed so far", window.carryAfter(4400).isEmpty())

        window.add(chunk(4400, 1600))
        val out = window.carryAfter(4400)
        assertEquals("the chunk that follows the boundary is the carry", 1600, out.sumOf { it.size })
        assertEquals(4400f, out.first().first())
    }

    /** A window that ends before the boundary contributes nothing: the next chunk is what carries. */
    @Test
    fun aWindowThatEndsBeforeTheBoundaryContributesNothing() {
        val window = TakeWindow.AudioWindow(originSamples = 0, maxSamples = 32000)
        window.add(chunk(0, 1600))
        assertTrue(window.carryAfter(1600).isEmpty())
        assertTrue(window.carryAfter(5000).isEmpty())
    }

    /** A window that begins after the boundary is entirely after it. */
    @Test
    fun aWindowThatBeginsAfterTheBoundaryCarriesAllOfIt() {
        val window = TakeWindow.AudioWindow(originSamples = 4000, maxSamples = 32000)
        window.add(chunk(4000, 800))
        window.add(chunk(4800, 800))
        val out = window.carryAfter(3500)
        assertEquals(1600, out.sumOf { it.size })
        assertEquals(4000f, out.first().first())
    }

    /** The window is bounded, so a long take cannot grow it. */
    @Test
    fun theWindowIsBounded() {
        val window = TakeWindow.AudioWindow(originSamples = 0, maxSamples = 3200)
        repeat(10) { window.add(chunk(it * 1600, 1600)) }
        assertTrue("no more than the bound is kept", window.carryAfter(0).sumOf { it.size } <= 3200)
    }

    /**
     * The boundary is the onset of the first unit aligned past the ayah, not the end of the last token inside it.
     * Carrying from the latter hands the next take the finished ayah's tail in front of its first word.
     */
    @Test
    fun theBoundaryIsTheOnsetOfTheNextAyahNotTheEndOfTheLastToken() {
        val boundary = TakeWindow.boundaryMs(
            alignedWord = intArrayOf(2, 2, 3),   // two units of the finished ayah's last word, then one past it
            firstMs = longArrayOf(100, 180, 300),
            lastMs = longArrayOf(160, 240, 380),
            ayahWords = 3,
            chunkStartMs = 50,
        )
        assertEquals("the first unit past the ayah starts the next one", 300L, boundary)
    }

    /** With nothing aligned past the ayah yet, the last token inside it is the best evidence there is. */
    @Test
    fun withoutATokenPastTheAyahTheLastTokenInsideItIsTheBoundary() {
        val boundary = TakeWindow.boundaryMs(
            alignedWord = intArrayOf(2, 2),
            firstMs = longArrayOf(100, 180),
            lastMs = longArrayOf(160, 240),
            ayahWords = 3,
            chunkStartMs = 50,
        )
        assertEquals(240L, boundary)
    }

    /** Nothing aligned at all: the chunk's own start. */
    @Test
    fun withoutAnyAlignedTokenTheChunkStartIsTheBoundary() {
        val boundary = TakeWindow.boundaryMs(
            alignedWord = intArrayOf(-1, -1),
            firstMs = longArrayOf(100, 180),
            lastMs = longArrayOf(160, 240),
            ayahWords = 3,
            chunkStartMs = 50,
        )
        assertEquals(50L, boundary)
    }

    /**
     * The seam: the chunk that arrives after the ayah was completed is the next ayah's first audio. It used to be
     * dropped, which is how the new take lost the opening of its first word.
     */
    @Test
    fun theChunkThatArrivesAfterTheAyahEndsIsCarried() {
        val window = TakeWindow.AudioWindow(originSamples = 0, maxSamples = 32000)
        window.add(chunk(0, 1600))
        val atCompletion = window.pushed // where the stream stood when the last word was heard
        window.add(chunk(1600, 1600)) // the chunk that arrives after the take ended
        val out = window.carryAfter(atCompletion)
        assertEquals("the whole post-ayah chunk is carried", 1600, out.sumOf { it.size })
        assertEquals(1600f, out.first().first())
    }

    /** The engine speaks milliseconds and the buffer counts samples. */
    @Test
    fun millisecondsBecomeSamples() {
        assertEquals(16000, TakeWindow.sampleForMs(1000, rate))
        assertEquals(8000, TakeWindow.sampleForMs(500, rate))
        assertEquals(0, TakeWindow.sampleForMs(-5, rate))
    }

    /** No boundary means no carry at all. */
    @Test
    fun withoutABoundaryNothingIsCarried() {
        val window = TakeWindow.AudioWindow(originSamples = 0, maxSamples = 32000)
        window.add(chunk(0, 1600))
        assertTrue(window.carryAfter(-1).isEmpty())
    }
}

class StartFreshFromWordTest {

    private fun ayah(n: Int, vararg words: String) =
        QuranAyah(112, n, words.joinToString(" "), words.joinToString(" "), words.mapIndexed { i, w -> QuranWord(i, w, w) })

    private fun tracker() = RecitationProgressTracker(listOf(ayah(1, "قل", "هو", "الله", "أحد")))

    /** The words before the start keep their marks; the words from it to the end go back to uncertain. */
    @Test
    fun startingFromAWordHidesAndUnmarksEverythingFromIt() {
        val t = tracker()
        t.acceptHeard(0, 0); t.acceptHeard(0, 1)
        assertNotNull(t.applyTextMismatch(0, 2))
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, t.currentResult().evaluation.words[2].status)

        t.startFreshFrom(0, 1)
        val result = t.currentResult()
        assertEquals("the word before the start keeps its mark", WordStatus.MATCHED, result.evaluation.words[0].status)
        assertEquals("the start word is hidden again", WordStatus.UNCERTAIN, result.evaluation.words[1].status)
        assertEquals("and so is everything after it", WordStatus.UNCERTAIN, result.evaluation.words[2].status)
        assertEquals("the cursor is the start word", 1, result.currentWordInAyah)
        assertTrue("and the next word heard there is accepted", t.acceptHeard(0, 1))
    }

    /** Starting from the first word of the ayah is a fresh ayah. */
    @Test
    fun startingFromTheFirstWordUnmarksTheWholeAyah() {
        val t = tracker()
        t.acceptHeard(0, 0); t.acceptHeard(0, 1); t.acceptHeard(0, 2)
        t.startFreshFrom(0, 0)
        val result = t.currentResult()
        assertTrue("nothing of the old attempt is left", result.evaluation.words.all { it.status == WordStatus.UNCERTAIN })
        assertEquals(0, result.currentWordInAyah)
    }

    private fun longAyah() =
        RecitationProgressTracker(listOf(ayah(1, "أ", "ب", "ت", "ث", "ج", "ح", "خ", "د")))

    /**
     * The voice path, which is what he actually does: he is at word 7 and the take opens with word 3. That is him
     * picking the ayah up from there, so the cursor moves to 3, everything from 3 to the end goes back to uncertain and
     * hidden, and the take is judged from 3 onwards.
     */
    @Test
    fun anOpeningAtAnEarlierWordStartsTheTakeThere() {
        val t = longAyah()
        for (i in 0..6) assertTrue("word $i", t.acceptHeard(0, i))
        assertEquals("the cursor is at word 7", 7, t.currentResult().currentWordInAyah)

        assertTrue("an opening at word 3 is a start there, not a word out of order", t.acceptHeard(0, 3, opening = true))

        val result = t.currentResult()
        // Word 3 is accepted as the first word of the new take, so the cursor stands at the word after it.
        assertEquals("the cursor is the word after the one he started at", 4, result.currentWordInAyah)
        assertEquals("that word is heard", WordStatus.MATCHED, result.evaluation.words[3].status)
        for (k in 4 until 8) {
            assertEquals("word $k is hidden and unmarked again", WordStatus.UNCERTAIN, result.evaluation.words[k].status)
        }
        assertEquals("the words before it keep their marks", WordStatus.MATCHED, result.evaluation.words[2].status)
        assertTrue("and the next word is accepted from there", t.acceptHeard(0, 4))
    }

    /**
     * The guard on the same operation: the follower's heard set keeps every word of a take, so a later publish
     * repeating an earlier word must not drag the cursor backwards in the middle of correct recitation.
     */
    @Test
    fun aLaterPublishAtAnEarlierWordDoesNotMoveTheCursor() {
        val t = longAyah()
        for (i in 0..6) assertTrue("word $i", t.acceptHeard(0, i))
        assertFalse("a repeat of an earlier word mid-take is not a fresh start", t.acceptHeard(0, 3, opening = false))
        assertEquals("the cursor does not move", 7, t.currentResult().currentWordInAyah)
    }

    /** A fresh start can never park the cursor past the ayah's last word. */
    @Test
    fun aFreshStartNeverParksPastTheLastWord() {
        val t = tracker()
        t.acceptHeard(0, 0)
        t.startFreshFrom(0, 4)
        assertEquals("the cursor stays on the last word", 3, t.currentResult().currentWordInAyah)
    }
}

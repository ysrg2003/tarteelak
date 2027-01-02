package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a take's findings may do to the recitation screen. These are the promises the user made us build to, so they are
 * asserted here rather than left to reading the view model.
 */
class FindingPolicyTest {

    private fun sound(word: Int, cls: SiteClass = SiteClass.VOWEL_SUB, status: CheckStatus = CheckStatus.VALIDATED) =
        Finding.Sound(unit = word, word = word, status = status, cls = cls, score = 9.0, expected = listOf(1), heard = listOf(2))

    private fun madd(word: Int, status: CheckStatus = CheckStatus.VALIDATED) =
        Finding.MaddLength(unit = word, word = word, status = status, heardCount = 2, allowed = setOf(2, 4))

    @Test
    fun aCorrectTakeSaysNothingAndCorrectsNothing() {
        assertNull(FindingPolicy.notice(emptyList(), 3))
        assertNull(FindingPolicy.correctionTarget(emptyList()))
    }

    @Test
    fun maddIsShownAndNeverCorrectedOnItsOwn() {
        val items = listOf(madd(1), madd(4))
        assertNull(FindingPolicy.correctionTarget(items))
        assertTrue(FindingPolicy.notice(items, 7)!!.contains("٢"))  // count in Arabic digits
    }

    @Test
    fun anExperimentalFindingWaitsForTheOptIn() {
        assertNull(FindingPolicy.correctionTarget(listOf(sound(2, status = CheckStatus.EXPERIMENTAL))))
        assertNull(FindingPolicy.correctionTarget(listOf(sound(2, status = CheckStatus.UNVERIFIED))))
        assertNull(FindingPolicy.correctionTarget(listOf(sound(2, status = CheckStatus.OFF))))
        assertEquals(2, FindingPolicy.correctionTarget(listOf(sound(2)))!!.word)
    }

    @Test
    fun theEarliestValidatedSoundFindingIsTheOneReopened() {
        val items = listOf(sound(5), madd(1), sound(3), sound(3, status = CheckStatus.EXPERIMENTAL))
        assertEquals(3, FindingPolicy.correctionTarget(items)!!.word)
    }

    @Test
    fun theNoticeNeverNamesABehaviourOrAClass() {
        val everything = SiteClass.values().mapIndexed { i, cls -> sound(i, cls) } + madd(0)
        val line = FindingPolicy.notice(everything, 12)!!
        for (cls in SiteClass.values()) assertFalse("class name reached the screen: ${cls.key}", line.contains(cls.key, ignoreCase = true))
        for (cls in SiteClass.values()) assertFalse("class name reached the screen: ${cls.name}", line.contains(cls.name, ignoreCase = true))
        assertTrue(line.contains("١٢"))          // the ayah
        assertTrue(line.contains(FindingPolicy.arabicDigits(everything.size)))  // the count, as Arabic digits
        assertTrue(line.contains("قد تخطئ"))
    }
}

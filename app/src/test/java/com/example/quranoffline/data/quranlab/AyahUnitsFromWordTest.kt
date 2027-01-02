package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A take that resumes inside an ayah must be given the text from the word the reciter is on, otherwise his first word
 * is matched against the ayah's first and the alignment accuses the beginning of the ayah.
 */
class AyahUnitsFromWordTest {

    private fun units(wordOf: IntArray) = AyahUnits(IntArray(wordOf.size) { it + 100 }, wordOf)

    @Test
    fun resumingInsideTheAyahStartsTheReferenceAtThatWord() {
        val u = units(intArrayOf(0, 0, 1, 1, 2, 2))
        val fromOne = u.fromWord(1)
        assertArrayEquals(intArrayOf(0, 0, 1, 1), fromOne.wordOf)
        assertEquals(2, fromOne.wordCount)
        assertArrayEquals(intArrayOf(102, 103, 104, 105), fromOne.units)
    }

    @Test
    fun resumingAtTheStartChangesNothing() {
        val u = units(intArrayOf(0, 1, 2))
        assertTrue(u.fromWord(0) === u)
    }

    @Test
    fun resumingPastTheEndIsAnEmptyReference() {
        val empty = units(intArrayOf(0, 1)).fromWord(5)
        assertEquals(0, empty.wordCount)
        assertEquals(0, empty.units.size)
    }
}

package com.example.quranoffline

import com.example.quranoffline.data.quranlab.AyahUnits
import com.example.quranoffline.data.quranlab.PhonemeFollower
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The word he is on, and a held vowel.
 *
 * Every earlier word is heard on 70% of its units, but the word being spoken used to need every unit - and a madd held
 * longer or shorter changes how many vowel units the decoder produces, so a correctly recited madd word could never be
 * heard while he was saying it. The last word of an ayah is exactly that word at the moment it is said, and the
 * last-word rule convicts it on the next pause: that is «الضالين» in Al-Fatiha, and the last word of every ayah after it.
 * The bar is now the consonants: every consonant matched, vowels elastic. A wrong consonant still fails.
 */
class MaddElasticTest {
    // Consonants are 2..29, short vowels 31..33, long vowels (madd) 34..36 in the decoder's vocabulary.
    private val c1 = 2
    private val c2 = 3
    private val c3 = 4
    private val shortV = 31
    private val madd = 34

    /** One word: consonant, short vowel, consonant, madd. Four units, two of them consonants. */
    private fun word() = AyahUnits(units = intArrayOf(c1, shortV, c2, madd), wordOf = intArrayOf(0, 0, 0, 0))

    /** Said exactly: heard, as before. */
    @Test
    fun `an exact word is heard`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, shortV, c2, madd))
        assertTrue(0 in p.heard)
    }

    /** The madd held one unit longer: the consonants are all right, so the word is heard. */
    @Test
    fun `a madd held longer is still the word`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, shortV, c2, madd, madd))
        assertTrue("the held madd must not make a correct word unheard: ${p.heard}", 0 in p.heard)
    }

    /** The madd cut short: the consonants are all right, so the word is heard. */
    @Test
    fun `a madd cut short is still the word`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, shortV, c2))
        assertTrue("a shortened madd must not make a correct word unheard: ${p.heard}", 0 in p.heard)
    }

    /** Two units short is not a madd length, it is a different word: still unheard. */
    @Test
    fun `two units missing is not the word`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, c2))
        assertFalse("two units short must not be heard: ${p.heard}", 0 in p.heard)
    }

    /** A wrong consonant is a wrong word, whatever the vowels do. */
    @Test
    fun `a wrong consonant is not the word`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, shortV, c3, madd))
        assertFalse("a substituted consonant must not be heard", 0 in p.heard)
    }

    /** A missing consonant is a missing word. */
    @Test
    fun `a missing consonant is not the word`() {
        val p = PhonemeFollower.follow(word(), intArrayOf(c1, shortV, madd))
        assertFalse("a dropped consonant must not be heard", 0 in p.heard)
    }
}

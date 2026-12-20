package com.example.quranoffline.data

/**
 * Converts TajweedFormer phoneme tokens to the Arabic word text the existing
 * recitation judge consumes.
 *
 * The model hears sounds, not words: consonants arrive as Arabic letters and
 * vowels as a/i/u (short) and aa/ii/uu (long). The judge compares against the
 * unvocalised spoken forms in the pronunciation reference (بسم، الرحمان…), so
 * short vowels are dropped and long vowels become their carrier letters.
 *
 * This is the bridge that lets the on-device engine reuse the current judge.
 * Its known limit: forms whose spelling carries letters the sound does not
 * (الله heard as لاه) depend on the matcher's normalisation. The planned
 * unit-level judge compares phonemes with the expected units directly and
 * removes this conversion entirely.
 */
object PhonemeText {

    /** One word: the token names the model heard inside one word bar. */
    fun fromTokenNames(tokenNames: List<String>): String =
        tokenNames.joinToString("") { tokenToText(it) }

    /** A whole take: words already split at the word bar. */
    fun fromWords(words: List<List<String>>): String =
        words.map { fromTokenNames(it) }
            .filter { it.isNotBlank() }
            .joinToString(" ")

    private fun tokenToText(name: String): String = when (name) {
        // Short vowels: not written in the spoken forms the judge expects.
        "a", "i", "u" -> ""
        // Long vowels: written with their carrier letters.
        "aa" -> "ا"
        "ii" -> "ي"
        "uu" -> "و"
        else -> when {
            // A single Arabic letter is a consonant the model heard.
            name.length == 1 && name[0] in '\u0621'..'\u064A' -> name
            // Blank, the word bar, the ikhfa nasal and the foreign-sound
            // token carry no letter the judge can use.
            else -> ""
        }
    }
}

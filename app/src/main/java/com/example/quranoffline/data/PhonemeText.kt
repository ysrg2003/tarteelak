package com.example.quranoffline.data

/**
 * Converts TajweedFormer phoneme tokens to readable Arabic words for display
 * while a take runs, so the learner can follow their place.
 *
 * The model hears sounds, not words: consonants arrive as Arabic letters and
 * vowels as a/i/u (short) and aa/ii/uu (long), so short vowels are dropped and
 * long vowels become their carrier letters. This text is never judged: the
 * feedback engine reads the take's heads against the expected units.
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

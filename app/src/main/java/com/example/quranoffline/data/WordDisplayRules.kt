package com.example.quranoffline.data

import android.content.Context

/** Colour and visibility rules for words in the tasmee/hifz views. Colours are exactly the v11 values. */
object WordDisplayRules {
    const val MATCHED = 0xFFDFF1E5L          // green
    const val ERROR = 0xFFFFDDD8L            // red: wrong, extra or missing word
    const val UNCERTAIN = 0xFFFFF0C9L        // yellow
    const val CURRENT = 0xFFDFF1E5L          // word being said now
    const val LIVE = 0xFFCFE6FAL             // word just heard live, not yet confirmed by the final pass
    const val NONE = 0x00000000L             // transparent

    fun background(status: WordStatus?, isCurrent: Boolean): Long = when (status) {
        WordStatus.MATCHED -> if (isCurrent) LIVE else MATCHED
        WordStatus.EXTRA_OR_UNEXPECTED, WordStatus.MISSING -> ERROR
        WordStatus.UNCERTAIN -> UNCERTAIN
        null -> if (isCurrent) CURRENT else NONE
    }

    enum class Shown {
        CORRECT_WORD,
        CURRENT_SPOKEN,
        DOT,
        HIDDEN,
        /** A word that was never heard but must not vanish: drawn as itself, in the uncertain style, never as correct. */
        UNCERTAIN_WORD,
    }

    /**
     * hidden = the "hide ayahs" mode. onlySpoken (new, default on) removes the dots so only words already said
     * or judged appear. A judged word always shows the CORRECT text, so a wrong word is displayed as the right one in red.
     */
    fun shown(
        hidden: Boolean,
        onlySpoken: Boolean,
        status: WordStatus?,
        revealed: Boolean,
        isCurrent: Boolean,
        /**
         * The first word of an ayah whose opening was clipped at a handover. It was never heard, so it is never drawn
         * as correct, but it is the one word the page must not hide: the reciter is looking at it and the app cannot
         * tell him it is not there. The exception is this word only, not every uncertain word, because hiding the
         * others is what keeps the page from showing the text he has not said.
         */
        openingUnheard: Boolean = false,
    ): Shown = when {
        !hidden -> Shown.CORRECT_WORD
        revealed -> Shown.CORRECT_WORD
        // A word not said yet carries the status UNCERTAIN (yellow, no observed word). It must stay hidden, otherwise the whole text appears after the first word.
        onlySpoken && status != null && status != WordStatus.UNCERTAIN -> Shown.CORRECT_WORD
        isCurrent -> Shown.CURRENT_SPOKEN
        // The word itself, in the uncertain style: he is looking at it, it was never heard, and a dot where the word
        // should be is the same as the word not being there.
        openingUnheard -> Shown.UNCERTAIN_WORD
        onlySpoken -> Shown.HIDDEN
        else -> Shown.DOT
    }

    /** v24.8: the mushaf page surface keeps its fixed line layout, so a word is either drawn or transparent. Same rule as the old per-ayah view with "only spoken" on. */
    fun pageWordVisible(hidden: Boolean, status: WordStatus?, revealed: Boolean, openingUnheard: Boolean = false): Boolean =
        when (shown(hidden, true, status, revealed, false, openingUnheard)) {
            // The line and the block must agree: the same one exception, drawn the same way.
            Shown.CORRECT_WORD, Shown.UNCERTAIN_WORD -> true
            else -> false
        }

    fun onlySpoken(context: Context): Boolean =
        context.applicationContext.getSharedPreferences("quran_display", Context.MODE_PRIVATE).getBoolean("only_spoken_when_hidden", true)
    fun setOnlySpoken(context: Context, v: Boolean) {
        context.applicationContext.getSharedPreferences("quran_display", Context.MODE_PRIVATE).edit().putBoolean("only_spoken_when_hidden", v).apply()
    }
}

package com.example.quranoffline

import com.example.quranoffline.data.WordDisplayRules
import com.example.quranoffline.data.WordStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The one display exception for a handover's first word: it was never heard, so it is never drawn as correct, but it
 * must not vanish either. Every other uncertain word keeps the rule it had.
 */
class OpeningUnheardDisplayTest {

    private fun shown(openingUnheard: Boolean, onlySpoken: Boolean = true, status: WordStatus = WordStatus.UNCERTAIN) =
        WordDisplayRules.shown(
            hidden = true,
            onlySpoken = onlySpoken,
            status = status,
            revealed = false,
            isCurrent = false,
            openingUnheard = openingUnheard,
        )

    @Test
    fun theUnheardOpeningWordIsDrawnInsteadOfHidden() {
        assertEquals(
            "the word he is looking at is drawn as itself, not as a dot",
            WordDisplayRules.Shown.UNCERTAIN_WORD,
            shown(openingUnheard = true),
        )
    }

    @Test
    fun everyOtherUncertainWordIsStillHidden() {
        assertEquals(WordDisplayRules.Shown.HIDDEN, shown(openingUnheard = false))
    }

    @Test
    fun theExceptionNeverDrawsTheWordAsCorrect() {
        val mode = shown(openingUnheard = true)
        assert(mode != WordDisplayRules.Shown.CORRECT_WORD) { "an unheard word is never correct" }
    }

    @Test
    fun theExceptionIsOnlyForTheUncertainStatus() {
        // A word that was heard and matched is drawn as correct by the existing rule, whatever this flag says.
        assertEquals(WordDisplayRules.Shown.CORRECT_WORD, shown(openingUnheard = true, status = WordStatus.MATCHED))
    }

    @Test
    fun theMushafPageDrawsItToo() {
        assertEquals(
            "the page surface draws it too, so the line and the block agree",
            true,
            WordDisplayRules.pageWordVisible(hidden = true, status = WordStatus.UNCERTAIN, revealed = false, openingUnheard = true),
        )
        assertEquals(
            "and hides the other uncertain words",
            false,
            WordDisplayRules.pageWordVisible(hidden = true, status = WordStatus.UNCERTAIN, revealed = false, openingUnheard = false),
        )
    }
}

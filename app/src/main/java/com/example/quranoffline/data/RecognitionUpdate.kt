package com.example.quranoffline.data

sealed interface RecognitionUpdate {
    data object Started : RecognitionUpdate
    data class Text(
        /** Text accumulated for the recitation state machine. */
        val value: String,
        val timestamps: FloatArray,
        val isFinal: Boolean = false,
        val segmentCompleted: Boolean = false,
        /** The exact primary candidate from the most recent recognizer callback. */
        val providerText: String = value,
        /** True only when the recognizer finished an utterance (not a mid-speech cut): a trailing partial word is then judged, not held back. */
        val endOfUtterance: Boolean = false,
    ) : RecognitionUpdate
    data class Failed(val message: String, /** True when the recognizer failed because there is no network, not because of the app. */ val noNetwork: Boolean = false) : RecognitionUpdate
    data object Stopped : RecognitionUpdate

    /**
     * Words the on-device engine has heard, by the ayah's own word index. Positions only: the engine never produces
     * text, and turning phonemes into fake Arabic would be inventing what he said.
     */
    /**
     * The words heard in [ayahIndex]. [adoptGap] is set on the first publish of a take that began at a boundary: the
     * words before the first one published were lost with the boundary rather than skipped, so the page adopts the
     * first word it actually heard instead of refusing everything until the missing one arrives.
     */
    data class Heard(
        val ayahIndex: Int,
        val words: List<Int>,
        val adoptGap: Boolean = false,
        /**
         * The first words of a take. Only an opening may move the cursor back inside the ayah: the follower's heard set
         * is cumulative for a take, so a later publish repeating a word he already said must never do it.
         */
        val opening: Boolean = false,
        /**
         * The word he went back to, when the follower's search back over the take's own tokens found a complete run from
         * an earlier word up to the one the take was waiting at. -1 otherwise. The reason travels with the publish
         * because only the alignment can produce it: the caller cannot set it, and it cannot be inferred from the words.
         */
        val rewindFrom: Int = -1,
        /** The take these words were heard in. A word cleared by being said again is protected from that take's own
         *  verdicts and from nothing else. */
        val takeId: Long = 0,
    ) : RecognitionUpdate

    /**
     * What the calibrated check found when a take ended. Only complete ayat are judged, so this arrives after the
     * sound, never during it.
     */
    data class Findings(
        val ayahIndex: Int,
        val items: List<com.example.quranoffline.data.quranlab.Finding>,
        /**
         * The take these verdicts were computed from. A verdict may not convict a word that was said correctly in the
         * same take's audio, and it may well convict it in a later one: the record of a cleared word is scoped to this.
         */
        val takeId: Long = 0,
    ) : RecognitionUpdate

    /**
     * The text comparison failed at a word: the expected word was not matched and the recitation went past it. This is
     * not the calibrated check — it needs no take to end — so the word can be marked and corrected at once.
     */
    data class Mismatch(val ayahIndex: Int, val word: Int) : RecognitionUpdate
}

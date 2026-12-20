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
    /**
     * On-device engine feedback for one finished take of one ayah, from the calibrated
     * feedback engine. [flaggedWords] are word indexes in the ayah the engine flagged at the
     * strict set. [judged] is false when the model had no calibration or reference: the take
     * is shown as heard and nothing is judged.
     */
    data class TakeFeedback(
        val surah: Int,
        val ayah: Int,
        val flaggedWords: Set<Int>,
        val wordCount: Int,
        val heardText: String,
        val judged: Boolean,
    ) : RecognitionUpdate
    data object Stopped : RecognitionUpdate
}

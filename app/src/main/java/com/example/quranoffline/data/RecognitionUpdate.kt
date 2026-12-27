package com.example.quranoffline.data

import com.example.quranoffline.data.quranlab.Finding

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
    /** On-device engine: these words of the ayah were heard. No text is involved. */
    data class Heard(val ayahIndex: Int, val words: List<Int>) : RecognitionUpdate
    /** On-device engine: findings for an ayah after its take ended. */
    data class Findings(val ayahIndex: Int, val items: List<Finding>) : RecognitionUpdate
    /** On-device engine: the take was too long to check. */
    data class Unjudged(val ayahIndex: Int) : RecognitionUpdate
    data object Stopped : RecognitionUpdate
}

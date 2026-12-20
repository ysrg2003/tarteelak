package com.example.quranoffline.data

import android.content.Context
import com.example.quranoffline.BuildConfig

/**
 * Builds the engine chosen in Settings > Engine.
 *
 * TajweedFormer runs on the device and needs no Internet while reciting,
 * after its one-time model download. It is only built when this build
 * carries a Quran Lab key; without one the choice falls back to the Android
 * system recognizer instead of failing the session.
 */
object SpeechEngineFactory {
    /** True when tasmee will run on the device: chosen in Settings and this build carries a key. */
    fun onDeviceActive(context: Context): Boolean =
        LocalSpeechEngineStore(context).current() == SpeechEngineKind.TAJWEEDFORMER &&
            BuildConfig.QURANLAB_KEY.isNotBlank()

    fun create(
        context: Context,
        onUpdate: (RecognitionUpdate) -> Unit,
        ayahProvider: () -> Pair<Int, Int>? = { null },
    ): SpeechEngine =
        if (onDeviceActive(context)) {
            TajweedFormerSpeechSession(context, onUpdate, ayahProvider)
        } else {
            OnlineSpeechSession(context, onUpdate)
        }
}

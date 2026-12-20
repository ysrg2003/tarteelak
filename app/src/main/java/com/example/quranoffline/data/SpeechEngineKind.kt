package com.example.quranoffline.data

import android.content.Context

/** Which speech engine tasmee uses. Chosen in Settings > Engine; ONLINE is the historical default. */
enum class SpeechEngineKind {
    /** Android SpeechRecognizer: needs Internet while reciting. */
    ONLINE,

    /** Quran Lab TajweedFormer on the device: offline after a one-time model download. */
    TAJWEEDFORMER,
    ;

    companion object {
        fun fromStored(value: String?): SpeechEngineKind =
            entries.firstOrNull { it.name == value } ?: ONLINE
    }
}

/** Stores only the chosen speech engine on the device. */
class LocalSpeechEngineStore(context: Context) {
    private val preferences = context.getSharedPreferences("quran_speech_engine", Context.MODE_PRIVATE)

    fun current(): SpeechEngineKind =
        SpeechEngineKind.fromStored(preferences.getString("kind", null))

    fun save(kind: SpeechEngineKind) {
        preferences.edit().putString("kind", kind.name).apply()
    }
}

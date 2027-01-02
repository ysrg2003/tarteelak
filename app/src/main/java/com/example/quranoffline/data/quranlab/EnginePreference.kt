package com.example.quranoffline.data.quranlab

import android.content.Context
import com.example.quranoffline.data.RecitationEngine

/**
 * Which engine the learner chose. The *preference* is not the engine in use: the engine in use is decided per session
 * from the model's state (ready, downloading, absent, refused), so a missing model never leaves the app without a
 * recogniser.
 *
 * The default is [RecitationEngine.SYSTEM_SPEECH] until the gates in section 12 of the spec pass; flipping it is its own
 * commit, as the guide requires.
 */
object EnginePreference {
    private const val FILE = "recitation-engine"
    private const val KEY = "engine"

    fun get(context: Context): RecitationEngine {
        val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return RecitationEngine.SYSTEM_SPEECH
        return runCatching { RecitationEngine.valueOf(raw) }.getOrDefault(RecitationEngine.SYSTEM_SPEECH)
    }

    fun set(context: Context, engine: RecitationEngine) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, engine.name).apply()
    }
}

/**
 * The engine actually used for a session, from the learner's choice and the model's state. Pure so the fallback table
 * can be checked without a phone: a choice of the on-device engine never leaves the app without a recogniser.
 */
fun engineInUse(preference: RecitationEngine, modelReady: Boolean): RecitationEngine =
    if (preference == RecitationEngine.QURANLAB_ON_DEVICE && modelReady) RecitationEngine.QURANLAB_ON_DEVICE
    else RecitationEngine.SYSTEM_SPEECH

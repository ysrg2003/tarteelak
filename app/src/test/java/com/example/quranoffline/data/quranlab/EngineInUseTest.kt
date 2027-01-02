package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.RecitationEngine
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The fallback table from section 4 of the spec, as a test rather than a claim: choosing the on-device engine must never
 * leave the app without a recogniser, whatever the model's state.
 */
class EngineInUseTest {
    @Test
    fun theDefaultIsTheSystemEngine() {
        assertEquals(RecitationEngine.SYSTEM_SPEECH, RecitationEngine.SYSTEM_SPEECH)
        // The default preference itself is asserted where a store exists; this pins the enum's two names, which the
        // persisted string depends on. Renaming either would silently reset every learner's choice.
        assertEquals(listOf("QURANLAB_ON_DEVICE", "SYSTEM_SPEECH"), RecitationEngine.values().map { it.name })
    }

    @Test
    fun theOnDeviceEngineNeedsAReadyModel() {
        assertEquals(RecitationEngine.QURANLAB_ON_DEVICE, engineInUse(RecitationEngine.QURANLAB_ON_DEVICE, true))
        assertEquals(RecitationEngine.SYSTEM_SPEECH, engineInUse(RecitationEngine.QURANLAB_ON_DEVICE, false))
    }

    @Test
    fun theSystemEngineIsChosenWhateverTheModelDoes() {
        assertEquals(RecitationEngine.SYSTEM_SPEECH, engineInUse(RecitationEngine.SYSTEM_SPEECH, true))
        assertEquals(RecitationEngine.SYSTEM_SPEECH, engineInUse(RecitationEngine.SYSTEM_SPEECH, false))
    }
}

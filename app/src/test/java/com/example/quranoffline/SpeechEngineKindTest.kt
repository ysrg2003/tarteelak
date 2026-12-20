package com.example.quranoffline

import com.example.quranoffline.data.SpeechEngineKind
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechEngineKindTest {
    @Test fun storedChoiceRoundTrips() {
        assertEquals(SpeechEngineKind.ONLINE, SpeechEngineKind.fromStored("ONLINE"))
        assertEquals(SpeechEngineKind.TAJWEEDFORMER, SpeechEngineKind.fromStored("TAJWEEDFORMER"))
    }

    @Test fun missingOrUnknownChoiceDefaultsToOnline() {
        assertEquals(SpeechEngineKind.ONLINE, SpeechEngineKind.fromStored(null))
        assertEquals(SpeechEngineKind.ONLINE, SpeechEngineKind.fromStored(""))
        assertEquals(SpeechEngineKind.ONLINE, SpeechEngineKind.fromStored("sherpa"))
    }
}

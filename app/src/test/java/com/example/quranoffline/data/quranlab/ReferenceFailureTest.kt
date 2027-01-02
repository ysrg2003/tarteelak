package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The path that used to end the process: a reference the app's text disagrees with. The refusal itself stays — judging a
 * word against the wrong text is worse than refusing — and what changes is that it is reported instead of thrown.
 */
class ReferenceFailureTest {

    @Test
    fun aReferenceShorterThanTheAppsTextIsRefused() {
        // Two reference words (one bar), three app words: the adapter refuses rather than judging against another text.
        val thrown = runCatching { AyahUnits.from(intArrayOf(2, Tok.BAR, 3), appWordCount = 3) }.exceptionOrNull()
        assertTrue("the refusal is an IllegalArgumentException", thrown is IllegalArgumentException)
    }

    @Test
    fun theReportNamesTheAyah() {
        val ayah = QuranAyah(2, 181, "نص", "نص", listOf(QuranWord(0, "نص", "نص")))
        assertEquals(
            "تعذّر تجهيز مرجع الآية 2:181: عدد كلمات المرجع لا يطابق نص التطبيق. أوقف التسميع واختر موضعًا آخر.",
            ReferenceFailure.message(ayah),
        )
    }

    @Test
    fun aMissingAyahStillGetsAReport() {
        assertTrue(ReferenceFailure.message(null).isNotBlank())
    }
}

package com.example.quranoffline.data.quranlab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelMessagesTest {
    @Test
    fun everyFailureLineSaysRecitationStillWorks() {
        for (code in listOf("network", "storage", "key_refused", "unsupported", "something_new", null)) {
            val line = ModelMessages.failureLine(code, null)
            assertTrue(code, line.contains("محرك النظام"))
            assertFalse("the raw code must not reach the learner: $code", line.contains(code ?: "zzz"))
        }
    }

    @Test
    fun theCodesWeKnowSayWhatHappened() {
        assertTrue(ModelMessages.failureLine("network", null).contains("الاتصال"))
        assertTrue(ModelMessages.failureLine("no_space_left", null).contains("التخزين"))
        assertTrue(ModelMessages.failureLine("license_refused", null).contains("مزوّد"))
        assertTrue(ModelMessages.failureLine("unsupported_abi", null).contains("غير مدعوم"))
        // A refused key is not an unsupported phone: the app is not licensed yet, and the learner is told that.
        assertTrue(ModelMessages.failureLine("refused", null).contains("مزوّد"))
        assertEquals(
            "لم يكتمل تنزيل النموذج. التسميع يعمل الآن بمحرك النظام، ولا شيء يتوقف.",
            ModelMessages.failureLine("weird", null),
        )
    }

    @Test
    fun theSizeIsArabicDigitsWithOneDecimal() {
        assertEquals("٦٨٫٤", ModelMessages.megabytes(71_700_000))
        assertEquals("٠٫٥", ModelMessages.megabytes(524_288))
        assertEquals("٢٠٠٫٠", ModelMessages.megabytes(209_715_200))
    }
}

package com.example.quranoffline.data.quranlab

import java.util.Locale

/**
 * What a learner reads about the model, in Arabic only. The SDK's own codes are diagnostic and stay out of the UI: a
 * learner reading "storage" in Latin letters learns nothing and worries more, so each code we know becomes a sentence
 * that says what happened and what still works. An unknown code says the download did not finish and recitation still
 * works, which is true whatever the cause.
 */
object ModelMessages {

    /** The failure line for a state. Never contains the raw code. */
    fun failureLine(code: String?, needs: String?): String {
        val reason = (code.orEmpty() + " " + needs.orEmpty()).lowercase(Locale.US)
        val what = when {
            reason.contains("network") || reason.contains("connect") || reason.contains("timeout") || reason.contains("offline") ->
                "لم يكتمل التنزيل لأن الاتصال انقطع أو لم يكن كافيًا"
            reason.contains("storage") || reason.contains("space") || reason.contains("disk") || reason.contains("quota") ->
                "لم يكتمل التنزيل لأن مساحة التخزين لا تكفي"
            reason.contains("key") || reason.contains("licen") || reason.contains("auth") || reason.contains("forbidden") ||
                reason.contains("unauthor") || reason.contains("refus") ->
                "لم يكتمل التنزيل لأن التطبيق لم يُقبل لدى مزوّد النموذج"
            reason.contains("unsupported") || reason.contains("device") || reason.contains("abi") ->
                "لم يكتمل التنزيل لأن هذا الجهاز غير مدعوم"
            else -> "لم يكتمل تنزيل النموذج"
        }
        return "$what. التسميع يعمل الآن بمحرك النظام، ولا شيء يتوقف."
    }

    /**
     * A byte count as megabytes, one decimal, Arabic-Indic digits and the Arabic decimal separator: the measured number
     * as it should read to this app's reader, not a Latin figure in the middle of an Arabic sentence.
     */
    fun megabytes(bytes: Long): String =
        String.format(Locale("ar", "EG"), "%.1f", bytes / 1048576.0)
}

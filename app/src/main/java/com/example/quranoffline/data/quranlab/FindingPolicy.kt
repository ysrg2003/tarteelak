package com.example.quranoffline.data.quranlab

/**
 * What a take's findings are allowed to do. Pure, so the promise can be tested without a phone.
 *
 * Two rules, both the user's: a take that was recited correctly must produce nothing at all, and a finding may never
 * be turned into a list of behaviours on the recitation screen. The engine's classes are diagnostic names
 * (`vowel_sub`, `cons_del`, ...), so they stay out of every learner-facing string; the learner is told a count and that
 * the machine can be wrong, and nothing more.
 */
object FindingPolicy {

    /**
     * The one finding worth reopening the barrier for: the earliest validated sound finding in the ayah. Madd is never
     * corrected automatically (it is shown only), an experimental finding waits for the learner's opt-in, and a take
     * with no findings returns null.
     */
    fun correctionTarget(items: List<Finding>): Finding.Sound? =
        items.filterIsInstance<Finding.Sound>()
            .filter { it.status == CheckStatus.VALIDATED }
            .minByOrNull { it.word }

    /**
     * What the learner is told when a take was judged: nothing when nothing was found, one sentence when something was.
     * No class name, no behaviour list, no threshold, no word-by-word verdict.
     */
    fun notice(items: List<Finding>, ayahNumber: Int): String? =
        if (items.isEmpty()) null
        else "لوحظ ${arabicDigits(items.size)} موضع في الآية ${arabicDigits(ayahNumber)}. الملاحظة الآلية قد تخطئ."

    /** A number as this app writes numbers: Arabic-Indic digits, so a count reads inside an Arabic sentence. */
    fun arabicDigits(n: Int): String =
        n.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
}

/**
 * Whether the calibrated check's findings reach the page.
 *
 * On: QuranLabSession runs the calibrated engine on the finished take, and FindingPolicy turns the result into the
 * learner-facing notice/correction. The engine's vectors pass in the project's tests; the learner sees the app's
 * count/correction, not the engine's internal class names. Turning this off stops the page from using the findings.
 */
object FindingGate {
    const val FINDINGS_TO_PAGE: Boolean = true
}

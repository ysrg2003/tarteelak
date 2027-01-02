package com.example.quranoffline.data.quranlab

import com.example.quranoffline.data.QuranAyah

/**
 * What the learner is told when one ayah's reference cannot be built — the engine's reference and the app's own text
 * disagree on the word count, and [AyahUnits.from] refuses that rather than judge a word against the wrong text.
 *
 * Pure, so the wording and the ayah it names are checked without a model. It exists because the alternative was an
 * exception out of a `launch`, which kills the process.
 */
object ReferenceFailure {

    fun message(ayah: QuranAyah?): String = if (ayah == null) {
        "تعذّر تجهيز مرجع الآية الحالية: عدد كلمات المرجع لا يطابق نص التطبيق. أوقف التسميع واختر موضعًا آخر."
    } else {
        "تعذّر تجهيز مرجع الآية ${ayah.surah}:${ayah.ayah}: عدد كلمات المرجع لا يطابق نص التطبيق. أوقف التسميع واختر موضعًا آخر."
    }
}

package com.example.quranoffline.data.quranlab

import com.example.quranoffline.BuildConfig

/**
 * The Quran Lab key this build carries, or an empty string when it carries none.
 *
 * It lives in the flavour's own source set so that a flavour without the key has no field for one: the offline build
 * must not contain a key, and an empty placeholder would only invite one to be pasted in later. Absent means absent.
 */
internal object QuranLabKey {
    val value: String = BuildConfig.QURANLAB_KEY
}

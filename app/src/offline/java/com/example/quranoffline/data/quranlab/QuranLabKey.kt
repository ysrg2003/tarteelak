package com.example.quranoffline.data.quranlab

/**
 * The offline build carries no Quran Lab key and no field for one. The key is for a build that talks to a service; an
 * artifact meant to work with the radio off has no business holding one, and absent is the honest value here.
 */
internal object QuranLabKey {
    val value: String = ""
}

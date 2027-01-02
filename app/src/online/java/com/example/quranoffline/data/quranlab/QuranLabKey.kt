package com.example.quranoffline.data.quranlab

import com.example.quranoffline.BuildConfig

/**
 * The Quran Lab key this build carries, or an empty string when it carries none.
 *
 * The online build is a different app id and carries no key. The offline build (which runs the on-device engine)
 * carries it from git-ignored local.properties or the CI secret; both flavours read the same BuildConfig field.
 * The key is never hardcoded here or committed.
 */
internal object QuranLabKey {
    val value: String = BuildConfig.QURANLAB_KEY
}

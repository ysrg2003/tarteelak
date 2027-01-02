package com.example.quranoffline.data.quranlab

import com.example.quranoffline.BuildConfig

/**
 * The Quran Lab key this build carries, or an empty string when it carries none.
 *
 * The offline build is the one that runs the on-device engine, so it carries the key from git-ignored
 * `local.properties` or the CI secret; it is never in source or the repo. The key is a client key, not a
 * secret in the usual sense: it ships inside the app like any client configuration, but it stays out of
 * commits and is supplied per build.
 */
internal object QuranLabKey {
    val value: String = BuildConfig.QURANLAB_KEY
}

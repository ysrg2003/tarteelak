package com.example.quranoffline.data.quranlab

import android.content.Context

/**
 * "تنبيه فوري (تجريبي)": judge after every word instead of at the end of the ayah.
 *
 * Off by default, and it stays off unless the learner turns it on. When it is on, a take ends at every word, so the
 * verdict arrives at that word — and the check is then given a reference of one word against that word's audio, which
 * is outside the fit the thresholds come from. Measured on the vendor's own data, that window flags 43 % of the windows
 * of a clean recitation against 0 % for the whole ayah. The option carries that warning in its own subtitle.
 *
 * Read once when a recitation starts; changing it never touches a session that is already running.
 */
object InstantAlertPreference {
    private const val FILE = "recitation-engine"
    private const val KEY = "instant-alert"

    fun get(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(context: Context, on: Boolean) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY, on).apply()
    }
}

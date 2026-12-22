package com.example.quranoffline.data.quranlab

import org.json.JSONObject

/** Reads `TajweedCalibration.json` for one context ("160ms", "320ms", "480ms") and one threshold set. */
object CalibrationJson {
    fun parse(json: String, context: String, set: String = "strict"): Calibration? {
        val c = JSONObject(json).optJSONObject("contexts")?.optJSONObject(context) ?: return null
        val fusion = c.getJSONObject("fusion")
        val a = fusion.getJSONObject("a")
        val clip = fusion.getJSONArray("clip")
        val sites = c.getJSONObject("sites")
        val madd = c.optJSONObject("madd")
        fun status(o: JSONObject?) = runCatching { CheckStatus.valueOf(o!!.getString("status").uppercase()) }
            .getOrDefault(CheckStatus.OFF)
        fun JSONObject.number(k: String): Double? = optDouble(k).takeUnless { it.isNaN() }
        return Calibration(
            alpha = { a.number(it.key) ?: a.getDouble("default") },
            clip = clip.getDouble(0)..clip.getDouble(1),
            threshold = { sites.optJSONObject(it.key)?.optJSONObject("thresholds")?.number(set) },
            status = { status(sites.optJSONObject(it.key)) },
            maddStatus = status(madd),
            minShortVowels = madd?.optInt("min_short_vowels", Int.MAX_VALUE) ?: Int.MAX_VALUE,
            maddCut = { cls, cut ->
                val name = cls.name.lowercase()
                val preset = madd?.optJSONObject("preset_cuts")?.optJSONObject(set)?.optJSONObject(name)
                val base = madd?.optJSONObject("cuts")?.optJSONObject(name)
                // strict is the base block; presets override it.
                preset?.number(cut) ?: base?.number(cut)
            },
        )
    }
}

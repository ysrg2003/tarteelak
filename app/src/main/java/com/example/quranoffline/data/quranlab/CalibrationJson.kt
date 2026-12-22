package com.example.quranoffline.data.quranlab

import org.json.JSONObject

/** Reads `model.calibration.json` for one context (for example "c16_l64") and one threshold set. */
object CalibrationJson {
    fun parse(json: String, context: String, set: String = "strict", optIn: Set<String> = emptySet()): Calibration? =
        parse(JSONObject(json), context, set, optIn)

    fun parse(root: JSONObject, context: String, set: String, optIn: Set<String>): Calibration? {
        val c = root.optJSONObject("contexts")?.optJSONObject(context) ?: return null
        val fusion = c.getJSONObject("fusion")
        val a = fusion.getJSONObject("a")
        val clip = fusion.getJSONArray("clip")
        val sites = c.getJSONObject("sites")
        val madd = c.optJSONObject("madd")
        fun status(o: JSONObject?) = runCatching { CheckStatus.valueOf(o!!.getString("status").uppercase()) }
            .getOrDefault(CheckStatus.OFF)
        fun JSONObject.number(k: String): Double? = optDouble(k).takeUnless { it.isNaN() }
        val names = root.optJSONArray("classes")
        val order = if (names == null) SiteClass.entries.toList() else
            (0 until names.length()).mapNotNull { i -> SiteClass.entries.firstOrNull { it.key == names.getString(i) } }
        return Calibration(
            alpha = { a.number(it.key) ?: a.getDouble("default") },
            clip = clip.getDouble(0)..clip.getDouble(1),
            threshold = { sites.optJSONObject(it.key)?.optJSONObject("thresholds")?.number(set) },
            status = { status(sites.optJSONObject(it.key)) },
            order = order,
            maddStatus = status(madd),
            lazimStatus = status(madd?.optJSONObject("cuts")?.optJSONObject("lazim"))
                .takeIf { madd?.optJSONObject("cuts")?.optJSONObject("lazim")?.has("status") == true } ?: status(madd),
            minShortVowels = madd?.optInt("min_short_vowels", Int.MAX_VALUE) ?: Int.MAX_VALUE,
            maddCut = { cls, cut ->
                val name = cls.name.lowercase()
                madd?.optJSONObject("preset_cuts")?.optJSONObject(set)?.optJSONObject(name)?.number(cut)
                    ?: madd?.optJSONObject("cuts")?.optJSONObject(name)?.number(cut)
            },
            optIn = optIn,
        )
    }
}

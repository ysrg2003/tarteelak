package com.example.quranoffline.data.quranlab

import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-word readout rule, against the vendor's recorded word values.
 *
 * Step 14: a word's score is the largest fused value of any single edit inside the word's own units, and the word is
 * flagged when that score is at least the larger of `word.presets.<set>.tau` and `word.floor`. The vectors record, for
 * every word of every case that has a word block, that score and the three flag booleans.
 *
 * What this can and cannot prove, stated here so no one reads more into a green run: the recorded per-word value equals
 * the maximum over the sites inside that word, so the rule is checked against the vendor's numbers exactly. The CTC
 * path that computes those values from a take's heads is exercised separately, on a synthetic head, because the vectors
 * carry the log-likelihood ratios and not the heads. Whether a word's score read at the moment its units close matches
 * its score at the end of the take needs a real take and remains unmeasured.
 */
class WordReadoutVectorsTest {

    private fun files(): List<String> = listOf(
        "/engine-vectors/747b7b4cff040efbd46b2ef709f9344c35771b109a4ca1bee1e52b65a5bd991c.json",
        "/engine-vectors/aa1680f3aadb1183d4cc79cb4820e0b4c7b6199356d3491f4e5d7a3452f9f1b1.json",
    )

    private fun read(path: String): String =
        javaClass.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() } ?: error("missing $path")

    @Test
    fun everyRecordedWordScoreAndFlagReproduces() {
        var words = 0
        var flagged = 0
        val byKind = HashMap<String, IntArray>()
        val failures = ArrayList<String>()
        for (path in files()) {
            val root = JSONObject(read(path))
            val tolerance = root.getJSONObject("tolerance").getDouble("llr")
            val calibration = JSONObject(root.getString("calibration"))
            val cases = root.getJSONArray("cases")
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val recorded = case.optJSONArray("words") ?: continue
                val ctxName = case.getString("context")
                val wordBlock = calibration.getJSONObject("contexts").getJSONObject(ctxName).optJSONObject("word")
                    ?: continue
                val floor = wordBlock.optDouble("floor", 0.0)
                val presets = wordBlock.getJSONObject("presets")
                val kind = case.optString("kind", "?")
                // The score is the max over the sites inside the word; the vectors carry the sites' fused values.
                val best = HashMap<Int, Double>()
                val sites = case.getJSONArray("sites")
                for (s in 0 until sites.length()) {
                    val site = sites.getJSONObject(s)
                    val w = site.getInt("word")
                    val classes = site.getJSONObject("classes")
                    var top = Double.NEGATIVE_INFINITY
                    for (cls in classes.keys()) top = maxOf(top, classes.getJSONObject(cls).getDouble("fused"))
                    best[w] = maxOf(best[w] ?: Double.NEGATIVE_INFINITY, top)
                }
                val counter = byKind.getOrPut(kind) { IntArray(2) }
                for (i in 0 until recorded.length()) {
                    val w = recorded.getJSONObject(i)
                    val index = w.getInt("word")
                    val mine = best[index] ?: continue
                    words++
                    counter[0]++
                    if (abs(mine - w.getDouble("fused")) > tolerance) {
                        failures += "${case.getString("id")} word $index: score $mine vs ${w.getDouble("fused")}"
                    }
                    for (preset in presets.keys()) {
                        val tau = presets.getJSONObject(preset).getDouble("tau")
                        val limit = maxOf(tau, floor)
                        val myFlag = mine >= limit
                        val theirFlag = w.getJSONObject("flagged").getBoolean(preset)
                        if (myFlag != theirFlag) {
                            failures += "${case.getString("id")} word $index $preset: flag $myFlag vs $theirFlag"
                        }
                        if (preset == "strict" && myFlag) { flagged++; counter[1]++ }
                    }
                }
            }
        }
        assertEquals("word readout disagrees:\n" + failures.take(10).joinToString("\n"), 0, failures.size)
        assertTrue("words checked: $words", words >= 300)
        println("WORDS " + byKind.entries.joinToString(" ") { (k, v) -> "$k=${v[1]}/${v[0]}" })
    }
}

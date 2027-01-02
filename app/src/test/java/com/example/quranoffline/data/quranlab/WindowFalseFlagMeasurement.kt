package com.example.quranoffline.data.quranlab

import org.json.JSONObject
import org.junit.Test

/**
 * The measurement behind closing a take early: how many false flags does the calibrated check produce when its window is
 * a word, two words, or the whole ayah?
 *
 * It reads the vendor's published vectors. For every case they record each site's fused value per class and each word's
 * score, so the score of any window is the largest fused value of the sites inside it — that is the rule, not an
 * approximation. A window is flagged when its score is at least the larger of the word preset's tau and the floor.
 *
 * What it does not measure, and this is the whole caveat: the vectors carry the heads of a whole take. A window taken
 * here is a slice of a whole take's numbers, not the numbers a short take would give. So this answers "does the window
 * rule accuse a clean recitation", not "does a one-word take accuse one". The second needs a device.
 *
 * The numbers are written to /tmp/window-measurement.txt so they can be read without a test report.
 */
class WindowFalseFlagMeasurement {

    private fun files(): List<String> = listOf(
        "/engine-vectors/747b7b4cff040efbd46b2ef709f9344c35771b109a4ca1bee1e52b65a5bd991c.json",
        "/engine-vectors/aa1680f3aadb1183d4cc79cb4820e0b4c7b6199356d3491f4e5d7a3452f9f1b1.json",
    )

    private fun read(path: String): String =
        javaClass.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() } ?: error("missing $path")

    @Test
    fun measure() {
        val out = StringBuilder()
        val kinds = listOf("clean", "mutated", "planted", "probe")
        for (path in files()) {
            val root = JSONObject(read(path))
            val calibration = JSONObject(root.getString("calibration"))
            val cases = root.getJSONArray("cases")
            val stats = HashMap<String, HashMap<String, IntArray>>()   // kind -> window -> [windows, flags]
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val kind = case.optString("kind", "?")
                if (kind !in kinds) continue
                val ctxName = case.getString("context")
                val wordBlock = calibration.getJSONObject("contexts").getJSONObject(ctxName).optJSONObject("word") ?: continue
                val floor = wordBlock.optDouble("floor", 0.0)
                val tau = wordBlock.getJSONObject("presets").getJSONObject("strict").getDouble("tau")
                val limit = maxOf(tau, floor)
                // Per word: the largest fused value of the sites inside it.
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
                if (best.isEmpty()) continue
                val words = best.keys.max() + 1
                val kindStats = stats.getOrPut(kind) { HashMap() }
                fun add(window: String, score: Double) {
                    val a = kindStats.getOrPut(window) { IntArray(2) }
                    a[0]++
                    if (score >= limit) a[1]++
                }
                for (w in 0 until words) {
                    val score = best[w] ?: continue
                    add("one word", score)
                }
                var w = 0
                while (w + 1 < words) {
                    val a = best[w] ?: Double.NEGATIVE_INFINITY
                    val b = best[w + 1] ?: Double.NEGATIVE_INFINITY
                    add("two words", maxOf(a, b))
                    w += 2
                }
                // The whole ayah: any site flagged at strict.
                val mustFlag = case.optJSONObject("must_flag")
                val ayahFlagged = mustFlag?.optJSONArray("strict")?.length()?.let { it > 0 }
                    ?: run {
                        var any = false
                        for (s in 0 until sites.length()) {
                            val site = sites.getJSONObject(s)
                            val classes = site.getJSONObject("classes")
                            for (cls in classes.keys()) {
                                val flagged = classes.getJSONObject(cls).optJSONObject("flagged")?.optBoolean("strict") ?: false
                                if (flagged) any = true
                            }
                        }
                        any
                    }
                val a = kindStats.getOrPut("whole ayah") { IntArray(2) }
                a[0]++
                if (ayahFlagged) a[1]++
            }
            out.append("file ${path.substringAfterLast('/')}\n")
            for (kind in kinds) {
                val s = stats[kind] ?: continue
                for (window in listOf("one word", "two words", "whole ayah")) {
                    val a = s[window] ?: continue
                    val pct = if (a[0] == 0) "0" else String.format(java.util.Locale.US, "%.2f", 100.0 * a[1] / a[0])
                    out.append("  $kind / $window: ${a[1]} flagged of ${a[0]} ($pct %)\n")
                }
            }
        }
        java.io.File("/tmp/window-measurement.txt").writeText(out.toString())
        println(out)
    }
}

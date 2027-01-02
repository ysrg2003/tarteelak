package com.example.quranoffline.data.quranlab

import kotlin.math.abs
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fusion arithmetic, against every value the vendor's vectors record.
 *
 * Step 7: `fused = a*llr_A + (1-a)*llr_B`, a non-number becomes the clip's floor, and the clip is applied after
 * fusing. The vectors give `llr_log_probs`, `llr_inter1` and `fused` for every alternative of every site, so the
 * arithmetic can be checked without a take or a device.
 *
 * One class of entries cannot agree and is counted, not hidden: the record pins a head at -30.0 for display while the
 * fusion used the unclipped value, so for those the recorded inputs cannot reproduce the recorded output. Every one of
 * them is checked to be exactly that case — a clipped head whose implied unclipped value is below -30.
 */
class FusionVectorsTest {

    private fun files(): List<String> = listOf(
        "/engine-vectors/747b7b4cff040efbd46b2ef709f9344c35771b109a4ca1bee1e52b65a5bd991c.json",
        "/engine-vectors/aa1680f3aadb1183d4cc79cb4820e0b4c7b6199356d3491f4e5d7a3452f9f1b1.json",
    )

    private fun read(path: String): String =
        javaClass.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() } ?: error("missing $path")

    @Test
    fun everyRecordedFusedValueReproduces() {
        var checked = 0
        var clipped = 0
        val failures = ArrayList<String>()
        for (path in files()) {
            val root = JSONObject(read(path))
            val tolerance = root.getJSONObject("tolerance").getDouble("llr")
            val calibration = JSONObject(root.getString("calibration"))
            val cases = root.getJSONArray("cases")
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val ctx = case.getString("context")
                val fusion = calibration.getJSONObject("contexts").getJSONObject(ctx).getJSONObject("fusion")
                val weights = fusion.getJSONObject("a")
                val clipArray = fusion.getJSONArray("clip")
                val clip = clipArray.getDouble(0)..clipArray.getDouble(1)
                val sites = case.getJSONArray("sites")
                for (s in 0 until sites.length()) {
                    val classes = sites.getJSONObject(s).getJSONObject("classes")
                    for (cls in classes.keys()) {
                        val v = classes.getJSONObject(cls)
                        val llrA = v.getDouble("llr_log_probs")
                        val llrB = v.getDouble("llr_inter1")
                        val recorded = v.getDouble("fused")
                        val alpha = if (weights.has(cls)) weights.getDouble(cls) else weights.getDouble("default")
                        // The record clips a head for display; the vendor's rule clips only after fusing. Where the
                        // record did that, its own inputs cannot produce its own output, and the value it implies
                        // must be below the floor.
                        if (llrA <= clip.start + 1e-6 || llrB <= clip.start + 1e-6) {
                            val implied = (recorded - (1 - alpha) * llrB) / alpha
                            assertTrue(
                                "${case.getString("id")} site $s $cls: clipped but implied $implied is not below the floor",
                                implied < clip.start || llrA <= clip.start + 1e-6 && abs(recorded - FeedbackEngine.fuse(alpha, clip, llrA, llrB)) <= tolerance,
                            )
                            clipped++
                            continue
                        }
                        val mine = FeedbackEngine.fuse(alpha, clip, llrA, llrB)
                        checked++
                        if (abs(mine - recorded) > tolerance) {
                            failures += "${case.getString("id")} site $s $cls: $mine vs $recorded"
                        }
                    }
                }
            }
        }
        assertEquals("fused values disagree:\n" + failures.take(10).joinToString("\n"), 0, failures.size)
        assertTrue("checked $checked, clipped $clipped", checked > 9000)
        assertTrue("clipped entries: $clipped", clipped in 1..200)
    }

    /**
     * The flag decision, against the record's own outcome for every preset.
     *
     * Step 9: a class is flagged at a site when its status lets it show and its fused value is **strictly** greater
     * than that context's threshold; the site's class is the flagged class with the largest value. This runs that rule
     * on the recorded fused values and compares the result with what the record says the vendor's own implementation
     * flagged, preset by preset — so it checks our rule, not the vendor's numbers.
     */
    @Test
    fun everyRecordedFlagOutcomeReproduces() {
        var sites = 0
        var flaggedSites = 0
        val byKind = HashMap<String, IntArray>()
        val failures = ArrayList<String>()
        for (path in files()) {
            val root = JSONObject(read(path))
            val calibration = JSONObject(root.getString("calibration"))
            val cases = root.getJSONArray("cases")
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val kind = case.optString("kind", "?")
                val ctxName = case.getString("context")
                val ctx = calibration.getJSONObject("contexts").getJSONObject(ctxName)
                // Cases that opt in to an experimental check say so; the record only flags what the case opted into.
                val optIn = case.optJSONArray("opt_in")?.let { a ->
                    (0 until a.length()).map { a.getString(it) }.toSet()
                } ?: emptySet()
                val siteCal = ctx.getJSONObject("sites")
                // Probe cases move one calibration value to test the boundary; the change is a flat map of dotted
                // paths, and ignoring it made 97 disagreements that were the test's, not the rule's.
                val changes = case.optJSONObject("calibration_changes") ?: JSONObject()
                fun override(path: String): Double? =
                    if (changes.has(path)) changes.getDouble(path) else null
                val presets = calibration.getJSONObject("presets").keys().asSequence().toList()
                val sitesJson = case.getJSONArray("sites")
                for (s in 0 until sitesJson.length()) {
                    val site = sitesJson.getJSONObject(s)
                    val classes = site.getJSONObject("classes")
                    val recorded = site.getJSONObject("flagged")
                    sites++
                    val counter = byKind.getOrPut(kind) { IntArray(2) }
                    counter[0]++
                    var any = false
                    for (preset in presets) {
                        val hits = ArrayList<Pair<String, Double>>()
                        for (cls in classes.keys()) {
                            val cal = siteCal.optJSONObject(cls) ?: continue
                            val status = if (changes.has("contexts.$ctxName.sites.$cls.status"))
                                changes.getString("contexts.$ctxName.sites.$cls.status")
                            else cal.optString("status", "off")
                            val shown = status == "validated" || (status != "off" && cls in optIn)
                            if (!shown) continue
                            val threshold = override("contexts.$ctxName.sites.$cls.thresholds.$preset")
                                ?: cal.getJSONObject("thresholds").optDouble(preset, Double.NaN)
                            if (threshold.isNaN()) continue
                            val fused = classes.getJSONObject(cls).getDouble("fused")
                            if (fused > threshold) hits += cls to fused
                        }
                        val mine = hits.map { it.first }.toSet()
                        val theirs = recorded.getJSONObject(preset).getJSONArray("classes").let { a ->
                            (0 until a.length()).map { a.getString(it) }.toSet()
                        }
                        if (mine != theirs) {
                            failures += "${case.getString("id")} site $s $preset: mine $mine theirs $theirs"
                        }
                        val mySite = hits.maxByOrNull { it.second }?.first
                        val theirSite = recorded.getJSONObject(preset).optString("site_class", "")
                            .let { if (it == "null") "" else it }
                        if ((mySite ?: "") != theirSite) {
                            failures += "${case.getString("id")} site $s $preset: site class ${mySite ?: ""} vs $theirSite"
                        }
                        if (preset == "strict" && hits.isNotEmpty()) any = true
                    }
                    if (any) { flaggedSites++; byKind[kind]!![1]++ }
                }
            }
        }
        assertEquals("flag outcomes disagree:\n" + failures.take(10).joinToString("\n"), 0, failures.size)
        assertTrue("sites walked: $sites, flagged at strict: $flaggedSites", sites >= 2000)
        println("FLAGS " + byKind.entries.joinToString(" ") { (k, v) -> "$k=${v[1]}/${v[0]}" })
    }
}

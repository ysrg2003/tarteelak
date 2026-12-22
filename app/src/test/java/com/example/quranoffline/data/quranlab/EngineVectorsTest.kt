package com.example.quranoffline.data.quranlab

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Quran Lab's published numbers for this engine. Runs when QURANLAB_VECTORS points at the downloaded files. */
class EngineVectorsTest {
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.ints() = IntArray(length()) { getInt(it) }

    private fun head(o: JSONObject): Head {
        val bytes = ByteBuffer.wrap(Base64.getDecoder().decode(o.getString("float32le_base64"))).order(ByteOrder.LITTLE_ENDIAN)
        val frames = o.getInt("frames")
        val classes = o.getInt("classes")
        return Head(frames, classes, FloatArray(frames * classes) { bytes.float })
    }

    /** `calibration_changes`: a key path (dotted, or nested objects) with its new value. */
    private fun change(root: JSONObject, changes: Any?) {
        fun set(path: List<String>, value: Any) {
            var o = root
            for (k in path.dropLast(1)) o = o.getJSONObject(k)
            o.put(path.last(), value)
        }
        when (changes) {
            is JSONObject -> changes.keys().asSequence().map { "$it" }.toList().forEach { set(it.split('.'), changes.get(it)) }
            is JSONArray -> changes.objects().forEach { c ->
                val path = c.get("path")
                set(if (path is JSONArray) (0 until path.length()).map { path.getString(it) } else path.toString().split('.'), c.get("value"))
            }
        }
    }

    @Test fun matchesThePublishedVectors() {
        val dir = System.getenv("QURANLAB_VECTORS")
        assumeTrue("QURANLAB_VECTORS is not set", dir != null)
        val files = File(dir!!).listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        assertTrue("no vector files", files.isNotEmpty())
        val problems = ArrayList<String>()
        var checked = 0
        for (file in files) {
            val doc = JSONObject(file.readText())
            val calibration = doc.getString("calibration")
            val byId = doc.getJSONArray("cases").objects().associateBy { it.optString("id") }
            for (case in byId.values) {
                val from = case.opt("heads_from") as? String
                val heads = case.optJSONObject("heads") ?: from?.let { byId[it]?.optJSONObject("heads") } ?: continue
                val id = "${file.name} ${case.optString("id")}"
                val input = case.getJSONObject("input")
                val madd = input.getJSONArray("lengthening").objects().associate { m ->
                    m.getInt("unit") to Madd(MaddClass.valueOf(m.getString("class").uppercase()), m.getJSONArray("scoring").ints().toSet())
                }
                val ayah = AyahUnits(input.getJSONArray("units").ints(), input.getJSONArray("words").ints(), madd)
                val root = JSONObject(calibration)
                change(root, case.opt("calibration_changes"))
                val optIn = case.optJSONArray("opt_in")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty()
                val context = case.getString("context")
                fun cal(set: String) = CalibrationJson.parse(root, context, set, optIn)!!
                val final = head(heads.getJSONObject("log_probs"))
                val inter = head(heads.getJSONObject("inter1_log_probs"))
                val sites = FeedbackEngine.evaluate(ayah, final, inter, cal("strict"))
                if (problems.isEmpty()) {
                    val a = Ctc(final, ayah.units)
                    val probe = a.replaced(0, 1, IntArray(0))
                    val direct = Ctc(final, ayah.units.copyOfRange(1, ayah.units.size)).logLikelihood
                    fun stat(h: Head) = "f=${h.frames} c=${h.classes} min=${h.values.minOrNull()} max=${h.values.maxOrNull()} nan=${h.values.count { it.isNaN() }} row0=${(0 until h.classes).sumOf { kotlin.math.exp(h.at(0, it)) }}"
                    problems += "DIAG $id units=${ayah.units.size} ${ayah.units.toList()} final[${stat(final)}] inter[${stat(inter)}] LL=${a.logLikelihood} del0=$probe direct=$direct LLb=${Ctc(FeedbackEngine.foldBar(inter), ayah.units).logLikelihood} clip=${cal("strict").clip} alpha=${cal("strict").alpha(SiteClass.CONS_DEL)}"
                }
                val expected = case.getJSONArray("sites").objects()
                if (expected.size != sites.size) problems += "$id: ${sites.size} sites, expected ${expected.size}"
                for ((mine, want) in sites.zip(expected)) {
                    checked++
                    val classes = want.getJSONObject("classes")
                    for (key in classes.keys().asSequence().map { "$it" }.toList()) {
                        val w = classes.getJSONObject(key)
                        val m = mine.classes.entries.firstOrNull { it.key.key == key }?.value
                        if (m == null) { problems += "$id site ${mine.unit}: no $key"; continue }
                        if (abs(m.fused - w.getDouble("fused")) > 0.001) problems += "$id site ${mine.unit} $key fused ${m.fused} want ${w.getDouble("fused")}"
                        else if (!m.replacement.contentEquals(w.getJSONArray("alternative").ints())) problems += "$id site ${mine.unit} $key alternative ${m.replacement.toList()} want ${w.getJSONArray("alternative")}"
                    }
                    val flagged = want.getJSONObject("flagged")
                    for (set in flagged.keys().asSequence().map { "$it" }.toList()) {
                        val c = cal(set)
                        val w = flagged.getJSONObject(set)
                        val names = w.getJSONArray("classes").let { a -> (0 until a.length()).map { a.getString(it) } }
                        val got = FeedbackEngine.flagged(mine, c).map { it.key }
                        val top = FeedbackEngine.siteClass(mine, c)?.key
                        val wantTop = if (w.isNull("site_class")) null else w.getString("site_class")
                        if (got != names || top != wantTop) problems += "$id site ${mine.unit} $set flags $got/$top want $names/$wantTop"
                    }
                }
                val spans = FeedbackEngine.spans(ayah, head(heads.getJSONObject("timing_log_probs")))
                val wantSpans = case.getJSONArray("spans")
                if (spans == null) { problems += "$id: no spans"; continue }
                for (i in 0 until wantSpans.length()) {
                    val w = wantSpans.getJSONArray(i)
                    val s = spans[w.getInt(0)]
                    if (s.first != w.getInt(1) || s.last + 1 != w.getInt(2)) problems += "$id span ${w.getInt(0)}: ${s.first}..${s.last + 1} want $w"
                }
                val items = case.getJSONObject("madd").getJSONArray("items").objects()
                for (set in listOf("strict", "balanced")) {
                    val readings = FeedbackEngine.maddReadings(ayah, spans, cal(set)).associateBy { it.unit }
                    for (w in items) {
                        if (w.isNull("ratio")) continue
                        val r = readings[w.getInt("i")]
                        if (r == null) { problems += "$id madd ${w.getInt("i")}: no reading"; continue }
                        if (abs(r.ratio - w.getDouble("ratio")) > 0.001 || r.count != w.getJSONObject("count").getInt(set) ||
                            r.flagged != w.getJSONObject("flagged").getBoolean(set)
                        ) problems += "$id madd ${r.unit} $set ${r.ratio}/${r.count}/${r.flagged} want ${w.getDouble("ratio")}/${w.getJSONObject("count").get(set)}/${w.getJSONObject("flagged").get(set)}"
                    }
                }
            }
        }
        println("engine vectors: $checked sites checked, ${problems.size} problems")
        File("build").mkdirs()
        File("build/engine-vectors.txt").writeText("files=${files.size} sites=$checked problems=${problems.size}\n")
        assertTrue("${problems.size} problems, $checked sites:\n" + problems.take(12).joinToString("\n"), problems.isEmpty() && checked > 0)
    }
}

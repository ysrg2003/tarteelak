package com.example.quranoffline

import com.example.quranoffline.data.feedback.TajweedFeedbackEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gate for the feedback engine: Quran Lab's published engine vectors
 * (https://sdk.quranlab.ai/engine-vectors/index.json, calibration 747b7b4c..., file sha256
 * b4a4f6b9...). Every case with heads must match within tolerance: LLRs 0.001 nats,
 * probabilities 0.0001, ratios 0.001, spans exactly, flags exactly at every set.
 * A failure is a fault in the engine, never in the vectors.
 */
class TajweedFeedbackEngineVectorsTest {

    private fun Map<*, *>.obj(key: String): Map<*, *> = this[key] as Map<*, *>
    private fun Map<*, *>.arr(key: String): List<*> = this[key] as List<*>
    private fun Map<*, *>.num(key: String): Double = (this[key] as Number).toDouble()
    private fun Map<*, *>.intList(key: String): List<Int> =
        (this[key] as List<*>).map { (it as Number).toInt() }

    private fun decodeHeads(caseHeads: Map<*, *>): Map<String, TajweedFeedbackEngine.HeadData> =
        caseHeads.entries.associate { (name, raw) ->
            val head = raw as Map<*, *>
            val bytes = Base64.getDecoder().decode(head["float32le_base64"] as String)
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val values = FloatArray(buffer.remaining())
            buffer.get(values)
            name as String to TajweedFeedbackEngine.HeadData(
                (head["frames"] as Number).toInt(),
                (head["classes"] as Number).toInt(),
                values,
            )
        }

    @Test
    fun engineMatchesPublishedVectors() {
        val text = javaClass.getResourceAsStream("/engine-vectors-747b7b4c.json")!!
            .readBytes().toString(Charsets.UTF_8)
        val doc = TajweedFeedbackEngine.Json.parse(text) as Map<*, *>
        val calibration = doc["calibration"] as String
        val cases = doc.arr("cases").map { it as Map<*, *> }
        val byId = cases.associateBy { it["id"] as String }
        var checked = 0

        for (case in cases) {
            val headsRaw = (case["heads"] as? Map<*, *>)
                ?: (case["heads_from"] as? String)?.let { byId[it]?.get("heads") as? Map<*, *> }
                ?: continue
            // calibration_changes: dotted paths into a copy of the calibration
            var calText = calibration
            val changes = case.obj("calibration_changes")
            if (changes.isNotEmpty()) {
                val cal = TajweedFeedbackEngine.Json.parse(calibration) as MutableMap<String, Any?>
                for ((path, value) in changes) {
                    val parts = (path as String).split(".")
                    var node: MutableMap<String, Any?> = cal
                    for (part in parts.dropLast(1)) {
                        @Suppress("UNCHECKED_CAST")
                        node = node[part] as MutableMap<String, Any?>
                    }
                    node[parts.last()] = value
                }
                calText = toJson(cal)
            }
            val input = case.obj("input")
            val result = TajweedFeedbackEngine.run(
                heads = decodeHeads(headsRaw),
                calibrationJson = calText,
                context = case["context"] as String,
                units = input.intList("units"),
                words = input.intList("words"),
                lengthening = input.arr("lengthening").map { raw ->
                    val e = raw as Map<*, *>
                    TajweedFeedbackEngine.LengtheningEntry(
                        (e["unit"] as Number).toInt(),
                        e["class"] as String,
                        e.intList("scoring"),
                    )
                },
                geminate = input.intList("geminate"),
                optIn = case.arr("opt_in").map { it as String }.toSet(),
            )
            checked++
            val id = case["id"] as String
            assertEquals("$id path", case.intList("path"), result.path)
            assertEquals("$id path_word", case.intList("path_word"), result.pathWord)

            val expectedSites = case.arr("sites").map { it as Map<*, *> }
            assertEquals("$id sites", expectedSites.size, result.sites.size)
            for ((expected, site) in expectedSites.zip(result.sites)) {
                assertEquals("$id site i", (expected["i"] as Number).toInt(), site.i)
                assertEquals("$id site window", expected.intList("window"), site.window)
                assertEquals("$id site word", (expected["word"] as Number).toInt(), site.word)
                for ((cls, raw) in expected.obj("classes")) {
                    val exp = raw as Map<*, *>
                    val got = site.classes[cls as String]
                    assertTrue("$id site ${site.i} missing $cls", got != null)
                    assertEquals("$id site ${site.i} $cls alternative", exp.intList("alternative"), got!!.alternative)
                    assertClose("$id site ${site.i} $cls llr_log_probs", exp.num("llr_log_probs"), got.llrLogProbs.coerceIn(-30.0, 30.0), 0.001)
                    assertClose("$id site ${site.i} $cls llr_inter1", exp.num("llr_inter1"), got.llrInter1.coerceIn(-30.0, 30.0), 0.001)
                    assertClose("$id site ${site.i} $cls fused", exp.num("fused"), got.fused, 0.001)
                }
                for ((preset, raw) in expected.obj("flagged")) {
                    val exp = raw as Map<*, *>
                    val got = site.flagged[preset as String]!!
                    assertEquals(
                        "$id site ${site.i} flagged $preset",
                        exp.arr("classes").map { it as String }.sorted(),
                        got.first.sorted(),
                    )
                    assertEquals("$id site ${site.i} site_class $preset", exp["site_class"], got.second)
                }
            }

            val expectedSpans = case.arr("spans").map { raw ->
                val s = raw as List<*>
                (s[0] as Number).toInt() to listOf((s[1] as Number).toInt(), (s[2] as Number).toInt())
            }.toMap()
            for ((i, span) in result.spans.withIndex()) {
                assertEquals("$id span $i", expectedSpans[i], span?.toList())
            }

            val expectedMadd = case.obj("madd")
            assertEquals(
                "$id median",
                (expectedMadd["short_vowel_median_frames"] as? Number)?.toDouble(),
                result.shortVowelMedianFrames,
            )
            val expectedMaddItems = expectedMadd.arr("items").map { it as Map<*, *> }
            assertEquals("$id madd items", expectedMaddItems.size, result.madd.size)
            for ((exp, item) in expectedMaddItems.zip(result.madd)) {
                assertEquals("$id madd i", (exp["i"] as Number).toInt(), item.i)
                assertEquals("$id madd class", exp["class"], item.entryClass)
                assertEquals("$id madd scoring", exp.intList("scoring"), item.scoring)
                assertEquals("$id madd aared", exp["aared_at_stop"], item.aaredAtStop)
                val expRatio = (exp["ratio"] as? Number)?.toDouble()
                assertEquals("$id madd ratio null", expRatio == null, item.ratio == null)
                if (expRatio != null) assertClose("$id madd ratio", expRatio, item.ratio!!, 0.001)
                for (preset in listOf("strict", "balanced")) {
                    assertEquals(
                        "$id madd count $preset",
                        (exp.obj("count")[preset] as? Number)?.toInt(),
                        item.count[preset],
                    )
                    assertEquals("$id madd flagged $preset", exp.obj("flagged")[preset], item.flagged[preset])
                }
            }

            for ((name, items, key) in listOf(
                Triple("qalqalah", result.qalqalah, "p_burst"),
                Triple("gemination", result.gemination, "p_held"),
            )) {
                val expectedItems = case.arr(name).map { it as Map<*, *> }
                assertEquals("$id $name items", expectedItems.size, items.size)
                for ((exp, item) in expectedItems.zip(items)) {
                    assertEquals("$id $name i", (exp["i"] as Number).toInt(), item.i)
                    val expP = (exp[key] as? Number)?.toDouble()
                    assertEquals("$id $name p null", expP == null, item.probability == null)
                    if (expP != null) assertClose("$id $name p", expP, item.probability!!, 0.0001)
                    for (preset in listOf("strict", "balanced")) {
                        assertEquals("$id $name flagged $preset", exp.obj("flagged")[preset], item.flagged[preset])
                    }
                }
            }

            val expectedWords = case.arr("words").map { it as Map<*, *> }
            assertEquals("$id words", expectedWords.size, result.words.size)
            for ((exp, word) in expectedWords.zip(result.words)) {
                assertClose("$id word ${word.word} fused", exp.num("fused"), word.fused, 0.001)
                assertEquals("$id word ${word.word} class", exp["class"], word.editClass)
                for (preset in listOf("strict", "general", "beginner")) {
                    assertEquals("$id word flagged $preset", exp.obj("flagged")[preset], word.flagged[preset])
                }
            }

            for ((preset, raw) in case.obj("must_flag")) {
                val expected = (raw as List<*>).map { pair ->
                    val p = pair as List<*>
                    (p[0] as Number).toInt() to p[1] as String
                }.sortedBy { it.first }
                val got = result.sites
                    .mapNotNull { site -> site.flagged[preset as String]?.second?.let { site.i to it } }
                    .sortedBy { it.first }
                assertEquals("$id must_flag $preset", expected, got)
            }
        }
        assertTrue("expected cases with heads, checked $checked", checked >= 29)
    }

    private fun assertClose(label: String, expected: Double, got: Double, tolerance: Double) {
        assertTrue("$label: $got vs $expected", abs(got - expected) <= tolerance)
    }

    private fun toJson(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
        is Number, is Boolean -> value.toString()
        is List<*> -> value.joinToString(",", "[", "]") { toJson(it) }
        is Map<*, *> -> value.entries.joinToString(",", "{", "}") { (k, v) -> toJson(k.toString()) + ":" + toJson(v) }
        else -> error("cannot serialise $value")
    }
}

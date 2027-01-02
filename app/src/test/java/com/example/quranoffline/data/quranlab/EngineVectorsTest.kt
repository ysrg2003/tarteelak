package com.example.quranoffline.data.quranlab

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The engine's alternative set, against the vendor's own published vectors.
 *
 * `sdk.quranlab.ai/docs/engine` step 5 defines the alternatives and the vectors record, for every site of every case,
 * the alternative each class kept. This walks all of them and asserts two things per site: the engine produces exactly
 * the classes the record has, and the alternative the record names for each class is one the engine enumerates.
 *
 * It is the check that was missing. The engine used to substitute only inside a handful of articulation groups, which
 * left ten consonants with no substitution at all, and the vectors record alternatives for them; nothing noticed
 * because nothing ran them.
 */
class EngineVectorsTest {

    private fun files(): List<String> = listOf(
        "/engine-vectors/747b7b4cff040efbd46b2ef709f9344c35771b109a4ca1bee1e52b65a5bd991c.json",
        "/engine-vectors/aa1680f3aadb1183d4cc79cb4820e0b4c7b6199356d3491f4e5d7a3452f9f1b1.json",
    )

    private fun read(path: String): String =
        javaClass.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() }
            ?: error("missing $path")

    /** The site's window with one alternative applied: the units [s, e) replaced by w, an insertion appended at the end. */
    private fun windowWith(u: IntArray, site: Int, alt: FeedbackEngine.Alt): List<Int> {
        val end = site + (if (site + 1 < u.size && u[site + 1] in 31..36) 2 else 1)
        val out = ArrayList<Int>()
        for (k in site until end) {
            if (k == alt.s) out += alt.w.toList()
            else if (k > alt.s && k < alt.e) Unit
            else out += u[k]
        }
        if (alt.s >= end) out += alt.w.toList()
        return out
    }

    @Test
    fun everySiteEnumeratesWhatTheVendorRecords() {
        var sites = 0
        var alternativesChecked = 0
        val failures = ArrayList<String>()
        for (path in files()) {
            val root = JSONObject(read(path))
            val cases = root.getJSONArray("cases")
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val input = case.getJSONObject("input")
                val ref = input.getJSONArray("units").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val words = input.getJSONArray("words").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val appWords = (words.maxOrNull() ?: 0) + 1
                val ayah = AyahUnits.from(ref, appWords)
                val recorded = case.getJSONArray("sites")
                for (s in 0 until recorded.length()) {
                    val site = recorded.getJSONObject(s)
                    val index = site.getInt("i")
                    if (index !in ayah.units.indices) {
                        failures += "${case.getString("id")} site $index outside the path"
                        continue
                    }
                    sites++
                    val mine = FeedbackEngine.alternatives(ayah.units, index)
                    // The engine stores a replacement (start, end, units); the record stores the whole window with
                    // that replacement applied, which is what a reader sees as the alternative.
                    val minePairs = mine.map { it.cls.key to windowWith(ayah.units, index, it) }.toSet()
                    val myClasses = mine.map { it.cls.key }.toSet()
                    val theirs = site.getJSONObject("classes")
                    val theirClasses = theirs.keys().asSequence().toSet()
                    if (myClasses != theirClasses) {
                        failures += "${case.getString("id")} site $index: classes ${theirClasses - myClasses} missing, " +
                            "${myClasses - theirClasses} extra"
                        continue
                    }
                    for (cls in theirClasses) {
                        val alt = theirs.getJSONObject(cls).getJSONArray("alternative")
                            .let { a -> (0 until a.length()).map { a.getInt(it) } }
                        alternativesChecked++
                        if ((cls to alt) !in minePairs) {
                            failures += "${case.getString("id")} site $index: $cls $alt not enumerated"
                        }
                    }
                }
            }
        }
        assertTrue("no sites were walked", sites > 0)
        assertEquals("sites disagree with the vendor's vectors:\n" + failures.take(12).joinToString("\n"), 0, failures.size)
        assertTrue("sites walked: $sites, alternatives checked: $alternativesChecked", sites >= 2061)
    }
}

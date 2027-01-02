package com.example.quranoffline.data.quranlab

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import org.json.JSONObject
import org.junit.Test

/**
 * The measurement behind judging after every word: what does the calibrated check say when its reference is the ayah
 * from the start to the current word?
 *
 * It runs the real engine on the vendor's published heads. For each case it walks the words and, at each word, runs
 * `FeedbackEngine.sounds` with the reference cut at that word's end — the cumulative window — and counts the flags.
 * It does the same for the one-word window and for the whole ayah, so the three can be compared on the same data.
 *
 * The limit, stated where it belongs: the heads are a whole take's. At runtime a cumulative window also has shorter
 * audio, because heads only exist after `session.finish()`. So these numbers measure the reference being short, not the
 * audio being short. The second is the runtime case and it cannot be measured from the vectors.
 *
 * Written to /tmp/cumulative-window.txt.
 */
class CumulativeWindowMeasurement {

    private fun files(): List<String> = listOf(
        "/engine-vectors/747b7b4cff040efbd46b2ef709f9344c35771b109a4ca1bee1e52b65a5bd991c.json",
        "/engine-vectors/aa1680f3aadb1183d4cc79cb4820e0b4c7b6199356d3491f4e5d7a3452f9f1b1.json",
    )

    private fun read(path: String): String =
        javaClass.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() } ?: error("missing $path")

    private fun head(json: JSONObject, name: String): Head? {
        val h = json.optJSONObject("heads")?.optJSONObject(name) ?: return null
        val frames = h.getInt("frames")
        val classes = h.getInt("classes")
        val bytes = Base64.getDecoder().decode(h.getString("float32le_base64"))
        val values = FloatArray(frames * classes)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(values)
        return Head(frames, classes, values)
    }

    private fun calibration(root: JSONObject, context: String): Calibration =
        CalibrationJson.parse(root.getString("calibration"), context) ?: error("no calibration for $context")

    /** The reference cut at the end of [word]: the units of words 0..word, renumbered. */
    private fun prefix(units: AyahUnits, word: Int): AyahUnits {
        val keep = units.wordOf.indices.filter { units.wordOf[it] <= word }
        if (keep.isEmpty()) return AyahUnits(IntArray(0), IntArray(0))
        return AyahUnits(keep.map { units.units[it] }.toIntArray(), keep.map { units.wordOf[it] }.toIntArray())
    }

    private fun word(units: AyahUnits, w: Int): AyahUnits {
        val keep = units.wordOf.indices.filter { units.wordOf[it] == w }
        if (keep.isEmpty()) return AyahUnits(IntArray(0), IntArray(0))
        return AyahUnits(keep.map { units.units[it] }.toIntArray(), keep.map { units.wordOf[it] - w }.toIntArray())
    }

    @Test
    fun measure() {
        val out = StringBuilder()
        var cumulativeWindows = 0
        var cumulativeFlagged = 0
        var wordWindows = 0
        var wordFlagged = 0
        var ayahWindows = 0
        var ayahFlagged = 0
        var elapsedNs = 0L
        var cleanCases = 0
        var errorWords = 0
        var caughtCumulative = 0
        var caughtWhole = 0
        var falseBefore = 0
        for (path in files()) {
            val root = JSONObject(read(path))
            val cases = root.getJSONArray("cases")
            // Heads may be borrowed: a mutated case often reads the heads of the clean case it was made from.
            val headsById = HashMap<String, JSONObject>()
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                case.optJSONObject("heads")?.let { headsById[case.getString("id")] = it }
            }
            fun headsOf(case: JSONObject): JSONObject? =
                case.optJSONObject("heads") ?: case.optString("heads_from").takeIf { it.isNotEmpty() }?.let { headsById[it] }
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                if (case.optString("kind") != "clean") continue
                val final = head(case, "log_probs") ?: continue
                val inter = head(case, "inter1_log_probs") ?: continue
                val cal = calibration(root, case.getString("context"))
                val input = case.getJSONObject("input")
                val ref = input.getJSONArray("units").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val words = input.getJSONArray("words").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val units = AyahUnits.from(ref, (words.maxOrNull() ?: 0) + 1)
                cleanCases++
                val n = units.wordCount
                for (w in 0 until n) {
                    val t0 = System.nanoTime()
                    val cum = FeedbackEngine.sounds(prefix(units, w), final, inter, cal, experimental = false)
                    elapsedNs += System.nanoTime() - t0
                    cumulativeWindows++
                    if (cum.isNotEmpty()) cumulativeFlagged++
                    val one = FeedbackEngine.sounds(word(units, w), final, inter, cal, experimental = false)
                    wordWindows++
                    if (one.isNotEmpty()) wordFlagged++
                }
                val whole = FeedbackEngine.sounds(units, final, inter, cal, experimental = false)
                ayahWindows++
                if (whole.isNotEmpty()) ayahFlagged++
            }
            // The cases with a mistake in them: is the error word caught by the cumulative window, and is the window
            // before it quiet?
            for (c in 0 until cases.length()) {
                val case = cases.getJSONObject(c)
                val kind = case.optString("kind")
                if (kind != "mutated" && kind != "planted") continue
                val heads = headsOf(case) ?: continue
                val final = head(JSONObject().put("heads", heads), "log_probs") ?: continue
                val inter = head(JSONObject().put("heads", heads), "inter1_log_probs") ?: continue
                val cal = calibration(root, case.getString("context"))
                val input = case.getJSONObject("input")
                val ref = input.getJSONArray("units").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val words = input.getJSONArray("words").let { a -> IntArray(a.length()) { a.getInt(it) } }
                val units = AyahUnits.from(ref, (words.maxOrNull() ?: 0) + 1)
                val mutationUnit = case.optJSONObject("mutation")?.optInt("unit", -1) ?: -1
                if (mutationUnit !in 0 until units.units.size) continue
                val errorWord = units.wordOf[mutationUnit]
                errorWords++
                if (FeedbackEngine.sounds(prefix(units, errorWord), final, inter, cal, false).isNotEmpty()) caughtCumulative++
                if (FeedbackEngine.sounds(units, final, inter, cal, false).isNotEmpty()) caughtWhole++
                if (errorWord > 0 && FeedbackEngine.sounds(prefix(units, errorWord - 1), final, inter, cal, false).isNotEmpty()) falseBefore++
            }
        }
        val perCheck = if (cumulativeWindows == 0) 0 else elapsedNs / cumulativeWindows / 1_000_000
        out.append("clean cases with heads: $cleanCases\n")
        out.append("cumulative window (start to this word): $cumulativeFlagged flagged of $cumulativeWindows windows\n")
        out.append("one-word window: $wordFlagged flagged of $wordWindows windows\n")
        out.append("whole ayah: $ayahFlagged flagged of $ayahWindows windows\n")
        out.append("average cumulative check: $perCheck ms per window (whole-take heads)\n")
        out.append("mistake cases with heads: $errorWords\n")
        out.append("error word caught by the cumulative window: $caughtCumulative of $errorWords\n")
        out.append("error word caught by the whole ayah: $caughtWhole of $errorWords\n")
        out.append("the window just before the error also flagged: $falseBefore of $errorWords\n")
        java.io.File("/tmp/cumulative-window.txt").writeText(out.toString())
        println(out)
    }
}

package com.example.quranoffline.data.feedback

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * The documented Quran Lab feedback engine (https://sdk.quranlab.ai/docs/engine), built step by
 * step as that page specifies and proven by its published vectors in the unit tests.
 *
 * The SDK hears and reports what it heard; this engine is the app's own feedback on that output.
 * It reads the whole take's heads after the take ends and compares, at each site, the expected
 * units against every single-edit alternative with the calibrated computation the thresholds were
 * fitted for. Thresholds, fusion weights and cuts come only from the loaded model's calibration;
 * nothing is copied into code. Without a calibration the app shows what was heard and judges
 * nothing (the caller enforces that).
 */
object TajweedFeedbackEngine {

    /** One head of a finished take: [frames] rows of [classes] numbers, row by row. */
    class HeadData(val frames: Int, val classes: Int, val values: FloatArray) {
        fun at(frame: Int, cls: Int): Double = values[frame * classes + cls].toDouble()
    }

    data class LengtheningEntry(val unit: Int, val entryClass: String, val scoring: List<Int>)

    data class ClassValue(
        val alternative: List<Int>,
        val fused: Double,
        val llrLogProbs: Double,
        val llrInter1: Double,
    )

    data class SiteResult(
        val i: Int,
        val window: List<Int>,
        val word: Int,
        val classes: Map<String, ClassValue>,
        /** preset -> (flagged classes, site class) */
        val flagged: Map<String, Pair<List<String>, String?>>,
    )

    data class MaddItem(
        val i: Int,
        val entryClass: String,
        val scoring: List<Int>,
        val aaredAtStop: Boolean,
        val ratio: Double?,
        val count: Map<String, Int?>,
        val flagged: Map<String, Boolean>,
    )

    data class ProbabilityItem(
        val i: Int,
        val probability: Double?,
        val flagged: Map<String, Boolean>,
    )

    data class WordResult(
        val word: Int,
        val fused: Double,
        val editClass: String,
        val flagged: Map<String, Boolean>,
    )

    data class Result(
        val path: List<Int>,
        val pathWord: List<Int>,
        val sites: List<SiteResult>,
        /** per path unit: [firstFrame, frameAfterLast] on the timing head, or null */
        val spans: List<IntArray?>,
        val shortVowelMedianFrames: Double?,
        val madd: List<MaddItem>,
        val qalqalah: List<ProbabilityItem>,
        val gemination: List<ProbabilityItem>,
        val words: List<WordResult>,
    )

    private const val NEG = Double.NEGATIVE_INFINITY
    private val VOWELS = 31..36

    private fun lse(a: Double, b: Double): Double {
        if (a == NEG) return b
        if (b == NEG) return a
        val m = max(a, b)
        return m + ln(exp(a - m) + exp(b - m))
    }

    private fun lse3(a: Double, b: Double, c: Double): Double = lse(lse(a, b), c)

    /**
     * CTC forward/backward variables for path [p] on one head, keeping only the columns the
     * window join reads: alpha at the blank before each unit and at the unit before it, beta at
     * the blank after each prefix and at the first suffix unit.
     */
    private class CtcHead(private val p: List<Int>, private val head: HeadData) {
        private val t = head.frames
        private val n = p.size
        // alphaBlank[frame][i] = alpha at blank state 2i (i in 0..n)
        // alphaUnit[frame][i]  = alpha at unit state 2i-1 (i in 1..n, index i)
        private val alphaBlank = Array(t) { DoubleArray(n + 1) { NEG } }
        private val alphaUnit = Array(t) { DoubleArray(n + 1) { NEG } }
        // betaBlank[frame][j] = beta at blank state 2j (j in 0..n)
        // betaUnit[frame][j]  = beta at unit state 2j+1 (j in 0 until n)
        private val betaBlank = Array(t) { DoubleArray(n + 1) { NEG } }
        private val betaUnit = Array(t) { DoubleArray(max(n, 1)) { NEG } }
        val ll: Double

        init {
            val s = 2 * n + 1
            var prev = DoubleArray(s) { NEG }
            if (t > 0) {
                prev[0] = head.at(0, 0)
                if (s > 1) prev[1] = head.at(0, p[0])
                recordAlpha(0, prev)
                for (frame in 1 until t) {
                    val cur = DoubleArray(s) { NEG }
                    for (state in 0 until s) {
                        var v = prev[state]
                        if (state >= 1) v = lse(v, prev[state - 1])
                        if (canJump(state)) v = lse(v, prev[state - 2])
                        cur[state] = v + head.at(frame, stateToken(state))
                    }
                    recordAlpha(frame, cur)
                    prev = cur
                }
            }
            ll = if (n == 0) {
                (0 until t).sumOf { head.at(it, 0) }
            } else {
                lse(prev[s - 1], prev[s - 2])
            }
            if (t > 0) {
                var next = DoubleArray(s) { NEG }
                next[s - 1] = 0.0
                if (n > 0) next[s - 2] = 0.0
                recordBeta(t - 1, next)
                for (frame in t - 2 downTo 0) {
                    val cur = DoubleArray(s) { NEG }
                    for (state in 0 until s) {
                        var v = NEG
                        for (ns in state..min(state + 2, s - 1)) {
                            if (ns == state + 2 && !canJump(ns)) continue
                            v = lse(v, head.at(frame + 1, stateToken(ns)) + next[ns])
                        }
                        cur[state] = v
                    }
                    recordBeta(frame, cur)
                    next = cur
                }
            }
        }

        private fun stateToken(state: Int): Int = if (state % 2 == 0) 0 else p[state / 2]

        private fun canJump(state: Int): Boolean =
            state % 2 == 1 && state >= 3 && p[state / 2] != p[state / 2 - 1]

        private fun recordAlpha(frame: Int, row: DoubleArray) {
            for (i in 0..n) alphaBlank[frame][i] = row[2 * i]
            for (i in 1..n) alphaUnit[frame][i] = row[2 * i - 1]
        }

        private fun recordBeta(frame: Int, row: DoubleArray) {
            for (j in 0..n) betaBlank[frame][j] = row[2 * j]
            for (j in 0 until n) betaUnit[frame][j] = row[2 * j + 1]
        }

        /** Log-likelihood of p[:i] + alt + p[i+w:] by a short forward over the changed window. */
        fun llWindow(i: Int, w: Int, alt: List<Int>): Double {
            val m = alt.size
            val suffixStart = i + w
            val hasSuffix = suffixStart < n
            val unitAlpha = Array(m) { DoubleArray(t) { NEG } }
            val blankAlpha = Array(m) { DoubleArray(t) { NEG } }
            for (frame in 0 until t) {
                for (k in 0 until m) {
                    var v = NEG
                    if (frame == 0) {
                        if (i == 0 && k == 0) v = 0.0
                    } else {
                        v = unitAlpha[k][frame - 1]
                        if (k == 0) {
                            v = lse(v, alphaBlank[frame - 1][i])
                            if (i > 0 && alt[0] != p[i - 1]) v = lse(v, alphaUnit[frame - 1][i])
                        } else {
                            v = lse(v, blankAlpha[k - 1][frame - 1])
                            if (alt[k] != alt[k - 1]) v = lse(v, unitAlpha[k - 1][frame - 1])
                        }
                    }
                    unitAlpha[k][frame] = if (v == NEG) NEG else v + head.at(frame, alt[k])
                }
                for (k in 0 until m) {
                    blankAlpha[k][frame] = if (frame == 0) {
                        NEG
                    } else {
                        lse(blankAlpha[k][frame - 1], unitAlpha[k][frame - 1]) + head.at(frame, 0)
                    }
                }
            }
            if (!hasSuffix) {
                return when {
                    m > 0 -> lse(blankAlpha[m - 1][t - 1], unitAlpha[m - 1][t - 1])
                    i > 0 -> lse(alphaBlank[t - 1][i], alphaUnit[t - 1][i])
                    else -> (0 until t).sumOf { head.at(it, 0) }
                }
            }
            val uVal = p[suffixStart]
            var total = NEG
            if (m > 0) {
                val lastUnit = unitAlpha[m - 1]
                val lastVal = alt[m - 1]
                for (frame in 1 until t) {
                    val entryBlank = lastUnit[frame - 1] + head.at(frame, 0)
                    if (entryBlank != NEG && betaBlank[frame][suffixStart] != NEG) {
                        total = lse(total, entryBlank + betaBlank[frame][suffixStart])
                    }
                    if (uVal != lastVal) {
                        val entryUnit = lastUnit[frame - 1] + head.at(frame, uVal)
                        if (entryUnit != NEG && betaUnit[frame][suffixStart] != NEG) {
                            total = lse(total, entryUnit + betaUnit[frame][suffixStart])
                        }
                    }
                }
            } else if (i == 0) {
                total = lse(total, head.at(0, 0) + betaBlank[0][0])
                total = lse(total, head.at(0, uVal) + betaUnit[0][0])
            } else {
                for (frame in 1 until t) {
                    val entryBlank = alphaUnit[frame - 1][i] + head.at(frame, 0)
                    if (entryBlank != NEG && betaBlank[frame][suffixStart] != NEG) {
                        total = lse(total, entryBlank + betaBlank[frame][suffixStart])
                    }
                    if (uVal != p[i - 1]) {
                        val entryUnit = alphaUnit[frame - 1][i] + head.at(frame, uVal)
                        if (entryUnit != NEG && betaUnit[frame][suffixStart] != NEG) {
                            total = lse(total, entryUnit + betaUnit[frame][suffixStart])
                        }
                    }
                }
            }
            return total
        }
    }

    private data class Alternative(val window: List<Int>, val editClass: String)

    private fun altClass(orig: Int?, new: Int?): String {
        if (orig == null) return "vowel_ins"
        if (new == null) return if (orig in VOWELS) "vowel_del" else "cons_del"
        val pair = when (orig) {
            31 -> 34; 34 -> 31; 32 -> 35; 35 -> 32; 33 -> 36; 36 -> 33
            else -> -1
        }
        if (orig in VOWELS && pair == new) return if (orig < 34) "short_to_long" else "long_to_short"
        if (orig in VOWELS && new in VOWELS) return "vowel_sub"
        return "cons_sub"
    }

    /** Step 5 order: per position, substitutions ascending, deletion, vowel insertions. */
    private fun alternatives(window: List<Int>): List<Alternative> {
        val out = ArrayList<Alternative>()
        for (pos in window.indices) {
            val orig = window[pos]
            val group = if (orig <= 30) 2..30 else 31..36
            for (new in group) {
                if (new == orig) continue
                out += Alternative(window.toMutableList().also { it[pos] = new }, altClass(orig, new))
            }
            out += Alternative(window.filterIndexed { idx, _ -> idx != pos }, altClass(orig, null))
            if (orig <= 30 && (pos + 1 >= window.size || window[pos + 1] !in VOWELS)) {
                for (v in 31..36) {
                    out += Alternative(
                        window.subList(0, pos + 1) + v + window.subList(pos + 1, window.size),
                        "vowel_ins",
                    )
                }
            }
        }
        return out
    }

    /** Step 10: Viterbi alignment on the timing head; one blank between words and at both ends. */
    private fun spans(p: List<Int>, words: List<Int>, head: HeadData): List<IntArray?> {
        val stateToken = ArrayList<Int>()
        val stateUnit = ArrayList<Int>()
        stateToken += 0; stateUnit += -1
        var curWord: Int? = null
        for (idx in p.indices) {
            if (curWord != null && words[idx] != curWord) {
                stateToken += 0; stateUnit += -1
            }
            stateToken += p[idx]; stateUnit += idx; curWord = words[idx]
        }
        stateToken += 0; stateUnit += -1
        val s = stateToken.size
        val t = head.frames
        if (t == 0) return List(p.size) { null }
        val dp = Array(t) { DoubleArray(s) { NEG } }
        val bp = Array(t) { IntArray(s) { -1 } }
        dp[0][0] = head.at(0, 0)
        if (s > 1) dp[0][1] = head.at(0, stateToken[1])
        for (frame in 1 until t) {
            for (state in 0 until s) {
                var best = NEG
                var bestFrom = -1
                // Tie order: staying before moving before jumping (later candidate wins ties).
                if (stateUnit[state] >= 0 && state >= 2 && stateUnit[state - 1] == -1 && stateUnit[state - 2] >= 0) {
                    if (dp[frame - 1][state - 2] >= best) { best = dp[frame - 1][state - 2]; bestFrom = state - 2 }
                }
                if (state >= 1 && dp[frame - 1][state - 1] >= best) {
                    best = dp[frame - 1][state - 1]; bestFrom = state - 1
                }
                if (dp[frame - 1][state] >= best) {
                    best = dp[frame - 1][state]; bestFrom = state
                }
                dp[frame][state] = if (best == NEG) NEG else best + head.at(frame, stateToken[state])
                bp[frame][state] = bestFrom
            }
        }
        var end = s - 1
        if (s >= 2 && dp[t - 1][s - 2] > dp[t - 1][s - 1]) end = s - 2
        val result = arrayOfNulls<IntArray>(p.size)
        var state = end
        for (frame in t - 1 downTo 0) {
            val unit = stateUnit[state]
            if (unit >= 0) {
                val cur = result[unit]
                if (cur == null) result[unit] = intArrayOf(frame, frame + 1) else cur[0] = frame
            }
            if (frame > 0) state = bp[frame][state]
        }
        return result.toList()
    }

    /**
     * Runs the engine on one finished take.
     *
     * @param heads the five heads from session.finish(): log_probs, inter1_log_probs,
     *   timing_log_probs, attr_qalqalah, gem
     * @param calibrationJson model.calibration text of the loaded model
     * @param context the context the take ran in
     * @param units expected units with word bars (model.reference), [words] their word numbers
     * @param lengthening dataset-join lengthening entries by path position (may be empty)
     * @param geminate dataset-join geminate path positions (may be empty)
     * @param optIn checks chosen beyond validated (experimental/unverified ones the app shows)
     */
    fun run(
        heads: Map<String, HeadData>,
        calibrationJson: String,
        context: String,
        units: List<Int>,
        words: List<Int>,
        lengthening: List<LengtheningEntry>,
        geminate: List<Int>,
        optIn: Set<String>,
    ): Result {
        val cal = Json.parse(calibrationJson) as Map<*, *>
        val ctx = (cal["contexts"] as Map<*, *>)[context] as Map<*, *>
        val classes = (cal["classes"] as List<*>).map { it as String }
        val presets = (cal["presets"] as Map<*, *>).keys.map { it as String }

        val path = ArrayList<Int>()
        val pathWord = ArrayList<Int>()
        for (idx in units.indices) {
            if (units[idx] == 1) continue
            path += units[idx]; pathWord += words[idx]
        }

        val fusion = ctx["fusion"] as Map<*, *>
        val fusionA = fusion["a"] as Map<*, *>
        val clip = fusion["clip"] as List<*>
        val clipLo = (clip[0] as Number).toDouble()
        val clipHi = (clip[1] as Number).toDouble()

        val headA = CtcHead(path, heads.getValue("log_probs"))
        val inter1 = heads.getValue("inter1_log_probs")
        val folded = FloatArray(inter1.values.size)
        for (frame in 0 until inter1.frames) {
            for (cls in 0 until inter1.classes) {
                folded[frame * inter1.classes + cls] = inter1.values[frame * inter1.classes + cls]
            }
            val blank = lse(inter1.at(frame, 0), inter1.at(frame, 1))
            folded[frame * inter1.classes] = blank.toFloat()
            folded[frame * inter1.classes + 1] = Float.NEGATIVE_INFINITY
        }
        val headB = CtcHead(path, HeadData(inter1.frames, inter1.classes, folded))

        fun fusedValue(i: Int, w: Int, alt: List<Int>, editClass: String): ClassValue {
            val llrA = headA.llWindow(i, w, alt) - headA.ll
            val llrB = headB.llWindow(i, w, alt) - headB.ll
            val a = (fusionA[editClass] as? Number)?.toDouble()
                ?: (fusionA["default"] as Number).toDouble()
            var f = a * llrA + (1 - a) * llrB
            if (f.isNaN()) f = -30.0
            return ClassValue(alt, f.coerceIn(clipLo, clipHi), llrA, llrB)
        }

        fun shows(status: String, name: String): Boolean = when (status) {
            "validated" -> true
            "off" -> false
            else -> name in optIn
        }

        // Sites (steps 4-9)
        val sitesCfg = ctx["sites"] as Map<*, *>
        val sites = ArrayList<SiteResult>()
        for (i in path.indices) {
            if (path[i] !in 2..29) continue
            val w = if (i + 1 < path.size && path[i + 1] in VOWELS) 2 else 1
            val window = path.subList(i, i + w)
            val best = LinkedHashMap<String, ClassValue>()
            for (alt in alternatives(window)) {
                val value = fusedValue(i, w, alt.window, alt.editClass)
                val cur = best[alt.editClass]
                if (cur == null || value.fused > cur.fused) best[alt.editClass] = value
            }
            val flagged = LinkedHashMap<String, Pair<List<String>, String?>>()
            for (preset in presets) {
                val flaggedClasses = ArrayList<String>()
                for (cls in classes) {
                    val value = best[cls] ?: continue
                    val info = sitesCfg[cls] as? Map<*, *> ?: continue
                    if (!shows(info["status"] as String, cls)) continue
                    val threshold = ((info["thresholds"] as Map<*, *>)[preset] as Number).toDouble()
                    if (value.fused > threshold) flaggedClasses += cls
                }
                val siteClass = flaggedClasses.maxWithOrNull(
                    compareBy<String> { best.getValue(it).fused }
                        .thenBy { -classes.indexOf(it) },
                )
                flagged[preset] = flaggedClasses to siteClass
            }
            sites += SiteResult(i, window, pathWord[i], best, flagged)
        }

        // Spans, then lengthening / qalqalah / gemination (steps 10-13)
        val spanList = spans(path, pathWord, heads.getValue("timing_log_probs"))
        val shortSpans = path.indices
            .filter { path[it] in 31..33 && spanList[it] != null }
            .map { spanList[it]!![1] - spanList[it]!![0] }
        val median: Double? = if (shortSpans.isEmpty()) {
            null
        } else {
            val sorted = shortSpans.sorted()
            val mid = sorted.size / 2
            if (sorted.size % 2 == 1) sorted[mid].toDouble()
            else (sorted[mid - 1] + sorted[mid]) / 2.0
        }

        val maddCfg = ctx["madd"] as Map<*, *>
        val entries = lengthening.associateBy { it.unit }
        val lastWord = pathWord.lastOrNull()
        fun aaredAt(i: Int): Boolean =
            path[i] in 34..36 && pathWord[i] == lastWord && i + 2 == path.size && path[i + 1] in 2..29 &&
                (entries[i] == null || entries[i]!!.entryClass == "fixed2")
        val maddUnits = (entries.keys + path.indices.filter { aaredAt(it) }).toSortedSet()
        val madd = maddUnits.map { i ->
            val entry = entries[i]
            val aared = aaredAt(i)
            val entryClass = if (aared) "free" else entry!!.entryClass
            val scoring = if (aared) listOf(2, 4, 6) else entry!!.scoring
            val ratio = if (median != null && shortSpans.size >= (maddCfg["min_short_vowels"] as Number).toInt() &&
                spanList[i] != null
            ) {
                (spanList[i]!![1] - spanList[i]!![0]) / median
            } else {
                null
            }
            val count = LinkedHashMap<String, Int?>()
            val flagged = LinkedHashMap<String, Boolean>()
            for (preset in listOf("strict", "balanced")) {
                var c: Int? = null
                var f = false
                if (ratio != null) {
                    val presetCuts = (maddCfg["preset_cuts"] as? Map<*, *>)?.get(preset) as? Map<*, *>
                    val cuts = (presetCuts?.get(entryClass) as? Map<*, *>)
                        ?: ((maddCfg["cuts"] as Map<*, *>)[entryClass] as? Map<*, *>)
                        ?: ((maddCfg["cuts"] as Map<*, *>)["free"] as Map<*, *>)
                    val c24 = (cuts["2|4"] as Number).toDouble()
                    var c46 = (cuts["4|6"] as Number).toDouble()
                    if (c46 <= c24) c46 = c24
                    c = when {
                        ratio < c24 -> 2
                        ratio < c46 -> 4
                        else -> 6
                    }
                    var show = shows(maddCfg["status"] as String, "madd")
                    if (entryClass == "lazim") {
                        val lazimStatus = ((maddCfg["cuts"] as Map<*, *>)["lazim"] as? Map<*, *>)
                            ?.get("status") as? String ?: maddCfg["status"] as String
                        show = show && shows(lazimStatus, "lazim")
                    }
                    f = show && c !in scoring
                }
                count[preset] = c
                flagged[preset] = f
            }
            MaddItem(i, entryClass, scoring, aared, ratio, count, flagged)
        }

        val qCfg = ctx["qalqalah"] as Map<*, *>
        val attr = heads.getValue("attr_qalqalah")
        val qalqalah = path.indices
            .filter { path[it] in setOf(3, 6, 9, 17, 22) && !(it + 1 < path.size && path[it + 1] in VOWELS) }
            .map { i ->
                val end = spanList[i]?.get(1)
                val p = if (end != null && end + 2 < attr.frames) {
                    val from = end + 2
                    val to = min(end + 14, attr.frames)
                    (from until to).sumOf { attr.at(it, 1) + attr.at(it, 2) } / (to - from)
                } else {
                    null
                }
                val flagged = listOf("strict", "balanced").associateWith { preset ->
                    val tau = ((qCfg["preset_tau"] as? Map<*, *>)?.get(preset) as? Number)?.toDouble()
                        ?: (qCfg["tau"] as Number).toDouble()
                    p != null && shows(qCfg["status"] as String, "qalqalah") && p < tau
                }
                ProbabilityItem(i, p, flagged)
            }

        val gCfg = ctx["gemination"] as Map<*, *>
        val gem = heads.getValue("gem")
        val gemination = geminate.map { i ->
            val span = spanList.getOrNull(i)
            val p = if (span != null) {
                val from = span[0]
                val to = max(span[1], span[0] + 1)
                (from until to).sumOf { gem.at(it, 1) } / (to - from)
            } else {
                null
            }
            val flagged = listOf("strict", "balanced").associateWith { preset ->
                val tau = ((gCfg["preset_tau"] as? Map<*, *>)?.get(preset) as? Number)?.toDouble()
                    ?: (gCfg["tau"] as Number).toDouble()
                p != null && shows(gCfg["status"] as String, "gemination") && p < tau
            }
            ProbabilityItem(i, p, flagged)
        }

        // Per-word readout (step 14)
        val wordResults = ArrayList<WordResult>()
        val wCfg = ctx["word"] as? Map<*, *>
        if (wCfg != null) {
            for (word in pathWord.toSortedSet()) {
                val idx = path.indices.filter { pathWord[it] == word }
                val i0 = idx.first()
                val window = path.subList(i0, i0 + idx.size)
                var best: ClassValue? = null
                var bestClass = ""
                for (alt in alternatives(window)) {
                    if (alt.window.isEmpty()) continue
                    val value = fusedValue(i0, idx.size, alt.window, alt.editClass)
                    if (best == null || value.fused > best.fused) {
                        best = value
                        bestClass = alt.editClass
                    }
                }
                val floor = (wCfg["floor"] as? Number)?.toDouble() ?: NEG
                val flagged = listOf("strict", "general", "beginner").associateWith { preset ->
                    val tau = max(
                        (((wCfg["presets"] as Map<*, *>)[preset] as Map<*, *>)["tau"] as Number).toDouble(),
                        floor,
                    )
                    shows(wCfg["status"] as String, "word") && best!!.fused >= tau
                }
                wordResults += WordResult(word, best!!.fused, bestClass, flagged)
            }
        }

        return Result(path, pathWord, sites, spanList, median, madd, qalqalah, gemination, wordResults)
    }

    /** Minimal JSON reader for the calibration text: objects, arrays, strings, numbers, literals. */
    internal object Json {
        fun parse(text: String): Any? {
            val parser = Parser(text)
            val value = parser.value()
            parser.ws()
            require(parser.pos == text.length) { "trailing characters in JSON" }
            return value
        }

        private class Parser(private val text: String) {
            var pos = 0

            fun ws() {
                while (pos < text.length && text[pos] in " \t\n\r") pos++
            }

            fun value(): Any? {
                ws()
                return when (text[pos]) {
                    '{' -> obj()
                    '[' -> arr()
                    '"' -> str()
                    't' -> literal("true", true)
                    'f' -> literal("false", false)
                    'n' -> literal("null", null)
                    else -> number()
                }
            }

            private fun literal(word: String, value: Any?): Any? {
                require(text.startsWith(word, pos)) { "bad literal at $pos" }
                pos += word.length
                return value
            }

            private fun obj(): Map<String, Any?> {
                val out = LinkedHashMap<String, Any?>()
                pos++ // {
                ws()
                if (text[pos] == '}') { pos++; return out }
                while (true) {
                    ws()
                    val key = str()
                    ws()
                    require(text[pos] == ':'); pos++
                    out[key] = value()
                    ws()
                    when (text[pos]) {
                        ',' -> pos++
                        '}' -> { pos++; return out }
                        else -> error("bad object at $pos")
                    }
                }
            }

            private fun arr(): List<Any?> {
                val out = ArrayList<Any?>()
                pos++ // [
                ws()
                if (text[pos] == ']') { pos++; return out }
                while (true) {
                    out += value()
                    ws()
                    when (text[pos]) {
                        ',' -> pos++
                        ']' -> { pos++; return out }
                        else -> error("bad array at $pos")
                    }
                }
            }

            private fun str(): String {
                require(text[pos] == '"'); pos++
                val sb = StringBuilder()
                while (true) {
                    val c = text[pos++]
                    when (c) {
                        '"' -> return sb.toString()
                        '\\' -> when (val e = text[pos++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("bad escape \\$e")
                        }
                        else -> sb.append(c)
                    }
                }
            }

            private fun number(): Double {
                val start = pos
                while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
                return text.substring(start, pos).toDouble()
            }
        }
    }
}

package com.example.quranoffline.data.quranlab

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min

/** A model head over a whole take: `values[frame * classes + cls]`. */
class Head(val frames: Int, val classes: Int, val values: FloatArray) {
    init { require(values.size == frames * classes) }
    fun at(t: Int, c: Int): Double = values[t * classes + c].toDouble()
}

enum class SiteClass { VOWEL_SUB, VOWEL_DEL, VOWEL_INS, SHORT_TO_LONG, LONG_TO_SHORT, CONS_SUB, CONS_DEL;
    val key get() = name.lowercase()
}

enum class CheckStatus { VALIDATED, EXPERIMENTAL, UNVERIFIED, OFF;
    fun shown(experimentalOptIn: Boolean) = this == VALIDATED || (this != OFF && experimentalOptIn)
}

/** One threshold set of one context, read from `model.calibration`. Nothing here has a default value. */
class Calibration(
    val alpha: (SiteClass) -> Double,
    val clip: ClosedFloatingPointRange<Double>,
    val threshold: (SiteClass) -> Double?,
    val status: (SiteClass) -> CheckStatus,
    val maddStatus: CheckStatus,
    val minShortVowels: Int,
    /** (class, "2|4" or "4|6") -> ratio cut. */
    val maddCut: (MaddClass, String) -> Double?,
    /** `word.presets.<set>.tau`, when the calibration has a word block. Null means no word readout. */
    val wordTau: (String) -> Double? = { null },
    /** `word.floor`, the lower bound a word's threshold may not go under. */
    val wordFloor: Double = 0.0,
)

sealed class Finding(val unit: Int, val word: Int, val status: CheckStatus) {
    class Sound(unit: Int, word: Int, status: CheckStatus, val cls: SiteClass, val score: Double,
                val expected: List<Int>, val heard: List<Int>) : Finding(unit, word, status)
    class MaddLength(unit: Int, word: Int, status: CheckStatus, val heardCount: Int, val allowed: Set<Int>) :
        Finding(unit, word, status)
}

private const val NEG = Double.NEGATIVE_INFINITY

private fun add(a: Double, b: Double): Double =
    if (a == NEG) b else if (b == NEG) a else max(a, b) + ln1p(exp(-abs(a - b)))

/**
 * CTC likelihood of one unit sequence, plus exact cheap rescoring of "replace units s until e".
 * Forward values of the unchanged prefix and backward values of the unchanged suffix are reused.
 */
class Ctc(private val p: Head, private val units: IntArray) {
    private val T = p.frames
    /** fu[k][t]: forward in unit k's state. fb[k][t]: forward in the blank before unit k (fb[n]: final blank). */
    private val fu = Array(units.size) { DoubleArray(T) }
    private val fb = Array(units.size + 1) { DoubleArray(T) }
    /** bu[k][t]: log probability of frames after t, given unit k's state at t. */
    private val bu = Array(units.size) { DoubleArray(T) }

    val logLikelihood: Double

    init {
        val n = units.size
        require(n > 0 && T > 0)
        fb[0] = blankColumn(null, first = true)
        for (k in 0 until n) {
            fu[k] = unitColumn(units[k], fb[k], if (k > 0) fu[k - 1] else null, if (k > 0) units[k - 1] else -1, k == 0)
            fb[k + 1] = blankColumn(fu[k], first = false)
        }
        logLikelihood = add(fu[n - 1][T - 1], fb[n][T - 1])
        var nextBlank = DoubleArray(T) { NEG }
        nextBlank[T - 1] = 0.0
        for (t in T - 2 downTo 0) nextBlank[t] = nextBlank[t + 1] + p.at(t + 1, Tok.BLANK)
        for (k in n - 1 downTo 0) {
            val b = DoubleArray(T) { NEG }
            b[T - 1] = if (k == n - 1) 0.0 else NEG
            val blankAfter = nextBlank
            for (t in T - 2 downTo 0) {
                var v = bu[k].let { b[t + 1] + p.at(t + 1, units[k]) }
                v = add(v, blankAfter[t + 1] + p.at(t + 1, Tok.BLANK))
                if (k < n - 1 && units[k + 1] != units[k]) v = add(v, bu[k + 1][t + 1] + p.at(t + 1, units[k + 1]))
                b[t] = v
            }
            bu[k] = b
            // backward of the blank before unit k
            val before = DoubleArray(T) { NEG }
            for (t in T - 2 downTo 0) {
                before[t] = add(before[t + 1] + p.at(t + 1, Tok.BLANK), b[t + 1] + p.at(t + 1, units[k]))
            }
            nextBlank = before
        }
    }

    private fun blankColumn(prevUnit: DoubleArray?, first: Boolean) = DoubleArray(T).also { c ->
        c[0] = if (first) p.at(0, Tok.BLANK) else NEG
        for (t in 1 until T) c[t] = add(c[t - 1], prevUnit?.get(t - 1) ?: NEG) + p.at(t, Tok.BLANK)
    }

    private fun unitColumn(u: Int, blank: DoubleArray, prev: DoubleArray?, prevId: Int, first: Boolean) =
        DoubleArray(T).also { c ->
            c[0] = if (first) p.at(0, u) else NEG
            for (t in 1 until T) {
                var v = add(c[t - 1], blank[t - 1])
                if (prev != null && prevId != u) v = add(v, prev[t - 1])
                c[t] = v + p.at(t, u)
            }
        }

    /** Log likelihood of the units with [s, e) replaced by [w]. */
    fun replaced(s: Int, e: Int, w: IntArray): Double {
        var prev: DoubleArray? = if (s > 0) fu[s - 1] else null
        var prevId = if (s > 0) units[s - 1] else -1
        var blank = fb[s]
        var first = s == 0
        for (u in w) {
            val col = unitColumn(u, blank, prev, prevId, first)
            blank = blankColumn(col, first = false)
            prev = col; prevId = u; first = false
        }
        if (e == units.size) return add(prev?.get(T - 1) ?: NEG, blank[T - 1])
        val v = units[e]
        var total = if (first) p.at(0, v) + bu[e][0] else NEG
        for (t in 0 until T - 1) {
            var into = blank[t]
            if (prev != null && prevId != v) into = add(into, prev[t])
            total = add(total, into + p.at(t + 1, v) + bu[e][t + 1])
        }
        return total
    }
}

object FeedbackEngine {
    internal class Alt(val s: Int, val e: Int, val w: IntArray, val cls: SiteClass)

    /** `inter1_log_probs` with the word bar's probability folded into blank. */
    fun foldBar(h: Head): Head {
        val v = h.values.copyOf()
        for (t in 0 until h.frames) {
            val i = t * h.classes
            v[i + Tok.BLANK] = add(v[i + Tok.BLANK].toDouble(), v[i + Tok.BAR].toDouble()).toFloat()
            v[i + Tok.BAR] = Float.NEGATIVE_INFINITY
        }
        return Head(h.frames, h.classes, v)
    }

    private fun window(units: IntArray, site: Int) =
        if (site + 1 < units.size && Tok.isVowel(units[site + 1])) 2 else 1

    /**
     * Every single-unit alternative at one site, in the vendor's order.
     *
     * `sdk.quranlab.ai/docs/engine`, step 5: "For each position of the window, in order: first every substitution,
     * by each other id in the same group in ascending order (a consonant or the ikhfa nasal: ids 2 to 30; a vowel:
     * ids 31 to 36); then the deletion of that unit; then, for a consonant or the ikhfa nasal with no vowel after it
     * inside the window, the insertion right after it of each vowel, 31 to 36 in order."
     *
     * This used to substitute only within a handful of articulation groups, which left ten of the twenty-eight
     * consonants with no substitution at all (ids 3, 8, 21, 24, 25, 26, 27, 28, 29 and the nasal 30) and split the
     * vowels across their length groups. The vendor's own vectors record alternatives that the narrower set cannot
     * produce, so the engine could not have matched them. `EngineVectorsTest` is the check.
     */
    internal fun alternatives(u: IntArray, site: Int): List<Alt> {
        val out = ArrayList<Alt>()
        val end = site + window(u, site)
        for (i in site until end) {
            val x = u[i]
            if (x in 2..30) {
                for (y in 2..30) if (y != x) out += Alt(i, i + 1, intArrayOf(y), SiteClass.CONS_SUB)
                out += Alt(i, i + 1, IntArray(0), SiteClass.CONS_DEL)
            } else if (x in 31..36) {
                for (y in 31..36) if (y != x) {
                    val cls = when {
                        x in 31..33 && y == x + 3 -> SiteClass.SHORT_TO_LONG
                        x in 34..36 && y == x - 3 -> SiteClass.LONG_TO_SHORT
                        else -> SiteClass.VOWEL_SUB
                    }
                    out += Alt(i, i + 1, intArrayOf(y), cls)
                }
                out += Alt(i, i + 1, IntArray(0), SiteClass.VOWEL_DEL)
            }
        }
        if (end - site == 1) for (v in 31..36) out += Alt(end, end, intArrayOf(v), SiteClass.VOWEL_INS)
        return out
    }

    /**
     * The fused evidence of one alternative, exactly as the vendor defines it: `a*llr_A + (1-a)*llr_B`, a value that
     * is not a number becomes the clip's floor, and the clip is applied **after** fusing, never to each head before
     * ("Clip after fusing, never each head before", step 7). Their own vectors clip a head at -30 for display, which is
     * why `FusionVectorsTest` skips the entries where the record did that rather than pretending they agree.
     */
    internal fun fuse(alpha: Double, clip: ClosedFloatingPointRange<Double>, llrA: Double, llrB: Double): Double {
        var f = alpha * llrA + (1 - alpha) * llrB
        if (f.isNaN()) f = clip.start
        return min(max(f, clip.start), clip.endInclusive)
    }

    fun sounds(ayah: AyahUnits, final: Head, inter: Head, cal: Calibration, experimental: Boolean): List<Finding.Sound> {
        val u = ayah.units
        val a = Ctc(final, u)
        val b = Ctc(foldBar(inter), u)
        val out = ArrayList<Finding.Sound>()
        for (site in u.indices) {
            if (!Tok.isConsonant(u[site])) continue
            val best = HashMap<SiteClass, Pair<Double, Alt>>()
            for (alt in alternatives(u, site)) {
                val f = fuse(
                    cal.alpha(alt.cls), cal.clip,
                    a.replaced(alt.s, alt.e, alt.w) - a.logLikelihood,
                    b.replaced(alt.s, alt.e, alt.w) - b.logLikelihood,
                )
                if (f > (best[alt.cls]?.first ?: NEG)) best[alt.cls] = f to alt
            }
            val top = best.entries.filter { (cls, r) ->
                val th = cal.threshold(cls)
                th != null && r.first > th && cal.status(cls).shown(experimental)
            }.maxByOrNull { it.value.first } ?: continue
            val alt = top.value.second
            out += Finding.Sound(
                alt.s.coerceAtMost(u.lastIndex), ayah.wordOf[alt.s.coerceAtMost(u.lastIndex)], cal.status(top.key),
                top.key, top.value.first, u.copyOfRange(alt.s, alt.e).toList(), alt.w.toList(),
            )
        }
        return out
    }

    /** One word's score and whether it is flagged at a named set. */
    class WordScore(val word: Int, val score: Double, val cls: SiteClass?, val flagged: Boolean) {
        override fun toString() = "word $word score ${"%.3f".format(score)} ${cls?.key ?: "-"} flagged=$flagged"
    }

    /**
     * Every single edit inside one word's own units: the vendor's step 14 window.
     *
     * "the window is all its units, and its alternatives are those of step 5 over that window... leaving out one that
     * empties it". The class of each edit is step 6's, unchanged.
     */
    internal fun wordAlternatives(u: IntArray, from: Int, to: Int): List<Alt> {
        val out = ArrayList<Alt>()
        for (i in from until to) {
            val x = u[i]
            if (x in 2..30) {
                for (y in 2..30) if (y != x) out += Alt(i, i + 1, intArrayOf(y), SiteClass.CONS_SUB)
                if (to - from > 1) out += Alt(i, i + 1, IntArray(0), SiteClass.CONS_DEL)
            } else if (x in 31..36) {
                for (y in 31..36) if (y != x) {
                    val cls = when {
                        x in 31..33 && y == x + 3 -> SiteClass.SHORT_TO_LONG
                        x in 34..36 && y == x - 3 -> SiteClass.LONG_TO_SHORT
                        else -> SiteClass.VOWEL_SUB
                    }
                    out += Alt(i, i + 1, intArrayOf(y), cls)
                }
                if (to - from > 1) out += Alt(i, i + 1, IntArray(0), SiteClass.VOWEL_DEL)
            }
            if (x in 2..30 && (i + 1 >= to || u[i + 1] !in 31..36)) {
                for (v in 31..36) out += Alt(i + 1, i + 1, intArrayOf(v), SiteClass.VOWEL_INS)
            }
        }
        return out
    }

    /**
     * The per-word readout: each word's score is the largest fused value of any single edit inside it, and the word is
     * flagged when that score is at least the larger of the set's tau and the calibration's floor (step 14, `score >=
     * tau`, inclusive where the site classes use strictly greater).
     *
     * Returns an empty list when the calibration has no word block, which is the vendor's own condition: "A build may
     * also come without the per-word readout: its calibration then has no `word` block."
     */
    fun words(
        ayah: AyahUnits, final: Head, inter: Head, cal: Calibration, preset: String, experimental: Boolean,
    ): List<WordScore> {
        val tau = cal.wordTau(preset) ?: return emptyList()
        val limit = maxOf(tau, cal.wordFloor)
        val a = Ctc(final, ayah.units)
        val b = Ctc(foldBar(inter), ayah.units)
        val out = ArrayList<WordScore>()
        var from = 0
        while (from < ayah.units.size) {
            var to = from
            while (to < ayah.units.size && ayah.wordOf[to] == ayah.wordOf[from]) to++
            var best = Double.NEGATIVE_INFINITY
            var bestCls: SiteClass? = null
            for (alt in wordAlternatives(ayah.units, from, to)) {
                val f = fuse(
                    cal.alpha(alt.cls), cal.clip,
                    a.replaced(alt.s, alt.e, alt.w) - a.logLikelihood,
                    b.replaced(alt.s, alt.e, alt.w) - b.logLikelihood,
                )
                if (f > best) { best = f; bestCls = alt.cls }
            }
            if (best != Double.NEGATIVE_INFINITY) {
                out += WordScore(ayah.wordOf[from], best, bestCls, best >= limit)
            }
            from = to
        }
        return out
    }

    /** Viterbi frame spans (start, end exclusive) per unit on the timing head; null when the take is too short. */
    fun spans(ayah: AyahUnits, timing: Head): Array<IntRange>? {
        val ids = ArrayList<Int>()
        val unitAt = ArrayList<Int>()
        ids += Tok.BLANK; unitAt += -1
        ayah.units.forEachIndexed { k, id ->
            ids += id; unitAt += k
            if (k == ayah.units.lastIndex || ayah.wordOf[k + 1] != ayah.wordOf[k]) { ids += Tok.BLANK; unitAt += -1 }
        }
        val n = ids.size
        val T = timing.frames
        val d = Array(T) { DoubleArray(n) { NEG } }
        val from = Array(T) { IntArray(n) }
        d[0][0] = timing.at(0, ids[0])
        d[0][1] = timing.at(0, ids[1])
        for (t in 1 until T) for (s in 0 until n) {
            var best = d[t - 1][s]; var src = s                       // stay wins ties
            if (s >= 1 && d[t - 1][s - 1] > best) { best = d[t - 1][s - 1]; src = s - 1 }
            if (s >= 2 && ids[s - 1] == Tok.BLANK && d[t - 1][s - 2] > best) { best = d[t - 1][s - 2]; src = s - 2 }
            d[t][s] = best + timing.at(t, ids[s]); from[t][s] = src
        }
        var s = if (d[T - 1][n - 1] >= d[T - 1][n - 2]) n - 1 else n - 2
        if (d[T - 1][s] == NEG) return null
        val first = IntArray(ayah.units.size) { -1 }
        val last = IntArray(ayah.units.size) { -1 }
        for (t in T - 1 downTo 0) {
            val k = unitAt[s]
            if (k >= 0) { first[k] = t; if (last[k] < 0) last[k] = t }
            s = from[t][s]
        }
        return Array(ayah.units.size) { first[it] until last[it] + 1 }
    }

    private val MADD_SHOWN = setOf(MaddClass.MUTTASIL, MaddClass.FREE, MaddClass.LAZIM)

    fun madd(ayah: AyahUnits, spans: Array<IntRange>, cal: Calibration, experimental: Boolean): List<Finding.MaddLength> {
        if (!cal.maddStatus.shown(experimental)) return emptyList()
        val u = ayah.units
        val entries = HashMap(ayah.madd)
        // Stopping on the last word: a long vowel followed by exactly one consonant is read free (2, 4 or 6).
        val i = u.size - 2
        if (i >= 0 && Tok.isLongVowel(u[i]) && Tok.isConsonant(u[i + 1]) && ayah.wordOf[i] == ayah.wordOf[i + 1] &&
            (entries[i] == null || entries[i]!!.cls == MaddClass.FIXED2)) entries[i] = Madd(MaddClass.FREE, setOf(2, 4, 6))
        val short = u.indices.filter { Tok.isShortVowel(u[it]) }.map { spans[it].count() }.sorted()
        if (short.size < cal.minShortVowels) return emptyList()
        val median = if (short.size % 2 == 1) short[short.size / 2].toDouble()
        else (short[short.size / 2 - 1] + short[short.size / 2]) / 2.0
        return entries.entries.sortedBy { it.key }.mapNotNull { (k, m) ->
            if (m.cls !in MADD_SHOWN || k !in u.indices || !Tok.isLongVowel(u[k])) return@mapNotNull null
            val c24 = cal.maddCut(m.cls, "2|4") ?: return@mapNotNull null
            val c46 = cal.maddCut(m.cls, "4|6") ?: return@mapNotNull null
            val ratio = spans[k].count() / median
            val heard = if (ratio < c24) 2 else if (ratio < c46) 4 else 6
            if (heard in m.counts) null
            else Finding.MaddLength(k, ayah.wordOf[k], cal.maddStatus, heard, m.counts)
        }
    }
}

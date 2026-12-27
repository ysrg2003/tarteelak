package com.example.quranoffline.data.quranlab

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min

/** A model head over a whole take: `values[frame * classes + cls]`. */
class Head(
    val frames: Int, val classes: Int, val values: FloatArray,
    /** Blank column in full precision, when it was computed rather than read from the model. */
    private val blank: DoubleArray? = null,
) {
    init { require(values.size == frames * classes) }
    fun at(t: Int, c: Int): Double = if (c == Tok.BLANK && blank != null) blank[t] else values[t * classes + c].toDouble()
}

enum class SiteClass { VOWEL_SUB, VOWEL_DEL, VOWEL_INS, SHORT_TO_LONG, LONG_TO_SHORT, CONS_SUB, CONS_DEL;
    val key get() = name.lowercase()
}

enum class CheckStatus { VALIDATED, EXPERIMENTAL, UNVERIFIED, OFF;
    fun shown(chosen: Boolean) = this == VALIDATED || (this != OFF && chosen)
}

/** One threshold set of one context, read from `model.calibration`. Nothing here has a default value. */
class Calibration(
    val alpha: (SiteClass) -> Double,
    val clip: ClosedFloatingPointRange<Double>,
    val threshold: (SiteClass) -> Double?,
    val status: (SiteClass) -> CheckStatus,
    /** The calibration's class order, which breaks ties between flagged classes. */
    val order: List<SiteClass>,
    val maddStatus: CheckStatus,
    val lazimStatus: CheckStatus,
    val minShortVowels: Int,
    /** (class, "2|4" or "4|6") -> ratio cut. */
    val maddCut: (MaddClass, String) -> Double?,
    /** Checks chosen beyond the validated ones, by name ("cons_sub", "madd", ...). "off" never shows. */
    val optIn: Set<String> = emptySet(),
) {
    fun shows(name: String, status: CheckStatus) = status.shown(name in optIn)
}

sealed class Finding(val unit: Int, val word: Int, val status: CheckStatus) {
    class Sound(unit: Int, word: Int, status: CheckStatus, val cls: SiteClass, val score: Double,
                val expected: List<Int>, val heard: List<Int>) : Finding(unit, word, status)
    class MaddLength(unit: Int, word: Int, status: CheckStatus, val heardCount: Int, val allowed: Set<Int>) :
        Finding(unit, word, status)
    class Skipped(unit: Int, word: Int, val score: Double) : Finding(unit, word, CheckStatus.UNVERIFIED)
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
    private class Alt(val s: Int, val e: Int, val w: IntArray, val cls: SiteClass)

    /** The best alternative of one class at one site. [replacement] is the site's window as changed. */
    class ClassBest(
        val cls: SiteClass, val replacement: IntArray, val s: Int, val e: Int,
        val llrFinal: Double, val llrInter: Double, val fused: Double,
    )

    class Site(val unit: Int, val end: Int, val classes: Map<SiteClass, ClassBest>)

    /** `inter1_log_probs` with the word bar's probability folded into blank. */
    fun foldBar(h: Head): Head {
        val v = h.values.copyOf()
        val folded = DoubleArray(h.frames)
        for (t in 0 until h.frames) {
            folded[t] = add(h.at(t, Tok.BLANK), h.at(t, Tok.BAR))
            v[t * h.classes + Tok.BAR] = Float.NEGATIVE_INFINITY
        }
        return Head(h.frames, h.classes, v, folded)
    }

    private fun window(units: IntArray, site: Int) =
        if (site + 1 < units.size && Tok.isVowel(units[site + 1])) 2 else 1

    private fun alternatives(u: IntArray, site: Int): List<Alt> {
        val out = ArrayList<Alt>()
        val end = site + window(u, site)
        for (i in site until end) {
            val x = u[i]
            val vowel = Tok.isVowel(x)
            for (y in if (vowel) 31..36 else 2..30) {
                if (y == x) continue
                val cls = when {
                    !vowel -> SiteClass.CONS_SUB
                    Tok.isShortVowel(x) && y == x + 3 -> SiteClass.SHORT_TO_LONG
                    Tok.isLongVowel(x) && y == x - 3 -> SiteClass.LONG_TO_SHORT
                    else -> SiteClass.VOWEL_SUB
                }
                out += Alt(i, i + 1, intArrayOf(y), cls)
            }
            out += Alt(i, i + 1, IntArray(0), if (vowel) SiteClass.VOWEL_DEL else SiteClass.CONS_DEL)
            if (!vowel && end - site == 1) for (v in 31..36) out += Alt(i + 1, i + 1, intArrayOf(v), SiteClass.VOWEL_INS)
        }
        return out
    }

    private fun clipped(x: Double, cal: Calibration) =
        if (x.isNaN()) -30.0 else min(max(x, cal.clip.start), cal.clip.endInclusive)

    /** Every value of the calibrated check, whatever the statuses. */
    fun evaluate(
        ayah: AyahUnits, final: Head, inter: Head, cal: Calibration, words: (Int) -> Boolean = { true },
    ): List<Site> {
        val u = ayah.units
        val a = Ctc(final, u)
        val b = Ctc(foldBar(inter), u)
        return u.indices.filter { u[it] in 2..29 && words(ayah.wordOf[it]) }.map { site ->
            val end = site + window(u, site)
            val best = LinkedHashMap<SiteClass, ClassBest>()
            for (alt in alternatives(u, site)) {
                val alpha = cal.alpha(alt.cls)
                val la = a.replaced(alt.s, alt.e, alt.w) - a.logLikelihood
                val lb = b.replaced(alt.s, alt.e, alt.w) - b.logLikelihood
                val fused = clipped(alpha * la + (1 - alpha) * lb, cal)
                if (fused > (best[alt.cls]?.fused ?: NEG)) {
                    val changed = u.copyOfRange(site, alt.s) + alt.w + u.copyOfRange(alt.e, end)
                    best[alt.cls] = ClassBest(alt.cls, changed, alt.s, alt.e, la, lb, fused)
                }
            }
            Site(site, end, best)
        }
    }

    /** The classes flagged at a site, in the calibration's order. */
    fun flagged(site: Site, cal: Calibration): List<SiteClass> = cal.order.filter { cls ->
        val r = site.classes[cls]
        val threshold = cal.threshold(cls)
        r != null && threshold != null && r.fused > threshold && cal.shows(cls.key, cal.status(cls))
    }

    fun siteClass(site: Site, cal: Calibration): SiteClass? {
        var top: SiteClass? = null
        for (cls in flagged(site, cal)) if (top == null || site.classes[cls]!!.fused > site.classes[top]!!.fused) top = cls
        return top
    }

    fun sounds(
        ayah: AyahUnits, final: Head, inter: Head, cal: Calibration, words: (Int) -> Boolean = { true },
    ): List<Finding.Sound> {
        val u = ayah.units
        return evaluate(ayah, final, inter, cal, words).mapNotNull { site ->
            val cls = siteClass(site, cal) ?: return@mapNotNull null
            val best = site.classes[cls]!!
            val at = best.s.coerceAtMost(u.lastIndex)
            Finding.Sound(
                at, ayah.wordOf[site.unit], cal.status(cls), cls, best.fused,
                u.copyOfRange(site.unit, site.end).toList(), best.replacement.toList(),
            )
        }
    }

    /**
     * Words in [words] whose absence explains the audio better than their presence, by more than [margin] nats.
     * This check is ours, not the vendor's calibrated one.
     */
    fun skipped(ayah: AyahUnits, final: Head, words: Collection<Int>, margin: Double = 10.0): List<Finding.Skipped> {
        if (words.isEmpty()) return emptyList()
        val a = Ctc(final, ayah.units)
        return words.mapNotNull { w ->
            val s = ayah.wordOf.indexOfFirst { it == w }
            val e = ayah.wordOf.indexOfLast { it == w } + 1
            if (s < 0 || e - s == ayah.units.size) return@mapNotNull null
            val gain = a.replaced(s, e, IntArray(0)) - a.logLikelihood
            if (gain > margin) Finding.Skipped(s, w, gain) else null
        }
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

    class MaddReading(val unit: Int, val madd: Madd, val ratio: Double, val count: Int, val flagged: Boolean)

    /** Every long vowel's reading; empty when the take has too few short vowels to set the pace. */
    fun maddReadings(ayah: AyahUnits, spans: Array<IntRange>, cal: Calibration): List<MaddReading> {
        val u = ayah.units
        val entries = HashMap(ayah.madd)
        // Stopping on the last word: a long vowel followed by exactly one consonant is read free (2, 4 or 6).
        val i = u.size - 2
        if (i >= 0 && Tok.isLongVowel(u[i]) && u[i + 1] in 2..29 &&
            (entries[i] == null || entries[i]!!.cls == MaddClass.FIXED2)) entries[i] = Madd(MaddClass.FREE, setOf(2, 4, 6))
        val short = u.indices.filter { Tok.isShortVowel(u[it]) }.map { spans[it].count() }.sorted()
        if (short.isEmpty() || short.size < cal.minShortVowels) return emptyList()
        val median = if (short.size % 2 == 1) short[short.size / 2].toDouble()
        else (short[short.size / 2 - 1] + short[short.size / 2]) / 2.0
        return entries.entries.sortedBy { it.key }.mapNotNull { (k, m) ->
            if (m.cls == MaddClass.CONSONANT_LENGTH || k !in u.indices || !Tok.isLongVowel(u[k])) return@mapNotNull null
            val c24 = cal.maddCut(m.cls, "2|4") ?: cal.maddCut(MaddClass.FREE, "2|4") ?: return@mapNotNull null
            val c46 = (cal.maddCut(m.cls, "4|6") ?: cal.maddCut(MaddClass.FREE, "4|6") ?: return@mapNotNull null)
                .let { if (it > c24) it else c24 }
            val ratio = spans[k].count() / median
            val heard = if (ratio < c24) 2 else if (ratio < c46) 4 else 6
            val shown = cal.shows("madd", cal.maddStatus) &&
                (m.cls != MaddClass.LAZIM || cal.shows("lazim", cal.lazimStatus))
            MaddReading(k, m, ratio, heard, shown && heard !in m.counts)
        }
    }

    fun madd(ayah: AyahUnits, spans: Array<IntRange>, cal: Calibration): List<Finding.MaddLength> =
        maddReadings(ayah, spans, cal).filter { it.flagged }
            .map { Finding.MaddLength(it.unit, ayah.wordOf[it.unit], cal.maddStatus, it.count, it.madd.counts) }
}

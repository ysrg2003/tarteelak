package com.example.quranoffline.data.quranlab

/**
 * What one finished take says about the ayat in it. Pure logic: no Android or SDK types.
 * Sound findings come from the calibrated check (proven by Quran Lab's engine vectors). Skipped or unheard
 * words are our own check, with no measured false rate.
 */
object TakeJudge {
    /** Units times frames above this would not fit a phone's heap (about 36 MB per head). */
    const val MAX_CELLS = 1_500_000L

    /** [accepted] words of the ayah are free of findings and can be passed; findings use the ayah's word indices. */
    class AyahVerdict(val part: Int, val accepted: List<Int>, val findings: List<Finding>)

    /** How many leading parts the reciter reached the end of (the furthest heard word is one of their last two). */
    fun reached(parts: List<AyahUnits>, heard: Set<Int>): Int {
        val last = heard.maxOrNull() ?: return 0
        var end = 0
        var count = 0
        for (p in parts) {
            end += p.wordCount
            if (last >= end - 2) count++ else break
        }
        return count
    }

    /**
     * [parts] are the ayat of the take, [heard] and [silent] word indices over all of them, [startWord] the word
     * of the first ayah the take began from, [basmala] its units when the reciter was heard saying it first.
     * Returns null when the take is too long to check.
     */
    fun judge(
        parts: List<AyahUnits>, heard: Set<Int>, silent: Set<Int>, startWord: Int,
        final: Head, inter: Head, cal: Calibration, basmala: AyahUnits? = null,
    ): List<AyahVerdict>? {
        val complete = reached(parts, heard)
        if (complete == 0) return emptyList()
        val judged = parts.take(complete).reduce(AyahUnits::plus)
        val start = minOf(startWord, heard.minOrNull() ?: startWord)
        val slice = judged.fromWord(start)
        val prefix = basmala?.takeIf { start == 0 }
        val units = if (prefix != null) prefix + slice else slice
        val shift = (prefix?.wordCount ?: 0) - start // judged word -> word of `units`
        if (units.units.size.toLong() * final.frames > MAX_CELLS) return null

        // Every word the live text did not confirm is asked of the audio itself.
        val suspects = (start until judged.wordCount).filter { it !in heard }
        val byAudio = FeedbackEngine.skipped(units, final, suspects.map { it + shift }).map { it.word - shift }.toSet()
        // A word of four or more sounds with none of them decoded also counts as not heard.
        val missing = byAudio + suspects.filter { w -> w in silent && judged.wordOf.count { it == w } >= 4 }

        val sounds = FeedbackEngine.sounds(units, final, inter, cal)
        var base = 0
        return (0 until complete).map { i ->
            val size = parts[i].wordCount
            val range = base until base + size
            val findings = ArrayList<Finding>()
            missing.filter { it in range }.forEach { findings += Finding.Skipped(0, it - base, 0.0) }
            sounds.forEach { f ->
                val w = f.word - shift
                val junction = (i > 0 && w == base) || (i < complete - 1 && w == base + size - 1)
                // A take resumed mid-ayah opens differently from the reference on its first sound.
                val resumed = start > 0 && w == start && f.unit == (prefix?.units?.size ?: 0)
                // Next to a missing word the audio is matched against sounds that were never said.
                val besideGap = w - 1 in missing || w + 1 in missing
                if (w in range && w !in missing && !besideGap && !junction && !resumed) {
                    findings += Finding.Sound(f.unit, w - base, f.status, f.cls, f.score, f.expected, f.heard)
                }
            }
            findings.sortBy { it.word }
            val firstBad = findings.firstOrNull()?.word ?: size
            base += size
            AyahVerdict(i, (0 until firstBad).toList(), findings)
        }
    }
}

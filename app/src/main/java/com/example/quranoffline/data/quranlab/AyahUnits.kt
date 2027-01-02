package com.example.quranoffline.data.quranlab

/** Token ids of TajweedFormer V4 (38 tokens). */
object Tok {
    const val BLANK = 0
    const val BAR = 1
    fun isConsonant(t: Int) = t in 2..29
    fun isShortVowel(t: Int) = t in 31..33
    fun isLongVowel(t: Int) = t in 34..36
    fun isVowel(t: Int) = t in 31..36
}

enum class MaddClass { FIXED2, MUTTASIL, FREE, LAZIM, CONSONANT_LENGTH }

data class Madd(val cls: MaddClass, val counts: Set<Int>)

/** One expected ayah: units without word bars, each tagged with the app's word index. */
class AyahUnits(
    val units: IntArray,
    val wordOf: IntArray,
    val madd: Map<Int, Madd> = emptyMap(),
    val geminate: Set<Int> = emptySet(),
) {
    val wordCount: Int get() = if (wordOf.isEmpty()) 0 else wordOf.last() + 1

    /** The expected units of [word], in order: the text that word has to be heard as. */
    fun unitsFor(word: Int): IntArray {
        var count = 0
        for (k in units.indices) if (wordOf[k] == word) count++
        if (count == 0) return IntArray(0)
        val out = IntArray(count)
        var at = 0
        for (k in units.indices) if (wordOf[k] == word) { out[at++] = units[k] }
        return out
    }

    /** Appends [next]; its word indices continue after this one's. */
    operator fun plus(next: AyahUnits) = AyahUnits(
        units + next.units,
        wordOf + IntArray(next.wordOf.size) { next.wordOf[it] + wordCount },
        madd + next.madd.mapKeys { it.key + units.size },
        geminate + next.geminate.map { it + units.size },
    )

    /**
     * The units from [start] words in, renumbered, for a take that resumes inside the ayah. The reference for a take
     * must be the text from the word the reciter is on, otherwise his first word is matched against the ayah's first.
     */
    fun fromWord(start: Int): AyahUnits {
        if (start <= 0) return this
        val keep = wordOf.indices.filter { wordOf[it] >= start }
        if (keep.isEmpty()) return AyahUnits(IntArray(0), IntArray(0))
        val firstUnit = keep.first()
        return AyahUnits(
            keep.map { units[it] }.toIntArray(),
            keep.map { wordOf[it] - start }.toIntArray(),
            madd.filterKeys { it >= firstUnit }.mapKeys { it.key - firstUnit },
            geminate.filter { it >= firstUnit }.map { it - firstUnit }.toSet(),
        )
    }

    companion object {
        /**
         * [ref] is `reference.units()` (word bars included). Quran Lab spells opening letters as several words,
         * the app as one, so the extra leading words are merged into app word 0.
         * [maddAt] and [geminateAt] use indices into [ref] (bars counted), as the SDK's madd entries do.
         */
        fun from(
            ref: IntArray,
            appWordCount: Int,
            maddAt: Map<Int, Madd> = emptyMap(),
            geminateAt: Set<Int> = emptySet(),
        ): AyahUnits {
            val merge = ref.count { it == Tok.BAR } + 1 - appWordCount
            require(merge >= 0) { "reference has fewer words than the app" }
            val units = ArrayList<Int>()
            val wordOf = ArrayList<Int>()
            val madd = HashMap<Int, Madd>()
            val gem = HashSet<Int>()
            var word = 0
            ref.forEachIndexed { i, t ->
                if (t == Tok.BAR) word++ else {
                    maddAt[i]?.let { madd[units.size] = it }
                    if (i in geminateAt) gem += units.size
                    units += t
                    wordOf += maxOf(0, word - merge)
                }
            }
            return AyahUnits(units.toIntArray(), wordOf.toIntArray(), madd, gem)
        }
    }
}

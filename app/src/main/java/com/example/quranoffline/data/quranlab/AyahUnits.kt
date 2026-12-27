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

    /** Appends [next]; its word indices continue after this one's. */
    operator fun plus(next: AyahUnits) = AyahUnits(
        units + next.units,
        wordOf + IntArray(next.wordOf.size) { next.wordOf[it] + wordCount },
        madd + next.madd.mapKeys { it.key + units.size },
        geminate + next.geminate.map { it + units.size },
    )

    /** The units from [word] on; that word becomes word 0. */
    fun fromWord(word: Int): AyahUnits {
        val at = wordOf.indexOfFirst { it >= word }.coerceAtLeast(0)
        return AyahUnits(
            units.copyOfRange(at, units.size),
            IntArray(units.size - at) { wordOf[at + it] - word },
            madd.filterKeys { it >= at }.mapKeys { it.key - at },
            geminate.filter { it >= at }.map { it - at }.toSet(),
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

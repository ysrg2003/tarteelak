package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.TajweedReference
import com.example.quranoffline.data.QuranAyah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * `model.reference` to `AyahUnits`: the expected units of one ayah, each tagged with the app's word index, plus the
 * lengthening entries and the geminate sites the calibrated check needs.
 *
 * The madd `unit` indices and the word `offset`s count the word bars, exactly as the SDK's records do, and `AyahUnits`
 * expects them that way; the bars are dropped only when the units become a path.
 */
class ReferenceAdapter(private val reference: TajweedReference) {

    suspend fun units(ayah: QuranAyah): AyahUnits = withContext(Dispatchers.IO) {
        val madd = HashMap<Int, Madd>()
        val geminate = HashSet<Int>()
        reference.words(ayah.surah, ayah.ayah).forEach { w ->
            w.flags.forEachIndexed { i, f -> if (f.geminate) geminate += w.offset + i }
            w.madd.forEach { m ->
                madd[m.unit] = Madd(MaddClass.valueOf(m.maddClass.name), m.accepted.toSet())
            }
        }
        AyahUnits.from(reference.units(ayah.surah, ayah.ayah), ayah.words.size, madd, geminate)
    }
}

package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import com.example.quranoffline.data.QuranAyah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReferenceAdapter(private val reference: TajweedReference) {
    /** The basmala as recited before a surah: the units of 1:1, four words. */
    suspend fun basmala(): AyahUnits = withContext(Dispatchers.IO) { AyahUnits.from(reference.units(1, 1), 4) }

    suspend fun units(ayah: QuranAyah): AyahUnits = withContext(Dispatchers.IO) {
        val madd = HashMap<Int, Madd>()
        val geminate = HashSet<Int>()
        reference.words(ayah.surah, ayah.ayah).forEach { w ->
            w.flags.forEachIndexed { i, f -> if (f.geminate) geminate += w.offset + i }
            w.madd.forEach { m ->
                // unit: فهرس داخل الآية مع احتساب فواصل الكلمات
                madd[m.unit] = Madd(MaddClass.valueOf(m.maddClass.name), m.accepted.toSet())
            }
        }
        AyahUnits.from(reference.units(ayah.surah, ayah.ayah), ayah.words.size, madd, geminate)
    }
}

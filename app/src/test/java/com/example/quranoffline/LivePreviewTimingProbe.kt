package com.example.quranoffline

import com.example.quranoffline.data.PronunciationReference
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import java.io.File
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test

class LivePreviewTimingProbe {
    private fun dir() = listOf("src/main/assets/quran", "app/src/main/assets/quran", "../app/src/main/assets/quran")
        .map(::File).firstOrNull { it.isDirectory }

    private fun ayahs(raw: String): List<QuranAyah> {
        val items = JSONObject(raw).getJSONArray("ayahs")
        return (0 until items.length()).map { i ->
            val it = items.getJSONObject(i)
            val ws = it.getJSONArray("words")
            QuranAyah(it.getInt("surah"), it.getInt("ayah"), it.getString("text"), it.getString("matchText"),
                (0 until ws.length()).map { j -> val w = ws.getJSONObject(j); QuranWord(j, w.getString("text"), w.getString("matchText")) })
        }
    }

    @Test
    fun timePerPartial() {
        val d = dir(); assumeTrue(d != null)
        val ref = PronunciationReference.fromPronunciationJson(File(d!!, "pronunciation_reference.json").readText())
        val all = ayahs(File(d, "word_reference_ayahs.json").readText())
        val ayah = all.first { it.surah == 1 && it.ayah == 3 }
        val spoken = listOf("الرحمان", "الرحمان الرحيم")
        for (live in listOf(false, true)) {
            val times = ArrayList<Long>()
            repeat(5) {
                val t = RecitationProgressTracker(all, ref) // the real 6236-ayah list, as in the app
                t.update(RecitationProgressInput(spoken[0], isFinal = false, segmentCompleted = false, livePreview = live))
                repeat(60) { i ->
                    val text = spoken[i % 2]
                    val s = System.nanoTime()
                    t.update(RecitationProgressInput(text, isFinal = false, segmentCompleted = false, livePreview = live))
                    times += (System.nanoTime() - s) / 1000
                }
            }
            times.sort()
            println("TIMING live=$live n=${times.size} median_us=${times[times.size / 2]} p90_us=${times[(times.size * 9) / 10]} max_us=${times.last()}")
        }
        // cost of one 77k copy, for reference
        val words = all.flatMap { a -> a.words.map { w -> w.text } }
        val s = System.nanoTime(); repeat(60) { ArrayList(words) }; val per = (System.nanoTime() - s) / 60 / 1000
        println("TIMING listCopy words=${words.size} us_per_copy=$per")
    }
}

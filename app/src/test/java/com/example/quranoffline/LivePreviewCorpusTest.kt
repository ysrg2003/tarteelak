package com.example.quranoffline

import com.example.quranoffline.data.PronunciationReference
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationEvaluation
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.WordStatus
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Replays a streaming recognizer over the app's own Quran and pronunciation assets.
 * This is a logic test, not a recitation: the "recognizer" is a script of cumulative
 * partial results followed by a final result, so the timings of a real phone run are
 * not reproduced here. What it does show is that on real verse text the live preview
 * advances word by word before the final arrives, and that the final alignment is
 * exactly the same with the live preview on and off.
 */
class LivePreviewCorpusTest {
    private fun assetDir(): File? = listOf("src/main/assets/quran", "app/src/main/assets/quran", "../app/src/main/assets/quran")
        .map(::File).firstOrNull { it.isDirectory }

    private fun ayahsFromJson(raw: String): List<QuranAyah> {
        val items = JSONObject(raw).getJSONArray("ayahs")
        return (0 until items.length()).map { i ->
            val item = items.getJSONObject(i)
            val wordsJson = item.getJSONArray("words")
            val words = (0 until wordsJson.length()).map { j ->
                val w = wordsJson.getJSONObject(j)
                QuranWord(j, w.getString("text"), w.getString("matchText"))
            }
            QuranAyah(item.getInt("surah"), item.getInt("ayah"), item.getString("text"), item.getString("matchText"), words)
        }
    }

    private fun partial(t: String) = RecitationProgressInput(t, isFinal = false, segmentCompleted = false, livePreview = true)
    private fun plainPartial(t: String) = RecitationProgressInput(t, isFinal = false, segmentCompleted = false, livePreview = false)
    private fun final(t: String) = RecitationProgressInput(t, isFinal = true, segmentCompleted = true, livePreview = true)
    private fun plainFinal(t: String) = RecitationProgressInput(t, isFinal = true, segmentCompleted = true, livePreview = false)

    private fun spokenWords(ref: PronunciationReference, ayah: QuranAyah): List<String> =
        ayah.words.indices.map { i ->
            val w = ref.word(ayah.surah, ayah.ayah, i)
            val tokens = w?.spokenTokens?.filter(String::isNotBlank).orEmpty()
            if (tokens.isNotEmpty()) tokens.joinToString(" ") else w?.spoken?.takeIf { it.isNotBlank() } ?: ayah.words[i].matchText
        }

    @Test
    fun realVerseTextAdvancesLiveAndEndsWithTheSameFinalAlignment() {
        val dir = assetDir()
        assumeTrue(dir != null)
        val ref = PronunciationReference.fromPronunciationJson(File(dir!!, "pronunciation_reference.json").readText())
        val all = ayahsFromJson(File(dir, "word_reference_ayahs.json").readText())
        val sample = all.filter { it.surah in setOf(1, 103, 108, 110, 112, 114) }
        assumeTrue(sample.isNotEmpty())

        var ayahsChecked = 0
        var liveSteps = 0
        var mismatchedFinals = 0
        var advanceFailures = 0
        var partialAcceptedUnexpected = 0

        sample.forEach { ayah ->
            val spoken = spokenWords(ref, ayah)
            if (spoken.size != ayah.words.size) return@forEach
            // One recognizer token per word, and no disjoined-letter word: keeps the script 1:1 with the verse.
            if (spoken.any { it.isBlank() || it.contains(' ') }) return@forEach
            if (ayah.words.any { com.example.quranoffline.data.Muqattaat.pronunciationFor(it) != null }) return@forEach
            val live = RecitationProgressTracker(listOf(ayah), ref)
            val plain = RecitationProgressTracker(listOf(ayah), ref)
            val expectedStart = live.globalWordIndex(0, 0) ?: 0
            var liveSeen = -1
            for (i in spoken.indices) {
                val text = spoken.subList(0, i + 1).joinToString(" ")
                val lr = live.update(partial(text))
                val pr = plain.update(plainPartial(text))
                // A partial must never accept a word outside the verse's own positions.
                if (lr.liveWordIndex > expectedStart + ayah.words.lastIndex) partialAcceptedUnexpected++
                // The committed position must not move on a partial.
                assertEquals(0, lr.currentWordInAyah)
                assertEquals(0, pr.currentWordInAyah)
                if (lr.liveWordIndex > liveSeen) {
                    liveSeen = lr.liveWordIndex
                    liveSteps++
                }
                if (lr.liveWordIndex != expectedStart + i) advanceFailures++
            }
            val full = spoken.joinToString(" ")
            val finalLive: RecitationEvaluation = live.update(final(full)).evaluation
            val finalPlain: RecitationEvaluation = plain.update(plainFinal(full)).evaluation
            if (finalLive.words.map { it.status to it.observed } != finalPlain.words.map { it.status to it.observed }) mismatchedFinals++
            if (finalLive.words.all { it.status == WordStatus.MATCHED }) ayahsChecked++
        }

        println("CORPUS ayahs=${sample.size} fullyMatched=$ayahsChecked liveSteps=$liveSteps advanceFailures=$advanceFailures mismatchedFinals=$mismatchedFinals outOfRange=$partialAcceptedUnexpected")
        assertEquals(0, mismatchedFinals)
        assertEquals(0, partialAcceptedUnexpected)
        assertEquals(0, advanceFailures)
        assertTrue(ayahsChecked > 0)
    }

    @Test
    fun aWrongLiveWordIsCorrectedByTheFinal() {
        val dir = assetDir()
        assumeTrue(dir != null)
        val ref = PronunciationReference.fromPronunciationJson(File(dir!!, "pronunciation_reference.json").readText())
        val ayah = ayahsFromJson(File(dir, "word_reference_ayahs.json").readText())
            .first { it.surah == 112 && it.ayah == 1 }
        val spoken = spokenWords(ref, ayah)
        val live = RecitationProgressTracker(listOf(ayah), ref)
        val plain = RecitationProgressTracker(listOf(ayah), ref)
        // Live: first two words right, third misrecognized, then the final gives the correct word.
        live.update(partial(spoken[0]))
        live.update(partial(spoken[0] + " " + spoken[1]))
        val wrong = live.update(partial(spoken[0] + " " + spoken[1] + " ززز"))
        assertEquals(1, wrong.liveWordIndex) // the wrong token was not accepted
        plain.update(plainPartial(spoken[0]))
        plain.update(plainPartial(spoken[0] + " " + spoken[1]))
        plain.update(plainPartial(spoken[0] + " " + spoken[1] + " ززز"))
        val finalText = spoken.joinToString(" ")
        val a = live.update(final(finalText)).evaluation.words.map { it.status to it.observed }
        val b = plain.update(plainFinal(finalText)).evaluation.words.map { it.status to it.observed }
        assertEquals(b, a)
        assertEquals(WordStatus.MATCHED, a[0].first)
        assertEquals(WordStatus.MATCHED, a[1].first)
    }
}

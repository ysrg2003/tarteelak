package com.example.quranoffline

import com.example.quranoffline.data.PronunciationReference
import com.example.quranoffline.data.QuranAyah
import com.example.quranoffline.data.QuranWord
import com.example.quranoffline.data.RecitationProgressInput
import com.example.quranoffline.data.RecitationProgressTracker
import com.example.quranoffline.data.RecognizerForms
import com.example.quranoffline.data.WordStatus
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The variant a recogniser writes must keep being accepted across an APK update.
 *
 * The forms are built the way the device builds them: RecognizerForms.buildForms on the Quran Foundation plain
 * (imlaei) text, then RecognizerForms.applyTo, which is exactly what the startup path calls. Nothing is injected by
 * hand, so this covers the case that let the regression through the first time.
 */
class FormsSurviveUpdateTest {
    /** Quran Foundation plain text for Al-Fatiha 1:3, as api.quran.com/api/v4/quran/verses/imlaei returns it. */
    private val imlaei13 = "الرَّحْمَٰنِ الرَّحِيمِ"
    private val recognized = "الرحمن الرحيم"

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

    private fun final(t: String, live: Boolean) = RecitationProgressInput(t, isFinal = true, segmentCompleted = true, livePreview = live)
    private fun partial(t: String, live: Boolean) = RecitationProgressInput(t, isFinal = false, segmentCompleted = false, livePreview = live)

    @Test
    fun formsBuiltFromThePlainTextAcceptTheVariant() {
        val forms = RecognizerForms.buildForms(imlaei13, 2)
        assertTrue("buildForms returned null", forms != null)
        assertEquals(listOf("الرحمن", "الرحيم"), forms)
    }

    @Test
    fun variantIsMatchedOnlyWhenTheFormsAreMerged() {
        val d = dir(); assumeTrue(d != null)
        val ref = PronunciationReference.fromPronunciationJson(File(d!!, "pronunciation_reference.json").readText())
        val ayah = ayahs(File(d, "word_reference_ayahs.json").readText()).first { it.surah == 1 && it.ayah == 3 }
        val forms = RecognizerForms.buildForms(imlaei13, ayah.words.size)!!

        val bare = RecitationProgressTracker(listOf(ayah), ref)
        val bareResult = bare.update(final(recognized, live = false)).evaluation
        assertEquals(WordStatus.EXTRA_OR_UNEXPECTED, bareResult.words[0].status)

        val merged = RecognizerForms.applyTo(listOf(ayah), mapOf("1:3" to forms)).single()
        assertTrue(merged.words[0].recognizedForms.contains("الرحمن"))
        val mergedTracker = RecitationProgressTracker(listOf(merged), ref)
        val mergedResult = mergedTracker.update(final(recognized, live = false)).evaluation
        assertEquals(WordStatus.MATCHED, mergedResult.words[0].status)
        assertEquals(WordStatus.MATCHED, mergedResult.words[1].status)
    }

    @Test
    fun theLivePreviewDoesNotChangeTheFinalAlignment() {
        val d = dir(); assumeTrue(d != null)
        val ref = PronunciationReference.fromPronunciationJson(File(d!!, "pronunciation_reference.json").readText())
        val ayah = ayahs(File(d, "word_reference_ayahs.json").readText()).first { it.surah == 1 && it.ayah == 3 }
        val merged = RecognizerForms.applyTo(listOf(ayah), mapOf("1:3" to RecognizerForms.buildForms(imlaei13, ayah.words.size)!!)).single()

        fun run(live: Boolean): List<Pair<WordStatus, String?>> {
            val t = RecitationProgressTracker(listOf(merged), ref)
            t.update(partial("الرحمن", live))
            return t.update(final(recognized, live)).evaluation.words.map { it.status to it.observed }
        }
        assertEquals(run(false), run(true))
        assertEquals(WordStatus.MATCHED, run(true)[0].first)
    }

    @Test
    fun theSavedCopySurvivesACacheRebuild() {
        val tmp = File.createTempFile("applied", ".json")
        tmp.deleteOnExit()
        val forms = mapOf("1:3" to listOf("الرحمن", "الرحيم"))
        RecognizerForms.saveApplied(tmp, forms)
        // The parsed cache is rebuilt on every update; the saved copy is a separate file and is unaffected.
        assertFalse(tmp.parentFile?.name == "parsed_cache")
        val read = RecognizerForms.readApplied(tmp, mapOf("1:3" to 2))
        assertEquals(forms, read)
        // A changed word count is dropped rather than misaligned.
        assertTrue(RecognizerForms.readApplied(tmp, mapOf("1:3" to 3)).isEmpty())
        // An ayah with no saved entry keeps none.
        assertTrue(RecognizerForms.readApplied(tmp, mapOf("1:4" to 2)).isEmpty())
    }
}

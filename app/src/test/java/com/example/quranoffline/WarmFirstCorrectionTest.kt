package com.example.quranoffline

import com.example.quranoffline.data.AudioPackStore
import com.example.quranoffline.data.Reciters
import com.example.quranoffline.data.ReferenceTimingRepository
import com.example.quranoffline.data.TimingSegment
import com.example.quranoffline.data.WordTimingRepository
import com.example.quranoffline.data.WordTimingRepository.Seg
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v26: the first correction of a session must not wait for the network.
 *
 * Measured before the fix: the first correction of a session paid two fetches the later ones never paid. The surah's
 * timings were downloaded again in every session, because the timings file was written only when the surah's audio was
 * downloaded; and the ayah's own mp3 was downloaded whole the first time a correction landed on that ayah, because the
 * word clip is cut from that file. These tests hold the two halves of the fix: the timings are kept on disk without
 * audio, and a warmed surah is settled, so the correction path takes the file branch instead of the network branch.
 */
class WarmFirstCorrectionTest {
    private fun store(): AudioPackStore =
        AudioPackStore(Files.createTempDirectory("packs").toFile().also { it.mkdirs() })

    @Test
    fun timingsAreKeptWithoutDownloadedAudio() {
        val s = store()
        val map = mapOf(1 to listOf(Seg(1, 0, 900), Seg(2, 900, 2100)), 2 to listOf(Seg(1, 0, 400)))
        assertEquals("the pack has no audio for this surah", 0, s.surahCount(108))
        WordTimingRepository.save(s, 108, map)
        assertTrue("timings must be kept with no audio in the pack", s.timingsFile(108).isFile)
        assertEquals(map, WordTimingRepository.surahMap(s, Reciters.DEFAULT_ID, 108))
    }

    @Test
    fun savedTimingsAreReadWithoutAFetch() {
        val s = store()
        val map = (1..286).associateWith { a -> (1..20).map { w -> Seg(w, (w - 1) * 400, w * 400) } }
        WordTimingRepository.save(s, 101, map)
        val started = System.nanoTime()
        val read = WordTimingRepository.surahMap(s, Reciters.DEFAULT_ID, 101)
        val ms = (System.nanoTime() - started) / 1_000_000
        println("WARM: read of a saved 286-ayah surah took ${ms}ms")
        assertEquals(map, read)
        // No network fetch can finish this fast: this is the file branch the warm-up puts the first correction on.
        assertTrue("reading the saved surah took ${ms}ms", ms < 300)
    }

    @Test
    fun warmedSurahIsSettledSoTheCorrectionSkipsTheFetch() {
        val repo = ReferenceTimingRepository()
        assertFalse(repo.isSettled(96))
        repo.putSurah(Reciters.DEFAULT_ID, 96, mapOf(1 to listOf(TimingSegment(1, 2, 0, 900))))
        assertTrue("a warmed surah must not be fetched again", repo.isSettled(96))
        assertEquals(listOf(TimingSegment(1, 2, 0, 900)), repo.forAyah(96, 1))
    }

    @Test
    fun aFailedLoadIsNotAvailabilityButIsNotRetriedAtOnceEither() {
        val repo = ReferenceTimingRepository()
        repo.putSurah(Reciters.DEFAULT_ID, 36, null)
        // A failed attempt is not a loaded surah. Reading it as availability is what let a missing timing reach the
        // page as a red word, so `isSettled` says loaded and nothing else.
        assertFalse("a failed attempt is not a loaded surah", repo.isSettled(36))
        assertTrue("a failed attempt must not be retried at once", repo.recentlyFailed(36))
        assertFalse("but it must be retried after 30 s", repo.recentlyFailed(36, System.currentTimeMillis() + 30_001))
    }
}

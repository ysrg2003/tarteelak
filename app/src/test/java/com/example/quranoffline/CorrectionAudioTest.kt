package com.example.quranoffline

import com.example.quranoffline.data.correctionAudioFor
import com.example.quranoffline.data.correctionAudioForAyah
import com.example.quranoffline.data.correctionAudioKey
import com.example.quranoffline.data.warmCorrectionAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The correction's first sound: a recording on the device plays the word from its own timing window, so nothing is
 * fetched and nothing is resolved while he waits. The word reference is the last resort, and it is the only path that
 * costs an API call and an mp3 fetch per correction.
 */
class CorrectionAudioTest {

    private val wordReference = "quranapi://word/1/1/2?count=4&text=%D8%A7%D9%84%D9%84%D9%87"

    @Test
    fun aLocalRecordingWinsOverTheWordReference() {
        val audio = correctionAudioFor(wordReference, localAyahPath = "/data/audio/001001.mp3", bundledAssetPath = null)
        assertEquals("/data/audio/001001.mp3", audio.source)
        assertNull("a file needs no asset path", audio.assetPath)
        assertTrue("the word's own window is played from it", audio.wordWindow)
    }

    @Test
    fun aBundledRecordingIsUsedWhenNothingIsDownloaded() {
        val audio = correctionAudioFor(wordReference, localAyahPath = null, bundledAssetPath = "quran/audio/husary_aac/001001.m4a")
        assertEquals("", audio.source)
        assertEquals("quran/audio/husary_aac/001001.m4a", audio.assetPath)
        assertTrue(audio.wordWindow)
    }

    @Test
    fun theWordReferenceIsTheLastResort() {
        val audio = correctionAudioFor(wordReference, localAyahPath = null, bundledAssetPath = null)
        assertEquals(wordReference, audio.source)
        assertNull(audio.assetPath)
        assertFalse("a word clip is played whole, not windowed", audio.wordWindow)
    }

    /**
     * The player is only reused when the recording prepared when he entered the ayah is literally the recording the
     * correction asks for. The two are chosen in different places, so this is the test that keeps them honest: the same
     * ayah must produce the same key on both sides, and another ayah must not.
     */
    @Test
    fun thePlayerPreparedForAnAyahIsTheOneTheCorrectionAsksFor() {
        val bundled = "quran/audio/husary_aac/001001.m4a"
        val warm = warmCorrectionAudio(localAyahPath = null, bundledAssetPath = bundled)
        val play = correctionAudioForAyah(wordReference, wholeAyahSource = "", bundledAssetPath = bundled)
        assertEquals(
            "the prepared player must be the one the correction plays",
            correctionAudioKey(warm.source, warm.assetPath),
            correctionAudioKey(play.source, play.assetPath),
        )
        assertTrue("a bundled recording is played as a window", play.wordWindow)

        val otherAyah = correctionAudioForAyah(
            wordReference,
            wholeAyahSource = "",
            bundledAssetPath = "quran/audio/husary_aac/001002.m4a",
        )
        assertNotEquals(
            "another ayah must never reuse this player",
            correctionAudioKey(warm.source, warm.assetPath),
            correctionAudioKey(otherAyah.source, otherAyah.assetPath),
        )
    }

    @Test
    fun thePlayerPreparedFromADownloadedFileIsTheOneTheCorrectionAsksFor() {
        val path = "/data/user/0/com.tarteelak/files/audio/001001.mp3"
        val warm = warmCorrectionAudio(localAyahPath = path, bundledAssetPath = null)
        val play = correctionAudioForAyah(wordReference, wholeAyahSource = path, bundledAssetPath = null)
        assertEquals(
            correctionAudioKey(warm.source, warm.assetPath),
            correctionAudioKey(play.source, play.assetPath),
        )

        val otherPath = "/data/user/0/com.tarteelak/files/audio/001002.mp3"
        val otherAyah = correctionAudioForAyah(wordReference, wholeAyahSource = otherPath, bundledAssetPath = null)
        assertNotEquals(
            correctionAudioKey(warm.source, warm.assetPath),
            correctionAudioKey(otherAyah.source, otherAyah.assetPath),
        )
    }

    /**
     * With nothing on the device there is nothing to prepare, and the correction falls to the word reference. The test
     * says so, so nobody reads a missing prepared player as a broken one.
     */
    @Test
    fun withNothingOnTheDeviceThereIsNothingToPrepare() {
        val warm = warmCorrectionAudio(localAyahPath = null, bundledAssetPath = null)
        assertEquals("", warm.source)
        assertNull(warm.assetPath)

        val play = correctionAudioForAyah(
            wordReference,
            wholeAyahSource = "https://audio.example.invalid/001001.mp3",
            bundledAssetPath = null,
        )
        assertEquals(wordReference, play.source)
        assertFalse("a one-word clip is played whole", play.wordWindow)
    }
}

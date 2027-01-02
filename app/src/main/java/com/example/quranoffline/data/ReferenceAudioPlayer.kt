package com.example.quranoffline.data

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

/** A contiguous reference segment in milliseconds from the selected reciter's ayah audio. */
data class TimingSegment(
    val wordStart: Int,
    val wordEnd: Int,
    val startMs: Int,
    val endMs: Int,
)

private const val AUTOMATIC_EDGE_GUARD_MS = 120

/**
 * Expands a word clip only into measured inter-word silence. It cannot cross a
 * neighbouring canonical segment, so the correction remains one word.
 */
internal fun TimingSegment.withCorrectionPadding(
    settings: CorrectionSettings,
    previousWord: TimingSegment? = null,
    nextWord: TimingSegment? = null,
): TimingSegment {
    val safeBeforeGap = previousWord?.let { (startMs - it.endMs).coerceAtLeast(0) } ?: 0
    val safeAfterGap = nextWord?.let { (it.startMs - endMs).coerceAtLeast(0) } ?: 0
    val requestedBefore = settings.clipPaddingBeforeMs + (safeBeforeGap / 2).coerceAtMost(AUTOMATIC_EDGE_GUARD_MS)
    val requestedAfter = settings.clipPaddingAfterMs + (safeAfterGap / 2).coerceAtMost(AUTOMATIC_EDGE_GUARD_MS)
    val actualBefore = if (previousWord == null) requestedBefore else requestedBefore.coerceAtMost(safeBeforeGap)
    val actualAfter = if (nextWord == null) requestedAfter else requestedAfter.coerceAtMost(safeAfterGap)
    return copy(
        startMs = (startMs - actualBefore).coerceAtLeast(0),
        endMs = endMs + actualAfter,
    )
}

/**
 * Word timings of the current reciter's own ayah audio, taken from the Quran Foundation API segments
 * (WordTimingRepository). Nothing is bundled in the APK. Filled per surah before playback or correction.
 */
class ReferenceTimingRepository {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<TimingSegment>>()
    private val settled = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun key(reciterId: Int, surah: Int) = "$reciterId:$surah"

    fun forAyah(surah: Int, ayah: Int): List<TimingSegment> =
        cache["${Reciters.currentId}:$surah:$ayah"].orEmpty()

    /**
     * True only when this surah was actually loaded for the current reciter. A failed attempt is not availability: it is
     * [recentlyFailed], which exists to stop a retry loop and must never be read as "the timings are here".
     */
    fun isSettled(surah: Int): Boolean = settled[key(Reciters.currentId, surah)] == Long.MAX_VALUE

    /** True when an attempt was made and failed less than 30 s ago, so a second attempt is not started yet. */
    fun recentlyFailed(surah: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val t = settled[key(Reciters.currentId, surah)] ?: return false
        return t != Long.MAX_VALUE && nowMs - t < 30_000L
    }

    fun putSurah(reciterId: Int, surah: Int, perAyah: Map<Int, List<TimingSegment>>?, nowMs: Long = System.currentTimeMillis()) {
        if (perAyah != null) perAyah.forEach { (ayah, segs) -> cache["$reciterId:$surah:$ayah"] = segs }
        settled[key(reciterId, surah)] = if (perAyah != null) Long.MAX_VALUE else nowMs
    }

    companion object {
        /**
         * One window per canonical word, in order. The first segment for a word position wins, segments past the last
         * word (ayah marker) are ignored, and a word with no segment takes the gap between its neighbours or, at the
         * end of the ayah, a window as long as the previous one. Empty only when nothing usable is left (v16: a single
         * missing word no longer drops the whole ayah, which QF does in a few ayahs around a pause mark).
         */
        fun fromSegments(segs: List<WordTimingRepository.Seg>, wordCount: Int): List<TimingSegment> {
            if (wordCount <= 0) return emptyList()
            val byPos = HashMap<Int, WordTimingRepository.Seg>()
            for (s in segs) if (s.wordPos in 1..wordCount && s.endMs > s.startMs) byPos.putIfAbsent(s.wordPos, s)
            if (byPos.isEmpty()) return emptyList()
            val out = ArrayList<TimingSegment>(wordCount)
            var prevEnd = 0
            var prevDur = 0
            for (pos in 1..wordCount) {
                val s = byPos[pos]
                if (s != null) {
                    out += TimingSegment(pos - 1, pos, s.startMs, s.endMs)
                    prevEnd = s.endMs; prevDur = s.endMs - s.startMs
                } else {
                    val next = (pos + 1..wordCount).firstNotNullOfOrNull { byPos[it] }
                    val end = when {
                        next != null && next.startMs > prevEnd -> next.startMs
                        prevDur > 0 -> prevEnd + prevDur
                        else -> prevEnd
                    }
                    out += TimingSegment(pos - 1, pos, prevEnd, end)
                    prevEnd = end
                }
            }
            return out
        }
    }
}

/** Plays a local file or streams a public URL without persisting the streamed media. */
class ReferenceAudioPlayer(private val context: Context) {
    init { Reciters.ensureLoaded(context) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val audioWorker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var audioTask:java.util.concurrent.Future<*>?=null
    @Volatile private var audioGeneration=0L
    private var assetDescriptor: AssetFileDescriptor? = null
    private var stopRunnable: Runnable? = null
    /**
     * One prepared player, kept for the recording it was prepared for. A correction that asks for the same recording
     * seeks and starts instead of building a player again, which is the cost he feels as a delay before the sound on
     * every mistake. The key is the source and its asset path together, so a player prepared for one ayah can never be
     * used for another: a different key releases it first.
     */
    private var warm: Pair<String, MediaPlayer>? = null
    private var nextSequenceRunnable: Runnable? = null

    fun playLocalFile(filePath: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(filePath, startMs, endMs, onFinished)

    fun playRemoteUrl(url: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(url, startMs, endMs, onFinished)

    fun playWord(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit = {}) =
        playDataSource(source, startMs, endMs, onFinished)

    /**
     * Plays a correction according to the user policy. A whole-ayah request is
     * represented by the first-error word followed by the complete ayah when
     * that option is enabled; a word-only request seeks only the first-word
     * window in the ayah source. If firstWordSource is a physical one-word
     * file, it may be different from source and is played without seeking.
     */
    fun playCorrection(
        source: String,
        firstWord: TimingSegment,
        previousWord: TimingSegment? = null,
        nextWord: TimingSegment? = null,
        wholeAyah: TimingSegment?,
        settings: CorrectionSettings,
        firstWordSource: String = source,
        wholeAyahSource: String = source,
        firstWordAssetPath: String? = null,
        wholeAyahAssetPath: String? = null,
        // Whether the first-word sound is a window cut out of the ayah's recording. A one-word clip is played whole,
        // so its own duration decides the sound, never the ayah's timings.
        firstWordWindowed: Boolean = firstWordSource == source,
        onWholeAyahStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
    ) {
        val normalized = settings.normalized()
        val items = buildList {
            if (wholeAyah == null) {
                repeat(normalized.wordRepeatCount) {
                    val segment = firstWord.takeIf { firstWordWindowed }?.withCorrectionPadding(normalized, previousWord, nextWord)
                    add(PlaybackItem(firstWordSource, segment, isWholeAyah = false, assetPath = firstWordAssetPath, fallbackSource = source.takeIf { firstWordSource != source }, fallbackSegment = firstWord.withCorrectionPadding(normalized, previousWord, nextWord)))
                }
            } else {
                if (normalized.playFirstErrorBeforeWholeAyah) {
                    repeat(normalized.wordRepeatCount) {
                        add(
                            PlaybackItem(
                                firstWordSource,
                                firstWord.takeIf { firstWordWindowed }?.withCorrectionPadding(normalized, previousWord, nextWord),
                                isWholeAyah = false,
                                assetPath = firstWordAssetPath,
                                fallbackSource = source.takeIf { firstWordSource != source },
                                fallbackSegment = firstWord.withCorrectionPadding(normalized, previousWord, nextWord),
                            ),
                        )
                    }
                }
                repeat(normalized.wholeAyahRepeatCount) {
                    add(PlaybackItem(wholeAyahSource, if(wholeAyahAssetPath==null)null else wholeAyah.withCorrectionPadding(normalized), isWholeAyah = true, assetPath = wholeAyahAssetPath))
                }
            }
        }
        playSequence(items, normalized.pauseBetweenPartsMs, onWholeAyahStarted, onFinished)
    }

    /** Backward-compatible default policy used by older callers and tests. */
    fun playWordThenWholeAyah(
        source: String,
        firstWord: TimingSegment,
        wholeAyah: TimingSegment,
        onWholeAyahStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
        ) = playCorrection(
        source = source,
        firstWord = firstWord,
        wholeAyah = wholeAyah,
        settings = CorrectionSettings.DEFAULTS,
        onWholeAyahStarted = onWholeAyahStarted,
        onFinished = onFinished,
    )

    data class QueueItem(
        val source: String,
        val startMs: Int,
        val endMs: Int,
        val key: String,
        val assetPath: String? = null,
    )

    /** Plays a cancellable sequence; it owns no background service and stops on stop(). */
    fun playQueue(
        items: List<QueueItem>,
        pauseBetweenMs: Int = 180,
        onItemStarted: (String) -> Unit = {},
        onFinished: () -> Unit = {},
    ) {
        stop()
        if (items.isEmpty()) { onFinished(); return }
        var index = 0
        fun next() {
            if (index >= items.size) { onFinished(); return }
            val item = items[index++]
            onItemStarted(item.key)
            playDataSource(item.source, item.assetPath, if(item.assetPath==null)null else TimingSegment(0, 0, item.startMs, item.endMs)) {
                if (index < items.size && pauseBetweenMs > 0) {
                    val nextRun = Runnable { nextSequenceRunnable = null; next() }
                    nextSequenceRunnable = nextRun
                    mainHandler.postDelayed(nextRun, pauseBetweenMs.toLong())
                } else next()
            }
        }
        next()
    }

    @Volatile var lastAudioError: String? = null
    private data class PlaybackItem(
        val source: String,
        val segment: TimingSegment?,
        val isWholeAyah: Boolean,
        val assetPath: String? = null,
        val fallbackSource: String? = null,
        val fallbackSegment: TimingSegment? = null,
    )

    private fun playSequence(
        items: List<PlaybackItem>,
        pauseBetweenPartsMs: Int,
        onWholeAyahStarted: () -> Unit,
        onFinished: () -> Unit,
    ) {
        if (items.isEmpty()) {
            onFinished()
            return
        }
        var index = 0
        fun playNext() {
            if (index >= items.size) {
                onFinished()
                return
            }
            val item = items[index++]
            if (item.isWholeAyah) onWholeAyahStarted()
            val after: () -> Unit = {
                if (index < items.size && pauseBetweenPartsMs > 0) {
                    val delayedNext = Runnable {
                        nextSequenceRunnable = null
                        playNext()
                    }
                    nextSequenceRunnable = delayedNext
                    mainHandler.postDelayed(delayedNext, pauseBetweenPartsMs.toLong())
                } else {
                    playNext()
                }
            }
            val fb: (() -> Unit)? = item.fallbackSource?.let { fs -> { playDataSource(fs, null, item.fallbackSegment, after) } }
            playDataSourceFb(item.source, item.assetPath, item.segment, fb, after)
        }
        playNext()
    }

    private fun playDataSource(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit) =
        playDataSource(source, null, TimingSegment(0, 0, startMs, endMs), onFinished)

    private fun playDataSource(source: String, assetPath: String?, segment: TimingSegment?, onFinished: () -> Unit) =
        playDataSourceFb(source, assetPath, segment, null, onFinished)

    private fun playDataSourceFb(
        source: String,
        assetPath: String?,
        segment: TimingSegment?,
        fallback: (() -> Unit)?,
        onFinished: () -> Unit,
    ) {
        cancelPlayback()
        val ticket=audioGeneration
        if(assetPath!=null){
            // A recording that ships with the app is on the device: nothing to resolve and nothing to fetch.
            playResolvedDataSource(source,assetPath,segment,onFinished)
            return
        }
        if(QuranComAudio.isReference(source)){
            // Optional offline pack: a complete private local file wins; otherwise stream as in v11.
            (localAyahFile(source)?:localWordFile(source))?.let{playResolvedDataSource(it.absolutePath,null,null,onFinished);return}
            audioTask=audioWorker.submit{
                val resolved=runCatching{QuranComAudio.resolve(source)}
                mainHandler.post{if(ticket==audioGeneration){resolved.onSuccess{url->
                    // API ayah files and physical word files are played completely.
                    // Old estimated offsets never apply to a different recording.
                    playResolvedDataSource(url,null,null,onFinished,ayahFallback(source,onFinished)?:fallback)
                }.onFailure{e->
                    // v25.18: log the exact reason (class, message, source reference) and fall back to the ayah-file clip when one is available.
                    val why="${e.javaClass.simpleName}: ${e.message?.take(160)} src=${source.substringBefore('?')}"
                    android.util.Log.e("QuranAudio","audio resolve failed $why")
                    lastAudioError=why
                    if(fallback!=null){android.widget.Toast.makeText(context,"تعذر صوت الكلمة المستقل؛ يُشغَّل مقطعها من ملف الآية. ($why)",android.widget.Toast.LENGTH_LONG).show();fallback()}
                    else{android.widget.Toast.makeText(context,"الصوت غير متاح الآن. تحقق من الإنترنت وحاول مجددًا.",android.widget.Toast.LENGTH_LONG).show();onFinished()}}}}
            }
            return
        }
        playResolvedDataSource(source,assetPath,segment,onFinished)
    }

    /** v18: an ayah played from the built-in direct URL falls back to the Quran Foundation metadata API once, then stops with a clear message. */
    private fun ayahFallback(source:String,onFinished:()->Unit):(() -> Unit)? = runCatching{
        val u=java.net.URI(source)
        if(u.host!="ayah") null else ({ retryAyahViaApi(source,onFinished) })
    }.getOrNull()

    private fun retryAyahViaApi(source:String,onFinished:()->Unit){
        audioTask=audioWorker.submit{
            val r=runCatching{QuranComAudio.resolveViaApi(source)}
            mainHandler.post{
                r.onSuccess{url->playResolvedDataSource(url,null,null,onFinished)}
                 .onFailure{e->
                    lastAudioError="${e.javaClass.simpleName}: ${e.message?.take(160)}"
                    android.util.Log.e("QuranAudio","api fallback failed $lastAudioError")
                    android.widget.Toast.makeText(context,"الصوت غير متاح الآن. تحقق من الإنترنت وحاول مجددًا.",android.widget.Toast.LENGTH_LONG).show()
                    onFinished()
                 }
            }
        }
    }

    private fun localWordFile(source:String):java.io.File?=runCatching{
        val u=java.net.URI(source);if(u.host!="word")return null
        val p=u.path.trim('/').split('/')
        val q=u.rawQuery.split("&").associate{val kv=it.split("=",limit=2);kv[0] to java.net.URLDecoder.decode(kv[1],"UTF-8")}
        WordPackStore(context).localWord(p[0].toInt(),p[1].toInt(),p[2].toInt(),q.getValue("count").toInt(),QuranComAudio.normalized(q.getValue("text")))
    }.getOrNull()

    private fun localAyahFile(source:String):java.io.File?=runCatching{
        val u=java.net.URI(source);if(u.host!="ayah")return null
        val p=u.path.trim('/').split('/');AudioPackStore(context, Reciters.currentId).localAyah(p[0].toInt(),p[1].toInt())
    }.getOrNull()

    private fun playResolvedDataSource(source:String,assetPath:String?,segment:TimingSegment?,onFinished:()->Unit,onError:(()->Unit)?=null){
        val key = correctionAudioKey(source, assetPath)
        // A recording that is on the device can be kept prepared between corrections; a streamed clip cannot.
        val parkable = assetPath != null || source.startsWith("/")
        val reused = warm?.takeIf { it.first == key }?.second
        if (reused != null) {
            // Prepared when the reciter entered this ayah: seek and start, nothing to build and nothing to fetch.
            warm = null
            player = reused
            // A kept player carries the listeners of the play it was parked after; replace them, so a failure now ends
            // this correction instead of reporting the previous one and leaving the correction playing forever.
            reused.setOnCompletionListener(null)
            reused.setOnErrorListener { failed, what, extra ->
                android.util.Log.e("QuranAudio", "kept player error what=$what extra=$extra src=${source.substringBefore('?')}")
                lastAudioError = "kept player what=$what extra=$extra src=${source.substringBefore('?')}"
                if (player === failed) player = null
                stopRunnable = null
                runCatching { failed.release() }
                onFinished()
                true
            }
            val started = runCatching { startSegment(reused, segment, key, parkable, {}, onFinished) }.isSuccess
            if (started) return
            runCatching { reused.release() }
            player = null
        }
        val mediaPlayer = MediaPlayer()
        try {
            val openedDescriptor = assetPath?.let { context.assets.openFd(it) }
            assetDescriptor = openedDescriptor
            val closeDescriptor = {
                openedDescriptor?.close()
                if (assetDescriptor === openedDescriptor) assetDescriptor = null
            }
            if (openedDescriptor != null) {
                val descriptor = openedDescriptor
                mediaPlayer.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
            } else {
                mediaPlayer.setDataSource(source)
            }
            val preparedFlag = BooleanArray(1)
            mediaPlayer.setOnPreparedListener { prepared ->
                preparedFlag[0] = true
                if (player !== prepared) {
                    runCatching { prepared.release() }
                    closeDescriptor()
                    return@setOnPreparedListener
                }
                if (segment == null) {
                    prepared.setOnCompletionListener {
                        if (player === prepared) {
                            player = null
                            stopRunnable = null
                            prepared.setOnCompletionListener(null)
                            parkOrRelease(prepared, key, parkable, closeDescriptor)
                            onFinished()
                        }
                    }
                    prepared.start()
                    return@setOnPreparedListener
                }
                startSegment(prepared, segment, key, parkable, closeDescriptor, onFinished)
            }
            mediaPlayer.setOnErrorListener { _, what, extra ->
                android.util.Log.e("QuranAudio", "MediaPlayer error what=$what extra=$extra src=${source.substringBefore('?')}")
                lastAudioError = "MediaPlayer what=$what extra=$extra src=${source.substringBefore('?')}"
                if (player === mediaPlayer) player = null
                stopRunnable = null
                mediaPlayer.release()
                closeDescriptor()
                if (onError != null) onError() else onFinished()
                true
            }
            player = mediaPlayer
            if (onError != null) {
                // v25.19: a word clip that does not become ready in 6 s is abandoned and the ayah-file clip plays instead.
                val wd = Runnable {
                    if (player === mediaPlayer && !preparedFlag[0]) {
                        android.util.Log.e("QuranAudio", "word clip not ready in 6 s src=${source.substringBefore('?')}")
                        lastAudioError = "timeout 6s src=${source.substringBefore('?')}"
                        player = null; stopRunnable = null
                        runCatching { mediaPlayer.release() }
                        closeDescriptor()
                        onError()
                    }
                }
                mainHandler.postDelayed(wd, 6000)
            }
            mediaPlayer.prepareAsync()
        } catch (_: Throwable) {
            mediaPlayer.release()
            assetDescriptor?.close()
            assetDescriptor = null
            onFinished()
        }
    }

    /**
     * Plays one word window of a prepared player.
     *
     * At the end of the window the player is paused and kept, not released: the next correction in the same ayah seeks
     * and starts instead of paying for prepare again, which is the wait he feels before every correction. A recording
     * that differs from the kept one releases it first, so a player prepared for one ayah is never used for another.
     *
     * SEEK_CLOSEST stays, deliberately: the previous-sync seek the older code used can land on the word before the one
     * asked for, and playing the wrong word is worse than a few milliseconds of decode.
     */
    private fun startSegment(
        prepared: MediaPlayer,
        segment: TimingSegment?,
        key: String,
        canPark: Boolean,
        closeDescriptor: () -> Unit,
        onFinished: () -> Unit,
    ) {
        val durationMs = prepared.duration.coerceAtLeast(1)
        val rawStart = segment?.startMs?.coerceAtLeast(0) ?: 0
        val rawEnd = segment?.endMs?.coerceAtLeast(0) ?: durationMs
        // QUL timestamps are integer millisecond cues and a transcoded AAC container can be a few milliseconds shorter
        // than the MP3 source. Clamp both bounds to the prepared file so a stale end cue cannot schedule a late stop.
        val safeStart = minOf(rawStart, rawEnd, (durationMs - 1).coerceAtLeast(0))
        val safeEnd = minOf(durationMs, maxOf(rawStart, rawEnd, safeStart + 80))
        if (safeEnd <= safeStart) {
            runCatching { prepared.release() }
            closeDescriptor()
            player = null
            onFinished()
            return
        }
        prepared.seekTo(safeStart.toLong(), MediaPlayer.SEEK_CLOSEST)
        prepared.start()
        val stop = Runnable {
            if (player === prepared) {
                player = null
                stopRunnable = null
                parkOrRelease(prepared, key, canPark, closeDescriptor)
                onFinished()
            }
        }
        stopRunnable = stop
        mainHandler.postDelayed(stop, (safeEnd - safeStart).toLong() + 80L)
    }

    /**
     * Keeps a finished recording prepared for the next correction in the same ayah, or releases it.
     *
     * This is what makes the second and third mistakes in an ayah cost what the first one costs: the recording is
     * opened and prepared once per ayah, not once per correction. The descriptor may be closed because MediaPlayer
     * duplicates the file descriptor when it is handed one, and a player prepared from an asset plays after the
     * AssetFileDescriptor is closed.
     */
    private fun parkOrRelease(prepared: MediaPlayer, key: String, canPark: Boolean, closeDescriptor: () -> Unit) {
        val parked = canPark && runCatching { prepared.pause() }.isSuccess
        if (parked) {
            releaseWarm()
            warm = key to prepared
        } else {
            runCatching { prepared.release() }
        }
        closeDescriptor()
    }

    /** v25.9: playback position of the current ayah file in ms, or -1 when nothing is playing. */
    fun positionMs(): Int = runCatching { player?.takeIf { it.isPlaying }?.currentPosition }.getOrNull() ?: -1

    /**
     * Prepares the player for this recording before it is needed. Called when the reciter enters an ayah, so the first
     * mistake in it finds a player that is already prepared; the rest of the ayah reuses it.
     */
    fun prepareCorrectionSource(source: String, assetPath: String?) {
        if (source.isEmpty() && assetPath == null) return
        val key = correctionAudioKey(source, assetPath)
        if (warm?.first == key) return
        releaseWarm()
        val prepared = MediaPlayer()
        try {
            if (assetPath != null) {
                val descriptor = context.assets.openFd(assetPath)
                prepared.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                descriptor.close()
            } else {
                prepared.setDataSource(source)
            }
            prepared.setOnErrorListener { failed, _, _ ->
                if (warm?.second === failed) warm = null
                runCatching { failed.release() }
                true
            }
            warm = key to prepared
            prepared.prepareAsync()
        } catch (_: Throwable) {
            runCatching { prepared.release() }
            warm = null
        }
    }

    private fun releaseWarm() {
        warm?.second?.let { runCatching { it.release() } }
        warm = null
    }

    fun stop() {
        cancelPlayback()
        releaseWarm()
    }

    /**
     * Stops the sound that is playing but keeps the player prepared for the recording it belongs to. Called when one
     * part of a correction hands over to the next, which must not pay for opening and preparing the ayah again.
     */
    private fun cancelPlayback() {
        audioGeneration++;audioTask?.cancel(true);audioTask=null
        stopRunnable?.let(mainHandler::removeCallbacks)
        stopRunnable = null
        nextSequenceRunnable?.let(mainHandler::removeCallbacks)
        nextSequenceRunnable = null
        player?.let { active ->
            try { if (active.isPlaying) active.stop() } catch (_: IllegalStateException) { }
            active.release()
        }
        assetDescriptor?.close()
        assetDescriptor = null
        player = null
    }
}

/**
 * Where a correction's first sound comes from.
 *
 * A recording of the ayah that is already on the device plays the word from its own timing window: no API round-trip,
 * no stream, and the sound arrives with the red mark instead of after it. The word reference — an API resolve followed
 * by an mp3 fetch — is the last resort, for when no recording of this ayah is on the device at all.
 */
data class CorrectionAudio(val source: String, val assetPath: String?, val wordWindow: Boolean)

/**
 * Whether a correction has a sound to play at all.
 *
 * A correction that cannot play must not pause the take: the word is marked exactly as it is marked when there is
 * sound, the barrier opens at that word, and the recitation goes on. Pausing first and discovering afterwards that
 * there was nothing to play is what stranded the take, so this is asked before anything is paused.
 */
fun correctionCanPlay(
    timingsSettled: Boolean,
    hasWordSegment: Boolean,
    hasPlayableSource: Boolean,
): Boolean = timingsSettled && hasWordSegment && hasPlayableSource

/**
 * The identity of a recording as the player sees it. The preparing side and the playing side must build this the same
 * way for the same recording, or a prepared player is never reused and the delay comes back without anything failing;
 * that is why both sides call this and why a test holds them equal.
 */
fun correctionAudioKey(source: String, assetPath: String?): String = "$source|${assetPath ?: ""}"

/**
 * What to prepare when the reciter enters an ayah: the same choice the correction makes, in the same order, so the
 * prepared player is always the one the correction will ask for. An empty source with no asset path means there is
 * nothing on the device to prepare, and the correction will have to resolve the word reference when the time comes.
 */
fun warmCorrectionAudio(localAyahPath: String?, bundledAssetPath: String?): CorrectionAudio =
    correctionAudioFor("", localAyahPath, bundledAssetPath)

/**
 * The recording a correction will play from, given the ayah-level source the page handed it: a path on the device is a
 * recording of this ayah, anything else (a reference, a stream URL, nothing) is not. The warming side asks
 * [warmCorrectionAudio] the same question, and the two must agree or the prepared player is never the one played.
 */
fun correctionAudioForAyah(
    wordReference: String,
    wholeAyahSource: String?,
    bundledAssetPath: String?,
): CorrectionAudio = correctionAudioFor(
    wordReference,
    wholeAyahSource?.takeIf { it.startsWith("/") },
    bundledAssetPath,
)

fun correctionAudioFor(
    wordReference: String,
    localAyahPath: String?,
    bundledAssetPath: String?,
): CorrectionAudio = when {
    localAyahPath != null -> CorrectionAudio(localAyahPath, null, wordWindow = true)
    bundledAssetPath != null -> CorrectionAudio("", bundledAssetPath, wordWindow = true)
    else -> CorrectionAudio(wordReference, null, wordWindow = false)
}

/** What a path that needs a surah's word timings should do next. */
enum class TimingGate {
    /** The timings are loaded: go on. */
    PROCEED,

    /** Nothing is loaded and nothing failed: fetch, then go on. */
    LOAD,

    /** Nothing is loaded and the last attempt failed: report, and do not re-enter the caller. */
    REPORT,
}

/**
 * The decision in front of every timing-dependent path, in one place. [REPORT] is the case that used to re-enter the
 * caller: with a failed load the fetch list was empty, the "then" was called straight away, and the caller asked again —
 * unbounded recursion that ended the app with a StackOverflowError the moment a correction was due with no timings on
 * the device. Now a recorded failure reports instead of proceeding, so the path simply does not play.
 */
fun timingGate(
    surahs: Collection<Int>,
    isSettled: (Int) -> Boolean,
    recentlyFailed: (Int) -> Boolean,
): TimingGate {
    if (surahs.isEmpty()) return TimingGate.PROCEED
    if (surahs.any { !isSettled(it) && !recentlyFailed(it) }) return TimingGate.LOAD
    return if (surahs.all { isSettled(it) }) TimingGate.PROCEED else TimingGate.REPORT
}

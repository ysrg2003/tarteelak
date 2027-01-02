package com.example.quranoffline.data

import java.util.UUID

/** Stable input from either the online recognizer or a local recognizer. */
data class RecitationProgressInput(
    val transcript: String,
    val isFinal: Boolean,
    val segmentCompleted: Boolean,
    /** The recognizer ended an utterance: a trailing token that is only the start of the expected word is judged now (v25.6). */
    val endOfUtterance: Boolean = false,
    /** Live per-word preview on partial results. Read-only: never changes committed state; the final pass decides. Off by default (opening-basmala tracker, tests). */
    val livePreview: Boolean = false,
)

enum class CorrectionKind {
    WRONG_WORD,
    SKIPPED_WORD,
    FIRST_WORD_EXPECTED_AYAH,
}

enum class CorrectionPhase {
    LISTENING,
    PLAYING_FIRST_ERROR,
    PLAYING_WHOLE_AYAH,
    WAITING_RESUME,
}

data class CorrectionRequest(
    val kind: CorrectionKind,
    val ayahIndex: Int,
    val localWordIndex: Int,
    val observed: String?,
    val dedupeKey: String,
    val readWholeAyah: Boolean = true,
    val rangeEndLocalWordIndex: Int = localWordIndex,
    val stopProcessingSegment: Boolean = false,
)

data class RecitationProgressResult(
    val evaluation: RecitationEvaluation,
    val currentAyahIndex: Int,
    val currentWordInAyah: Int,
    val currentGlobalWordIndex: Int,
    val spokenWord: String?,
    val spokenGlobalWordIndex: Int,
    val correction: CorrectionRequest?,
    val correctedErrors: List<CorrectedRecitationError> = emptyList(),
    val currentAyahLocked: Boolean = false,
    val transcriptChanged: Boolean,
    /** Global index of the last word accepted live from a partial result (-1 when none). Not committed. */
    val liveWordIndex: Int = -1,
)

/**
 * Keeps recitation progress inside an ayah instead of searching the whole surah.
 * It commits only final/segment-complete recognizer output; unstable partials are
 * exposed as the current spoken word without advancing the expected context.
 */
class RecitationProgressTracker(
    private val ayahs: List<QuranAyah>,
    /** Null is reserved for synthetic unit tests; production passes the loaded reference explicitly. */
    private val pronunciationReference: PronunciationReference? = null,
    /** Text mode accepts canonical Quran spelling alongside spoken comparison forms. */
    private val allowCanonicalQuranSpelling: Boolean = false,
    private val rollbackWindow: Int = 3,
    private val jumpConfirmationWords: Int = 2,
    correctionSettings: CorrectionSettings = CorrectionSettings.DEFAULTS,
) {
    private var settings = correctionSettings.normalized()
    private val cache = sharedFor(ayahs)
    private val words = cache.words
    private val ayahStarts = IntArray(ayahs.size).also { starts ->
        var offset = 0
        ayahs.forEachIndexed { index, ayah ->
            starts[index] = offset
            offset += ayah.words.size
        }
    }
    private val committedTokens = mutableListOf<String>()
    // Copying the shared pristine list is a cheap array copy; building 77k
    // WordEvaluation objects on the main thread at every start caused stutter.
    private val evaluationWords = ArrayList(cache.pristine)
    private val openErrorKinds = mutableMapOf<Int, CorrectionKind>()
    private val correctedErrors = mutableListOf<CorrectedRecitationError>()
    private var matchedCount = 0
    private var uncertainCount = evaluationWords.size
    private var missingCount = 0
    private var unexpectedCount = 0
    private var currentAyahIndex = 0
    private var nextWordInAyah = 0
    private var activeCorrectionKey: String? = null
    private var activeCorrectionGlobalIndex: Int = -1
    private var awaitingResume = false
    /**
     * The words skipped over when a take began at a boundary — the lost opening. They stay repeatable: each may be said
     * once and is marked where it is, without the cursor jumping back to it.
     */
    private var gapAyah = -1
    private val gapWords = HashSet<Int>()
    private var resumeAnchorLocalIndex = 0
    private var lastTranscriptTokens: List<String> = emptyList()
    private var pendingWordPrefix: String? = null
    private var muqattaatLeftover: List<MuqattaatLetter> = emptyList()
    private var stopProcessingSegment = false
    // Consecutive issues counted across recognizer segments, not only inside one segment (v24.6).
    private var consecutiveIssueAyah = -1
    private var consecutiveIssues = 0
    // Last live preview handed to the UI, so an unchanged partial reuses the same object instead of rebuilding a
    // 77k-word list on every recognizer partial (about 8 per second while someone is reciting).
    private var lastPreviewKey: List<Pair<Int, String>> = emptyList()
    /**
     * Words cleared by being said again after a conviction. A verdict that arrives afterwards describes audio that still
     * contains the mistake, so it must not put the red back: a word he has since said correctly does not go red again
     * from an older attempt.
     */
    private val clearedInTake = HashMap<Int, Long>()
    private var lastPreviewEvaluation: RecitationEvaluation? = null
    private var cachedEvaluation = RecitationEvaluation(
        words = evaluationWords.toList(),
        matched = 0,
        uncertain = evaluationWords.size,
        missing = 0,
        unexpected = 0,
    )

    fun updateSettings(newSettings: CorrectionSettings) {
        settings = newSettings.normalized()
    }

    fun reset() {
        committedTokens.clear()
        evaluationWords.clear()
        evaluationWords.addAll(cache.pristine)
        openErrorKinds.clear()
        correctedErrors.clear()
        matchedCount = 0
        uncertainCount = evaluationWords.size
        missingCount = 0
        unexpectedCount = 0
        currentAyahIndex = 0
        nextWordInAyah = 0
        activeCorrectionKey = null
        activeCorrectionGlobalIndex = -1
        awaitingResume = false
        resumeAnchorLocalIndex = 0
        lastTranscriptTokens = emptyList()
        pendingWordPrefix = null
        stopProcessingSegment = false
        cachedEvaluation = RecitationEvaluation(
            words = evaluationWords.toList(),
            matched = 0,
            uncertain = evaluationWords.size,
            missing = 0,
            unexpected = 0,
        )
    }

    /** Start a new recitation session from a chosen ayah and discard the prior session judgement. */
    /**
     * Start again from a word inside an ayah, as if he had begun there for the first time: every word from that one to
     * the end of the ayah goes back to uncertain (hidden and unmarked on the page), the cursor is set there, and the gap
     * memory, the barrier and any active correction are cleared. The words before it keep their marks.
     */
    /**
     * The ayah the recitation is in now. Read by the engine when it decides where the take after a crossing starts: the
     * tracker has already accepted the words of the next ayah that the crossing take heard, so its word is the one the
     * next take must begin at, and reading the tracker itself is what keeps that from lagging an update behind.
     */
    val currentAyah: Int get() = currentAyahIndex

    /** Set when a take's opening moved the recitation back; the engine has to be reopened at the new word. */
    private var voiceFreshStart = false

    /** True once per voice fresh start. */
    fun consumeVoiceFreshStart(): Boolean {
        val asked = voiceFreshStart
        voiceFreshStart = false
        return asked
    }

    /**
     * He went back to an earlier word of the ayah he is in, and the engine's own search back over the take's tokens is
     * what found it. Same effect as a fresh start by voice: everything from that word to the end of the ayah is hidden
     * and unmarked again, the cursor moves there, and the take is reopened at it.
     */
    fun acceptRewind(ayahIndex: Int, localWordIndex: Int): Boolean {
        if (ayahIndex != currentAyahIndex) return false
        val size = ayahs.getOrNull(ayahIndex)?.words?.size ?: return false
        if (localWordIndex !in 0 until size || localWordIndex >= nextWordInAyah) return false
        // The engine found him restarting from this word. Keep it and everything before it; hide what follows and
        // resume at the next word. The word is an anchor, not a word to repeat.
        startAfterWord(ayahIndex, localWordIndex)
        voiceFreshStart = true
        return true
    }

    fun startFreshFrom(ayahIndex: Int, localWordIndex: Int) {
        if (ayahIndex !in ayahs.indices) return
        val size = ayahs[ayahIndex].words.size
        // Never past the ayah's last word: a fresh start at "one after the last word" would park the cursor outside the
        // ayah, where the next take has nothing to say and every word reads as already done.
        val word = localWordIndex.coerceIn(0, (size - 1).coerceAtLeast(0))
        // A correction he made at or after the word he is starting again from belongs to a passage the page is about to
        // show as unsaid, so it must not stay in the history or the exported report. The entries carry their word, so
        // the ones at and after the restart point are dropped with the words themselves.
        val restartAyah = ayahs[ayahIndex]
        correctedErrors.removeAll { it.surah == restartAyah.surah && it.ayah == restartAyah.ayah && it.localWordIndex >= word }
        for (k in word until size) {
            val global = globalWordIndex(ayahIndex, k) ?: continue
            setEvaluation(global, WordEvaluation(ayahs[ayahIndex].words[k].text, null, WordStatus.UNCERTAIN))
            openErrorKinds.remove(global)
        }
        currentAyahIndex = ayahIndex
        nextWordInAyah = word
        awaitingResume = false
        // The record of a word cleared by being said again is NOT pruned here. A fresh start reopens the words, and if
        // the protection went with it, the next verdict from audio that still holds the earlier attempt could convict
        // the word again - which is the red he could never get rid of.
        gapAyah = -1
        gapWords.clear()
        activeCorrectionKey = null
        activeCorrectionGlobalIndex = -1
        committedTokens.clear()
        lastTranscriptTokens = emptyList()
        pendingWordPrefix = null
        stopProcessingSegment = false
    }

    /**
     * Start again from the word AFTER [localWordIndex]: the chosen word and everything before it keep their
     * marks, everything after it is hidden and unmarked, the cursor moves to the next word, and a fresh take
     * opens there. This is the "restart from an earlier word" path: the chosen word is the anchor, not the
     * word to repeat.
     */
    fun startAfterWord(ayahIndex: Int, localWordIndex: Int) {
        if (ayahIndex !in ayahs.indices) return
        val size = ayahs[ayahIndex].words.size
        val word = localWordIndex.coerceIn(0, (size - 1).coerceAtLeast(0))
        val restartAyah = ayahs[ayahIndex]
        // Corrections at/after the anchor belong to the passage that is about to become unsaid.
        correctedErrors.removeAll { it.surah == restartAyah.surah && it.ayah == restartAyah.ayah && it.localWordIndex > word }
        for (k in (word + 1) until size) {
            val global = globalWordIndex(ayahIndex, k) ?: continue
            setEvaluation(global, WordEvaluation(ayahs[ayahIndex].words[k].text, null, WordStatus.UNCERTAIN))
            openErrorKinds.remove(global)
        }
        currentAyahIndex = ayahIndex
        nextWordInAyah = (word + 1).coerceAtMost(size)
        awaitingResume = false
        gapAyah = -1
        gapWords.clear()
        activeCorrectionKey = null
        activeCorrectionGlobalIndex = -1
        committedTokens.clear()
        lastTranscriptTokens = emptyList()
        pendingWordPrefix = null
        stopProcessingSegment = false
        if (nextWordInAyah >= size) advanceAyah()
    }

    fun startFromAyah(ayahIndex: Int) {
        reset()
        currentAyahIndex = ayahIndex.coerceIn(0, ayahs.lastIndex.coerceAtLeast(0))
    }

    /** Start a fresh session from an exact Quran word position. */
    fun startFromPosition(ayahIndex: Int, localWordIndex: Int) {
        reset()
        currentAyahIndex = ayahIndex.coerceIn(0, ayahs.lastIndex.coerceAtLeast(0))
        nextWordInAyah = localWordIndex.coerceIn(0, ayahs.getOrNull(currentAyahIndex)?.words?.size ?: 0)
    }

    /** Prepare a fresh recognizer segment while preserving the current ayah and evaluations. */
    fun resumeFrom(ayahIndex: Int, localWordIndex: Int) {
        currentAyahIndex = ayahIndex.coerceIn(0, ayahs.lastIndex.coerceAtLeast(0))
        // He may start from the word he stopped at, or from any word before it that is already matched — the green
        // region of this ayah. The anchor is where the recitation is expected to resume, not where it must restart.
        nextWordInAyah = localWordIndex.coerceIn(0, ayahs.getOrNull(currentAyahIndex)?.words?.size ?: 0)
        resumeAnchorLocalIndex = localWordIndex.coerceAtLeast(0)
        awaitingResume = true
        activeCorrectionKey = null
        activeCorrectionGlobalIndex = -1
        gapAyah = -1
        gapWords.clear()
        committedTokens.clear()
        lastTranscriptTokens = emptyList()
        pendingWordPrefix = null
        stopProcessingSegment = false
    }

    fun update(input: RecitationProgressInput): RecitationProgressResult {
        val tokens = tokenize(input.transcript)
        val changed = tokens != lastTranscriptTokens
        lastTranscriptTokens = tokens
        val stable = input.isFinal || input.segmentCompleted
        var correction: CorrectionRequest? = null
        var spokenGlobalWordIndex = -1

        if (stable) {
            stopProcessingSegment = false
            val newTokens = suffixAfterCommitted(tokens)
            val contextWordIndex = currentGlobalWordIndex()
            val contextMatched = matchCompleteAyahFromReference(newTokens)
            if (contextMatched) spokenGlobalWordIndex = contextWordIndex
            var index = 0
            if (contextMatched) {
                index = newTokens.size
            }
            while (index < newTokens.size) {
                var token = newTokens[index]
                if (muqattaatLeftover.isNotEmpty()) {
                    val next = muqattaatLeftover.first()
                    muqattaatLeftover = muqattaatLeftover.drop(1)
                    if (Muqattaat.unitMatchesToken(next, token)) { index++; continue }
                    muqattaatLeftover = emptyList()
                }
                val expectedCurrent = ayahs.getOrNull(currentAyahIndex)?.words?.getOrNull(nextWordInAyah)
                if (expectedCurrent != null && pendingWordPrefix == null) {
                    val used = Muqattaat.matchedTokenCount(expectedCurrent, newTokens, index)
                    val units = Muqattaat.pronunciationFor(expectedCurrent)?.units?.size ?: 0
                    if (used in 1 until units) {
                        token = newTokens.subList(index, index + used).joinToString(" ")
                        muqattaatLeftover = Muqattaat.missingUnitsAfter(expectedCurrent, used)
                        index += used - 1
                    }
                }
                val muqattaatPhrase = newTokens.drop(index).joinToString(" ")
                if (expectedCurrent != null && Muqattaat.isPotentialPrefix(expectedCurrent, muqattaatPhrase)) {
                    pendingWordPrefix = muqattaatPhrase
                    spokenGlobalWordIndex = currentGlobalWordIndex()
                    break
                }
                if (pendingWordPrefix != null) {
                    val pending = pendingWordPrefix.orEmpty()
                    pendingWordPrefix = null
                    when {
                        matchesCurrentExpected(token) -> Unit
                        matchesCurrentExpected(pending + token) -> token = pending + token
                        else -> {
                            val beforePending = currentGlobalWordIndex()
                            val pendingEvent = acceptStableToken(pending, listOf(pending), 0)
                            if (pendingEvent != null && correction == null) correction = pendingEvent
                            if (pendingEvent?.kind == CorrectionKind.FIRST_WORD_EXPECTED_AYAH || pendingEvent?.stopProcessingSegment == true || stopProcessingSegment) {
                                spokenGlobalWordIndex = beforePending
                                break
                            }
                        }
                    }
                }
                if (index < newTokens.lastIndex) {
                    val joined = newTokens[index] + newTokens[index + 1]
                    if (matchesCurrentExpected(joined)) {
                        token = joined
                        index++
                    }
                }
                if (!input.endOfUtterance && isPotentialWordPrefix(token) && index == newTokens.lastIndex) {
                    pendingWordPrefix = token
                    spokenGlobalWordIndex = currentGlobalWordIndex()
                    break
                }
                val before = currentGlobalWordIndex()
                val event = acceptStableToken(token, newTokens, index)
                if (event != null && correction == null) correction = event
                if (event?.kind == CorrectionKind.FIRST_WORD_EXPECTED_AYAH || event?.stopProcessingSegment == true || stopProcessingSegment) {
                    spokenGlobalWordIndex = before
                    break
                }
                spokenGlobalWordIndex = acceptedGlobalWordIndex(token, before)
                index++
            }
            committedTokens.clear()
            committedTokens.addAll(tokens)
            cachedEvaluation = buildEvaluation()
        }

        var shownEvaluation = cachedEvaluation
        var liveWordIndex = -1
        if (stable) {
            lastPreviewKey = emptyList()
            lastPreviewEvaluation = null
        }
        if (!stable && input.livePreview) {
            val live = previewLiveWords(suffixAfterCommitted(tokens))
            if (live == lastPreviewKey && live.isNotEmpty()) {
                shownEvaluation = lastPreviewEvaluation ?: cachedEvaluation
                liveWordIndex = live.last().first
                spokenGlobalWordIndex = liveWordIndex
            } else if (live.isNotEmpty()) {
                lastPreviewKey = live
                val shown = ArrayList(cachedEvaluation.words)
                var gained = 0
                live.forEach { (global, observed) ->
                    val old = shown.getOrNull(global) ?: return@forEach
                    if (old.status == WordStatus.UNCERTAIN) {
                        shown[global] = WordEvaluation(old.expected, observed, WordStatus.MATCHED)
                        gained++
                    }
                }
                shownEvaluation = RecitationEvaluation(
                    words = shown,
                    matched = cachedEvaluation.matched + gained,
                    uncertain = cachedEvaluation.uncertain - gained,
                    missing = cachedEvaluation.missing,
                    unexpected = cachedEvaluation.unexpected,
                )
                lastPreviewEvaluation = shownEvaluation
                liveWordIndex = live.last().first
                spokenGlobalWordIndex = liveWordIndex
            }
        }
        val spokenWord = rawLastToken(input.transcript)
        val currentGlobal = currentGlobalWordIndex()
        val resolvedErrors = correctedErrors.toList()
        correctedErrors.clear()
        return RecitationProgressResult(
            evaluation = shownEvaluation,
            currentAyahIndex = currentAyahIndex,
            currentWordInAyah = nextWordInAyah,
            currentGlobalWordIndex = currentGlobal,
            spokenWord = spokenWord,
            spokenGlobalWordIndex = spokenGlobalWordIndex,
            correction = correction,
            correctedErrors = resolvedErrors,
            currentAyahLocked = currentAyahHasUnresolvedError(),
            transcriptChanged = changed,
            liveWordIndex = liveWordIndex,
        )
    }

    /**
     * Read-only look-ahead for partial results: the in-order run of expected words (current ayah only, from the
     * committed position) that the partial tokens match exactly. Stops at the first token that is not the next expected
     * word, so a live guess can never accept a word the verse does not have there. Touches no committed state.
     */
    private fun previewLiveWords(newTokens: List<String>): List<Pair<Int, String>> {
        if (awaitingResume || pendingWordPrefix != null || muqattaatLeftover.isNotEmpty()) return emptyList()
        if (currentAyahIndex !in ayahs.indices || currentAyahHasUnresolvedError()) return emptyList()
        val size = ayahs[currentAyahIndex].words.size
        val out = ArrayList<Pair<Int, String>>()
        var local = nextWordInAyah
        for (token in newTokens) {
            if (local >= size) break
            if (!matchesWord(currentAyahIndex, local, token)) break
            out += (ayahStarts[currentAyahIndex] + local) to token
            local++
        }
        return out
    }

    fun globalWordIndex(ayahIndex: Int, localWordIndex: Int): Int? {
        if (ayahIndex !in ayahs.indices) return null
        if (localWordIndex !in 0..ayahs[ayahIndex].words.size) return null
        return ayahStarts[ayahIndex] + localWordIndex
    }

    private fun suffixAfterCommitted(tokens: List<String>): List<String> {
        val prefix = longestCommonPrefix(tokens, committedTokens)
        return if (prefix == committedTokens.size) {
            tokens.drop(prefix)
        } else {
            // A recognizer can rebase a result after a restart. Do not replay the
            // entire old transcript; keep the newest result as one stable segment.
            tokens
        }
    }

    private fun acceptStableToken(
        token: String,
        segment: List<String>,
        segmentIndex: Int,
    ): CorrectionRequest? {
        if (currentAyahIndex !in ayahs.indices) return null
        val expectedAyah = ayahs[currentAyahIndex]
        val expectedWords = expectedAyah.words
        val expected = expectedWords.map { it.matchText }
        if (expected.isEmpty()) {
            advanceAyah()
            return acceptStableToken(token, segment, segmentIndex)
        }

        if (awaitingResume) {
            // While the word at the anchor is still wrong or missing, only that word may be
            // recited: later or earlier words are not accepted before it is pronounced correctly.
            val anchorOpen = globalWordIndex(currentAyahIndex, resumeAnchorLocalIndex)?.let { openErrorKinds.containsKey(it) } == true
            val resumeIndex = expected.indices
                .filter { !anchorOpen || it <= resumeAnchorLocalIndex }
                .filter { matchesWord(currentAyahIndex, it, token) }
                .minByOrNull { kotlin.math.abs(it - resumeAnchorLocalIndex) }
            if (resumeIndex != null) {
                awaitingResume = false
                nextWordInAyah = resumeIndex + 1
                // Restarting from an earlier word discards the progress after it.
                if (resumeIndex < resumeAnchorLocalIndex) resetFollowingWordsToUncertain(resumeIndex)
                markMatched(resumeIndex, token)
                clearCorrectionIfResolved(globalWordIndex(currentAyahIndex, resumeIndex))
                if (nextWordInAyah >= expected.size) advanceAyah()
                return null
            }
            // A wrong first word after playback is judged near the saved error,
            // not at word zero; the reader may still choose another valid word.
            awaitingResume = false
            nextWordInAyah = resumeAnchorLocalIndex.coerceIn(0, expected.lastIndex)
        }

        // Opening letters are never blocking: if the reader goes straight on to the word that follows
        // them (self-recited, or too long a madd for the recognizer), the opening counts as done.
        run {
            val at = nextWordInAyah.coerceIn(0, expectedWords.lastIndex)
            val openingWord = expectedWords[at]
            if (Muqattaat.pronunciationFor(openingWord) != null && !Muqattaat.matches(openingWord, token)) {
                val followsInAyah = at + 1 < expectedWords.size && matchesWord(currentAyahIndex, at + 1, token)
                val followsInNextAyah = at + 1 >= expectedWords.size && currentAyahIndex + 1 < ayahs.size &&
                    ayahs[currentAyahIndex + 1].surah == expectedAyah.surah && matchesWord(currentAyahIndex + 1, 0, token)
                if (followsInAyah || followsInNextAyah) {
                    markMatched(at, "")
                    nextWordInAyah = at + 1
                    if (nextWordInAyah >= expected.size) advanceAyah()
                    return acceptStableToken(token, segment, segmentIndex)
                }
            }
        }

        if (settings.automaticPreviousAyah && isPreviousAyahStart(segment, segmentIndex)) {
            val previousAyahIndex = currentAyahIndex - 1
            currentAyahIndex = previousAyahIndex
            nextWordInAyah = 0
            val previousWords = ayahs[previousAyahIndex].words
            markMatched(0, token)
            nextWordInAyah = 1
            if (nextWordInAyah >= previousWords.size) advanceAyah()
            return null
        }

        val current = nextWordInAyah.coerceIn(0, expected.lastIndex)
        val exactCurrent = matchesWord(currentAyahIndex, current, token)
        // The reader may restart from any earlier word of the same ayah (nearest match); progress after
        // that word is cleared. Later words are still never accepted before the current word is right.
        val rollbackMatch = (0 until current).lastOrNull { matchesWord(currentAyahIndex, it, token) }
        val laterMatch = ((current + 1)..expected.lastIndex).firstOrNull { matchesWord(currentAyahIndex, it, token) }

        return when {
            exactCurrent -> {
                markMatched(current, token)
                noteMatch()
                nextWordInAyah = current + 1
                clearCorrectionIfResolved(globalWordIndex(currentAyahIndex, current))
                if (nextWordInAyah >= expected.size) advanceAyah()
                null
            }
            rollbackMatch != null -> {
                // A reader may go back within the same ayah to repair or restart.
                resetFollowingWordsToUncertain(rollbackMatch)
                markMatched(rollbackMatch, token)
                noteMatch()
                nextWordInAyah = rollbackMatch + 1
                clearCorrectionIfResolved(globalWordIndex(currentAyahIndex, rollbackMatch))
                null
            }
            laterMatch == current + 1 && isConjunctionWord(expectedWords[current].matchText) && confirmsNext(segment, segmentIndex, laterMatch) -> {
                // v25.7 (user 29457342): the recognizer dropped a short conjunction word (وكفى) and returned the next word.
                // The next words follow in order, so this is the recognizer's omission, not a skipped word.
                markMatched(current, "")
                noteMatch()
                nextWordInAyah = current + 1
                clearCorrectionIfResolved(globalWordIndex(currentAyahIndex, current))
                acceptStableToken(token, segment, segmentIndex)
            }
            laterMatch != null -> {
                // A later token never validates the words after the first gap.
                // Keep this ayah locked and return all following words to the
                // default state until the missing word is repaired.
                resetFollowingWordsToUncertain(current)
                markMissing(current)
                stopProcessingSegment = true
                correctionForIfEnabled(
                    kind = CorrectionKind.SKIPPED_WORD,
                    ayahIndex = currentAyahIndex,
                    localWordIndex = current,
                    observed = token,
                    readWholeAyah = shouldReadWholeAyah(maxOf(noteIssue(), consecutiveIssueCount(expectedWords, current, segment, segmentIndex))),
                    stopProcessingSegment = true,
                )
            }
            isClearJump(segment, segmentIndex) -> {
                stopProcessingSegment = true
                // A future ayah is never evaluated while this ayah has an
                // unresolved word. Mark only the current ayah and stop this
                // recognizer segment; the next segment must repair it first.
                resetFollowingWordsToUncertain(current - 1)
                for (missing in current until expected.size) markMissing(missing)
                correctionForIfEnabled(
                    kind = CorrectionKind.SKIPPED_WORD,
                    ayahIndex = currentAyahIndex,
                    localWordIndex = current,
                    observed = token,
                    readWholeAyah = shouldReadWholeAyah(expected.size - current),
                    stopProcessingSegment = true,
                )
            }
            else -> {
                resetFollowingWordsToUncertain(current)
                markWrong(current, token)
                stopProcessingSegment = true
                val request = correctionForIfEnabled(
                    kind = CorrectionKind.WRONG_WORD,
                    ayahIndex = currentAyahIndex,
                    localWordIndex = current,
                    observed = token,
                    readWholeAyah = shouldReadWholeAyah(maxOf(noteIssue(), consecutiveIssueCount(expectedWords, current, segment, segmentIndex))),
                    stopProcessingSegment = true,
                )
                nextWordInAyah = current
                request
            }
        }
    }

    private fun isConjunctionWord(matchText: String): Boolean {
        val n = normalizeArabicForComparison(matchText)
        return n.length in 4..5 && (n.startsWith("و") || n.startsWith("ف"))
    }

    /** The token after [segmentIndex] also matches the word after [laterIndex] (or [laterIndex] is the ayah's last word and the token is the last of the segment). */
    private fun confirmsNext(segment: List<String>, segmentIndex: Int, laterIndex: Int): Boolean {
        val expected = ayahs[currentAyahIndex].words
        return if (laterIndex + 1 < expected.size) segmentIndex + 1 < segment.size && matchesWord(currentAyahIndex, laterIndex + 1, segment[segmentIndex + 1])
        else segmentIndex + 1 >= segment.size
    }

    private fun isPreviousAyahStart(segment: List<String>, segmentIndex: Int): Boolean {
        if (currentAyahIndex <= 0 || currentAyahIndex !in ayahs.indices || nextWordInAyah != 0) return false
        val currentWords = ayahs[currentAyahIndex].words
        val previousWords = ayahs[currentAyahIndex - 1].words
        val confirmationCount = minOf(jumpConfirmationWords, previousWords.size)
        if (confirmationCount <= 0 || segmentIndex + confirmationCount > segment.size) return false
        if (matchesWord(currentAyahIndex, 0, segment[segmentIndex])) return false
        return (0 until confirmationCount).all { offset ->
            matchesWord(currentAyahIndex - 1, offset, segment[segmentIndex + offset])
        }
    }

    private fun matchesCurrentExpected(token: String): Boolean {
        if (currentAyahIndex !in ayahs.indices) return false
        val expectedWords = ayahs[currentAyahIndex].words
        val candidateIndices = if (awaitingResume) {
            expectedWords.indices
        } else {
            listOf(nextWordInAyah.coerceIn(0, expectedWords.lastIndex))
        }
        return candidateIndices.any { matchesWord(currentAyahIndex, it, token) }
    }

    private fun isPotentialWordPrefix(token: String): Boolean {
        if (currentAyahIndex !in ayahs.indices) return false
        val expectedWords = ayahs[currentAyahIndex].words
        val targetIndex = if (awaitingResume) {
            resumeAnchorLocalIndex.coerceIn(0, expectedWords.lastIndex)
        } else {
            nextWordInAyah.coerceIn(0, expectedWords.lastIndex)
        }
        if (Muqattaat.isPotentialPrefix(expectedWords[targetIndex], token)) return true
        val observed = normalizeArabicForComparison(token)
        if (observed.length < 2) return false
        val expectedForms = arabicSpellingForms(expectedWords[targetIndex].text, allowSpeechTaMarbutaSubstitution = true) +
            arabicSpellingForms(expectedWords[targetIndex].matchText, allowSpeechTaMarbutaSubstitution = false)
        return expectedForms.any { it.startsWith(observed) && it.length > observed.length }
    }

    private fun consecutiveIssueCount(
        expected: List<QuranWord>,
        startIndex: Int,
        segment: List<String>,
        segmentIndex: Int,
    ): Int {
        var expectedIndex = startIndex
        var issueCount = 0
        var maximum = 0
        for (token in segment.drop(segmentIndex)) {
            if (expectedIndex >= expected.size) break
            if (matchesWord(currentAyahIndex, expectedIndex, token)) {
                maximum = maxOf(maximum, issueCount)
                issueCount = 0
                expectedIndex++
                continue
            }
            val later = ((expectedIndex + 1)..expected.lastIndex).firstOrNull { matchesWord(currentAyahIndex, it, token) }
            if (later != null) {
                issueCount += later - expectedIndex
                expectedIndex = later + 1
            } else {
                issueCount++
                expectedIndex++
            }
        }
        return maxOf(maximum, issueCount)
    }

    /**
     * Ayahs grouped by everything that decides whether their FIRST word matches an observed token (the word and its
     * pronunciation reference). Built once; lets isClearJump test each distinct first word once instead of scanning all
     * later ayahs on every mismatching token (v24.5).
     */
    private val firstWordGroups: List<IntArray> by lazy {
        val byKey = LinkedHashMap<Any?, MutableList<Int>>()
        ayahs.forEachIndexed { i, a ->
            val w = a.words.firstOrNull() ?: return@forEachIndexed
            val ref = pronunciationReference?.word(a.surah, a.ayah, 0)
            val refKey = ref?.let { listOf(it.spoken, it.spokenTokens, it.maddPositions, it.recognizedForms, it.waqfForms) }
            byKey.getOrPut(w to refKey) { mutableListOf() }.add(i)
        }
        byKey.values.map { it.toIntArray() }
    }

    /**
     * On-device engine: the next expected word was heard. No text is passed, so no canonical word is ever
     * presented as recognizer output. Returns false when this word is not the one expected now.
     */
    fun acceptHeard(ayahIndex: Int, wordIndex: Int, adoptGap: Boolean = false, opening: Boolean = false, takeId: Long = 0L): Boolean {
        // He went back and said a word that was lost with the boundary. It is marked where it is, once, and the cursor
        // stays where the recitation had reached: this comes first, because by now the cursor has usually moved on to
        // the next ayah and the checks below would refuse the word as out of order.
        if (ayahIndex == gapAyah && wordIndex in gapWords) {
            gapWords.remove(wordIndex)
            // Marked in ITS ayah, not in the one the cursor has moved on to: the page shows the word he went back for.
            val global = globalWordIndex(gapAyah, wordIndex)
            val text = ayahs.getOrNull(gapAyah)?.words?.getOrNull(wordIndex)?.text
            if (global != null && text != null) setEvaluation(global, WordEvaluation(text, "", WordStatus.MATCHED))
            noteMatch()
            return true
        }
        // Nothing of another ayah may move this cursor. A word is published for the ayah the take is in and for no
        // other, and the ayah changes only when the tracker itself finishes this one (advanceAyah), so a word of the
        // next ayah arriving here is refused below like any other word out of order.
        if (ayahIndex != currentAyahIndex) return false
        // He picked the ayah up from a word behind the cursor: a take that opens at an earlier word of the same ayah is
        // him going back, not a word out of order. Everything from that word to the end of the ayah goes back to
        // uncertain and hidden, the cursor moves there, and the rest of the take is judged from it, exactly as if he had
        // begun there. Gated on the opening: the follower's heard set keeps every word of the take, so a later publish
        // repeating an earlier word would otherwise drag the cursor backwards in the middle of correct recitation.
        if (opening && wordIndex < nextWordInAyah) {
            startFreshFrom(ayahIndex, wordIndex)
            // The engine is still running the take it was in, and it will judge the rest of the ayah against that take
            // unless it is reopened. The view model reads this once and restarts it after the callback returns.
            voiceFreshStart = true
        }
        // A take that began at a boundary is not allowed to adopt a word above the cursor any more: that was the door
        // a skipped word walked through. If the audio of the word he is on was lost with the boundary, the recitation
        // waits at it - he can see that and say it again - instead of the words after it being marked in its place.
        val size = ayahs.getOrNull(ayahIndex)?.words?.size ?: return false
        if (wordIndex !in 0 until size) return false
        // A word behind the cursor that is still red, said again correctly: it is cleared where it is and the cursor
        // does not move. This is the only word behind the cursor that may be accepted, so it cannot become a second way
        // past the rule that no word is passed unheard.
        if (!awaitingResume && wordIndex < nextWordInAyah) {
            val global = globalWordIndex(ayahIndex, wordIndex) ?: return false
            // Convicted means the page is showing it red, whatever state the correction slot is in. The open-error
            // map alone is not enough: a slot that has been cleared leaves the word red, and that is exactly the word
            // he keeps saying correctly and cannot get rid of.
            val status = evaluationWords.getOrNull(global)?.status
            val convicted = openErrorKinds.containsKey(global) ||
                status == WordStatus.MISSING || status == WordStatus.EXTRA_OR_UNEXPECTED
            if (!convicted) return false
            clearedInTake[global] = takeId
            markMatched(wordIndex, "")
            clearCorrectionIfResolved(global)
            return true
        }
        if (awaitingResume) {
            // After a correction, two ways out of the wrong word and both are his: say it again, or start the ayah
            // again from any word before it. Going back is a fresh start at that word, so everything from it to the
            // end of the ayah is hidden and unmarked again and the take is judged from there. Past the anchor is still
            // refused, because those words he has not said yet.
            if (wordIndex > nextWordInAyah) return false
            awaitingResume = false
            if (wordIndex < nextWordInAyah) startFreshFrom(ayahIndex, wordIndex)
        } else if (wordIndex != nextWordInAyah) return false
        // He said the word again and it matched: if it was red, it is cleared for good. A verdict that arrives after
        // this describes audio that still holds the earlier attempt, so it must not put the red back.
        globalWordIndex(ayahIndex, wordIndex)?.let { global ->
            if (openErrorKinds.containsKey(global)) {
                clearedInTake[global] = takeId
            }
        }
        // The owner's rule: a word that matched is green the moment it is heard, and stays that way.
        markMatched(wordIndex, "")
        clearCorrectionIfResolved(globalWordIndex(ayahIndex, wordIndex))
        noteMatch()
        nextWordInAyah = wordIndex + 1
        if (nextWordInAyah >= size) advanceAyah()
        return true
    }

    /**
     * On-device engine: a finding after the take ended. It reopens the barrier at that word and returns the
     * correction to play, or null when automatic correction is off or another correction is active.
     */
    fun applyFinding(
        ayahIndex: Int,
        wordIndex: Int,
        observed: String,
        /**
         * Show and play the correction for a word the judge convicted, whatever the automatic-correction settings say.
         * The owner asked for the wrong word to be shaded, its correction written, and the right word played, so on
         * the on-device path this is the behaviour rather than a setting.
         */
        alwaysShow: Boolean = false,
        /** The take these verdicts came from. A word cleared by being said again in this same take's audio cannot be
         *  convicted by it; a later take is a new attempt and may convict it. */
        takeId: Long = 0L,
    ): CorrectionRequest? {
        val size = ayahs.getOrNull(ayahIndex)?.words?.size ?: return null
        if (wordIndex !in 0 until size) return null
        // A word the reciter already got right stays right. The calibrated check runs over a take that can be a fragment
        // of the ayah, and a fragment reads differently from a whole ayah; its verdict may add a mark, never erase one
        // the reciter earned by matching the word. This is the owner's rule: what he saw green is the truth of what
        // happened, and the end of a take does not overwrite it.
        if (isMatched(ayahIndex, wordIndex)) return null
        // He has already said this word again, correctly, since it was convicted. A verdict that arrives afterwards
        // describes audio that still contains the earlier attempt, so it cannot put the red back.
        globalWordIndex(ayahIndex, wordIndex)?.let { global ->
            if (clearedInTake[global] == takeId) {
                return null
            }
        }
        // A verdict may never paint a word ahead of the cursor. The only way he is behind the page is that the cursor
        // has not caught up, and a red word in front of it reads as the app losing his place. The take that judges that
        // word properly will raise it again when he gets there.
        if (ayahIndex == currentAyahIndex && wordIndex > nextWordInAyah) return null
        if (activeCorrectionKey != null) {
            // One correction plays at a time, and the slot belongs to the word the page is already on. The verdict still
            // lands as a mark, so a second bad word is not left looking green — but the cursor and the audio stay with
            // the first correction.
            if (ayahIndex == currentAyahIndex && !isMatched(ayahIndex, wordIndex)) markWrong(wordIndex, observed)
            return null
        }
        // A finding is only ever about the ayah he is in. Anything else - a late verdict, or a word of the ayah he
        // has left - is history: it must not move the cursor, and it must not step it back an ayah.
        if (ayahIndex != currentAyahIndex) return null
        currentAyahIndex = ayahIndex
        nextWordInAyah = wordIndex
        resetFollowingWordsToUncertain(wordIndex)
        markWrong(wordIndex, observed)
        return if (alwaysShow) {
            correctionFor(CorrectionKind.WRONG_WORD, ayahIndex, wordIndex, observed)
        } else {
            correctionForIfEnabled(CorrectionKind.WRONG_WORD, ayahIndex, wordIndex, observed)
        }
    }

    /** The word the reciter is on inside the current ayah. Read-only: unlike [currentResult] it changes nothing. */
    val currentWordInAyah: Int get() = nextWordInAyah

    /**
     * The text comparison failed at [wordIndex]: the expected word was not what was heard. The word is marked exactly as
     * a convicted word is, and the correction is returned so the page can shade it and play the right word at once — no
     * take has to end first. Returns null when the word is not one this ayah has, or when a correction is already active.
     */
    fun applyTextMismatch(ayahIndex: Int, wordIndex: Int): CorrectionRequest? {
        if (ayahIndex !in ayahs.indices) return null
        val size = ayahs[ayahIndex].words.size
        if (wordIndex !in 0 until size) return null
        // Same rule as a finding: a word that already matched is not downgraded by a later verdict about the same word.
        if (isMatched(ayahIndex, wordIndex)) return null
        if (activeCorrectionKey != null) return null
        currentAyahIndex = ayahIndex
        nextWordInAyah = wordIndex
        markWrong(wordIndex, "")
        return correctionFor(CorrectionKind.WRONG_WORD, ayahIndex, wordIndex, "")
    }

    /** State after [acceptHeard] / [applyFinding], in the same shape [update] returns. */
    fun currentResult(correction: CorrectionRequest? = null): RecitationProgressResult {
        val resolved = correctedErrors.toList()
        correctedErrors.clear()
        return RecitationProgressResult(
            evaluation = buildEvaluation(),
            currentAyahIndex = currentAyahIndex,
            currentWordInAyah = nextWordInAyah,
            currentGlobalWordIndex = currentGlobalWordIndex(),
            spokenWord = null,
            spokenGlobalWordIndex = -1,
            correction = correction,
            correctedErrors = resolved,
            currentAyahLocked = currentAyahHasUnresolvedError(),
            transcriptChanged = true,
        )
    }

    private fun isClearJump(segment: List<String>, segmentIndex: Int): Boolean {
        if (segmentIndex + jumpConfirmationWords > segment.size) return false
        if (currentAyahIndex + 1 !in ayahs.indices) return false
        val phrase = segment.subList(segmentIndex, segmentIndex + jumpConfirmationWords)
        val after = currentAyahIndex + 1
        for (group in firstWordGroups) {
            if (group[group.size - 1] < after) continue
            // Members share the first word and its reference, so one test decides the first word for the whole group.
            if (!matchesWord(group[0], 0, phrase[0])) continue
            for (candidate in group) {
                if (candidate < after) continue
                val start = ayahs[candidate].words.take(jumpConfirmationWords)
                if (start.size >= jumpConfirmationWords && start.indices.all { matchesWord(candidate, it, phrase[it]) }) return true
            }
        }
        return false
    }

    private fun acceptedGlobalWordIndex(token: String, fallback: Int): Int {
        if (currentAyahIndex !in ayahs.indices) return fallback
        val start = ayahStarts[currentAyahIndex]
        val candidates = ayahs[currentAyahIndex].words.indices.filter { local ->
            matchesWord(currentAyahIndex, local, token)
        }
        return candidates.minByOrNull { local -> kotlin.math.abs(start + local - fallback) }?.let(start::plus) ?: fallback
    }

    private fun markMatched(localIndex: Int, observed: String) {
        val global = globalWordIndex(currentAyahIndex, localIndex) ?: return
        val previous = evaluationWords.getOrNull(global)
        if (previous != null && (previous.status == WordStatus.MISSING || previous.status == WordStatus.EXTRA_OR_UNEXPECTED)) {
            correctedErrors += CorrectedRecitationError(
                id = UUID.randomUUID().toString(),
                surah = ayahs[currentAyahIndex].surah,
                ayah = ayahs[currentAyahIndex].ayah,
                localWordIndex = localIndex,
                expected = previous.expected,
                observed = previous.observed,
                correctedWith = observed,
                kind = openErrorKinds[global] ?: CorrectionKind.WRONG_WORD,
                correctedAt = System.currentTimeMillis(),
            )
        }
        openErrorKinds.remove(global)
        setEvaluation(global, WordEvaluation(ayahs[currentAyahIndex].words[localIndex].text, observed, WordStatus.MATCHED))
    }

    private fun markMissing(localIndex: Int) {
        val global = globalWordIndex(currentAyahIndex, localIndex) ?: return
        openErrorKinds.putIfAbsent(global, CorrectionKind.SKIPPED_WORD)
        setEvaluation(global, WordEvaluation(ayahs[currentAyahIndex].words[localIndex].text, null, WordStatus.MISSING))
    }

    private fun resetFollowingWordsToUncertain(localIndex: Int) {
        if (currentAyahIndex !in ayahs.indices) return
        val start = ayahStarts[currentAyahIndex]
        val endExclusive = start + ayahs[currentAyahIndex].words.size
        for (global in (start + localIndex + 1).coerceAtLeast(start) until endExclusive) {
            openErrorKinds.remove(global)
            val word = words[global]
            setEvaluation(global, WordEvaluation(word.text, null, WordStatus.UNCERTAIN))
        }
    }

    /** True when the word is already green: it matched the text and nothing has a right to take that back. */
    private fun isMatched(ayahIndex: Int, localIndex: Int): Boolean {
        val global = globalWordIndex(ayahIndex, localIndex) ?: return false
        return evaluationWords.getOrNull(global)?.status == WordStatus.MATCHED
    }

    private fun markWrong(localIndex: Int, observed: String) {
        val global = globalWordIndex(currentAyahIndex, localIndex) ?: return
        openErrorKinds.putIfAbsent(global, CorrectionKind.WRONG_WORD)
        setEvaluation(global, WordEvaluation(ayahs[currentAyahIndex].words[localIndex].text, observed, WordStatus.EXTRA_OR_UNEXPECTED))
    }

    private fun correctionForIfEnabled(
        kind: CorrectionKind,
        ayahIndex: Int,
        localWordIndex: Int,
        observed: String?,
        readWholeAyah: Boolean = false,
        stopProcessingSegment: Boolean = false,
    ): CorrectionRequest? {
        if (!settings.automaticCorrectionEnabled) return null
        val enabled = when (kind) {
            CorrectionKind.WRONG_WORD -> settings.correctWrongWords
            CorrectionKind.SKIPPED_WORD -> settings.correctSkippedWords
            CorrectionKind.FIRST_WORD_EXPECTED_AYAH -> settings.correctAyahJumps
        }
        if (!enabled) return null
        return correctionFor(kind, ayahIndex, localWordIndex, observed, readWholeAyah, stopProcessingSegment)
    }

    private fun correctionFor(
        kind: CorrectionKind,
        ayahIndex: Int,
        localWordIndex: Int,
        observed: String?,
        readWholeAyah: Boolean = false,
        stopProcessingSegment: Boolean = false,
    ): CorrectionRequest? {
        val key = "$kind:$ayahIndex:$localWordIndex:${normalizeArabicForComparison(observed.orEmpty())}"
        if (activeCorrectionKey != null) return null
        activeCorrectionKey = key
        activeCorrectionGlobalIndex = globalWordIndex(ayahIndex, localWordIndex) ?: -1
        val end = if (kind == CorrectionKind.SKIPPED_WORD) {
            (ayahs.getOrNull(ayahIndex)?.words?.lastIndex ?: localWordIndex)
        } else localWordIndex
        return CorrectionRequest(kind, ayahIndex, localWordIndex, observed, key, readWholeAyah = readWholeAyah, rangeEndLocalWordIndex = end, stopProcessingSegment = stopProcessingSegment)
    }

    /** One issue event, counted across segments so the whole-ayah rule can actually reach its threshold. */
    private fun noteIssue(): Int {
        if (consecutiveIssueAyah != currentAyahIndex) { consecutiveIssueAyah = currentAyahIndex; consecutiveIssues = 0 }
        consecutiveIssues++
        return consecutiveIssues
    }

    private fun noteMatch() { consecutiveIssueAyah = currentAyahIndex; consecutiveIssues = 0 }

    private fun shouldReadWholeAyah(issueCount: Int): Boolean =
        settings.wholeAyahAfterConsecutiveErrors > 0 && issueCount >= settings.wholeAyahAfterConsecutiveErrors

    private fun clearCorrectionIfResolved(globalIndex: Int?) {
        if (globalIndex != null && globalIndex == activeCorrectionGlobalIndex) {
            activeCorrectionKey = null
            activeCorrectionGlobalIndex = -1
        }
    }

    private fun currentAyahHasUnresolvedError(): Boolean {
        if (currentAyahIndex !in ayahs.indices) return false
        val start = ayahStarts[currentAyahIndex]
        return ayahs[currentAyahIndex].words.indices.any { local ->
            evaluationWords.getOrNull(start + local)?.status in setOf(WordStatus.MISSING, WordStatus.EXTRA_OR_UNEXPECTED)
        }
    }

    /**
     * The ayah is over and the cursor moves to the next one, whether or not every word of it is green.
     *
     * This used to hold him inside the ayah until every word matched, which is the rule that made a mistake stop the
     * recitation: one wrong word and he could not go on. The owner's rule is that recitation flows, so the cursor moves
     * on and the word he got wrong stays red where it is. Nothing is lost by moving on: the marks live in the
     * evaluation, the earlier ayah is still reachable, and a word he recites correctly later is still marked green.
     */
    private fun rememberGap(ayahIndex: Int, words: IntRange) {
        if (words.isEmpty()) return
        if (gapAyah != ayahIndex) { gapAyah = ayahIndex; gapWords.clear() }
        gapWords.addAll(words)
    }

    private fun advanceAyah() {
        if (currentAyahIndex !in ayahs.indices) return
        currentAyahIndex++
        nextWordInAyah = 0
        consecutiveIssueAyah = -1
        consecutiveIssues = 0
    }

    private fun currentGlobalWordIndex(): Int {
        if (currentAyahIndex !in ayahs.indices) return words.size
        return ayahStarts[currentAyahIndex] + nextWordInAyah.coerceAtMost(ayahs[currentAyahIndex].words.size)
    }

    private fun setEvaluation(globalIndex: Int, evaluation: WordEvaluation) {
        if (globalIndex !in evaluationWords.indices) return
        when (evaluationWords[globalIndex].status) {
            WordStatus.MATCHED -> matchedCount--
            WordStatus.UNCERTAIN -> uncertainCount--
            WordStatus.MISSING -> missingCount--
            WordStatus.EXTRA_OR_UNEXPECTED -> unexpectedCount--
        }
        evaluationWords[globalIndex] = evaluation
        when (evaluation.status) {
            WordStatus.MATCHED -> matchedCount++
            WordStatus.UNCERTAIN -> uncertainCount++
            WordStatus.MISSING -> missingCount++
            WordStatus.EXTRA_OR_UNEXPECTED -> unexpectedCount++
        }
    }

    private fun buildEvaluation(): RecitationEvaluation = RecitationEvaluation(
        words = evaluationWords.toList(),
        matched = matchedCount,
        uncertain = uncertainCount,
        missing = missingCount,
        unexpected = unexpectedCount,
    )

    /**
     * Uses the complete Sheikh-derived ayah phrase as a second-level check.
     * It runs only at the beginning of an ayah and only on a stable complete
     * phrase, so it cannot skip an unresolved word or unlock the next ayah.
     */
    private fun matchCompleteAyahFromReference(tokens: List<String>): Boolean {
        if (tokens.isEmpty() || nextWordInAyah != 0 || awaitingResume || committedTokens.isNotEmpty()) return false
        val ayah = ayahs.getOrNull(currentAyahIndex) ?: return false
        val reference = pronunciationReference?.ayah(ayah.surah, ayah.ayah) ?: return false
        if (!PronunciationSpeechMatcher.matchesAyahPhrase(
                reference,
                tokens,
                visualWords = ayah.words,
                allowCanonicalQuranSpelling = allowCanonicalQuranSpelling,
            )) return false
        val observedUnits = tokens.flatMap { it.split(' ').filter(String::isNotBlank) }
        var observedIndex = 0
        ayah.words.indices.forEach { localIndex ->
            val referenceWord = reference.words.getOrNull(localIndex) ?: return@forEach
            val unitCount = referenceWord.spokenTokens.ifEmpty { listOf(referenceWord.spoken) }.size
            val observed = observedUnits.drop(observedIndex).take(unitCount).joinToString(" ")
            markMatched(localIndex, observed)
            observedIndex += unitCount
        }
        nextWordInAyah = ayah.words.size
        advanceAyah()
        return true
    }

    private fun matchesWord(ayahIndex: Int, localWordIndex: Int, observed: String): Boolean {
        val ayah = ayahs.getOrNull(ayahIndex) ?: return false
        val word = ayah.words.getOrNull(localWordIndex) ?: return false
        val referenceWord = pronunciationReference?.word(ayah.surah, ayah.ayah, localWordIndex)
        return if (pronunciationReference == null) {
            // This branch is only for synthetic tracker tests that omit the
            // speech asset. The app always injects the complete local asset.
            quranWordMatches(word, observed)
        } else {
            PronunciationSpeechMatcher.matches(
                word = word,
                pronunciation = referenceWord,
                observed = observed,
                allowCanonicalQuranSpelling = allowCanonicalQuranSpelling,
            )
        }
    }

    /**
     * Preserve the recognizer token as observed data. Arabic normalization is
     * performed only inside the speech matcher; it must not turn the observed
     * result into Quran display spelling before judgement.
     */
    private fun tokenize(text: String): List<String> = Muqattaat.coalesceSpeechTokens(
        text.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    )

    private fun rawLastToken(text: String): String? =
        text.trim().split(Regex("\\s+")).lastOrNull { it.isNotBlank() }

    private fun longestCommonPrefix(first: List<String>, second: List<String>): Int {
        val limit = minOf(first.size, second.size)
        var index = 0
        while (index < limit && first[index] == second[index]) index++
        return index
    }

    private class Shared(val words: List<QuranWord>, val pristine: List<WordEvaluation>)

    companion object {
        @Volatile private var shared: Pair<List<QuranAyah>, Shared>? = null

        private fun sharedFor(ayahs: List<QuranAyah>): Shared {
            shared?.let { if (it.first === ayahs) return it.second }
            synchronized(this) {
                shared?.let { if (it.first === ayahs) return it.second }
                val words = ayahs.flatMap { it.words }
                val built = Shared(words, words.map { WordEvaluation(it.text, null, WordStatus.UNCERTAIN) })
                shared = ayahs to built
                return built
            }
        }

        /** Build the shared word tables off the main thread before the first recitation starts. */
        fun prewarm(ayahs: List<QuranAyah>) { sharedFor(ayahs) }
    }
}

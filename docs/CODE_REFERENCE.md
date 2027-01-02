# Code reference (generated)

Every class, object and function in the tracked sources, with its line number. A supplement at the end adds the 17 main-source files the first index missed (15 sections; the two `QuranLabKey` flavors share one entry) and a complete 132-file / 641-test inventory. "Used by" and "Tests" come from matching top-level names across files, so treat them as a navigation aid, not a compiler-verified call graph.

## `Appearance.kt` (274 lines)

Used by: MainActivity, QuranComAudio, ReferenceAudioPlayer, RemoteAssetManager  
Tests: AppearanceTest, ColorSchemeTest, WordFileUrlTest

- L40 `data class AppearanceSpec(…)`: v24: user-chosen app colours and tab order. Stored once in SharedPreferences, read at launch; tasmee green/red/yellow rules are not part of it.
- L47 `companion object`
- L57 `class AppearancePreset(val id: String, val title: String, val accent: Long, val paper: Long, val text: Long)`
- L69 `class Appearance(…)`: The colours the UI reads. Pure function of the spec, so it is cheap to test.
- L88 `fun AppearanceSpec.resolve(): Appearance`
- L99 `fun mix(a: Color, b: Color, t: Float)`
- L116 `object AppearanceStore`
- L117 `private fun prefs(c: Context)`
- L120 `fun normalizeOrder(raw: List<Int>): List<Int>`
- L125 `fun load(c: Context): AppearanceSpec`
- L127 `fun opt(k: String): Long?`
- L136 `fun save(c: Context, s: AppearanceSpec)`
- L148 `private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit)`
- L158 `private fun FreeColorRow(title: String, current: Long?, fallback: Color, onChange: (Long?) -> Unit)`: Free colour: hue, saturation and brightness sliders. The theme changes when the finger is lifted, not on every tick.
- L165 `fun commit() { onChange(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)).toLong() and 0xFFFFFFFFL) }`
- L179 `fun AppearanceSettingsCard()`
- L207 `fun TabOrderSettingsCard()`
- L227 `fun Appearance.colorScheme()`: Colour scheme for the whole app: every Material role derives from the accent, so no component falls back to the default lavender.
- L245 `object OnDeep`: Component colours for the dark accent cards (tab 0, reader card): readable selected, unselected, disabled and hint states.
- L272 `fun outlinedBorder(enabled: Boolean`

## `AudioDownloadSettings.kt` (389 lines)

Used by: ImmersiveReader, MainActivity, TafsirDownloadSettings  

- L23 `private fun <T> pollBg(initial: T, everyMs: Long`: Runs [compute] off the main thread on a slow poll. Settings used to walk tens of thousands of files on the UI thread on every download tick.
- L35 `internal fun mb(b: Long)`
- L38 `internal fun selectionSizeText(sizes: List<Long?>, haveBytes: Long, free: Long): String`: v19: the total of a selection before it starts: known sizes summed, how much is already on the device, and free space. Unknown items are said, never g…
- L49 `fun ReciterPicker(onChanged: () -> Unit`: Compact reciter dropdown, shared by Settings and the reader screen. Selection is remembered.
- L84 `object WordPackPrompt { @Volatile var openWordSection`: v18: one-shot request from the first-launch advice dialog to open the word-download part of the download settings.
- L88 `fun AudioDownloadSettingsCard(suras: List<QuranSuraMetadata>)`: Settings > Download settings. Optional per-reciter offline ayah audio; streaming remains the default.
- L168 `fun WordAudioSettingsCard(suras: List<QuranSuraMetadata>)`: Per-surah word audio (optional). Word audio otherwise streams as in v11.
- L223 `fun BulkDownloadCard(suras: List<QuranSuraMetadata>)`: Download the entire Quran: all ayah audio for the chosen reciter, or all word audio. Confirmation, sizes, pause/resume.
- L275 `fun HiddenViewSettingsCard()`: Settings: what the "hide ayahs" mode shows. Default on: only words already said (or judged) appear.
- L292 `fun QuranComLayoutSettingsCard()`: Optional: use quran.com's page and line breaks. Downloaded on request into private storage; restart applies it.
- L328 `fun SurahMultiPicker(suras: List<QuranSuraMetadata>, selected: List<Int>, onChange: (List<Int>) -> Unit)`: Surah picker (user 41759338, 41765136, 41765987): a dialog with a filter box, checkboxes (one or many surahs), a from-to range and select-all / clear.…
- L374 `fun SelectionGroupRow(selected: List<QuranSuraMetadata>, running: Int, complete: Int, onStart: () -> Unit, onPause: () -> Unit, on`: Group buttons and one overall progress bar for the selected surahs. Lives outside the picker, so progress is visible while it is closed.

## `BarsPolicy.kt` (25 lines)

Used by: ImmersiveReader  
Tests: BarsPolicyTest

- L4 `object BarsPolicy`: v25.25: pure rules for the reader's top/bottom bars, so they can be unit-tested without a phone.
- L6 `fun afterTap(visible: Boolean, actionBusy: Boolean, selectionEmpty: Boolean): Boolean =`: A tap anywhere toggles the bars while an action runs; with no action it only toggles when nothing is selected (old behaviour).
- L10 `fun onActionStarted(visible: Boolean): Boolean`: An action starting hides the bars (any entry point: circle, bottom mic, sheets).
- L23 `fun pendingActionNeverStarted(actionActive: Boolean, pendingSeen: Boolean): Boolean`: A pending action that never became active (offline microphone, a playback that failed) used to leave the ayah selection in place for good, and with a …

## `FirstOpenSetup.kt` (162 lines)

Used by: MainActivity, SetupScreenContent  
Tests: FirstOpenSetupTest

- L35 `object FirstOpenSetup`: First open after a fresh install only. Shows the real setup progress, an entrance animation and the Basmala (ayah 1:1, streamed, never stored).
- L43 `private fun marker(context: Context)`: The "already shown" marker lives in noBackupFilesDir. That directory is excluded from Android auto-backup and from device-to-device transfer by the pl…
- L47 `fun shouldShow(context: Context): Boolean`: True until the screen has closed once on this install. Install times and backed-up preferences no longer decide it: a restored backup used to bring ba…
- L54 `fun markDone(context: Context)`: Called when the screen closes: by finishing its phases or by its hard cap. Either way it does not come back on this install.
- L60 `class Bars(private val window: android.view.Window)`: Status and navigation bars take the screen's own colours (light icons) while it is up; the previous values come back when it closes.
- L64 `fun apply()`
- L68 `fun restore()`
- L83 `fun mayClose(elapsedMs: Long, setupFinished: Boolean, localFinished: Boolean, audioStarted: Boolean, audioEnded: Boolean, localFin`: Pure decision, tested: may the screen close now?
- L93 `class Basmala(private val context: Context, private val onStarted: () -> Unit, private val onEnded: () -> Unit)`: Streams ayah 1:1 of the current reciter. Nothing is written to disk. Calls [onStarted] when sound starts and [onEnded] when it ends or fails.
- L96 `suspend fun start()`
- L110 `fun stop() { stopped`
- L111 `private fun release() { runCatching { player?.release() }; player`
- L116 `fun FirstOpenSetupScreen(onFinished: () -> Unit)`

## `ImmersiveReader.kt` (391 lines)

Used by: MainActivity  
Tests: NoReaderFlashTest

- L45 `internal fun ImmersiveReader(…)`: Optional full-screen reader drawn over the normal app. Tap the page to show or hide the two bars. Exit with the X button or Back; the normal screens u…

## `KhatmaReminders.kt` (190 lines)

Used by: KhatmaScreen, QuranViewModel  
Tests: ReminderSoundTest

- L25 `object KhatmaReminders`: Daily khatma reminders. One exact alarm that may fire in Doze, re-armed after every fire, boot, app update, time change and timezone change. Optional …
- L33 `fun duffHits(context: Context): Int =`: Number of duff hits in the reminder sound (1..4, default 2). One sound file and one channel per count: a channel's sound cannot change after creation.
- L36 `fun setDuffHits(context: Context, hits: Int)`
- L40 `private fun channelId(hits: Int)`
- L42 `private fun pending(context: Context, kind: SaveMarkKind, repeatNo: Int): PendingIntent =`
- L50 `fun canUseExact(context: Context): Boolean`
- L55 `fun notificationsAllowed(context: Context): Boolean`
- L57 `fun status(context: Context, s: KhatmaState): String`
- L66 `fun nextTrigger(hour: Int, minute: Int, now: Long`
- L73 `private fun arm(context: Context, at: Long, pi: PendingIntent)`
- L84 `fun apply(context: Context, s: KhatmaState)`: Re-arms the daily alarm and drops any pending repeat.
- L93 `fun scheduleRepeat(context: Context, s: KhatmaState, nextRepeatNo: Int)`
- L99 `private fun soundUri(context: Context, hits: Int): android.net.Uri`: The phone's own notification sound; if none can be resolved, the system default notification URI. No sound file is bundled in the app.
- L106 `fun channelInfo(context: Context): String`: What the phone really has for the reminder channel (shown in the Khatmas status line so a silent channel is visible).
- L114 `private fun ensureChannel(context: Context): String`
- L131 `private fun playDirect(context: Context)`
- L140 `fun notify(context: Context, s: KhatmaState, test: Boolean`: Returns false when the notification could not be shown (permission denied or channel blocked).
- L169 `class KhatmaReminderReceiver : BroadcastReceiver()`
- L170 `override fun onReceive(context: Context, intent: Intent)`

## `KhatmaScreen.kt` (207 lines)

Used by: MainActivity  

- L31 `fun KhatmaScreen(…)`
- L117 `private fun KhatmaCard(…)`
- L138 `fun dateAfter(days: Int): String`

## `LaunchTiming.kt` (35 lines)

Used by: FirstOpenSetup, MainActivity, QuranViewModel  

- L14 `object LaunchTiming`: Startup timing, logcat only: tag "LaunchTiming", one line per mark, in milliseconds since this class was first touched (which is the start of onCreate…
- L18 `fun mark(what: String)`
- L26 `fun firstTappableFrameAfter(what: String)`: Two frames after the current one: the first one that has actually been drawn and can take a tap. Must be called on the main thread.

## `MainActivity.kt` (2282 lines)

Used by: ImmersiveReader, KhatmaReminders, LineFitCache  
Tests: NoReaderFlashTest, NoSubcomposeInIntrinsicTest, OpeningPageJustifyTest

- L132 `class MainActivity : ComponentActivity()`
- L152 `override fun onCreate(savedInstanceState: Bundle?)`
- L210 `private fun QuranOfflineTheme(content: @Composable () -> Unit)`
- L219 `private fun QuranOfflineApp(…)`
- L468 `private fun LegalNoticesDialog(onDismiss: () -> Unit)`
- L506 `private fun LoadingScreen(notice: String, modifier: Modifier`
- L531 `private fun MushafIndexScreen(…)`
- L589 `private fun JuzIndexScreen(…)`
- L653 `private fun SectionHeader(title: String, subtitle: String)`
- L667 `private fun CorrectionSettingsCard(…)`
- L796 `private fun SettingSwitchRow(…)`
- L813 `private fun RepeatChoices(…)`
- L831 `private fun PaddingChoiceRow(…)`
- L850 `private fun ResumePosition.label(): String`
- L857 `private fun EngineCard()`
- L868 `private fun OnlineAssetCard(…)`
- L893 `private fun rangeLabel(first: Int, last: Int): String`
- L895 `private fun revelationLabel(type: com.example.quranoffline.data.RevelationType): String`
- L900 `private fun sajdaLabel(type: com.example.quranoffline.data.SajdaType): String`
- L905 `private fun quarterLabel(quarter: Int): String`
- L911 `private fun quarterRangeLabel(first: Int, last: Int): String =`
- L916 `internal fun AyahBlock(…)`
- L1045 `private fun RecitationCard(…)`
- L1233 `private fun HistoryScreen(…)`
- L1368 `private fun ReaderScreen(…)`
- L1556 `internal fun ReaderAyahActionsSheet(…)`
- L1639 `internal fun MushafPageSurface(…)`
- L1756 `object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection`
- L1758 `override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: a`
- L1762 `override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity`
- L1816 `private fun PageAyahInline(…)`
- L1875 `private fun PageAyahLine(…)`
- L1955 `private fun TypographySettingsCard(…)`
- L1996 `private fun SettingsScreen(…)`
- L2137 `private fun AboutCard(title: String, lines: List<String>, accentFirst: Boolean`: About screen: one card with a title and readable, right-aligned paragraphs. v19.
- L2165 `private fun SettingsLayer(…)`: The settings layer: opened only from the gear icon; a list of sections, a tap opens that section.
- L2207 `private fun readerScopeLabel(scope: com.example.quranoffline.data.ReaderScope): String`
- L2219 `internal fun MuqattaatOpeningCard(…)`: Notice about long madd plus, for surahs that open with disjoined letters, a way to start after them.
- L2266 `private fun SaveMarksCard(title: String, marks: List<com.example.quranoffline.data.SaveMark>, onOpen: (String) -> Unit, visibleRow`

## `ReaderUi.kt` (315 lines)

Used by: ImmersiveReader, MainActivity  

- L38 `internal fun ListenToSheet(…)`: "الاستماع إلى؟" sheet opened from the play triangle. Anchor = the ayah playback would start from.
- L76 `private fun CustomListenDialog(state: QuranUiState, surah: Int, ayah: Int, title: String`
- L83 `fun name(s: Int)`
- L104 `internal fun RadialAyahMenu(…)`: Radial menu drawn around the long-press point: a close button in the centre and round action buttons on a ring.
- L141 `internal fun ActionsCircle(…)`: v23 actions circle: stays on screen while a selection exists. It does not intercept touches outside its buttons, so the user can keep tapping ayahs to…
- L190 `internal fun AyahInfoDialog(state: QuranUiState, surah: Int, ayah: Int, onDismiss: () -> Unit)`
- L196 `fun nm(n: Int)`
- L200 `fun rng(v: List<Int>)`
- L244 `internal fun TasmeeRangeSheet(…)`: Tasmee range, same options as quick navigation. Starts where tasmee would start now and stops after the chosen range.
- L314 `private fun Modifier.androidx_onPos(cb: (Offset) -> Unit): Modifier`

## `ReportPdf.kt` (70 lines)

Used by: QuranViewModel  

- L13 `object ReportPdf`: PDF through the platform PdfDocument: no library. Arabic shaping and RTL come from the system text engine. Needs a phone to verify.
- L18 `fun write(title: String, tables: List<ExportTable>, out: OutputStream)`
- L27 `fun newPage()`
- L33 `fun layout(s: String, p: TextPaint, width: Int) =`
- L35 `fun block(s: String, p: TextPaint)`
- L48 `fun row(cells: List<String>, p: TextPaint)`

## `SearchNav.kt` (150 lines)

Used by: KhatmaScreen, MainActivity, ReaderUi  

- L31 `internal fun PickerField(label: String, valueText: String, options: List<Pair<String, Int>>, onPick: (Int) -> Unit, modifier: Modi`
- L46 `fun QuranSearchOverlay(state: QuranUiState, viewModel: QuranViewModel, onClose: () -> Unit, onOpenAyah: (Int, Int) -> Unit)`: Full-screen search: query, scope dropdown, banner with counts, result cards with the matched words highlighted.
- L118 `fun GoToDialog(state: QuranUiState, viewModel: QuranViewModel, onDismiss: () -> Unit, onGo: (Int) -> Unit)`: "Go to" dialog: page, juz, surah, ayah (typed), hizb. The field changed last decides where to go.

## `SetupScreenContent.kt` (94 lines)

Used by: FirstOpenSetup, QuranComLayout  

- L25 `object SetupColors`: Colours of the setup screen (the app's dark green). The status and navigation bars use the same two ends of the gradient.
- L42 `fun arabicDigits(n: Int): String`: Arabic-Indic digits, e.g. 35 -> ٣٥.
- L50 `fun SetupScreenContent(fraction: Float, reciterLine: String?, iconBg: androidx.compose.ui.graphics.painter.Painter, iconFg: androi`: The screen itself, free of app state so it can be rendered on its own: [fraction] is the real progress (0..1), [reciterLine] credits the reciter of th…

## `TafsirDownloadSettings.kt` (108 lines)

Used by: MainActivity  

- L19 `fun TafsirDownloadSettingsCard(suras: List<QuranSuraMetadata>)`: Settings > Downloads: optional offline tafsir, one book at a time, per surah or the whole book (user 41518153).

## `TafsirUi.kt` (129 lines)

Used by: ImmersiveReader  

- L33 `internal fun TafsirPageScreen(state: QuranUiState, onDismiss: () -> Unit)`: Reading-tab action "التفسير" (user 41447121): every ayah of the current page with its tafsir under it, "عرض المزيد" per ayah, "عرض الكل" for all at on…
- L56 `fun nm(n: Int)`

## `WordReferenceLineView.kt` (384 lines)

Used by: MainActivity  
Tests: LineContainmentTest, NoSubcomposeInIntrinsicTest, SelectionMarksTest

- L37 `internal fun WordReferenceLineView(…)`
- L152 `fun hitAyah(x: Float, y: Float, width: Int): QuranAyah?`
- L260 `internal fun annotatedWordReferenceLine(line: WordReferenceLine, state: QuranUiState): AnnotatedString`: Adds background spans only; the returned text is byte-for-byte the same as the Word-derived line. Missing word ranges are intentionally skipped becaus…
- L266 `private fun annotatedWordReferenceLine(…)`
- L338 `internal fun buildWordOffsets(ayahs: List<QuranAyah>): List<Int>`
- L349 `private fun statusHighlightColor(status: WordStatus?): Color?`
- L362 `private fun playingWordSpans(line: WordReferenceLine, ayah: QuranAyah?, key: String, wordIndex: Int): List<Pair<Int, Int>>`: v25.10: character spans of words 0..[wordIndex] of [ayah] that sit on this mushaf line (tasmee-style "already recited" words).
- L368 `private fun withSpaceSpacing(base: androidx.compose.ui.text.AnnotatedString, extra: androidx.compose.ui.unit.TextUnit): androidx.c`: v25.13: widen the spaces between words by [extra] so a short line fills the width.
- L377 `internal fun paintSelectionAroundMarks(b: AnnotatedString.Builder, base: AnnotatedString, st: Int, en: Int, tint: Color)`: v25.22: paints the selection tint on [st, en) only where [base] has no background mark (green/red word marks must stay visible).

## `data/AudioDownloadManager.kt` (266 lines)

Used by: AudioDownloadSettings, QuranViewModel, TafsirDownloadManager, TafsirDownloadSettings  

- L12 `class AudioDownloadManager private constructor(private val context: Context)`: Per-reciter ayah-audio downloads for the Settings UI. Streaming stays the default when nothing is downloaded.
- L13 `data class JobState(val running: Boolean`
- L36 `fun store(reciter: Int)`
- L37 `fun key(reciter: Int, surah: Int)`
- L43 `fun networkAllowed(): Boolean`
- L54 `fun surahSize(reciter: Int, surah: Int): Long? =`: Known size in bytes of one surah for a reciter, or null when not yet measured.
- L57 `fun totalSize(reciter: Int): Long?`
- L63 `fun measuredSurahs(reciter: Int)`
- L66 `fun measure(reciter: Int, ayahCounts: List<Int>)`: Lazily measures sizes with HEAD requests on a background thread; never blocks the UI.
- L91 `fun stopMeasure(reciter: Int) { measuring.remove(reciter) }`
- L93 `private fun set(k: Int, st: JobState) { _jobs.value`
- L95 `fun start(reciter: Int, surah: Int, ayahCount: Int)`
- L117 `fun pause(reciter: Int, surah: Int) { cancel[key(reciter, surah)]`
- L118 `fun delete(reciter: Int, surah: Int) { val k`
- L119 `fun deleteReciter(reciter: Int) { for (s in 1..114) cancel[key(reciter, s)]`
- L120 `fun deleteAll() { _jobs.value.keys.forEach { cancel[it]`
- L121 `fun usedBytes(reciter: Int)`
- L122 `fun usedBytesAll()`
- L132 `private fun setWord(s: Int, st: JobState) { _wordJobs.value`
- L133 `private fun wordHttp()`
- L134 `private fun wordDl()`
- L137 `fun wordSurahSize(s: Int): Long?`: Measured bytes of a surah's word files, or null.
- L139 `fun wordSurahSizeKnown(s: Int): Long?`: v19: size for display and space checks only: measured on this phone, else the shipped measured table. Completion logic keeps using [wordSurahSize].
- L140 `fun wordMeasured()`
- L141 `fun wordMeasuredBytes()`
- L143 `fun wordTotal(): Pair<Long, Boolean>`: Real total when every surah is measured; otherwise an estimate (measured average, or 57 KB/word from one sample).
- L149 `fun startWords(surah: Int)`
- L159 `private fun runWordSurah(surah: Int): AudioDownloader.Result`
- L171 `fun pauseWords(surah: Int) { wordCancel[surah]`
- L172 `fun deleteWords(surah: Int) { wordCancel[surah]`
- L173 `fun deleteAllWords() { _wordJobs.value.keys.forEach { wordCancel[it]`
- L176 `fun measureWords(surahs: List<Int>)`: Lazy HEAD measurement of one surah's word files.
- L191 `enum class BulkKind { AYAH, WORDS }`: ---------- download the entire Quran ----------
- L192 `data class BulkState(val kind: BulkKind?`
- L198 `fun freeBytes()`
- L200 `fun startBulk(kind: BulkKind, reciter: Int, ayahCounts: List<Int>)`
- L234 `private fun runWordSurahBulk(s: Int): AudioDownloader.Result`
- L241 `fun pauseBulk() { bulkCancel`
- L250 `fun autoStartWords()`: Resumable: finished surahs are skipped and a surah download continues from the files already saved.
- L260 `companion object`
- L263 `fun get(context: Context)`

## `data/AudioDownloader.kt` (144 lines)

Used by: AudioDownloadManager, WordPack  
Tests: AudioDownloaderTest

- L11 `class AudioDownloader(…)`: Downloads one surah of ayah audio into [AudioPackStore]. Resumes partial files, honors 429/Retry-After.
- L18 `sealed class Result`
- L19 `data class Done(val files: Int, val bytes: Long) : Result()`
- L20 `object Cancelled : Result()`
- L21 `data class Failed(val reason: String) : Result()`
- L25 `fun downloadSurah(surah: Int, ayahCount: Int, cancelled: () -> Boolean, progress: (done: Int, total: Int) -> Unit): Result`: @param cancelled polled between chunks; true means pause (the .part file is kept for resume).
- L45 `fun listUrls(surah: Int): Map<Int, String>`
- L68 `private fun hostUrls(surah: Int): Map<Int, String>?`: The host's own copy of the same per-surah list. Null when the host is off, or when its file carries nothing usable (no rows, a row without a URL, anot…
- L96 `fun contentLength(url: String): Long?`: Content-Length of one remote file, or null when unavailable.
- L101 `internal fun fetch(url: String, part: File, dest: File, cancelled: () -> Boolean): Result`

## `data/AudioPackSizes.kt` (9 lines)

Used by: AudioDownloadManager, AudioDownloadSettings  

- L4 `object AudioPackSizes`: Measured Content-Length totals (bytes) of Husary 64 kbps ayah files per surah, from Quran.com's mirror.
- L6 `fun surah(s: Int): Long`

## `data/AudioPackStore.kt` (58 lines)

Used by: AudioDownloadManager, AudioDownloader, QuranViewModel, ReferenceAudioPlayer, WordTimingRepository  
Tests: AudioDownloaderTest, RecitersTest

- L7 `class AudioPackStore(private val root: File)`: Private, app-only storage for user-requested ayah audio (Husary via Quran.com). Never exported.
- L12 `fun file(surah: Int, ayah: Int)`
- L14 `fun timingsFile(surah: Int)`: v25.11: word timings of a downloaded surah, stored with its audio (deleted with it).
- L15 `fun part(surah: Int, ayah: Int)`
- L17 `fun localAyah(surah: Int, ayah: Int): File?`: A file counts only when complete; partial downloads live in .part files.
- L18 `fun surahFiles(surah: Int): List<File> =`
- L20 `fun surahBytes(surah: Int): Long`
- L21 `fun surahCount(surah: Int): Int`
- L23 `fun countsBySurah(): IntArray`: One directory pass for all 114 surahs (index 1..114). Replaces 114 separate directory scans.
- L28 `fun usedBytes(): Long`
- L29 `fun deleteSurah(surah: Int)`
- L32 `fun deleteAll() { root.listFiles()?.forEach { it.delete() } }`
- L33 `fun ensureDir() { root.mkdirs() }`
- L35 `companion object`
- L38 `fun migrateLegacyNames(root: File)`: v25.22: names used to be built with the phone's default locale (Arabic-Indic digits on Arabic phones). Rename such files once to ASCII digits so the d…
- L52 `fun dirFor(context: Context, reciterId: Int)`: Reciter 6 keeps the v12 folder name so earlier downloads stay valid.
- L53 `fun rootAll(context: Context)`
- L54 `fun usedBytesAll(context: Context): Long`
- L55 `fun deleteEverything(context: Context) { rootAll(context).deleteRecursively() }`

## `data/AyahLookup.kt` (37 lines)

Used by: MainActivity, QuranPageLayout, QuranViewModel  

- L4 `class AyahLookup private constructor(val source: List<QuranAyah>)`: One shared set of lookup tables per loaded Quran, built once and reused by every screen and page turn.
- L22 `fun indexOf(surah: Int, ayah: Int): Int`
- L24 `companion object`
- L25 `private fun key(surah: Int, ayah: Int)`
- L29 `fun of(source: List<QuranAyah>): AyahLookup`: Rebuilt only when a different list instance is loaded (identity check, O(1)).

## `data/AyahSelection.kt` (92 lines)

Used by: AyahLookup, ImmersiveReader, LineWordSpans, MainActivity, QuranViewModel, WordReferenceLineView  
Tests: AyahMarkerDigitsTest, AyahSelectionTest, HifzMushafLayoutRegressionTest

- L4 `data class AyahSelection(…)`: A contiguous, inclusive range of Quran ayah indexes in Mushaf order.
- L17 `fun tap(index: Int): AyahSelection`: A normal tap extends forward or truncates the range; it never creates a gap.
- L23 `companion object`
- L24 `fun fromLongPress(index: Int): AyahSelection`
- L28 `fun QuranAyah.selectionKey(): String`
- L34 `fun ayahIndicesInMushafOrder(indices: Iterable<Int>): List<Int>`: Playback order is always the canonical Mushaf order, independent of touch order or the order in which a UI state happened to store the selected indice…
- L37 `object SelectionRange`: Pure selection arithmetic. The base ayah never leaves the range; each side moves on its own.
- L39 `fun tap(start: Int, end: Int, base: Int, tapped: Int): Pair<Int, Int>`: Returns (start, end). Tapping before the base moves the start (grow or shrink), after the base moves the end, on the base collapses to it.
- L51 `fun ayahSegments(line: WordReferenceLine): List<Triple<String, Int, Int>>`: Character span of each ayah inside one mushaf line: key, start, endExclusive. The bundled line data lists only SOME of the ayahs on a line (an ayah th…
- L57 `fun surahFor(ayahNo: Int, fallback: String): String =`
- L74 `fun ayahKeyAtOffset(segments: List<Triple<String, Int, Int>>, offset: Int): String? =`
- L85 `fun ayahHiddenInTasmee(hiddenMode: Boolean, selectedKeys: Set<Pair<Int, Int>>, pageKeys: List<Pair<Int, Int>>, key: Pair<Int, Int>`: Hide-ayahs rule for the full-screen reader (see [HIDE_ONLY_SELECTED]). pageKeys is kept for the whole-page mode.

## `data/AyahShareFormat.kt` (24 lines)

Used by: QuranViewModel  
Tests: AyahShareFormatTest

- L7 `object AyahShareFormat`: Copy/share format (user, v25.5): ONE block in curly braces, each ayah preceded by its number marker exactly as the reading screen draws it (﴿n﴾ text),…
- L8 `fun digits(n: Int): String`
- L11 `fun body(numbers: List<Int>, texts: List<String>): String =`: items = (surah, ayah, text)
- L14 `fun reference(firstSurahName: String, firstAyah: Int, lastSurahName: String, lastAyah: Int, sameSurah: Boolean, count: Int): Strin`
- L21 `fun text(numbers: List<Int>, texts: List<String>, firstSurahName: String, lastSurahName: String, sameSurah: Boolean): String =`

## `data/ContentBackend.kt` (120 lines)

Used by: AudioDownloader, MainActivity, QuranComAudio, QuranComLayout, QuranViewModel, RecognizerForms, Tafsir, TafsirDownloadManager, WordTimingRepository  
Tests: ContentBackendTest, ContentPackTest, TafsirBackendFallbackTest

- L12 `object ContentBackend`: The owner's own content host. It serves files built from Quran Foundation Content Sync (see backend/qf-sync). When it is configured, offline tafsir an…
- L16 `fun tafsirUrl(book: Int, surah: Int)`
- L17 `fun pageUrl(page: Int)`
- L20 `fun recitationUrl(reciter: Int, surah: Int)`: One reciter and surah: per-ayah audio URLs plus the per-word segments, in the same shape api.quran.com returns.
- L32 `fun formsUrl(surah: Int)`
- L35 `fun openFormsConnection(url: String): HttpURLConnection`: Opens a forms URL with the forms access key. The host answers 403 without it once enforcement is on.
- L49 `fun tafsirPackIndex(surah: Int): Int`
- L50 `fun tafsirPackUrl(book: Int, pack: Int)`
- L51 `fun pageRange(pack: Int): IntRange`
- L52 `fun pagePackUrl(pack: Int)`
- L58 `fun openConnection(url: String): HttpURLConnection`: Opens a host URL with the access key attached. The host answers 403 without it once enforcement is on.
- L65 `data class TafsirRow(val surah: Int, val from: Int, val to: Int, val text: String)`: One tafsir row of the backend file: a text that covers ayahs [from]..[to] of one surah.
- L67 `fun parseTafsirRows(body: String): List<TafsirRow>`
- L69 `fun parseTafsirRows(arr: org.json.JSONArray): List<TafsirRow>`
- L80 `fun rowToCacheFiles(row: TafsirRow): Map<Int, String>`: Cache file contents in the same shape the Reading page already parses, one file per ayah of the row.
- L87 `fun parseTafsirPack(body: String, pack: Int): Map<Int, List<TafsirRow>>`: A tafsir archive: surah -> rows. Throws unless it is the expected range and every surah of it is present, so a cut-off or wrong file never gets stored…
- L99 `fun parsePagePack(body: String, pack: Int): List<QcPage>`: A layout archive: the pages of [pack], in order. Throws unless every page of the range is present.
- L108 `fun parsePage(body: String): QcPage`
- L110 `fun parsePage(o: JSONObject): QcPage`

## `data/CorrectionSettings.kt` (102 lines)

Used by: ImmersiveReader, LocalBackup, LocalCorrectionSettingsStore, MainActivity, OpeningBasmalaProgressTracker, QuranViewModel, RecitationProgressTracker, ReferenceAudioPlayer  
Tests: CorrectionSettingsTest, HifzMushafLayoutRegressionTest, RecitationProgressTrackerTest, ReferenceAudioWindowTest

- L10 `data class CorrectionSettings(…)`: User-controlled policy for automatic reference-audio corrections. The defaults deliberately preserve the current behavior: a word clip for one or two …
- L29 `fun normalized(): CorrectionSettings`
- L50 `companion object`
- L77 `enum class ResumePosition`
- L92 `fun CorrectionSettings.displayResumePosition(): String`
- L98 `fun CorrectionSettings.displayPause(): String`

## `data/JuzSurahs.kt` (23 lines)

Used by: MainActivity  
Tests: JuzSurahsTest

- L4 `data class JuzSurahEntry(val surah: Int, val startAyah: Int, val endAyah: Int, val partial: Boolean)`: One surah's slice inside a juz. startAyah/endAyah are the ayahs that fall in the juz.
- L6 `object JuzSurahs`
- L8 `fun forJuz(metadata: QuranMetadata, juz: Int): List<JuzSurahEntry>`: Surahs of a juz, from the juz boundary list and surah start indexes already in the metadata. Pure.

## `data/Khatma.kt` (149 lines)

Used by: KhatmaList, KhatmaReminders, KhatmaScreen, QuranViewModel  
Tests: KhatmaListLogicTest, KhatmaTest

- L7 `data class KhatmaState(…)`: Khatmat are tracked per kind: HIFZ (tasmee/hifz) and READ (reciters/reading).
- L35 `object KhatmaLogic`: Pure logic, JVM-testable. Ayah indices are global mushaf positions 0..6235.
- L40 `fun targetInAyahs(value: Int, unit: Int): Int`
- L46 `fun record(state: KhatmaState, indices: Collection<Int>, dayKey: String, nowMillis: Long`
- L60 `data class Estimate(val remaining: Int, val pacePerDay: Double, val daysByPace: Int?, val daysByTarget: Int?)`: remaining ayahs, pace so far (ayahs/day, calendar days since start, today counted), days to finish at that pace and at the daily target.
- L62 `fun estimate(s: KhatmaState, nowMillis: Long): Estimate`
- L75 `fun encode(bits: BitSet): String`
- L82 `fun decode(hex: String?): BitSet`
- L87 `fun dayKey(millis: Long): String`
- L93 `class LegacyKhatmaStore(context: Context)`
- L96 `fun load(kind: SaveMarkKind): KhatmaState`
- L118 `fun save(s: KhatmaState)`
- L139 `class LocalKhatmaStore(context: Context)`: Same API as before; reads and writes the ACTIVE record of each kind in the khatmat list (v24.7).
- L142 `fun load(kind: SaveMarkKind): KhatmaState`
- L147 `fun save(s: KhatmaState) { list.saveState(s) }`

## `data/KhatmaList.kt` (167 lines)

Used by: Khatma, KhatmaScreen, QuranViewModel  
Tests: KhatmaListLogicTest

- L8 `data class KhatmaRecord(val id: String, val name: String, val kind: SaveMarkKind, val state: KhatmaState)`: One named khatma. [kind] keeps recitation tracking kind-keyed: the active record of a kind receives progress.
- L11 `object KhatmaListLogic`: Pure list and serialisation logic (JVM-testable). The Android store below only does prefs and migration.
- L15 `fun defaultName(kind: SaveMarkKind)`
- L17 `fun toJson(r: KhatmaRecord): JSONObject`
- L34 `fun fromJson(o: JSONObject): KhatmaRecord`
- L59 `fun encodeList(records: List<KhatmaRecord>): String`
- L61 `fun decodeList(raw: String?): List<KhatmaRecord>`
- L68 `fun activeFor(records: List<KhatmaRecord>, kind: SaveMarkKind, activeId: String?): KhatmaRecord? =`: The record that receives progress for [kind]: the stored active id if it is still a record of that kind, else the first one of that kind.
- L72 `fun delete(records: List<KhatmaRecord>, id: String): List<KhatmaRecord>?`: Returns null when the delete is refused: the last record of a kind must stay, tracking needs one.
- L78 `fun replace(records: List<KhatmaRecord>, record: KhatmaRecord): List<KhatmaRecord> =`
- L83 `fun migrate(old: List<KhatmaState>, newId: (Int) -> String): List<KhatmaRecord> =`: One record per existing kind, carrying the old state verbatim. Ids are supplied by the caller.
- L91 `class LocalKhatmaListStore(context: Context)`: Named khatmat in prefs "khatmat_v2". The first load migrates the two kind-keyed khatmat of v24.6 and leaves the old "khatmat" prefs untouched, so a ro…
- L95 `fun load(): List<KhatmaRecord>`
- L100 `fun saveAll(records: List<KhatmaRecord>)`
- L104 `fun activeId(kind: SaveMarkKind): String?`
- L106 `fun setActive(kind: SaveMarkKind, id: String)`
- L110 `fun active(kind: SaveMarkKind): KhatmaRecord?`
- L113 `fun saveState(state: KhatmaState): List<KhatmaRecord>`: Saves [state] into the active record of its kind, creating one if the kind has none.
- L124 `fun delete(id: String): List<KhatmaRecord>?`: Returns the new list, or null when the delete was refused (last record of its kind).
- L136 `fun add(name: String, kind: SaveMarkKind, state: KhatmaState?`
- L148 `fun rename(id: String, name: String): List<KhatmaRecord>`
- L155 `private fun newId(kind: SaveMarkKind)`
- L157 `private fun migrateIfNeeded()`

## `data/LineFitCache.kt` (281 lines)

Used by: FirstOpenSetup, MainActivity, QuranViewModel, WordReferenceLineView  
Tests: FitFileSafetyTest, LineContainmentTest, NoSubcomposeInIntrinsicTest, OpeningPageJustifyTest, PrepGateTest, ShortLineJustifyTest

- L25 `object LineFitCache`: v25.31 (user 34522796 + 34530625): ONCE EVER (first run, or when the screen width/font config really changes) a background pass measures every ayah li…
- L26 `data class Fit(val m: Float, val sx: Float, val space: Float, val boost: Float)`
- L43 `private fun safeLog(m: String) { try { android.util.Log.w("LineFit", m) } catch (t: Throwable) { } }`
- L44 `private fun tableFile(d: File)`
- L45 `private fun markerFile(d: File)`
- L46 `private fun offFile(d: File)`
- L51 `fun loadSaved(context: Context) { try { loadFrom(context.applicationContext.filesDir) } catch (t: Throwable) { safeLog("loadSaved `: One single read of the saved table into memory, once per process. Any failure (corrupt, truncated, empty, too big) deletes the file and continues.
- L53 `internal fun loadFrom(dir: File)`
- L93 `internal fun saveTo(dir: File, cfg: String, w: Int, t: Map<String, Fit>)`: Atomic: written to a temp file, then renamed over the real one.
- L104 `internal fun resetForTest() { loaded.set(false); table.clear(); tableCfg`: test hook
- L105 `internal fun tableSize()`
- L106 `internal fun isPassDisabled()`
- L108 `fun cfgKey(density: Float, fontScale: Float, textScale: Float)`
- L111 `fun fitKey(widthPx: Int, density: Float, fontScale: Float, drawScale: Float, text: String) =`: Full key: everything the fit depends on (line width, density, font scale, the scale the line is drawn at, the text).
- L115 `fun peek(key: String): Fit?`: Memory lookup (filled by the one-time pass, by the saved file, or by [initialFit] memoising).
- L116 `fun remember(key: String, fit: Fit) { table[key]`
- L121 `fun inkWidth(inkAtFontSize: Float, f: Fit, nSpaces: Int): Float`: Final ink width of a fit (what is drawn), given the ink of the plain line at the fit's font size.
- L127 `fun contain(key: String, f: Fit, widthPx: Int, nSpaces: Int, inkAt: (Float) -> Float): Fit`: v25.40: containment. The fit is extrapolated from one measurement; here the line is measured again at its FINAL font size and, if the drawn ink would …
- L143 `fun initialFit(key: String, widthPx: Int, nSpaces: Int, density: Float, natural: () -> Float): Fit?`: The fit a line gets BEFORE its first frame: the table value if there is one, otherwise computed right now from [natural] (measured with the same measu…
- L151 `fun needsPass(readyCfg: String?, readyW: Int, cfg: String, widthPx: Int): Boolean`: A new pass is needed when nothing is built yet, the config changed, or the width moved by more than 2% (min 6 px). Jitter of a few px never re-runs it…
- L175 `fun isCenteredLine(line: WordReferenceLine): Boolean =`: A line is centred only if it is an ayah line holding exactly one ayah, ending there (has its end marker), and that ayah is in the list.
- L182 `fun pageBoost(widthPx: Float, density: Float): Float`: Natural size and spacing, no stretch (the view centres it).
- L188 `fun shortFit(widthPx: Int, density: Float, natural: Float`: v25.47: the centred (short) line uses the SAME font multiplier as its justified neighbours (the boost), but never wider than the row: [natural] is its…
- L194 `fun fitFor(natural: Float, widthPx: Float, nSpaces: Int, density: Float): Fit`
- L211 `fun startAtLaunch(context: Context, layout: WordReferenceLayout?, density: Float, fontScale: Float, userTextScale: Float, screenWi`: v25.33: called once at app launch from the ViewModel, whatever section opens (Juz, surah, search, bookmark, last position). Uses the width saved by an…
- L219 `fun ensure(context: Context, layout: WordReferenceLayout?, widthPx: Int, density: Float, fontScale: Float, textScale: Float)`: Called with the real line width (from a line's layout). Starts the single startup pass; later calls only start a new one if the screen config really c…
- L250 `private suspend fun runPass(app: Context, layout: WordReferenceLayout, widthPx: Int, density: Float, fontScale: Float, textScale: `

## `data/LineWordSpans.kt` (40 lines)

Used by: WordReferenceLineView  
Tests: LineWordSpansTest

- L10 `fun lineWordSpans(line: WordReferenceLine, ayahsByKey: Map<String, QuranAyah>): Map<String, List<Triple<Int, Int, Int>>>`: v25.26: exact character span of each word of each ayah on one mushaf line. Root cause fixed: the old code searched each word with indexOf over the WHO…

## `data/LocalBackup.kt` (162 lines)

Used by: QuranViewModel  

- L8 `object LocalBackup`
- L9 `fun write(…)`
- L108 `data class Restored(…)`
- L117 `fun read(context: Context, uri: Uri): Restored`
- L122 `fun parse(text: String): Restored`
- L125 `fun arr(name: String): List<JSONObject>`

## `data/LocalCorrectionSettingsStore.kt` (68 lines)

Used by: QuranViewModel  

- L6 `class LocalCorrectionSettingsStore(context: Context)`: Stores only correction preferences on the device; Quran text and audio are not stored here.
- L14 `fun current(): CorrectionSettings`
- L41 `fun save(settings: CorrectionSettings)`
- L63 `fun reset(): CorrectionSettings`

## `data/LocalGoalStore.kt` (43 lines)

Used by: LocalBackup, QuranViewModel  

- L8 `data class DailyGoal(…)`
- L17 `class LocalGoalStore(context: Context)`
- L21 `fun current(): DailyGoal`
- L34 `fun setTarget(targetAyahs: Int)`
- L38 `fun addCompleted(ayahs: Int)`

## `data/LocalMemorizationProgressStore.kt` (60 lines)

Used by: LocalBackup, QuranViewModel  
Tests: LocalMemorizationProgressStoreTest

- L5 `data class MemorizationCheckpoint(…)`: Durable cursor for memorization; it deliberately does not use a global word index.
- L13 `fun key(): String`
- L15 `companion object`
- L17 `fun default(): MemorizationCheckpoint`
- L21 `class LocalMemorizationProgressStore(context: Context)`
- L25 `fun read(): MemorizationCheckpoint? =`
- L28 `fun save(checkpoint: MemorizationCheckpoint)`
- L32 `fun clear() { preferences.edit().remove(key).apply() }`
- L35 `object MemorizationCheckpointCodec`
- L36 `fun encode(checkpoint: MemorizationCheckpoint): String =`
- L39 `fun decode(raw: String): MemorizationCheckpoint?`
- L54 `fun MemorizationCheckpoint.validatedAgainst(ayahs: List<QuranAyah>): MemorizationCheckpoint?`

## `data/LocalRecitationErrorStore.kt` (128 lines)

Used by: LocalBackup, LogExport, MainActivity, QuranViewModel, RecitationProgressTracker  
Tests: LocalRecitationErrorStoreTest, LogExportTest, SaveMarksTest

- L7 `data class CorrectedRecitationError(…)`: One mistake that was eventually corrected during a recitation session.
- L20 `object CorrectedRecitationErrorCodec`: Small, deterministic line codec so JVM tests do not depend on Android JSON stubs.
- L23 `fun encode(errors: List<CorrectedRecitationError>): String`
- L39 `fun decode(raw: String?): List<CorrectedRecitationError>`
- L65 `private fun hexEncode(value: String): String`
- L69 `private fun hexDecode(value: String): String?`
- L81 `object CorrectedErrorGroups`
- L83 `fun bySurah(errors: List<CorrectedRecitationError>): List<Pair<Int, List<CorrectedRecitationError>>> =`: Surahs newest first (by the latest corrected word); each with all its words, newest first.
- L88 `fun merge(existing: List<CorrectedRecitationError>, added: List<CorrectedRecitationError>, surahs: Int, maxEntries: Int): List<Cor`: v25.60: pure merge used by the store. A just-recorded word can never be dropped: its surahs are always kept, on top of the newest [surahs].
- L95 `fun keepNewestSurahs(errors: List<CorrectedRecitationError>, surahs: Int): List<CorrectedRecitationError> =`
- L99 `class LocalRecitationErrorStore(private val context: Context)`
- L104 `fun list(): List<CorrectedRecitationError>`
- L107 `fun append(error: CorrectedRecitationError)`
- L109 `fun appendAll(errors: List<CorrectedRecitationError>)`
- L115 `fun clear()`
- L124 `companion object`
- L125 `fun newId(): String`

## `data/LocalSessionStore.kt` (138 lines)

Used by: LocalBackup, LogExport, QuranViewModel  
Tests: LogExportTest, SessionSummaryTest

- L9 `data class SessionSummary(…)`: Local, dependency-free store for reopenable reading and memorization sessions.
- L29 `object SessionSummaryRanking`
- L30 `fun latestFirst(sessions: List<SessionSummary>): List<SessionSummary>`
- L33 `object SessionSummaryCodec`
- L34 `fun encode(summary: SessionSummary): String`
- L36 `fun decode(raw: String): SessionSummary?`
- L60 `private fun SessionSummary.toJson(): JSONObject`
- L81 `class LocalSessionStore(context: Context)`
- L85 `fun list(): List<SessionSummary>`
- L95 `fun append(summary: SessionSummary`
- L110 `fun touch(id: String, openedAt: Long`
- L120 `fun trim(keep: Int)`: Keeps the newest [keep] sessions of each group (tasmee, reading); drops the older ones. Called only right after a save.
- L131 `fun clear()`
- L136 `private fun JSONObject.optNullableInt(name: String): Int? =`

## `data/LogExport.kt` (159 lines)

Used by: LocalSessionStore, QuranViewModel, ReportPdf, TasmeePerf  
Tests: LogExportTest

- L11 `data class ExportTable(val title: String, val headers: List<String>, val rows: List<List<Any>>)`: A table in the exported report. Cells are String or Number.
- L13 `object LogExport`
- L14 `private fun stamp(ms: Long)`
- L16 `fun marksTable(marks: List<SaveMark>, surahName: (Int) -> String)`
- L25 `fun logTables(sessions: List<SessionSummary>, marks: List<SaveMark>, errors: List<CorrectedRecitationError>, surahName: (Int) -> S`: The three Log sections as the Log screen shows them, each title carrying its row count.
- L32 `fun isHifzSession(s: SessionSummary)`: v25.56: sessions are tasmee (label starts with "جلسة تسميع") or reading references (everything else, "مرجع قراءة ...").
- L34 `fun scopeTitle(scope: String)`
- L37 `fun scopedTables(scope: String, sessions: List<SessionSummary>, marks: List<SaveMark>, errors: List<CorrectedRecitationError>, sur`: v25.56 (user 38706407): separate exports. hifz = tasmee records, read = all reading records, errors = corrected words.
- L56 `fun sessionsTable(sessions: List<SessionSummary>, surahName: (Int) -> String)`
- L64 `fun errorsTable(errors: List<CorrectedRecitationError>, surahName: (Int) -> String)`
- L73 `fun xml(text: String): String`: Removes characters XML 1.0 cannot carry, then escapes.
- L90 `private fun ZipOutputStream.entry(name: String, content: String)`
- L94 `private fun colName(i: Int): String`
- L100 `private fun sheetName(t: String, used: Set<String>): String`
- L107 `fun writeXlsx(tables: List<ExportTable>, out: OutputStream)`
- L120 `fun row(r: Int, cells: List<Any>)`
- L137 `fun writeDocx(title: String, tables: List<ExportTable>, out: OutputStream)`
- L138 `fun para(text: String, bold: Boolean) =`
- L140 `fun cell(text: String, bold: Boolean) =`

## `data/MeasuredSizes.kt` (53 lines)

Used by: AudioDownloadManager, AudioDownloadSettings, TafsirDownloadSettings  

- L11 `object MeasuredSizes`: v19: real download sizes measured once off-device (HEAD Content-Length per file on provider hosts, counted bytes on the owner's host) and shipped in a…
- L15 `private fun data(ctx: Context): JSONObject?`
- L25 `private fun arr(ctx: Context, group: String, key: String, surah: Int): Long?`
- L33 `fun ayah(ctx: Context, reciter: Int, surah: Int): Long?`: Ayah audio bytes of one surah for a reciter (Husary Murattal also has its own older table).
- L34 `fun ayahTotal(ctx: Context, reciter: Int): Long?`
- L39 `fun word(ctx: Context, surah: Int): Long?`
- L40 `fun wordTotal(ctx: Context): Long?`
- L46 `fun tafsirNet(ctx: Context, book: Int, surah: Int): Long?`: Tafsir file sizes: network transfer (the owner's host JSON) and what the files take on the device.
- L47 `fun tafsirDisk(ctx: Context, book: Int, surah: Int): Long?`
- L48 `fun tafsirNetTotal(ctx: Context, book: Int): Long? { var t`
- L49 `fun tafsirDiskTotal(ctx: Context, book: Int): Long? { var t`
- L50 `fun pagesBytes(ctx: Context): Long?`
- L51 `fun measuredAt(ctx: Context): String`

## `data/MicStart.kt` (27 lines)

Used by: QuranViewModel  
Tests: MicOfflineTest

- L11 `internal object MicStart`: The microphone's two offline decisions, kept pure so they can be tested without Android. The page used to go blank when the microphone was tapped with…
- L15 `fun offlineNotice(online: Boolean): String?`: Non-null when there is no connection: this session runs without a recognizer (the tasmee itself is unchanged).
- L21 `fun sessionWithoutRecognizer(online: Boolean, failureNoNetwork: Boolean): Boolean`: True when this session must run without a recognizer. Offline and a mid-session network drop are the same case: the tasmee keeps its hidden text and s…
- L24 `fun afterFailure(state: QuranUiState, hiddenBeforeListening: Boolean, message: String): QuranUiState =`: A session that ended by itself: listening stops and the text returns to how it was before the microphone was tapped.

## `data/Muqattaat.kt` (339 lines)

Used by: MainActivity, OnlineSpeechSession, PronunciationSpeechMatcher, QuranViewModel, RecitationMatcher, RecitationProgressTracker  
Tests: MuqattaatTest, RecognizerSpacedFormsTest, RecognizerSpellingCorpusTest, TrackerCorpusAuditTest

- L9 `enum class MuqattaatMaddCategory`: The pronunciation classification used by the recitation matcher. This is a pronunciation aid, not a complete tajweed judge. The Quran word remains one…
- L16 `data class MuqattaatLetter(…)`
- L24 `data class MuqattaatPronunciation(…)`
- L35 `object Muqattaat`: Pure, deterministic mapping for the 29 occurrences in the canonical Quran.
- L113 `fun pronunciationFor(word: QuranWord): MuqattaatPronunciation?`
- L115 `fun pronunciationFor(visualToken: String, matchToken: String`
- L121 `fun biasingPhrases(): List<String>`: Full letter-name phrases handed to the recognizer as biasing hints.
- L123 `fun allCanonicalSequences(): Set<String>`
- L125 `fun definitionForLetter(letter: String): MuqattaatLetter?`
- L132 `fun coalesceSpeechTokens(tokens: List<String>): List<String> =`: Joins a recognizer's separate letter names into one human-readable token. Complete and partial known sequences are joined; ordinary Quran words are un…
- L142 `private fun splitFusedNames(token: String): List<String>?`: A recognizer sometimes writes spoken letter names fused (لاميم, كافها). Splits only when every piece is a full name.
- L145 `fun split(from: Int): List<String>?`
- L158 `private fun coalesceNames(rawTokens: List<String>): List<String>`
- L189 `fun matches(word: QuranWord, observed: String): Boolean`: Matches one final recognizer token, including separately spoken names.
- L191 `private fun visualWordFor(visualToken: String, matchToken: String)`
- L193 `fun matches(visualToken: String, matchToken: String, observed: String): Boolean`
- L209 `private fun unitMatches(unit: MuqattaatLetter, observed: String): Boolean`
- L216 `private fun allowedMissing(unitCount: Int): Int`: Letters of a muqatta'at word that may be missing at the end when the recognizer cuts a long madd.
- L223 `fun matchedTokenCount(word: QuranWord, tokens: List<String>, start: Int): Int`: Number of leading tokens (starting at [start]) that spell this muqatta'at word, accepting a truncated tail (e.g. "الف ل" for الم when the recognizer d…
- L238 `fun missingUnitsAfter(word: QuranWord, consumedTokens: Int): List<MuqattaatLetter> =`: Letter units a truncated reading left unspoken (consumed if the recognizer delivers them late).
- L245 `fun looksTruncated(text: String): Boolean`: True when the text begins like a muqatta'at spelling (a prefix of the letter-name sequence) but is not a complete one, e.g. "الف ل" for الم. Used only…
- L254 `fun startsWithFullSequence(text: String): Boolean`
- L261 `fun unitMatchesToken(unit: MuqattaatLetter, token: String): Boolean`
- L263 `fun isPotentialPrefix(word: QuranWord, observed: String): Boolean`
- L272 `private fun speechNameMatches(definition: MuqattaatLetter, observed: String): Boolean`
- L280 `private fun collapseLongVowelRepeats(observed: String, expected: String): String`
- L305 `private fun duplicatedOnsetWithMadd(observed: String, expected: String): Boolean`: Some Arabic recognizers repeat the initial consonant while decoding a long letter name, e.g. `مميييم`. Accept that narrow form only if the remaining n…
- L311 `private fun stretchedFinalConsonant(observed: String, expected: String): Boolean`: Provider-compatible tail stretch for letter names only; ordinary words never use this path.
- L317 `private fun canonicalLetters(value: String): String`
- L322 `private fun normalizeSpeech(value: String): String`

## `data/OnlineSpeechSession.kt` (197 lines)

Used by: SpeechEngineFactory  
Tests: MicOfflineTest

- L14 `class OnlineSpeechSession(…)`: Online recognizer with automatic recovery from normal speech pauses.
- L46 `override fun onReadyForSpeech(params: Bundle?)`
- L47 `override fun onBeginningOfSpeech()`
- L48 `override fun onRmsChanged(rmsdB: Float)`
- L49 `override fun onBufferReceived(buffer: ByteArray?)`
- L50 `override fun onEndOfSpeech()`
- L52 `override fun onError(error: Int)`
- L64 `override fun onResults(results: Bundle?)`
- L69 `override fun onPartialResults(partialResults: Bundle?)`
- L73 `override fun onEvent(eventType: Int, params: Bundle?)`
- L75 `private fun emit(bundle: Bundle?, isFinal: Boolean)`
- L111 `private fun chooseAlternative(alternatives: List<String>): String`: Top result unless it looks like a truncated muqatta'at spelling (a long madd that the recognizer cut short) and a lower-ranked alternative carries the…
- L117 `override fun start()`
- L126 `override fun stop()`
- L148 `private fun startPlatformListening()`
- L157 `private fun scheduleRestart()`
- L163 `private fun joinTexts(first: String, second: String): String`
- L167 `companion object`
- L186 `internal fun recoverable(error: Int): Boolean`: True when a fresh provider segment can recover from this error. Network errors are NOT recoverable: with no connection the provider fails the same way…

## `data/OpeningBasmala.kt` (130 lines)

Used by: MainActivity, QuranViewModel  
Tests: BasmalaRuleTest, OpeningBasmalaTest

- L4 `data class OpeningBasmala(…)`: A presentation/recitation item, never a QuranAyah and never a progress word.
- L11 `data class OpeningBasmalaSpeechResult(…)`
- L31 `object OpeningBasmalaSpeechFilter`: Routes one recognizer candidate between the standalone opening basmala and the actual Quran ayah stream. Routing is deliberately conservative: until t…
- L36 `fun filter(…)`
- L122 `object QuranPresentation`
- L127 `fun openingBasmalaForSurah(surah: Int): OpeningBasmala? =`: The opening basmala is shown before every surah except al-Fatiha (where it is ayah 1:1) and al-Tawbah (which has no opening basmala).

## `data/OpeningBasmalaProgressTracker.kt` (43 lines)

Used by: OpeningBasmala, QuranViewModel  
Tests: OpeningBasmalaProgressTrackerTest

- L11 `class OpeningBasmalaProgressTracker(…)`: Progress state for the optional opening basmala. The basmala is evaluated against the Word-derived 1:1 words, but it is not inserted into the Quran ay…
- L25 `fun updateSettings(newSettings: CorrectionSettings)`
- L27 `fun reset()`
- L30 `fun resumeFrom(localWordIndex: Int)`: Resume from the first unresolved basmala word after the correction clip.
- L32 `fun update(input: RecitationProgressInput): RecitationProgressResult`

## `data/PageNavigation.kt` (37 lines)

Used by: ImmersiveReader, MainActivity  
Tests: EdgeSwipeTest, HifzMushafLayoutRegressionTest, PageNavigationTest

- L8 `fun pageAfterHorizontalSwipe(currentPage: Int, totalPages: Int, dragAmount: Float, threshold: Float`: Maps physical horizontal movement to mushaf pages. The user's requested reading direction is literal: left/north swipe = previous, right swipe = next,…
- L21 `class EdgeSwipeTracker`: v25.56: enlarged text scrolls sideways inside the page. Scrolling is one gesture; a page change needs a SEPARATE swipe that starts when there is nothi…
- L25 `fun onScroll(consumedX: Float, availableX: Float)`
- L31 `fun finish(): Float`: Drag amount to hand to [pageAfterHorizontalSwipe] at the end of the gesture (0 when the gesture scrolled). Resets the gesture.

## `data/ParsedCache.kt` (197 lines)

Used by: PronunciationReference, QuranRepository, WordReferenceLayout  
Tests: ParsedCacheTest

- L25 `object ParsedCache`: One-time binary cache of the parsed bundled data (v22). The big JSON assets (about 25 MB) were re-parsed at every launch; the first launch still parse…
- L30 `private fun dir(context: Context): File`
- L33 `fun signature(context: Context): Long`: Changes when the APK is updated or reinstalled, so stale data is never reused.
- L39 `fun <T> load(…)`: Returns the cached value, or builds it with [build] and stores it. Never throws because of the cache.
- L59 `fun <T> readFile(file: File, sig: Long, sizeHint: Int, read: (DataInputStream) -> T, variant: Long`: [variant] lets a caller rebuild when data it merged in changes without the app being updated (e.g. downloaded forms).
- L69 `fun <T> writeFile(file: File, sig: Long, sizeHint: Int, value: T, write: (DataOutputStream, T) -> Unit, variant: Long`
- L85 `private fun DataOutputStream.str(s: String) { val b`: ---- string helpers (writeUTF is limited to 64 KB, so use our own) ----
- L86 `private fun DataInputStream.str(): String`
- L90 `private fun DataOutputStream.nullableInt(v: Int?) { if (v == null) writeBoolean(false) else { writeBoolean(true); writeInt(v) } }`
- L91 `private fun DataInputStream.nullableInt(): Int?`
- L92 `private fun DataOutputStream.strs(c: Collection<String>) { writeInt(c.size); c.forEach { str(it) } }`
- L93 `private fun DataInputStream.strList(): List<String> { val n`
- L94 `private fun DataInputStream.strSet(): Set<String> { val n`
- L97 `class QuranData(val ayahs: List<QuranAyah>, val spacedForms: List<String>)`: ---- Quran text (with recognizer forms already merged) ----
- L99 `fun writeQuran(out: DataOutputStream, data: QuranData)`
- L112 `fun readQuran(input: DataInputStream): QuranData`
- L129 `fun writePronunciation(out: DataOutputStream, list: List<PronunciationAyah>)`: ---- Pronunciation reference ----
- L143 `fun readPronunciation(input: DataInputStream): List<PronunciationAyah>`
- L161 `fun writeLayout(out: DataOutputStream, l: WordReferenceLayout)`: ---- Page layout ----
- L176 `fun readLayout(input: DataInputStream): WordReferenceLayout`

## `data/PronunciationReference.kt` (193 lines)

Used by: OpeningBasmalaProgressTracker, ParsedCache, PronunciationSpeechMatcher, QuranViewModel, RecitationProgressTracker  
Tests: AsrTranscriptAuditTest, ImlaeiCorpusAuditTest, ParsedCacheTest, PronunciationSpeechMatcherTest, RecitationProgressTrackerTest, RecognizerSpacedFormsTest, RecognizerSpellingCorpusTest, TrackerCorpusAuditTest, WaqfRealPathTest

- L11 `data class PronunciationWord(…)`: Expected speech forms derived from the exact Word/Uthmanic token and the explicit pronunciation rules. This is not provider output: SpeechRecognizer s…
- L30 `data class PronunciationAyah(…)`
- L37 `class PronunciationReference private constructor(…)`
- L40 `fun ayah(surah: Int, ayah: Int): PronunciationAyah?`
- L42 `fun word(surah: Int, ayah: Int, localWordIndex: Int): PronunciationWord? =`
- L45 `fun isEmpty(): Boolean`
- L48 `fun allAyahs(): List<PronunciationAyah>`: Ayahs in their original order (used by the parsed-data cache).
- L50 `fun size(): Int`
- L52 `companion object`
- L53 `fun empty(): PronunciationReference`
- L56 `fun fromAyahs(ayahs: List<PronunciationAyah>): PronunciationReference =`: Builds a read-only reference from already-precomputed rows.
- L64 `fun load(context: Context): PronunciationReference`: Loads the precomputed speech-only reference. SpeechRecognizer output is still the observed runtime value; this asset supplies only the expected spoken…
- L76 `private fun loadFromJson(context: Context): PronunciationReference`
- L84 `fun fromPronunciationJson(raw: String): PronunciationReference`
- L125 `fun fromWordReferenceJson(raw: String): PronunciationReference`: Compatibility parser for the minimal Word-only fixture format.
- L169 `private fun JSONObject.optIntNullable(key: String): Int? =`
- L172 `private fun jsonStringList(word: JSONObject, key: String): List<String>`
- L182 `private fun jsonStringSet(word: JSONObject, key: String): Set<String> =`
- L185 `private fun jsonIntSet(word: JSONObject, key: String): Set<Int>`

## `data/PronunciationSpeechMatcher.kt` (113 lines)

Used by: RecitationProgressTracker  
Tests: ImlaeiCorpusAuditTest, PronunciationSpeechMatcherTest, RecognizerSpacedFormsTest, RecognizerSpellingCorpusTest

- L4 `object PronunciationSpeechMatcher`: Speech-only matching against the pronunciation reference asset.
- L12 `fun matches(…)`: Matches the raw recognizer token against the speech-only reference. Typed recitation may accept both the canonical Quran/provider spelling and the pro…
- L42 `fun collapseValidMaddRepeats(observed: String, expected: String, maddPositions: Set<Int>): String`: Collapse only repeated alif/waw/ya at positions known to be long-vowel carriers in the reference word. Repeated consonants are never collapsed.
- L66 `fun matchesAyahPhrase(…)`: Scores a complete recognized phrase against the reference ayah in order. This is used as context evidence when a provider emits ambiguous word spellin…
- L94 `private fun collapseLongVowelRepeats(observed: String, expected: String): String`

## `data/QuranComAudio.kt` (125 lines)

Used by: AudioDownloader, FirstOpenSetup, MainActivity, QuranViewModel, ReferenceAudioPlayer, RemoteAssetManager, WordPack  
Tests: QuranComAudioTest, WordFileUrlTest

- L8 `object QuranComAudio`: Runtime audio metadata only. No Quran text or speech-recognition behavior is replaced.
- L28 `fun directAyahUrl(surah:Int,ayah:Int):String?`: Direct ayah file for the current reciter, or null when its root is unknown (then the API path is used).
- L33 `fun ayah(surah:Int,ayah:Int):String {require(surah in 1..114&&ayah>0);return "quranapi://ayah/$surah/$ayah"}`
- L34 `fun word(surah:Int,ayah:Int,index:Int,text:String,count:Int):String {require(index>=0);return "quranapi://word/$surah/$ayah/${inde`
- L36 `fun normalizedWord(text:String)=normalized(waqfMarks.replace(text,"")).replace(Regex("\\s"),"")`: Waqf/pause marks and the spaces the API puts before them are not part of the word identity.
- L40 `fun normalized(text:String)=java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKD).replace(Regex("[\\p{M}ـ]"),"").rep`
- L43 `fun wordFileUrl(apiUrl:String,position:Int):String=Regex("_\\d+\\.mp3$").replace(apiUrl,"_%03d.mp3".format(java.util.Locale.ROOT,p`: v25.16: the official API numbers word files with a gap after each pause sign (wbw/004_070_006.mp3 for word 5 of 4:70, the last word points to a file t…
- L45 `fun isReference(source:String)=source.startsWith("quranapi://")`
- L46 `private fun read(path:String):JSONObject`
- L69 `private fun hostAyahUrl(surah:Int,ayah:Int):String?`: v25.20: the host's recitation file for the surah already carries every ayah's own URL, so one small file answers what /recitations/<id>/by_ayah/<key> …
- L87 `fun resolveAyahViaApi(surah:Int,ayah:Int):String`: The Quran Foundation metadata lookup for one ayah. This is the fallback path.
- L95 `fun resolveViaApi(source:String):String`: Resolve a reference through the API only, ignoring the direct roots (used after a direct file fails).
- L104 `fun media(value:String,base:String):String`
- L109 `fun resolve(source:String):String`

## `data/QuranComLayout.kt` (329 lines)

Used by: AudioDownloadSettings, ContentBackend, QuranViewModel, WordReferenceLayout  
Tests: ContentBackendTest, ContentPackTest, QuranComLayoutBuilderTest

- L13 `data class QcWord(val line: Int, val isEnd: Boolean)`: One word position from the quran.com API: which mushaf line it sits on, or the ayah-end marker.
- L14 `data class QcVerse(val surah: Int, val ayah: Int, val words: List<QcWord>)`
- L15 `data class QcPage(val page: Int, val verses: List<QcVerse>)`
- L22 `object QuranComLayoutBuilder`: Builds a mushaf page/line layout that follows quran.com's page breaks and line breaks. Only the grouping comes from the API. The Arabic text of every …
- L23 `fun arabicDigits(n: Int): String`
- L25 `fun build(…)`
- L35 `class Seg(val key: String, val from: Int, val to: Int, val end: Boolean)`: line -> ordered segments
- L133 `fun isConsistent(layout: WordReferenceLayout, expectedAyahs: List<QuranAyah>): Boolean`: Checks that every ayah appears exactly once across pages in Quran order.
- L140 `fun toJson(layout: WordReferenceLayout): String`
- L171 `object QuranComLayoutStore`: Optional quran.com layout, downloaded on the user's request into private app storage.
- L176 `private fun dropLegacy(context: Context)`: v1 files carry misplaced ayah numbers: drop them once, so the correct bundled layout shows until v2 is downloaded.
- L186 `private fun file(context: Context): File { dropLegacy(context); return File(context.applicationContext.filesDir, FILE_NAME) }`
- L190 `private fun prefs(context: Context)`
- L191 `fun isInstalled(context: Context): Boolean`
- L193 `fun userChoseWord(context: Context): Boolean`: The user's "back to Word layout" choice. Stops the automatic download until they download again.
- L194 `fun remove(context: Context)`
- L200 `fun shouldAutoDownload(context: Context, nowMs: Long): Boolean`: True when the first-launch download should run now: not installed, not opted out, at most one try per 6 hours.
- L207 `fun isStale(context: Context, nowMs: Long): Boolean`: Quran Foundation terms: refresh a stored copy at least every 7 days. The old copy stays in use until a new one is fully built and valid.
- L208 `fun markAttempt(context: Context, nowMs: Long) { prefs(context).edit().putLong("lastAttemptMs", nowMs).apply() }`
- L211 `fun readCached(context: Context): String?`: Returns the cached layout JSON, or null. Caller validates before use.
- L214 `fun downloadAndInstall(…)`: Downloads 604 pages (a few MB total), builds, validates, then writes atomically. Blocking: call off the main thread.
- L250 `internal fun fetchAllPages(onProgress: (Int) -> Unit): Array<QcPage?>`: All 604 pages from the host (or quran.com): archives when the content host is set, single pages otherwise. Fails as a whole; nothing is written here.
- L283 `class PackMissing(msg: String) : Exception(msg)`: The archive is not published (HTTP 404): the caller falls back to single pages.
- L286 `private fun fetchPack(pack: Int): List<QcPage>`: One archive from the content host: 61 pages in one request. Any failure or cut-off body throws and nothing is kept.
- L297 `internal fun fetchPage(page: Int): QcPage`

## `data/QuranMetadata.kt` (280 lines)

Used by: AudioDownloadSettings, JuzSurahs, MainActivity, QuranPageLayout, QuranSearch, QuranViewModel, TafsirDownloadSettings  
Tests: JuzSurahsTest, QuranMetadataTest

- L10 `data class QuranSuraMetadata(…)`: Arabic-only structural metadata for the canonical Mushaf order.
- L20 `enum class RevelationType`
- L25 `data class QuranBoundary(…)`
- L32 `enum class SajdaType`
- L37 `data class QuranSajdaMetadata(…)`
- L45 `data class QuranAyahMetadata(…)`
- L57 `data class QuranMetadata(…)`
- L69 `fun sura(number: Int): QuranSuraMetadata?`
- L71 `fun ayah(surah: Int, ayah: Int): QuranAyahMetadata?`
- L74 `fun requireCompatible(ayahs: List<QuranAyah>)`: Fails loudly if metadata and the loaded Quran text do not describe the same Mushaf order.
- L91 `private fun buildAyahIndex(): Map<Long, QuranAyahMetadata>`
- L121 `private fun latestBoundaryByAyah(boundaries: List<QuranBoundary>): Map<Int, Int>`
- L135 `companion object`
- L136 `private fun key(surah: Int, ayah: Int): Long`
- L138 `fun parse(xml: String): QuranMetadata`
- L174 `fun boundarySection(parent: String, child: String): List<QuranBoundary> =`
- L208 `private fun safeSetFeature(factory: DocumentBuilderFactory, name: String, value: Boolean)`
- L217 `private fun validateStructure(metadata: QuranMetadata)`
- L231 `private fun requireBoundaryIndexes(boundaries: List<QuranBoundary>, expectedCount: Int)`
- L237 `private fun globalIndex(…)`
- L248 `private fun childElements(root: Element, parentName: String, childName: String): List<Element>`
- L254 `private fun intAttr(element: Element, name: String): Int =`
- L257 `private fun NodeListSequence(nodeList: org.w3c.dom.NodeList): Sequence<Node>`
- L261 `private fun org.w3c.dom.NodeList.asSequence(): Sequence<Node>`
- L265 `class QuranMetadataRepository(private val context: Context)`
- L266 `fun load(): QuranMetadata`
- L271 `fun RevelationType.displayArabic(): String`
- L276 `fun SajdaType.displayArabic(): String`

## `data/QuranPageLayout.kt` (183 lines)

Used by: QuranViewModel  
Tests: QuranLayoutTest, QuranMetadataTest, QuranPageLayoutTest

- L6 `data class QuranLayoutWordKey(…)`: A source word position used by the text-only mushaf page layout.
- L13 `companion object`
- L14 `fun parse(raw: String): QuranLayoutWordKey?`
- L22 `data class QuranLayoutMarker(…)`
- L31 `data class QuranLayoutItem(…)`
- L40 `data class QuranLayoutLine(…)`
- L48 `data class QuranLayoutPage(…)`
- L53 `data class QuranLayout(…)`
- L60 `fun page(number: Int): QuranLayoutPage?`
- L61 `fun linesForPage(number: Int): List<QuranLayoutLine>`
- L63 `companion object`
- L64 `fun fromJson(raw: String): QuranLayout`
- L145 `object QuranPageLayout`: Deterministic page projection over the canonical global ayah sequence.
- L146 `fun ayahsOnPage(…)`
- L155 `fun firstAyahIndexOnPage(…)`
- L163 `fun globalWordOffset(…)`
- L173 `fun pageForAyahIndex(…)`

## `data/QuranRepository.kt` (142 lines)

Used by: AyahLookup, AyahSelection, LineWordSpans, LocalMemorizationProgressStore, MainActivity, Muqattaat, OpeningBasmala, OpeningBasmalaProgressTracker, ParsedCache, PronunciationSpeechMatcher, QuranComLayout, QuranMetadata, QuranPageLayout, QuranSearch, QuranViewModel, RecitationMatcher, RecitationProgressTracker, RecognizerForms, TimingWordMapper, WordReferenceLineView  
Tests: AsrTranscriptAuditTest, ConjunctionDropTest, CorrectionFlowSimTest, CorrectionSettingsTest, DaggerAlifClassTest, HamzaAsAlifTest, ImlaeiCorpusAuditTest, LineWordSpansTest, LocalMemorizationProgressStoreTest, MispronunciationBoundaryTest, MuqattaatTest, OpeningBasmalaProgressTrackerTest (+20)

- L11 `data class QuranWord(…)`: Quran text repository whose only runtime source is the supplied Word-derived canonical asset. Speech comparison metadata is read from precomputed fiel…
- L23 `data class QuranAyah(…)`
- L31 `class QuranRepository(…)`
- L71 `private fun withRecognizerForms(base: List<QuranAyah>): List<QuranAyah>`: Adds the standard spelling a speech-to-text service writes for each word. Comparison only; displayed Quran text is never changed. The forms are built …
- L79 `fun allAyahs(): List<QuranAyah>`
- L81 `fun find(surah: Int, ayah: Int): QuranAyah? =`
- L84 `fun ayahsForSurah(surah: Int): List<QuranAyah>`
- L86 `fun firstAyahs(limit: Int`
- L88 `fun isPreview(): Boolean`
- L90 `fun surahNumbers(): List<Int>`
- L92 `companion object`
- L93 `private fun parseWordReference(raw: String): List<QuranAyah>`
- L131 `private fun jsonStringSet(word: JSONObject, key: String): Set<String>`

## `data/QuranSearch.kt` (55 lines)

Used by: QuranViewModel, SearchNav  
Tests: QuranSearchTest

- L3 `data class SearchHit(val surah: Int, val ayah: Int, val matchedWords: Set<Int>, val occurrences: Int)`
- L5 `data class SearchOutcome(val hits: List<SearchHit>, val occurrences: Int, val usedSubstring: Boolean)`
- L8 `object QuranSearch`: Pure word/phrase search over the loaded Quran text. Diacritics are ignored through [normalizeArabicForMatch].
- L10 `fun buildIndex(ayahs: List<QuranAyah>): List<List<String>> =`: Normalised word lists, built once per loaded Quran (not per keystroke).
- L13 `fun search(ayahs: List<QuranAyah>, index: List<List<String>>, query: String, surahScope: Int?`
- L16 `fun run(substring: Boolean): SearchOutcome`
- L44 `object QuickNav`: Resolves the "go to" dialog to a mushaf page.
- L45 `fun pageForSurah(metadata: QuranMetadata, surah: Int): Int?`
- L46 `fun pageForAyah(metadata: QuranMetadata, surah: Int, ayah: Int): Int?`
- L47 `fun pageForJuz(metadata: QuranMetadata, juz: Int): Int? =`
- L50 `fun pageForHizb(metadata: QuranMetadata, hizb: Int): Int?`: Hizb n starts at quarter 4(n-1)+1.

## `data/QuranTextPresentation.kt` (109 lines)

Used by: MainActivity  
Tests: QuranTextPresentationTest

- L9 `enum class QuranTextSpanKind`: Visual categories that are applied without changing the canonical Quran string.
- L14 `data class QuranTextSpan(…)`
- L24 `object QuranTextPresentation`: Keeps Quran text as-is and adds only visual spans for characters that behave like orthographic overlays in the reference mushaf. Matching and storage …
- L45 `fun spans(text: String): List<QuranTextSpan>`
- L54 `fun markerLabel(character: Char): String?`
- L56 `fun markerLegend(): List<Pair<Char, String>>`
- L58 `private fun isHamzaBetweenLamAndAlif(text: String, index: Int): Boolean`
- L67 `fun annotatedCached(text: String): AnnotatedString`: v23.3: pure function of the text, called for every word on every recomposition; memoized (bounded).
- L74 `fun annotated(text: String): AnnotatedString`: Returns the exact input text with rendering-only spans; no code point is removed or replaced.

## `data/QuranViewModel.kt` (2298 lines)

Used by: ImmersiveReader, KhatmaScreen, MainActivity, MicStart, ReaderUi, SearchNav, TafsirUi, WordReferenceLineView  
Tests: LineContainmentTest, MicOfflineTest, RecitationExitTest, StopRevealTest

- L24 `enum class AssetMode { STREAM, DOWNLOAD }`
- L25 `enum class RecitationEngine { ONLINE }`
- L26 `enum class RecitationInputMode { VOICE, TYPING }`
- L27 `enum class ReaderScope { AYAH, SURAH, JUZ, HIZB, PAGES, QURAN }`
- L29 `data class QuranUiState(…)`
- L97 `private data class LoadedAssetInputs(…)`
- L104 `private data class PreparedAssets(…)`
- L117 `class QuranViewModel(application: Application) : AndroidViewModel(application)`
- L177 `private fun startLayoutWatch()`: Auto-installs quran.com's page/line layout on first launch with internet, and swaps layouts when idle.
- L209 `private fun startRecognizerFormsWatch()`: Fetches the plain-spelling copy the recitation comparison needs, then applies it to the loaded ayahs without a restart. Both flavours carry a forms ho…
- L232 `private fun hasInternet(app: Application): Boolean`
- L237 `private suspend fun applyLayoutWhenIdle(app: Application)`
- L241 `private suspend fun applyLayoutWhenIdleInner(app: Application)`
- L272 `fun setMode(mode: AssetMode)`
- L281 `fun setEngine(@Suppress("UNUSED_PARAMETER") engine: RecitationEngine)`
- L285 `fun setRecitationInputMode(mode: RecitationInputMode)`
- L299 `private fun readBundledAsset(path: String): String =`
- L302 `private fun loadPreview(): Job`
- L334 `private fun loadAssets(mode: AssetMode)`
- L456 `fun openSurahAt(surah: Int, ayah: Int)`: Opens a surah at a given ayah: ayah 1 uses the normal surah selection, others land on that ayah's mushaf page.
- L463 `fun selectSurah(surah: Int)`
- L481 `fun nextPage()`
- L491 `fun previousPage()`
- L498 `fun goToPage(pageNumber: Int)`: Called by the reader's horizontal touch pager.
- L505 `private fun showPage(pageNumber: Int, notice: String?`
- L542 `fun downloadCurrentSurah()`
- L561 `fun deleteCurrentSurah()`
- L580 `fun playAyah(surah: Int, ayah: Int)`
- L582 `fun beginAyahSelection(surah: Int, ayah: Int)`
- L588 `fun tapAyahSelection(surah: Int, ayah: Int)`
- L599 `fun clearNotice() { if (state.value.notice.isNotEmpty()) state.value`: Drops a leftover reader message (for example after cancelling an ayah selection) so it does not follow the user into settings.
- L601 `fun clearAyahSelection()`
- L606 `fun clearAyahSelectionSilently()`: Same, without a notice: used when an action that never started is cleaned up and its own message must stay on screen.
- L610 `fun playSelectedAyahs()`
- L620 `private fun withTimings(surahs: Collection<Int>, then: () -> Unit)`: Word timings come from the Quran Foundation segments of the current reciter, loaded per surah before use.
- L630 `private fun loadSurahTimings(surah: Int)`
- L637 `fun playOpeningBasmala(surah: Int)`
- L686 `private fun trackReaderWords(generation: Long, key: String)`: v25.9: follows the playback position and publishes the word being recited. Needs the reciter's own ayah file (streamed or downloaded pack), not the bu…
- L706 `fun playFromHere(surah: Int, ayah: Int)`
- L708 `fun playSurahFromHere(surah: Int, ayah: Int)`
- L710 `fun playReaderScopeFromHere(scope: ReaderScope, surah: Int, ayah: Int)`
- L712 `fun playReaderScope(scope: ReaderScope)`
- L718 `fun stopReader()`
- L724 `private fun startReaderIndices(selected: List<Int>, label: String, repeat: Int`
- L746 `private fun startReader(scope: ReaderScope, surah: Int, ayah: Int)`
- L782 `private fun queueItemsWithBasmalas(indices: List<Int>): List<ReferenceAudioPlayer.QueueItem>`: v25.12 (user 30267678): when the queue crosses into the next surah, the reciter's basmala is read first (never before Al-Fatiha or At-Tawbah).
- L800 `private fun basmalaQueueItem(surah: Int): ReferenceAudioPlayer.QueueItem?`
- L809 `private fun queueItemForAyah(target: QuranAyah, first: TimingSegment, last: TimingSegment): ReferenceAudioPlayer.QueueItem?`
- L834 `private fun readerScopeLabel(scope: ReaderScope): String`
- L843 `fun startListening()`
- L925 `fun startTypedRecitation()`
- L931 `fun updateTypedInput(text: String)`
- L935 `fun submitTypedRecitation()`
- L958 `private fun startRecognitionOrSilent()`: Starts the recognizer, or runs the session without one when there is no connection. Either way the tasmee is the same.
- L969 `private fun startRecognitionSession()`
- L1002 `fun startFromPreviousAyah()`
- L1063 `private fun handleRecognitionUpdate(update: RecognitionUpdate)`
- L1070 `private fun handleRecognitionUpdateInner(update: RecognitionUpdate)`
- L1272 `private fun pauseRecognitionForBasmalaCorrection(request: CorrectionRequest)`
- L1287 `private fun playOpeningBasmalaCorrection(request: CorrectionRequest)`
- L1322 `private fun playOpeningBasmalaCorrectionSource(request: CorrectionRequest, firstWord: TimingSegment, ayahSource: String, bundledAs`
- L1338 `private fun finishOpeningBasmalaCorrection(message: String)`
- L1374 `private fun restartRecognitionAfterOpeningBasmala()`
- L1396 `private fun recognizerTextForComparison(update: RecognitionUpdate.Text): String =`: Keep the recognizer's primary candidate as observed data. In particular, do not replace it with canonical Word spelling before judgement or display.
- L1399 `private fun rawSpeechTextForDisplay(update: RecognitionUpdate.Text): String =`
- L1402 `private fun rawSpeechWordForDisplay(update: RecognitionUpdate.Text): String? =`
- L1408 `private fun openingBasmalaSpeechResult(transcript: String, isFinal: Boolean, segmentCompleted: Boolean): OpeningBasmalaSpeechResul`
- L1438 `private fun crossedIntoRequiredBasmala(previousAyahIndex: Int, currentAyahIndex: Int): Boolean`
- L1448 `private fun basmalaSourceAyah(): QuranAyah? =`
- L1451 `private fun isDirectFirstAyah(transcript: String): Boolean`
- L1474 `private fun createOpeningBasmalaTracker(ayahIndex: Int): OpeningBasmalaProgressTracker?`
- L1485 `private fun openingBasmalaCorrectionMessage(request: CorrectionRequest): String`
- L1490 `private fun pauseRecognitionForCorrection(request: CorrectionRequest)`
- L1506 `fun playCorrectionForCurrentWord()`
- L1526 `private fun playCorrection(request: CorrectionRequest)`
- L1574 `private fun playCorrectionSource(…)`
- L1603 `private fun finishCorrectionPlayback()`
- L1625 `private fun trackerGlobalIndex(request: CorrectionRequest): Int =`
- L1628 `private fun resumeAnchorFor(request: CorrectionRequest): Int`
- L1634 `private fun correctionMessage(request: CorrectionRequest): String`
- L1645 `private fun correctionText(prefix: String, word: String, wholeAyah: Boolean, settings: CorrectionSettings): String`
- L1654 `private fun locateWord(globalWordIndex: Int): Pair<QuranAyah, Int>?`
- L1663 `fun stopCorrection()`
- L1671 `fun clearTasmeeMarks() { state.value`: Reading screen stop square / end of range: stop, reveal, and drop every tasmee mark from the page.
- L1673 `fun stopListening(revealText: Boolean`
- L1712 `fun stopActiveAction()`: System back while an action runs: end the action and put the page back, instead of leaving the reader with the text hidden, the bars gone and the micr…
- L1723 `fun leaveRecitation()`: Leaving the reader (system back or the exit button) must never leave a page with ayah numbers and no text, and must not leave the microphone running. …
- L1732 `fun startMemorizationAfterOpening(surah: Int, ayah: Int, wordIndex: Int)`: Start after the disjoined opening letters; the word index is within [ayah].
- L1740 `fun startMemorizationFrom(surah: Int, ayah: Int)`
- L1748 `fun setMemorizationStart(surah: Int, ayah: Int, wordIndex: Int`
- L1762 `fun resumeFromCheckpoint()`
- L1770 `private fun persistCheckpoint(ayahIndex: Int, wordIndex: Int)`
- L1793 `fun saveCurrentSession()`
- L1825 `fun saveBookmark(surah: Int, ayah: Int)`
- L1855 `fun openSession(id: String)`
- L1882 `fun setDailyGoal(targetAyahs: Int) { goalStore.setTarget(targetAyahs); state.value`
- L1884 `fun updateCorrectionSettings(transform: (CorrectionSettings) -> CorrectionSettings)`
- L1891 `fun resetCorrectionSettings()`
- L1898 `fun exportReport(format: String, scope: String`: Builds a sessions + errors report (xlsx, docx or pdf) in cache/exports off the main thread, then hands the file to onReady for the share sheet.
- L1931 `fun exportBackup(uri: android.net.Uri)`
- L1949 `fun restoreBackup(uri: android.net.Uri)`: v25.57: restore adds what is missing (matched by id); nothing in the app is deleted.
- L1980 `fun clearSessions() { store.clear(); state.value`
- L1982 `fun clearCorrectedErrors()`
- L1987 `override fun onCleared() { recognitionGeneration++; onlineSession?.stop(); progressTracker`
- L1989 `private fun page(ayahs: List<QuranAyah>, metadata: QuranMetadata, pageNumber: Int): List<QuranAyah> =`
- L1992 `private fun globalWordOffset(allAyahs: List<QuranAyah>, firstVisibleAyah: QuranAyah?): Int =`
- L1995 `private fun shouldListenForOpeningBasmala(ayahIndex: Int): Boolean`
- L2002 `private fun pageForAyahIndex(index: Int): Int`
- L2008 `private fun recordMark(kind: SaveMarkKind, surah: Int, ayah: Int, page: Int, wordIndex: Int)`: ---- Save-marks (v19): tasmee/hifz and reading/listening are kept apart, last 3 each. ----
- L2014 `private fun recordReadFromKey(key: String)`
- L2026 `fun setErrorLogEnabled(on: Boolean)`
- L2031 `fun openSaveMark(id: String)`
- L2048 `suspend fun searchAyahs(query: String, surah: Int?): SearchOutcome`: Runs on a background dispatcher; the normalised index is built once per loaded Quran.
- L2056 `fun warmSearchIndex() { viewModelScope.launch { searchAyahs("x", null) } }`: Builds the search index off the main thread ahead of the first query.
- L2058 `fun pageOfAyah(surah: Int, ayah: Int): Int?`
- L2061 `fun jumpToPage(page: Int)`: Opens the mushaf page that holds this ayah (stops any playback first).
- L2069 `fun resolveQuickNav(surah: Int?, ayah: Int?, juz: Int?, hizb: Int?, page: Int?, lastField: String): Int?`
- L2084 `private fun khatmaOf(kind: SaveMarkKind)`: ---- Khatmat (v19.2) ----
- L2086 `private fun putKhatma(k: KhatmaState)`
- L2092 `private fun refreshKhatmaList()`
- L2102 `fun updateKhatma(id: String, change: (KhatmaState) -> KhatmaState)`: Edits any khatma by id. Reminders and tracking follow only the active one of each kind.
- L2111 `fun renameKhatma(id: String, name: String) { khatmaList.rename(id, name); refreshKhatmaList() }`
- L2113 `fun addKhatma(name: String, kind: SaveMarkKind, makeActive: Boolean): String`
- L2119 `fun activateKhatma(id: String)`
- L2126 `fun deleteKhatma(id: String)`
- L2133 `fun openKhatmaIndex(idx: Int)`
- L2138 `private fun recordKhatma(kind: SaveMarkKind, indices: List<Int>)`
- L2145 `fun setKhatmaTarget(kind: SaveMarkKind, perDay: Int)`
- L2147 `fun setKhatmaTargetUnit(kind: SaveMarkKind, unit: Int)`
- L2149 `fun setKhatmaRepeat(kind: SaveMarkKind, minutes: Int, count: Int)`
- L2155 `fun setKhatmaReminder(kind: SaveMarkKind, on: Boolean, hour: Int, minute: Int)`
- L2162 `fun openKhatmaPosition(kind: SaveMarkKind)`: Opens the page of the last ayah covered in this khatma.
- L2169 `fun playCustomRange(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int, repeat: Int)`: "مخصص": plays an explicit ayah range in mushaf order, repeated 1..5 times.
- L2180 `private fun toArabicDigits(n: Int): String`
- L2183 `fun ayahShareText(surah: Int, ayah: Int): String?`: Text for copy/share (user, v24.9): each ayah is an opening parenthesis, the ayah text, a closing parenthesis, nothing else added.
- L2190 `fun nm(n: Int)`
- L2196 `fun prepareTasmeeForSelection(surah: Int, ayah: Int)`: Radial menu "tasmee": start at the first selected ayah (or the tapped one) and stop after the last selected one.
- L2209 `fun prepareTasmeeRange(scope: ReaderScope, surah: Int, ayah: Int)`: Tasmee over a range chosen like the quick-navigation options, starting at [surah]:[ayah]. Stops after the range; QURAN has no end.
- L2213 `fun m(i: Int)`
- L2230 `fun prepareTasmeeByRange(byJuz: Boolean, from: Int, to: Int)`: v24.4: tasmee from page [from] to page [to] (inclusive, either order), or from juz [from] to juz [to].
- L2244 `private fun announceTasmeeEnd(lastIndex: Int)`: Tells the user where the chosen tasmee range stops (v24.3).
- L2252 `fun prepareTasmeeCustom(fromSurah: Int, fromAyah: Int, toSurah: Int, toAyah: Int)`
- L2265 `fun tasmeeAnchor(): Pair<Int, Int>?`: Where tasmee will start if the user just presses the microphone (same rule as startListening).
- L2272 `fun playSelectionOrAyah(surah: Int, ayah: Int)`: Radial menu "listen": the selection only, or the tapped ayah when nothing is selected.
- L2278 `internal fun QuranUiState.withoutTasmeeMarks(): QuranUiState`: v25.48 (user 37358631): after tasmee ends or is stopped the page shows no green/red marks, no highlight and no tasmee-mode view.
- L2283 `internal fun hiddenAfterStop(…)`
- L2296 `internal fun hiddenAfterExit(listening: Boolean, hidden: Boolean, tasmeeHidText: Boolean): Boolean =`: What the page must look like after leaving the reader: a tasmee session may not leave it hidden, a deliberate hide stays.

## `data/RecitationMatcher.kt` (517 lines)

Used by: MainActivity, OpeningBasmala, PronunciationSpeechMatcher, QuranSearch, QuranViewModel, RecitationProgressTracker, WordDisplayRules, WordReferenceLineView  
Tests: AmbiguityReportTest, AsrTranscriptAuditTest, CorrectionSettingsTest, DaggerAlifClassTest, HamzaAsAlifTest, HifzMushafLayoutRegressionTest, MuqattaatTest, OpeningBasmalaProgressTrackerTest, OriginalFormsRegressionTest, PronunciationSpeechMatcherTest, RecitationMatcherTest, RecitationProgressTrackerTest (+8)

- L15 `private fun String.daggerWawToAlif(): String`
- L21 `private fun String.innerSilentAlif(): String =`
- L25 `private class Memo<V>(private val limit: Int`
- L27 `fun get(key: String, compute: () -> V): V`
- L46 `private fun removeSilentMarkedLetters(value: String): String`: Removes the base letter that immediately carries the small round zero. It is deliberately not an "all final alifs are silent" rule: in أُو۟لَٰٓئِكَ on…
- L48 `private fun removeSilentMarkedLettersRaw(value: String): String =`
- L60 `fun normalizeArabicForMatch(value: String): String`
- L62 `private fun normalizeArabicForMatchRaw(value: String): String`
- L77 `private fun normalizeArabicWithSmallAlif(value: String): String`
- L79 `private fun normalizeArabicWithSmallAlifRaw(value: String): String`
- L97 `fun normalizeArabicForComparison(value: String): String`: Comparison-only spelling normalization; it never changes displayed Quran text.
- L109 `fun arabicWordsEquivalent(first: String, second: String): Boolean`: Treats a written dagger alif as a required pronounced carrier. The comparison can therefore accept the spoken alif in "مالك" and "العالمين", but never…
- L120 `fun arabicSpellingForms(value: String, allowSpeechTaMarbutaSubstitution: Boolean): Set<String>`: Android speech providers sometimes transcribe a final ta marbuta as ه. Keep the Quran/reference spelling untouched and allow that substitution only fr…
- L134 `fun quranWordMatchesAllowCanonicalSpelling(word: QuranWord, observed: String): Boolean`
- L142 `private fun foldSpelling(value: String): String`
- L144 `private fun foldSpellingRaw(value: String): String`
- L162 `fun writtenSpellingForms(wordText: String): Set<String>`: Ordinary written spellings of a Quran word, as a speech-to-text service writes it: every mark removed, every letter kept (including the final alif tha…
- L164 `private fun writtenSpellingFormsRaw(wordText: String): Set<String>`
- L176 `fun alt(src: String)`
- L219 `private fun normalizeArabicForMatchKeepingLetters(value: String): String =`
- L225 `fun matchesWrittenSpelling(word: QuranWord, observed: String): Boolean`: True when the recognizer wrote the word in its ordinary written spelling.
- L235 `fun quranWordMatches(word: QuranWord, observed: String): Boolean =`
- L238 `private fun matchesProvidedForms(word: QuranWord, observed: String): Boolean`
- L263 `enum class WordStatus { MATCHED, MISSING, EXTRA_OR_UNEXPECTED, UNCERTAIN }`
- L265 `data class WordEvaluation(…)`
- L271 `data class RecitationEvaluation(…)`
- L286 `fun canonicalizeRecognizedTranscript(raw: String, evaluation: List<WordEvaluation>): String`: Converts only successfully matched speech tokens to their canonical Quran spelling for the visible transcript. The raw observed token remains in the e…
- L303 `fun canonicalMatchedWord(expected: QuranWord?, observed: String?): String? =`: The visible current word uses the Quran spelling once the token matched.
- L310 `object RecitationMatcher`: Aligns speech with Quran words. Repeated words are resolved from the current recitation cursor first, not by an unrestricted global search.
- L315 `private enum class AlignmentOp { MATCH, SUBSTITUTE, DELETE, INSERT }`
- L317 `private data class AlignmentStep(…)`
- L323 `private data class Candidate(…)`
- L329 `fun evaluate(…)`
- L397 `fun mergePrevious(…)`: Preserve already-judged words when a recognizer returns a shorter/rebased segment.
- L409 `private fun summarize(words: List<WordEvaluation>, unexpected: Int): RecitationEvaluation`
- L425 `private fun alignGreedy(expected: List<QuranWord>, observed: List<String>): List<AlignmentStep>`: Walk from the current anchor and prefer the earliest local match. A global edit-distance backtrace can choose a later duplicate when two repeated Qura…
- L462 `private fun align(expected: List<QuranWord>, observed: List<String>): List<AlignmentStep>`

## `data/RecitationProgressTracker.kt` (854 lines)

Used by: LocalBackup, LocalRecitationErrorStore, MainActivity, OpeningBasmalaProgressTracker, QuranViewModel  
Tests: AsrTranscriptAuditTest, ConjunctionDropTest, CorrectionFlowSimTest, CorrectionSettingsTest, DaggerAlifClassTest, LocalMemorizationProgressStoreTest, LocalRecitationErrorStoreTest, LogExportTest, MispronunciationBoundaryTest, MuqattaatTest, OpeningBasmalaProgressTrackerTest, RecitationProgressTrackerTest (+4)

- L6 `data class RecitationProgressInput(…)`: Stable input from either the online recognizer or a local recognizer.
- L14 `enum class CorrectionKind`
- L20 `enum class CorrectionPhase`
- L27 `data class CorrectionRequest(…)`
- L38 `data class RecitationProgressResult(…)`
- L56 `class RecitationProgressTracker(…)`: Keeps recitation progress inside an ayah instead of searching the whole surah. It commits only final/segment-complete recognizer output; unstable part…
- L107 `fun updateSettings(newSettings: CorrectionSettings)`
- L111 `fun reset()`
- L140 `fun startFromAyah(ayahIndex: Int)`: Start a new recitation session from a chosen ayah and discard the prior session judgement.
- L146 `fun startFromPosition(ayahIndex: Int, localWordIndex: Int)`: Start a fresh session from an exact Quran word position.
- L153 `fun resumeFrom(ayahIndex: Int, localWordIndex: Int)`: Prepare a fresh recognizer segment while preserving the current ayah and evaluations.
- L166 `fun update(input: RecitationProgressInput): RecitationProgressResult`
- L270 `fun globalWordIndex(ayahIndex: Int, localWordIndex: Int): Int?`
- L276 `private fun suffixAfterCommitted(tokens: List<String>): List<String>`
- L287 `private fun acceptStableToken(…)`
- L438 `private fun isConjunctionWord(matchText: String): Boolean`
- L444 `private fun confirmsNext(segment: List<String>, segmentIndex: Int, laterIndex: Int): Boolean`: The token after [segmentIndex] also matches the word after [laterIndex] (or [laterIndex] is the ayah's last word and the token is the last of the segm…
- L450 `private fun isPreviousAyahStart(segment: List<String>, segmentIndex: Int): Boolean`
- L462 `private fun matchesCurrentExpected(token: String): Boolean`
- L473 `private fun isPotentialWordPrefix(token: String): Boolean`
- L489 `private fun consecutiveIssueCount(…)`
- L538 `fun acceptHeard(ayahIndex: Int, wordIndex: Int): Boolean`: On-device engine: the next expected word was heard. No text is passed, so no canonical word is ever presented as recognizer output. Returns false when…
- L559 `fun applyFinding(ayahIndex: Int, wordIndex: Int, observed: String): CorrectionRequest?`: On-device engine: a finding after the take ended. It reopens the barrier at that word and returns the correction to play, or null when automatic corre…
- L572 `fun currentResult(correction: CorrectionRequest?`: State after [acceptHeard] / [applyFinding], in the same shape [update] returns.
- L589 `private fun isClearJump(segment: List<String>, segmentIndex: Int): Boolean`
- L607 `private fun acceptedGlobalWordIndex(token: String, fallback: Int): Int`
- L616 `private fun markMatched(localIndex: Int, observed: String)`
- L636 `private fun markMissing(localIndex: Int)`
- L642 `private fun resetFollowingWordsToUncertain(localIndex: Int)`
- L653 `private fun markWrong(localIndex: Int, observed: String)`
- L659 `private fun correctionForIfEnabled(…)`
- L677 `private fun correctionFor(…)`
- L696 `private fun noteIssue(): Int`: One issue event, counted across segments so the whole-ayah rule can actually reach its threshold.
- L702 `private fun noteMatch() { consecutiveIssueAyah`
- L704 `private fun shouldReadWholeAyah(issueCount: Int): Boolean =`
- L707 `private fun clearCorrectionIfResolved(globalIndex: Int?)`
- L714 `private fun currentAyahHasUnresolvedError(): Boolean`
- L722 `private fun advanceAyah()`
- L738 `private fun currentGlobalWordIndex(): Int`
- L743 `private fun setEvaluation(globalIndex: Int, evaluation: WordEvaluation)`
- L760 `private fun buildEvaluation(): RecitationEvaluation`
- L773 `private fun matchCompleteAyahFromReference(tokens: List<String>): Boolean`: Uses the complete Sheikh-derived ayah phrase as a second-level check. It runs only at the beginning of an ayah and only on a stable complete phrase, s…
- L797 `private fun matchesWord(ayahIndex: Int, localWordIndex: Int, observed: String): Boolean`
- L820 `private fun tokenize(text: String): List<String>`: Preserve the recognizer token as observed data. Arabic normalization is performed only inside the speech matcher; it must not turn the observed result…
- L824 `private fun rawLastToken(text: String): String? =`
- L827 `private fun longestCommonPrefix(first: List<String>, second: List<String>): Int`
- L834 `private class Shared(val words: List<QuranWord>, val pristine: List<WordEvaluation>)`
- L836 `companion object`
- L839 `private fun sharedFor(ayahs: List<QuranAyah>): Shared`
- L851 `fun prewarm(ayahs: List<QuranAyah>) { sharedFor(ayahs) }`: Build the shared word tables off the main thread before the first recitation starts.

## `data/Reciters.kt` (46 lines)

Used by: AudioDownloadManager, AudioDownloadSettings, AudioDownloader, AudioPackStore, FirstOpenSetup, QuranComAudio, QuranViewModel, ReferenceAudioPlayer  
Tests: RecitersTest

- L5 `data class Reciter(val id: Int, val arabicName: String, val style: String?)`
- L7 `private fun styleAr(s: String)`
- L11 `object Reciters`: The 12 recitations api.quran.com/api/v4/resources/recitations lists (checked live). Default stays id 6, as in v11.
- L27 `fun byId(id: Int)`
- L33 `fun ensureLoaded(context: Context)`
- L40 `fun select(context: Context, id: Int)`

## `data/RecognitionUpdate.kt` (19 lines)

Used by: OnlineSpeechSession, QuranViewModel, SpeechEngine, SpeechEngineFactory  

- L3 `sealed interface RecognitionUpdate`
- L4 `data object Started : RecognitionUpdate`
- L5 `data class Text(…)`
- L16 `data class Failed(val message: String, /** True when the recognizer failed because there is no network, not because of the app. */`
- L17 `data object Stopped : RecognitionUpdate`

## `data/RecognizerForms.kt` (192 lines)

Used by: ContentBackend, QuranRepository, QuranViewModel  
Tests: RecognizerFormsIdentityTest, RecognizerFormsOfflineCostTest, RecognizerFormsTest

- L22 `object RecognizerForms`: The ordinary written spelling of each word, used only to compare what a speech recogniser heard with the Quran word on screen (ذلك for ذَٰلِكَ, يا أيه…
- L37 `fun dir(context: Context): File =`
- L40 `fun file(context: Context, surah: Int): File`
- L43 `fun signature(context: Context): Long`: Changes when the stored copy changes, so the parsed Quran cache is rebuilt with the new forms.
- L52 `fun needsRefresh(context: Context, nowMs: Long`: True when any surah is missing or older than [CACHE_MS]. Cheap: file checks only.
- L59 `fun stripMarks(text: String): String`: Marks and Quranic annotation signs a recogniser never writes.
- L76 `fun buildForms(text: String, wordCount: Int): List<String>?`: One form per word of [wordCount], or null when the ayah cannot be aligned. The join rule is ours, not Quran Foundation's: their plain text is the inpu…
- L96 `fun wordCounts(ayahs: List<QuranAyah>): Map<String, Int> =`: ayah key -> word count of this app's text.
- L100 `fun buildAll(verses: Map<String, List<String>>, wordCounts: Map<String, Int>): Map<String, List<String>>`: Builds forms for every ayah of [verses] that can be aligned to [wordCounts]. Ayah key is "surah:ayah".
- L110 `fun readCached(context: Context, wordCounts: Map<String, Int>): Map<String, List<String>>`: Forms from the stored copy, for the ayahs [wordCounts] describes. Empty when nothing is stored yet. Never throws.
- L132 `fun refresh(context: Context, nowMs: Long`: Downloads the surahs that are missing or older than [CACHE_MS] and stores them. Blocking: call off the main thread. A surah is stored only after its w…
- L153 `private fun fetchSurah(context: Context, surah: Int): Boolean`
- L177 `fun applyTo(ayahs: List<QuranAyah>, forms: Map<String, List<String>>): List<QuranAyah>`: Adds [forms] to the loaded ayahs and registers the multi-token ones with the recogniser. Ayahs without a form, or whose form does not line up with the…
- L188 `fun registerSpaced(forms: Map<String, List<String>>)`: The joined forms are process state in [RecognizerSpacedForms]; every launch and every refresh refills it.

## `data/RecognizerSpacedForms.kt` (43 lines)

Used by: Muqattaat, QuranRepository, RecognizerForms  
Tests: AsrTranscriptAuditTest, RecognizerSpacedFormsTest, TrackerCorpusAuditTest

- L8 `object RecognizerSpacedForms`: Speech-to-text writes a few Quran words as two tokens (يا أيها, يا قوم, ها أنتم). Consecutive recognizer tokens that form one of those known standard …
- L11 `private fun fold(value: String): String`
- L17 `fun register(forms: Collection<String>)`
- L21 `fun join(tokens: List<String>): List<String>`

## `data/ReferenceAudioPlayer.kt` (462 lines)

Used by: QuranViewModel, TimingWordMapper  
Tests: ReferenceAudioWindowTest, ReferenceTimingFromSegmentsTest, TimingWordMapperTest

- L10 `data class TimingSegment(…)`: A contiguous reference segment in milliseconds from the selected reciter's ayah audio.
- L23 `internal fun TimingSegment.withCorrectionPadding(…)`: Expands a word clip only into measured inter-word silence. It cannot cross a neighbouring canonical segment, so the correction remains one word.
- L44 `class ReferenceTimingRepository`: Word timings of the current reciter's own ayah audio, taken from the Quran Foundation API segments (WordTimingRepository). Nothing is bundled in the A…
- L48 `private fun key(reciterId: Int, surah: Int)`
- L50 `fun forAyah(surah: Int, ayah: Int): List<TimingSegment> =`
- L54 `fun isSettled(surah: Int, nowMs: Long`: True when this surah was loaded for the current reciter, or a failed attempt is less than 30 s old (no retry loop).
- L59 `fun putSurah(reciterId: Int, surah: Int, perAyah: Map<Int, List<TimingSegment>>?, nowMs: Long`
- L64 `companion object`
- L71 `fun fromSegments(segs: List<WordTimingRepository.Seg>, wordCount: Int): List<TimingSegment>`: One window per canonical word, in order. The first segment for a word position wins, segments past the last word (ayah marker) are ignored, and a word…
- L101 `class ReferenceAudioPlayer(private val context: Context)`: Plays a local file or streams a public URL without persisting the streamed media.
- L112 `fun playLocalFile(filePath: String, startMs: Int, endMs: Int, onFinished: () -> Unit`
- L115 `fun playRemoteUrl(url: String, startMs: Int, endMs: Int, onFinished: () -> Unit`
- L118 `fun playWord(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit`
- L128 `fun playCorrection(…)`: Plays a correction according to the user policy. A whole-ayah request is represented by the first-error word followed by the complete ayah when that o…
- L173 `fun playWordThenWholeAyah(…)`: Backward-compatible default policy used by older callers and tests.
- L188 `data class QueueItem(…)`
- L197 `fun playQueue(…)`: Plays a cancellable sequence; it owns no background service and stops on stop().
- L206 `fun next()`
- L222 `private data class PlaybackItem(…)`
- L231 `private fun playSequence(…)`
- L242 `fun playNext()`
- L267 `private fun playDataSource(source: String, startMs: Int, endMs: Int, onFinished: () -> Unit) =`
- L270 `private fun playDataSource(source: String, assetPath: String?, segment: TimingSegment?, onFinished: () -> Unit) =`
- L273 `private fun playDataSourceFb(…)`
- L305 `private fun ayahFallback(source:String,onFinished:()->Unit):(() -> Unit)?`: v18: an ayah played from the built-in direct URL falls back to the Quran Foundation metadata API once, then stops with a clear message.
- L310 `private fun retryAyahViaApi(source:String,onFinished:()->Unit)`
- L325 `private fun localWordFile(source:String):java.io.File?=runCatching`
- L332 `private fun localAyahFile(source:String):java.io.File?=runCatching`
- L337 `private fun playResolvedDataSource(source:String,assetPath:String?,segment:TimingSegment?,onFinished:()->Unit,onError:(()->Unit)?=`
- L445 `fun positionMs(): Int`: v25.9: playback position of the current ayah file in ms, or -1 when nothing is playing.
- L447 `fun stop()`

## `data/RemoteAssetManager.kt` (108 lines)

Used by: QuranViewModel  

- L9 `class RemoteAssetManager(context: Context)`: Resolves streamed Online audio and bundled Offline audio.
- L14 `companion object`
- L18 `fun audioFileName(surah: Int, ayah: Int): String`
- L24 `fun audioUrlFor(surah: Int, ayah: Int): String =`
- L28 `fun audioUrl(surah: Int, ayah: Int): String`
- L30 `fun cachedAudioFile(surah: Int, ayah: Int): File?`
- L35 `fun isSurahDownloaded(surah: Int, ayahCount: Int): Boolean =`
- L38 `fun downloadedAyahCount(surah: Int, ayahCount: Int): Int =`
- L42 `fun materializeBundledAyah(surah: Int, ayah: Int): File?`: Copies one bundled Offline AAC/M4A file to private storage so MediaPlayer can seek it.
- L57 `private fun bundledAudioFileName(surah: Int, ayah: Int): String =`
- L60 `fun bundledAudioAssetPath(surah: Int, ayah: Int): String =`
- L63 `fun isBundledOfflineAudioAvailable(surah: Int, ayah: Int): Boolean`
- L67 `fun deleteSurah(surah: Int, ayahCount: Int)`
- L71 `fun downloadAyah(surah: Int, ayah: Int): File`
- L81 `private fun fetchToFile(url: String, target: File)`
- L92 `private fun open(url: String): HttpURLConnection`

## `data/SaveMarks.kt` (78 lines)

Used by: Khatma, KhatmaList, KhatmaReminders, KhatmaScreen, LocalBackup, LocalRecitationErrorStore, LogExport, MainActivity, QuranViewModel  
Tests: KhatmaListLogicTest, KhatmaTest, LogExportTest, SaveMarksTest

- L6 `enum class SaveMarkKind { HIFZ, READ }`: HIFZ = tasmee/memorization. READ = reading and listening to a reciter. The two are kept apart.
- L8 `data class SaveMark(…)`
- L20 `object SaveMarkLogic`: Pure logic (no Android, no org.json) so it is unit-testable.
- L28 `fun upsert(…)`: v25.56 (user 38706407): every save ADDS a record (nothing is overwritten) so the user can go back and see progress, newest first. The only exception: …
- L47 `fun forKind(marks: List<SaveMark>, kind: SaveMarkKind)`
- L49 `fun encode(marks: List<SaveMark>): String`
- L53 `fun decode(raw: String?): List<SaveMark>`
- L62 `class LocalSaveMarkStore(context: Context)`
- L64 `fun list(): List<SaveMark>`
- L65 `fun save(marks: List<SaveMark>) { prefs.edit().putString("marks", SaveMarkLogic.encode(marks)).apply() }`
- L69 `object HistoryRowsPref`: v25.58 (user 38886647): the RETENTION cap per kind (hifz marks, reading marks, hifz sessions, reading sessions). Default 4. Records beyond it are drop…
- L71 `private fun p(c: Context)`
- L72 `fun get(c: Context): Int`
- L74 `fun getErrors(c: Context): Int`: v25.59 (user 38940327): corrected words are grouped by surah; this many surahs are kept (default 4, adjustable).
- L75 `fun setErrors(c: Context, n: Int) { p(c).edit().putInt("error_surahs", n.coerceIn(1, 114)).apply() }`
- L76 `fun set(c: Context, n: Int) { p(c).edit().putInt("rows", n.coerceIn(1, 100)).apply() }`

## `data/SetupProgress.kt` (59 lines)

Used by: FirstOpenSetup, LineFitCache, MainActivity, QuranViewModel  
Tests: FirstOpenSetupTest

- L10 `object SetupProgress`: Real progress of the work the app does on its first open, read by the first-launch setup screen. Nothing here is a timer: [localDone] counts finished …
- L12 `enum class Layout { UNKNOWN, NOT_NEEDED, DOWNLOADING, FAILED, APPLIED }`
- L21 `fun localStep() { _localDone.value`
- L22 `fun layoutPage(done: Int) { _layoutPages.value`
- L23 `fun layout(l: Layout) { _layout.value`
- L26 `fun fraction(local: Int, pages: Int, layout: Layout, fit: Float): Float`: 0..1 of the three things the screen waits for: local load 50%, layout download 25%, line-fit pass 25%.
- L39 `fun finished(local: Int, layout: Layout, fit: Float): Boolean =`: All three are done: local load, layout resolved (applied, not needed or failed), line-fit pass finished.
- L43 `fun unfinished(local: Int, layout: Layout, fit: Float): String`: Names what is still running, for the log line when the screen's cap is what closes it.

## `data/SpeechEngine.kt` (8 lines)

Used by: OnlineSpeechSession, QuranViewModel, SpeechEngineFactory  

- L4 `interface SpeechEngine`: A live speech-to-text source that reports through RecognitionUpdate.
- L5 `fun start()`
- L6 `fun stop()`

## `data/SpeechEngineFactory.kt` (9 lines)

Used by: QuranViewModel  

- L6 `object SpeechEngineFactory`: Builds the active engine: the Android system recognizer (needs Internet through the installed provider).
- L7 `fun create(context: Context, onUpdate: (RecognitionUpdate) -> Unit): SpeechEngine`

## `data/Tafsir.kt` (301 lines)

Used by: ContentBackend, MeasuredSizes, TafsirDownloadManager, TafsirDownloadSettings, TafsirUi  
Tests: ContentBackendTest, ContentPackTest, TafsirBackendFallbackTest, TafsirDownloadTest, TafsirRowsTest

- L9 `data class TafsirBook(val id: Int, val name: String)`: Selected Arabic tafsir books of the Quran.Foundation API (api.quran.com/api/v4/resources/tafsirs, checked live 2026-11-30).
- L11 `object TafsirBooks`
- L22 `fun byId(id: Int)`
- L26 `sealed class TafsirResult`: One API answer for one ayah: [text] is shared by every key in [verses] (grouped entries).
- L27 `data class Found(val text: String, val verses: List<String>) : TafsirResult()`
- L28 `object Absent : TafsirResult()`
- L29 `object Failed : TafsirResult()`
- L32 `sealed class TafsirRow`
- L34 `data class Own(val surah: Int, val ayah: Int, val text: String, val sharedWith: List<String>) : TafsirRow()`: Show the text here. [groupEnd] is the last page ayah that shares it (null when the group has no other page ayah).
- L36 `data class Member(val surah: Int, val ayah: Int, val ownerKey: String) : TafsirRow()`: Text is shown under [ownerKey] earlier on this page.
- L38 `data class Missing(val surah: Int, val ayah: Int) : TafsirRow()`: The API has no text for this ayah in this book.
- L39 `data class Loading(val surah: Int, val ayah: Int) : TafsirRow()`
- L40 `data class Error(val surah: Int, val ayah: Int) : TafsirRow()`
- L49 `object TafsirCoverage`: Ayahs the API returns no entry of their own for, but whose text is covered inside a neighbouring ayah's entry in the same book. Measured against api.q…
- L59 `object Tafsir`
- L65 `fun cleanHtml(html: String): String =`: The API returns small HTML (span class green/blue, br, p). Keep the text and paragraph breaks only.
- L71 `fun parse(body: String): TafsirResult`
- L82 `fun rows(pageAyahs: List<Pair<Int, Int>>, results: Map<String, TafsirResult?>): List<TafsirRow>`: Pure layout of one page: for each page ayah (in order) the first ayah of a group shows the text; later page ayahs in the same group point to it. An ay…
- L111 `fun url(book: Int, surah: Int, ayah: Int)`: Overridable in tests (local server).
- L112 `fun chapterUrl(book: Int, surah: Int)`
- L121 `fun fetchChapter(dir: File, book: Int, surah: Int): Int`: One request for a whole surah. Entries with text become per-ayah cache files (verses = that ayah only; group members are resolved by [downloadSurah] w…
- L146 `private fun fetchChapterBackend(dir: File, book: Int, surah: Int): Int`: Backend mode: one file per surah from the owner's host. Writes per-ayah cache files; returns entries written or -1 (also on 404: not published yet, tr…
- L169 `fun fetchPackBackend(dir: File, book: Int, pack: Int): Int`: Backend mode, 1.0.3: one archive (several surahs) in one request. Returns the number of surahs completed, -1 on any failure, -2 when the archive is no…
- L197 `fun prefetchPacks(dir: File, book: Int, surahs: Collection<Int>, cancelled: () -> Boolean, networkOk: () -> Boolean, requests: jav`: Fetch the archives that cover the not-yet-complete surahs of [surahs]. Failures are ignored here: the per-surah download that follows fills any gap.
- L208 `fun downloadSurah(dir: File, book: Int, surah: Int, ayahCount: Int, cancelled: () -> Boolean, networkOk: () -> Boolean, progress: `: Download one surah: chapter request first (once), then single-ayah requests only for ayahs the chapter list did not give text for. Returns a status me…
- L210 `fun have()`
- L234 `fun refreshStale(dir: File?)`: Quran Foundation terms: a stored copy must be refreshed at least every 7 days. Once per process, in the background: for every surah with files older t…
- L269 `private fun fetchRaw(book: Int, surah: Int, ayah: Int): String?`: Raw single-ayah answer to store: the response body, "ABSENT" for 404, or null on any failure (keep the old copy).
- L278 `fun fetch(cacheDir: File?, book: Int, surah: Int, ayah: Int): TafsirResult`: Disk cache (Found and Absent only, never a failure). Blocking: call off the main thread.

## `data/TafsirDownloadManager.kt` (83 lines)

Used by: TafsirDownloadSettings  

- L15 `class TafsirDownloadManager private constructor(private val context: Context)`: Optional offline tafsir (user 41518153), same shape as the audio downloads: pick one book, download per surah or the whole book. Each ayah answer is s…
- L16 `data class JobState(val running: Boolean`
- L25 `fun key(book: Int, surah: Int)`
- L26 `private fun set(k: Int, s: JobState) { _jobs.value`
- L27 `private fun files(book: Int, surah: Int): List<File>`
- L29 `fun countsBySurah(book: Int): IntArray`
- L34 `fun usedBytes(book: Int): Long`
- L36 `fun start(book: Int, surah: Int, ayahCount: Int)`
- L59 `fun startMany(book: Int, surahs: List<Pair<Int, Int>>)`: Download several surahs of one book. With the content host this first fetches the archives that cover them (a whole book is 8 requests), then starts t…
- L74 `fun pause(book: Int, surah: Int) { cancel[key(book, surah)]`
- L75 `fun delete(book: Int, surah: Int) { val k`
- L76 `fun deleteBook(book: Int) { for (s in 1..114) cancel[key(book, s)]`
- L78 `companion object`
- L80 `fun get(ctx: Context): TafsirDownloadManager`

## `data/TasmeePerf.kt` (29 lines)

Used by: QuranViewModel  

- L4 `object TasmeePerf`: v24.2: lightweight on-device timing of the per-recognizer-update path (main thread). In memory; exported in the Log report.
- L5 `private class Stat { var n`
- L23 `fun row(name: String, s: Stat): List<Any>`

## `data/TasmeeRanges.kt` (14 lines)

Used by: QuranViewModel  
Tests: TasmeeRangesTest

- L3 `object TasmeeRanges`
- L5 `fun span(values: List<Int>, from: Int, to: Int, min: Int, max: Int): Pair<Int, Int>?`: First and last ayah index whose value (page or juz) lies in lo..hi (swapped if reversed). Null when none or out of bounds.

## `data/TimingWordMapper.kt` (63 lines)

Used by: QuranViewModel  
Tests: TimingWordMapperTest

- L4 `object TimingWordMapper`: Maps canonical Word positions to the precomputed selected-reciter ayah windows.
- L8 `fun forWord(ayah: QuranAyah, timings: List<TimingSegment>, localWordIndex: Int): TimingSegment?`
- L22 `private fun repairSuspiciousEdgeCue(…)`: QUL occasionally emits a tiny first/last cue outside the spoken edge of an ayah. Playing that raw cue produces silence or a neighbouring fragment even…
- L54 `fun wholeAyah(ayah: QuranAyah, timings: List<TimingSegment>): TimingSegment?`

## `data/WordDisplayRules.kt` (46 lines)

Used by: AudioDownloadSettings, MainActivity, WordReferenceLineView  
Tests: HifzMushafLayoutRegressionTest, WordDisplayRulesTest

- L6 `object WordDisplayRules`: Colour and visibility rules for words in the tasmee/hifz views. Colours are exactly the v11 values.
- L13 `fun background(status: WordStatus?, isCurrent: Boolean): Long`
- L20 `enum class Shown { CORRECT_WORD, CURRENT_SPOKEN, DOT, HIDDEN }`
- L26 `fun shown(hidden: Boolean, onlySpoken: Boolean, status: WordStatus?, revealed: Boolean, isCurrent: Boolean): Shown`: hidden = the "hide ayahs" mode. onlySpoken (new, default on) removes the dots so only words already said or judged appear. A judged word always shows …
- L37 `fun pageWordVisible(hidden: Boolean, status: WordStatus?, revealed: Boolean): Boolean =`: v24.8: the mushaf page surface keeps its fixed line layout, so a word is either drawn or transparent. Same rule as the old per-ayah view with "only sp…
- L40 `fun onlySpoken(context: Context): Boolean =`
- L42 `fun setOnlySpoken(context: Context, v: Boolean)`

## `data/WordPack.kt` (120 lines)

Used by: AudioDownloadManager, ReferenceAudioPlayer  
Tests: WordPackTest

- L8 `class WordPackStore(private val root: File)`: Private storage for per-word audio (Quran.com wbw files). One index file per surah guards against misaligned words.
- L12 `fun file(s: Int, a: Int, w: Int)`
- L13 `fun part(s: Int, a: Int, w: Int)`
- L14 `fun index(s: Int)`
- L15 `fun ensureDir() { root.mkdirs() }`
- L16 `private fun surahFiles(s: Int)`
- L17 `fun surahCount(s: Int)`
- L18 `fun surahBytes(s: Int)`
- L20 `fun countsBySurah(): IntArray`: One directory pass for all 114 surahs (index 1..114).
- L25 `fun usedBytes()`
- L26 `fun deleteSurah(s: Int) { root.listFiles { f -> f.name.startsWith("%03d".format(java.util.Locale.ROOT, s)) }?.forEach { it.delete(`
- L27 `fun deleteAll() { root.deleteRecursively() }`
- L30 `fun writeIndex(s: Int, lines: List<String>) { ensureDir(); index(s).writeText(lines.joinToString("\n")) }`: Index lines: "n<TAB>ayah<TAB>wordCount" and "w<TAB>ayah<TAB>pos<TAB>imlaei<TAB>uthmani" (normalized).
- L32 `private companion object { val indexCache`
- L34 `private class ParsedIndex(val stamp: Long, val counts: Map<Int, Int>, val words: Map<Long, Pair<String, String>>)`
- L37 `private fun indexFor(s: Int): ParsedIndex?`: The per-surah index is parsed once and reused while the file is unchanged (it used to be re-read for every word played, on the main thread).
- L54 `fun localWord(s: Int, a: Int, w: Int, count: Int, normalizedText: String): File?`: Local file for a word only if complete and the API's word identity and count match what the app asks for.
- L66 `class WordDownloader(…)`
- L72 `data class Entry(val ayah: Int, val pos: Int, val url: String)`
- L75 `fun listWords(surah: Int): List<Entry>`: One request per surah: all words with audio url and imlaei text. Also writes the identity index.
- L102 `fun downloadSurah(surah: Int, cancelled: () -> Boolean, progress: (done: Int, total: Int) -> Unit): AudioDownloader.Result`
- L118 `fun wordUrls(surah: Int)`

## `data/WordReferenceLayout.kt` (163 lines)

Used by: AyahSelection, LineFitCache, LineWordSpans, MainActivity, Muqattaat, ParsedCache, QuranComLayout, QuranViewModel, WordReferenceLineView  
Tests: AyahMarkerDigitsTest, AyahSelectionTest, LineContainmentTest, LineWordSpansTest, OpeningPageJustifyTest, ParsedCacheTest, WordReferenceLayoutTest

- L7 `data class WordReferenceAyahNumber(…)`
- L14 `data class WordReferenceLine(…)`
- L30 `fun WordReferenceLine.displayText(): String`: v23.1: Android shapes the multi-digit ayah-end numbers of the KFGQPC font in reverse order (user screenshot, page 3: 12 drew as 21, 10 drew as a dot o…
- L42 `data class WordReferencePage(…)`
- L47 `class WordReferenceLayout(…)`
- L57 `fun hasPage(page: Int): Boolean`
- L60 `fun linesForPage(page: Int): List<WordReferenceLine> =`
- L63 `fun ayahKeysForPage(page: Int): List<Pair<Int, Int>> =`
- L73 `fun pageForAyah(surah: Int, ayah: Int): Int? =`
- L76 `companion object`
- L77 `fun loadBundled(context: Context): WordReferenceLayout`
- L87 `fun load(context: Context): WordReferenceLayout`: Uses the downloaded quran.com layout when present and valid; otherwise the bundled Word layout.
- L95 `internal fun withModelPages(downloaded: WordReferenceLayout, bundled: WordReferenceLayout): WordReferenceLayout`: v23.3: pages 1 and 2 (Al-Fatiha, first page of Al-Baqarah) follow the user's picture models (user 26138634/39); the bundled data carries that arrangem…
- L101 `fun loadPreview(context: Context): WordReferenceLayout`
- L106 `fun fromJson(raw: String): WordReferenceLayout`

## `data/WordTimingRepository.kt` (147 lines)

Used by: AudioDownloader, QuranViewModel, ReferenceAudioPlayer  
Tests: ReferenceTimingFromSegmentsTest, SegmentExpansionTest

- L15 `object WordTimingRepository`: v25.11: per-word timings of the chosen reciter's own ayah files (Quran.Foundation verse audio segments). One request per surah. They are saved next to…
- L17 `data class Seg(val wordPos: Int, val startMs: Int, val endMs: Int)`: wordPos (1-based), startMs, endMs, relative to the start of that reciter's ayah file.
- L21 `fun get(store: AudioPackStore, reciterId: Int, surah: Int, ayah: Int): List<Seg>`: Blocking (file/network): run off the main thread. Empty list = no word timings for this reciter/ayah.
- L27 `fun surahMap(store: AudioPackStore, reciterId: Int, surah: Int): Map<Int, List<Seg>>?`: Whole-surah word segments of [reciterId] (file, else Quran Foundation API). Blocking. Null when unavailable.
- L36 `fun saveForDownload(store: AudioPackStore, reciterId: Int, surah: Int): Boolean`: Called by the downloader after a surah's audio is complete. Best effort; returns true when timings are stored.
- L44 `private fun saveIfDownloaded(store: AudioPackStore, surah: Int, m: Map<Int, List<Seg>>)`
- L54 `private fun readFile(store: AudioPackStore, surah: Int): Map<Int, List<Seg>>?`
- L64 `private fun fetchSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>? =`: The host's own copy first (ContentBackend, one file per reciter and surah), the Quran Foundation API as the net.
- L72 `private fun hostSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>?`: The host file is the same response the API gives, so the same parser reads it. A 200 that carries nothing usable (no verses, no segments anywhere, ano…
- L87 `private fun apiSurah(reciterId: Int, surah: Int): Map<Int, List<Seg>>?`
- L94 `private fun parseVerses(verses: JSONArray): Map<Int, List<Seg>>`: Shared by the host file and the API response: verse_number -> one window per word (empty lists kept as they are).
- L111 `fun expand(raw: List<IntArray>): List<Seg>`: v16: turns Quran.Foundation `[startWord0, endWordExclusive, startMs, endMs]` rows into one window per word (1-based, in order). QF merges a word with …
- L145 `fun wordAt(segs: List<Seg>, posMs: Int): Int?`: Word being recited at [posMs]: the last word that has started (it stays lit through short gaps); null before the first word.

# Scripts, backend, native, CI

- `.github/ci/capture-reader-top.sh` (90 lines): Captures the top of the reader for two APKs in the same emulator: the released 1.0.10 and the candidate.. Functions: log, shot, dump, has_text, tap, run_case
- `.github/ci/capture-tafsir-lines.sh` (158 lines): Captures the tafsir screen on the candidate: one still where an ayah's text is covered by a neighbour,. Functions: log, shot, dump, keep, has_text, gotit, tap, open_surah, goto_page, open_tafsir, shot_when_visible
- `.github/workflows/build-main-identity.yml` (60 lines)
- `.github/workflows/build.yml` (97 lines)
- `.github/workflows/candidate-1.0.11-fresh.yml` (63 lines)
- `.github/workflows/capture-reader-top.yml` (76 lines)
- `.github/workflows/capture-tafsir-lines.yml` (87 lines)
- `app/build.gradle.kts` (118 lines)
- `backend/qf-sync/sync.mjs` (79 lines): Quran Foundation Content Sync -> static JSON for the app. Needs QF_CLIENT_ID and QF_CLIENT_SECRET (never printed, never . Functions: token, api
- `backend/qf-sync/test/transform.test.mjs` (30 lines)
- `backend/qf-sync/transform.mjs` (78 lines): Pure transforms from Quran Foundation Content Sync snapshots to the small JSON files the app reads.. Functions: tafsirBySurah, verseKeyById, mushafPages, imlaeiWordsBySurah, verseRecordFields
- `build-lang.sh` (13 lines): usage: build-lang.sh KEYNAME(reclone-new2|reclone-new3) ID_SUFFIX LABEL OUTNAME
- `build.gradle.kts` (6 lines)
- `docs/waqf-audit/reverify.py` (129 lines): Re-derive the numbers in docs/WAQF-WORD-AUDIO.md against the live API.. Functions: get, normalized, normalized_word, main
- `native/build.sh` (20 lines): Rebuild app/src/main/jniLibs/arm64-v8a/libwhisper_jni.so (arm64-v8a only).
- `native/whisper_jni.cpp` (56 lines): include <jni.h>
- `runall.sh` (10 lines): !/bin/bash
- `scripts/align_quran_content_to_reference.py` (162 lines): Align every eligible application Quran token to quran.com-images word_arabic.. Functions: parse_args, reference_tokens, is_basmala_prefix, split_app_segments, aligned_word, main
- `scripts/analyze_quran_metadata.py` (97 lines): Analyze the Arabic-relevant structure of the supplied Tanzil Quran metadata XML.. Functions: attr_int, key, validate_boundary_rows, main
- `scripts/analyze_quran_png_layout.py` (86 lines): Measure deterministic page-layout signals from Quran-PNG without OCR.. Functions: ink_mask, bands, summarize, main
- `scripts/analyze_quran_word_comparison.py` (61 lines): Summarize the deterministic quran.com-images word comparison report.. Functions: difference_pair, category_for_pair, main
- `scripts/audit_husary_audio_boundaries.py` (337 lines): Audit Husary ayah containers against QUL word timing boundaries.. Functions: probe_duration_ms, percentile, rounded, make_row, main
- `scripts/audit_pronunciation_reference_inputs.py` (83 lines): Audit the local recitation inputs before building pronunciation metadata.. Functions: load_json, main
- `scripts/audit_quran_ayah_contract.py` (292 lines): Audit the Quran data contract before/after opening-basmalah migration.. Functions: norm, parse_sql_tuples, load_reference, load_timings, segment_bounds, main
- `scripts/audit_quran_png_source.py` (113 lines). Functions: payload, rows, as_int, line_item
- `scripts/bootstrap_build_box.sh` (17 lines): The sandbox box can be reset between runs. Rebuild it: toolchain (JDK21, Gradle 8.7, Android SDK 35 / build-tools 34).
- `scripts/build_husary_audio_timings.py` (194 lines): Build word timing data for Mahmoud Khalil Al-Husary from QUL.. Functions: load_json, fetch, main
- `scripts/build_pronunciation_reference.py` (236 lines): Build speech-only pronunciation metadata from Word-canonical Quran words.. Functions: normalize_spoken_with_madd, legacy_groups, load, main
- `scripts/build_quran_assets.py` (101 lines): Build immutable offline Quran assets from a Tanzil pipe-delimited export.. Functions: normalize_for_match, parse_source, validate, main
- `scripts/build_word_reference_ayahs.py` (214 lines): Build per-ayah/per-word Quran records from the supplied Word layout.. Functions: is_ayah_number, arabic_number, merge_layout_tokens, comparison_hint, load, main
- `scripts/build_word_reference_preview.py` (67 lines): Build a small first-render preview from the canonical Word-derived JSON.. Functions: main
- `scripts/check_quranlab_word_alignment.py` (39 lines): Compare the app's per-ayah word count with Quran Lab's phonetic words.
- `scripts/download_full_everyayah_audio.sh` (39 lines): !/usr/bin/env bash. Functions: download_one
- `scripts/download_husary_audio.py` (88 lines): Download the exact ayah MP3s used by the Online runtime into the Offline flavor.. Functions: file_name, download
- `scripts/download_husary_audio_parallel.sh` (19 lines): !/usr/bin/env bash
- `scripts/estimate_husary_audio_size.py` (45 lines): Estimate the total size of the current Husary ayah CDN without downloading files.. Functions: head
- `scripts/extract_quran_image_layout.py` (90 lines): Extract page/line/word layout rows from quran.com-images SQL seed data.. Functions: insert_values, main
- `scripts/extract_reference_timings.py` (26 lines): Extract all reciter timings from the locked quran-align release.
- `scripts/generate_quran_page_layout.py` (107 lines). Functions: payloads
- `scripts/generate_word_reference_layout.py` (132 lines). Functions: extract_pages, is_sura_heading, is_basmala, is_footer, arabic_number, line_numbers
- `scripts/generate_word_test_fixtures.py` (178 lines): Generate Kotlin test fixtures from the supplied Word-derived layout.. Functions: visible_tokens, find_line, word_at, first_token_containing, quran_match_text, kotlin_string, make_word, main
- `scripts/gr.sh` (13 lines): Build helper. Usage: sh scripts/gr.sh <logfile> <gradle args>. Writes "DONE rc=N" at the end of the log.
- `scripts/inspect_glyph_markers.py` (62 lines). Functions: section, tuples
- `scripts/inspect_quran_reference_exceptions.py` (42 lines): Inspect selected quran.com-images rows for a comparison exception.. Functions: load_validator, main
- `scripts/inspect_target_words.py` (15 lines)
- `scripts/inspect_timing_gaps.py` (13 lines)
- `scripts/list_missing_husary_audio.py` (21 lines): Print curl config lines for missing canonical Husary ayah files.
- `scripts/migrate_opening_basmala_out_of_ayahs.py` (112 lines): Migrate opening basmala out of non-Fatiha/non-Tawbah first ayahs.. Functions: fail, main
- `scripts/summarize_audio_audit.py` (30 lines): Print concise facts from a generated Husary boundary audit.
- `scripts/summarize_quran_image_layout.py` (19 lines): !/usr/bin/env python3
- `scripts/summarize_quran_png_layout.py` (19 lines): !/usr/bin/env python3
- `scripts/transcode_husary_audio_offline.py` (78 lines): Create Android-compatible, smaller Offline AAC copies from the exact Husary source MP3s.. Functions: sha256, convert
- `scripts/validate_full_quran_assets.py` (67 lines): Validate the current full Quran Word, Husary timing, and source MP3 assets.
- `scripts/validate_full_quran_matching.py` (57 lines): Validate that every canonical Quran word accepts its source matchText form.. Functions: normalize_for_match, normalize_with_small_alif, equivalent, main
- `scripts/validate_pronunciation_reference.py` (94 lines): Validate the generated speech-only pronunciation reference.. Functions: main
- `scripts/validate_quran_metadata_against_content.py` (54 lines): Validate Arabic metadata boundaries against the canonical Quran JSON sequence.. Functions: main
- `scripts/validate_quran_png_page_layout.py` (246 lines): Validate the 604-page structural layout against Quran-PNG-related references.. Functions: key_string, parse_args, fail, parse_metadata_page_sequences, validate_image_layout, validate_png_directory, main
- `scripts/validate_quran_word_text_against_image_layout.py` (396 lines): Compare app ayah words with quran.com-images word tokens.. Functions: parse_args, insert_values, parse_sql_value, parse_sql_rows, load_word_arabic, load_words, normalize_for_match, normalize_with_small_alif, equivalent_token, sequence_equivalent, sequence_signature, first_difference, all_differences, key, load_layout_page_map, validate_reference_structure, run_self_check, main
- `scripts/validate_word_reference_content.py` (117 lines): Validate the generated Word-canonical Quran content asset.. Functions: main
- `scripts/validate_word_reference_layout.py` (58 lines). Functions: metadata_pages
- `scripts/verify_offline_apk.sh` (48 lines): !/usr/bin/env bash
- `scripts/verify_offline_audio_bundle.py` (46 lines): Verify the bundled Offline M4A set against its generated manifest.. Functions: sha256
- `scripts/verify_word_reference_preview.py` (44 lines): Verify that the first-render preview is an exact subset of canonical Word JSON.
- `settings.gradle.kts` (19 lines)


# Supplement — every remaining Kotlin file (added 2027-01-02)

The first index covered 76 files. This section adds the 17 main-source files it missed (15 sections; the two `QuranLabKey` flavors share one entry) and then a complete inventory of the 132 test files (641 `@Test` cases). Declarations are extracted from the working tree; line numbers are current at `52e6d1a8`.

## `VoiceStartRestarter.kt` (27 lines)

Used by: data/QuranViewModel.kt  
Tests: VoiceStartRestarterTest.kt

- L12 `class VoiceStartRestarter(`: Restarts the engine after a start-from-an-earlier-word that arrived by voice
- L16 `private var pending = false`
- L19 `fun onHeard(freshStart: Boolean) {`: True when the tracker says this update was an opening that moved the recitation back.
## `AyahUnits.kt` (92 lines)

Used by: data/quranlab/FeedbackEngine.kt, data/quranlab/FindingPolicy.kt, data/quranlab/PhonemeFollower.kt, data/quranlab/QuranLabSession.kt, data/quranlab/ReferenceAdapter.kt, data/quranlab/ReferenceFailure.kt, data/quranlab/TakeWindow.kt  
Tests: BoundaryFlowTest.kt, BoundaryTakeTest.kt, CrossingHandoverTest.kt, LastWordAndRewindTest.kt, MaddElasticTest.kt, OverlapCarryTest.kt, RepeatPublishTest.kt, RestartFromTest.kt, data/quranlab/AyahUnitsFromWordTest.kt, data/quranlab/CorrectTakeAccusesNothingTest.kt, data/quranlab/CumulativeWindowMeasurement.kt, data/quranlab/EngineVectorsTest.kt, data/quranlab/FeedbackEngineTest.kt, data/quranlab/LastWordOwnTokensTest.kt, data/quranlab/MaddVerdictTest.kt, data/quranlab/ReferenceFailureTest.kt, data/quranlab/TextMismatchTest.kt, data/quranlab/WordReadoutCtcTest.kt

- L4 `object Tok {`: Token ids of TajweedFormer V4 (38 tokens).
- L5 `const val BLANK = 0`
- L6 `const val BAR = 1`
- L7 `fun isConsonant(t: Int) = t in 2..29`
- L8 `fun isShortVowel(t: Int) = t in 31..33`
- L9 `fun isLongVowel(t: Int) = t in 34..36`
- L10 `fun isVowel(t: Int) = t in 31..36`
- L13 `enum class MaddClass { FIXED2, MUTTASIL, FREE, LAZIM, CONSONANT_LENGTH }`
- L15 `data class Madd(val cls: MaddClass, val counts: Set<Int>)`
- L18 `class AyahUnits(`: One expected ayah: units without word bars, each tagged with the app's word index.
- L24 `val wordCount: Int get() = if (wordOf.isEmpty()) 0 else wordOf.last() + 1`
- L27 `fun unitsFor(word: Int): IntArray {`: The expected units of [word], in order: the text that word has to be heard as.
- L38 `operator fun plus(next: AyahUnits) = AyahUnits(`: Appends [next]; its word indices continue after this one's.
- L49 `fun fromWord(start: Int): AyahUnits {`: The units from [start] words in, renumbered, for a take that resumes inside the ayah
## `CalibrationJson.kt` (33 lines)

Used by: data/quranlab/QuranLabSession.kt  
Tests: data/quranlab/CumulativeWindowMeasurement.kt, data/quranlab/FeedbackEngineTest.kt

- L6 `object CalibrationJson {`: Reads `TajweedCalibration.json` for one context ("160ms", "320ms", "480ms") and one threshold set.
- L7 `fun parse(json: String, context: String, set: String = "strict"): Calibration? {`
## `EnginePreference.kt` (36 lines)

Used by: data/QuranViewModel.kt  
Tests: —

- L14 `object EnginePreference {`: Which engine the learner chose
- L15 `private const val FILE = "recitation-engine"`
- L16 `private const val KEY = "engine"`
- L18 `fun get(context: Context): RecitationEngine {`
- L24 `fun set(context: Context, engine: RecitationEngine) {`
- L34 `fun engineInUse(preference: RecitationEngine, modelReady: Boolean): RecitationEngine =`: The engine actually used for a session, from the learner's choice and the model's state
## `FeedbackEngine.kt` (362 lines)

Used by: data/RecognitionUpdate.kt, data/quranlab/CalibrationJson.kt, data/quranlab/FindingPolicy.kt, data/quranlab/QuranLabSession.kt  
Tests: data/quranlab/CorrectTakeAccusesNothingTest.kt, data/quranlab/CumulativeWindowMeasurement.kt, data/quranlab/EngineVectorsTest.kt, data/quranlab/FeedbackEngineTest.kt, data/quranlab/FindingPolicyTest.kt, data/quranlab/FusionVectorsTest.kt, data/quranlab/WordReadoutCtcTest.kt

- L11 `class Head(val frames: Int, val classes: Int, val values: FloatArray) {`: A model head over a whole take: `values[frame * classes + cls]`.
- L13 `fun at(t: Int, c: Int): Double = values[t * classes + c].toDouble()`
- L16 `enum class SiteClass { VOWEL_SUB, VOWEL_DEL, VOWEL_INS, SHORT_TO_LONG, LONG_TO_SHORT, CONS_SUB, CONS_DEL;`
- L17 `val key get() = name.lowercase()`
- L20 `enum class CheckStatus { VALIDATED, EXPERIMENTAL, UNVERIFIED, OFF;`
- L21 `fun shown(experimentalOptIn: Boolean) = this == VALIDATED || (this != OFF && experimentalOptIn)`
- L25 `class Calibration(`: One threshold set of one context, read from `model.calibration`
- L40 `sealed class Finding(val unit: Int, val word: Int, val status: CheckStatus) {`
- L41 `class Sound(unit: Int, word: Int, status: CheckStatus, val cls: SiteClass, val score: Double,`
- L43 `class MaddLength(unit: Int, word: Int, status: CheckStatus, val heardCount: Int, val allowed: Set<Int>) :`
- L47 `private const val NEG = Double.NEGATIVE_INFINITY`
- L49 `private fun add(a: Double, b: Double): Double =`
- L56 `class Ctc(private val p: Head, private val units: IntArray) {`: CTC likelihood of one unit sequence, plus exact cheap rescoring of "replace units s until e"
- L57 `private val T = p.frames`
- L59 `private val fu = Array(units.size) { DoubleArray(T) }`: fu[k][t]: forward in unit k's state
- L60 `private val fb = Array(units.size + 1) { DoubleArray(T) }`
- L62 `private val bu = Array(units.size) { DoubleArray(T) }`: bu[k][t]: log probability of frames after t, given unit k's state at t.
- L64 `val logLikelihood: Double`
- L98 `private fun blankColumn(prevUnit: DoubleArray?, first: Boolean) = DoubleArray(T).also { c ->`
- L103 `private fun unitColumn(u: Int, blank: DoubleArray, prev: DoubleArray?, prevId: Int, first: Boolean) =`
- L114 `fun replaced(s: Int, e: Int, w: IntArray): Double {`: Log likelihood of the units with [s, e) replaced by [w].
- L136 `object FeedbackEngine {`
- L137 `internal class Alt(val s: Int, val e: Int, val w: IntArray, val cls: SiteClass)`
- L140 `fun foldBar(h: Head): Head {`: `inter1_log_probs` with the word bar's probability folded into blank.
- L150 `private fun window(units: IntArray, site: Int) =`
- L166 `internal fun alternatives(u: IntArray, site: Int): List<Alt> {`: Every single-unit alternative at one site, in the vendor's order
- L196 `internal fun fuse(alpha: Double, clip: ClosedFloatingPointRange<Double>, llrA: Double, llrB: Double): Double {`: The fused evidence of one alternative, exactly as the vendor defines it: `a*llr_A + (1-a)*llr_B`, a value that is not a number becomes the clip's floor, and the clip is applied **after** fusing, never to each head before ("Clip after fusing, never each head before", step 7)
- L202 `fun sounds(ayah: AyahUnits, final: Head, inter: Head, cal: Calibration, experimental: Boolean): List<Finding.Sound> {`
- L232 `class WordScore(val word: Int, val score: Double, val cls: SiteClass?, val flagged: Boolean) {`: One word's score and whether it is flagged at a named set.
- L242 `internal fun wordAlternatives(u: IntArray, from: Int, to: Int): List<Alt> {`: Every single edit inside one word's own units: the vendor's step 14 window
- L275 `fun words(`: The per-word readout: each word's score is the largest fused value of any single edit inside it, and the word is flagged when that score is at least the larger of the set's tau and the calibration's floor (step 14, `score >= tau`, inclusive where the site classes use strictly greater)
- L306 `fun spans(ayah: AyahUnits, timing: Head): Array<IntRange>? {`: Viterbi frame spans (start, end exclusive) per unit on the timing head; null when the take is too short.
- L338 `private val MADD_SHOWN = setOf(MaddClass.MUTTASIL, MaddClass.FREE, MaddClass.LAZIM)`
- L340 `fun madd(ayah: AyahUnits, spans: Array<IntRange>, cal: Calibration, experimental: Boolean): List<Finding.MaddLength> {`
## `FindingPolicy.kt` (46 lines)

Used by: data/QuranViewModel.kt  
Tests: data/quranlab/FindingPolicyTest.kt

- L11 `object FindingPolicy {`: What a take's findings are allowed to do
- L18 `fun correctionTarget(items: List<Finding>): Finding.Sound? =`: The one finding worth reopening the barrier for: the earliest validated sound finding in the ayah
- L27 `fun notice(items: List<Finding>, ayahNumber: Int): String? =`: What the learner is told when a take was judged: nothing when nothing was found, one sentence when something was
- L32 `fun arabicDigits(n: Int): String =`: A number as this app writes numbers: Arabic-Indic digits, so a count reads inside an Arabic sentence.
- L44 `object FindingGate {`: Whether the calibrated check's findings reach the page
- L45 `const val FINDINGS_TO_PAGE: Boolean = false`
## `InstantAlertPreference.kt` (26 lines)

Used by: MainActivity.kt, data/QuranViewModel.kt  
Tests: —

- L15 `object InstantAlertPreference {`: "تنبيه فوري (تجريبي)": judge after every word instead of at the end of the ayah
- L16 `private const val FILE = "recitation-engine"`
- L17 `private const val KEY = "instant-alert"`
- L19 `fun get(context: Context): Boolean =`
- L22 `fun set(context: Context, on: Boolean) {`
## `ModelManager.kt` (140 lines)

Used by: MainActivity.kt, TafsirUi.kt, data/AudioDownloadManager.kt, data/AudioDownloader.kt, data/OnlineSpeechSession.kt, data/QuranMetadata.kt, data/QuranViewModel.kt, data/RecognitionUpdate.kt, data/Tafsir.kt, data/TafsirDownloadManager.kt, data/WordPack.kt, data/quranlab/QuranLabSession.kt, app/src/online/java/com/example/quranoffline/data/quranlab/QuranLabKey.kt  
Tests: AudioDownloaderTest.kt, TafsirDownloadTest.kt, TafsirRowsTest.kt

- L15 `sealed interface ModelState {`: What the on-device model is doing right now
- L16 `data object Unsupported : ModelState`
- L17 `data object Absent : ModelState`
- L18 `data object AwaitingConsent : ModelState`
- L19 `data class Downloading(val done: Long, val total: Long) : ModelState`
- L20 `data class Ready(val model: TajweedModel) : ModelState`
- L21 `data class Failed(val code: String, val needs: String?) : ModelState`
- L38 `object ModelManager {`: The one client and the one model, process-wide
- L39 `private var client: TajweedClient? = null`
- L40 `private val lock = Mutex()`
- L41 `private val _state = MutableStateFlow<ModelState>(ModelState.Absent)`
- L42 `val state = _state.asStateFlow()`
- L45 `fun client(context: Context): TajweedClient? {`: The client, or null when this build carries no key: then the on-device option is hidden and nothing changes.
- L61 `private fun onDisk(c: TajweedClient) = (c.storage["models"] as? List<*>)?.isNotEmpty() == true`
- L67 `suspend fun prepare(context: Context, allowMetered: Boolean = false) = lock.withLock {`: Prepare the model
- L117 `suspend fun remove(context: Context) = lock.withLock {`: Forget the model and fall back to the system engine: the app stays usable with nothing downloaded.
- L123 `fun readyModel(): TajweedModel? = (_state.value as? ModelState.Ready)?.model`: The ready model, or null: the caller then uses the system engine.
- L125 `private fun rememberBytes(context: Context, bytes: Long) {`
- L137 `fun installedBytes(context: Context): Long =`: The size the SDK itself reported for the completed download, in bytes, or 0 when it has never completed here
## `ModelMessages.kt` (37 lines)

Used by: MainActivity.kt  
Tests: data/quranlab/ModelMessagesTest.kt

- L11 `object ModelMessages {`: What a learner reads about the model, in Arabic only
- L14 `fun failureLine(code: String?, needs: String?): String {`: The failure line for a state
- L35 `fun megabytes(bytes: Long): String =`: A byte count as megabytes, one decimal, Arabic-Indic digits and the Arabic decimal separator: the measured number as it should read to this app's reader, not a Latin figure in the middle of an Arabic sentence.
## `PhonemeFollower.kt` (241 lines)

Used by: data/quranlab/QuranLabSession.kt, data/quranlab/TakeWindow.kt  
Tests: BoundaryFlowTest.kt, BoundaryTakeTest.kt, CrossingHandoverTest.kt, LastWordAndRewindTest.kt, MaddElasticTest.kt, OverlapCarryTest.kt, RepeatPublishTest.kt, RestartFromTest.kt, data/quranlab/FeedbackEngineTest.kt, data/quranlab/LastWordOwnTokensTest.kt, data/quranlab/MaddVerdictTest.kt, data/quranlab/TextMismatchTest.kt

- L7 `object PhonemeFollower {`: Live position from decoded tokens
- L13 `data class Position(`: [heardWords] is the run of words matched from the start; [reachedWord] is the word of the last unit the alignment reached
- L65 `fun restartFrom(`: The word he started again from, judged on the tokens of the last few chunks
- L103 `private fun sitsInside(needle: IntArray, haystack: IntArray): Boolean {`: True when [needle] appears contiguously in [haystack].
- L112 `fun enough(size: Int, hits: Int, threshold: Double = 0.7): Boolean =`: The rule a word before the one being spoken has always had: every unit of a short word, 70% of a long one.
- L129 `fun wordHeard(size: Int, hits: Int, consonants: Int, consonantsHit: Int): Boolean {`: The one definition of "this word was heard", for the word he is speaking: every unit of it, or every CONSONANT of it with at most one unit missing
- L140 `fun counts(want: IntArray, got: IntArray): Pair<Int, Int> {`: The units of [want] matched by [got], in the order they were heard - the pairing the alignment's traceback makes - and how many of those matched units are consonants
- L158 `fun consonantsIn(want: IntArray): Int = want.count { Tok.isConsonant(it) }`
- L165 `fun wordHeard(expected: AyahUnits, position: Position, word: Int): Boolean {`: The same definition, measured on the tokens the alignment put on one word: [Position.heardTextFor] against the word's own units
- L172 `fun follow(expected: AyahUnits, decoded: IntArray, takeIsOver: Boolean = false, threshold: Double = 0.7): Position {`
## `QuranLabSession.kt` (537 lines)

Used by: data/QuranViewModel.kt  
Tests: —

- L37 `class QuranLabSession(`: The on-device engine: the microphone fills a channel, one consumer pushes the audio to the model, and a take ends on silence
- L59 `var onUpdate: (RecognitionUpdate) -> Unit = onUpdate`
- L62 `private val unexpectedReported = java.util.concurrent.atomic.AtomicBoolean(false)`: Set once, so a failure that repeats cannot loop the report back into the handler.
- L72 `private val reportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)`: The second belt
- L73 `private val scope = CoroutineScope(`
- L89 `private var job: Job? = null`
- L95 `private val resync = java.util.concurrent.atomic.AtomicBoolean(false)`: Set when something outside wants the recitation re-pointed at the tracker's current position - a tap to an earlier word, a basmala correction, a resume
- L97 `private val takeCounter = java.util.concurrent.atomic.AtomicLong(0)`: Counts the takes of this session: a verdict is only ever about the take whose audio produced it.
- L99 `override fun start() {`
- L126 `fun isRunning(): Boolean = job?.isActive == true`: True while a run of this session is alive
- L129 `fun resync() {`: Re-point at the tracker's position in place
- L133 `override fun stop() {`
- L143 `private suspend fun emit(update: RecognitionUpdate) = withContext(Dispatchers.Main) { onUpdate(update) }`
- L145 `private suspend fun run() = coroutineScope {`
- L169 `private suspend fun recite(reference: ReferenceAdapter, audio: Channel<FloatArray>) = coroutineScope {`: One running session for the whole recitation
- L465 `private suspend fun publish(`: Reveals the words heard in this ayah
- L486 `private suspend fun judge(`: The calibrated check, over the take that just ended
- L517 `private fun TajweedHeads.headOf(name: String): Head? = this[name]?.let { Head(it.frames, it.classes, it.values) }`
- L519 `private fun Finding.shifted(by: Int): Finding = when (this) {`
## `ReferenceAdapter.kt` (28 lines)

Used by: data/quranlab/QuranLabSession.kt  
Tests: —

- L15 `class ReferenceAdapter(private val reference: TajweedReference) {`: `model.reference` to `AyahUnits`: the expected units of one ayah, each tagged with the app's word index, plus the lengthening entries and the geminate sites the calibrated check needs
- L17 `suspend fun units(ayah: QuranAyah): AyahUnits = withContext(Dispatchers.IO) {`
## `ReferenceFailure.kt` (19 lines)

Used by: data/quranlab/QuranLabSession.kt  
Tests: data/quranlab/ReferenceFailureTest.kt

- L12 `object ReferenceFailure {`: What the learner is told when one ayah's reference cannot be built — the engine's reference and the app's own text disagree on the word count, and [AyahUnits.from] refuses that rather than judge a word against the wrong text
- L14 `fun message(ayah: QuranAyah?): String = if (ayah == null) {`
## `SessionGuard.kt` (68 lines)

Used by: data/quranlab/QuranLabSession.kt  
Tests: SessionGuardTest.kt

- L18 `object SessionGuard {`: One open engine session at a time, for the whole app
- L19 `private val open = AtomicInteger(0)`
- L28 `suspend fun acquire(waitMs: Long): Boolean {`: Waits, bounded, for the slot rather than refusing it at once
- L49 `fun abandon() {`: Gives the slot up on an explicit stop
- L54 `fun tryOpen(): Boolean = open.compareAndSet(0, 1)`: True when the caller may open a session; the slot is taken when it returns true.
- L57 `fun closed() {`: Releases the slot
- L62 `fun isOpen(): Boolean = open.get() == 1`: True while a session is open.
- L65 `fun reset() {`: Test hook: a fresh process state.
## `TakeWindow.kt` (501 lines)

Used by: data/quranlab/PhonemeFollower.kt, data/quranlab/QuranLabSession.kt  
Tests: BoundaryFlowTest.kt, BoundaryTakeTest.kt, CrossingHandoverTest.kt, LastWordAndRewindTest.kt, OverlapCarryTest.kt, RepeatPublishTest.kt, data/quranlab/ExpectedWordFailedTest.kt, data/quranlab/InstantAlertTest.kt, data/quranlab/LastWordOwnTokensTest.kt, data/quranlab/MaddVerdictTest.kt, data/quranlab/TakeWindowTest.kt, data/quranlab/TextMismatchTest.kt, data/quranlab/WrongWordAnyAyahTest.kt

- L12 `object TakeWindow {`: One ayah per take: the judgement is about the ayah the reciter is in, and nothing else
- L15 `fun completed(heard: Int, ayahWords: Int): Boolean = ayahWords > 0 && heard >= ayahWords`: The take is over: every word of this ayah has been heard
- L21 `fun counts(word: Int, heard: Int): Boolean = word in 0 until heard`: Whether a finding counts: only on a word that was actually said
- L27 `fun counts(word: Int, heard: Set<Int>): Boolean = word in heard`: The same rule against the words actually heard
- L40 `fun endsAtFailure(skippedWord: Int?): Boolean = skippedWord != null`: A take also ends when the recitation has moved past a word it never matched: the follower reports that word as skipped once the words after it are heard
- L47 `fun textMovedPast(expectedWord: Int, heardWords: Set<Int>): Boolean = heardWords.any { it > expectedWord }`: The second failure signal, and the one that needs no timing: the text has moved past the expected word
- L54 `fun expectedWordFailed(heardWords: Int, reachedWord: Int): Boolean = reachedWord > heardWords`: The failure the follower itself sees: the alignment has reached a word past the run of words that matched from the start
- L65 `fun carryMs(preRollSamples: Int, sampleRate: Int): Long = preRollSamples * 1000L / sampleRate`: Where this take's own audio begins, in the engine's own clock: the carry's length in milliseconds.
- L85 `fun withoutCarried(`: The take's own position, with everything the carry put into it taken back out
- L120 `fun ownAudio(`: The same removal, from the chunk as the session receives it: the chunk's token ids and token ends, bars and blanks included, and the carry's length in samples
- L148 `fun repeatsBelow(newlyHeard: Set<Int>, reported: Int): List<Int> =`: Words the take has already published past, that the alignment has just heard again
- L151 `fun crossedTheBoundary(reachedWord: Int, ayahWords: Int): Boolean = ayahWords > 0 && reachedWord >= ayahWords`
- L162 `fun lastWordUnheard(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {`: The last word of the ayah, judged at the one moment it can be: he has stopped speaking and the word was reached but never heard
- L183 `fun heardOnItsOwnTokens(expected: AyahUnits, position: PhonemeFollower.Position, word: Int): Boolean {`: Whether [word] is heard by [PhonemeFollower.wordHeard] measured on its own audio: the tokens the alignment put on it, plus the trailing tokens it discarded as insertions, against the word's own units
- L209 `fun openingWasLost(expected: AyahUnits, position: PhonemeFollower.Position): Boolean =`: Whether this take's opening audio was truncated at a boundary, on the evidence of the tokens themselves: they are the beginning of a longer later word (the take opened inside a later word), or they are the tail of the ayah's first word (the take opened inside that word, which is the common shape,...
- L225 `private fun openingIsTheTailOfTheFirstWord(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {`: The tokens heard are the end of the first word with its beginning gone with the boundary
- L249 `fun boundaryMs(`: Where the finished ayah ends and the next one begins, in the engine's milliseconds
- L281 `fun splitHeard(words: List<Int>, ownWords: Int): Pair<List<Int>, List<Int>> {`: The words a publish carries, split at the ayah boundary: the ones that belong to the take's own ayah, and the ones the alignment reached in the next ayah, already renumbered to that ayah's own word indices
- L289 `data class BufferedAudio(val startSample: Int, val samples: FloatArray)`: A chunk of microphone audio with the absolute index of its first sample in this session's stream.
- L299 `class AudioWindow(originSamples: Int, private val maxSamples: Int) {`: The audio a take has pushed, in the session's own sample timeline, so the boundary can be cut out of it
- L317 `fun sampleForMs(ms: Long, sampleRate: Int): Int =`: The engine reports milliseconds; the buffer counts samples.
- L330 `fun carryAfter(buffer: List<BufferedAudio>, boundarySample: Int): List<FloatArray> {`: The audio from the boundary onwards, plus the whole chunk that straddles it
- L342 `fun openingIsALaterWord(expected: AyahUnits, position: PhonemeFollower.Position): Boolean {`
- L363 `fun startWordForTake(crossed: Boolean, trackerWord: Int): Int =`: The word the next take starts at
- L371 `enum class TakeEnd { STAY_OPEN, CLOSE }`: Whether the take closes now, or stays open one more chunk so the next ayah's onset can arrive.
- L380 `fun takeEnd(ownWordsHeard: Boolean, crossed: Boolean, chunksSinceLastWord: Int, lookahead: Boolean): TakeEnd = when {`: The take must not close on its own last word when the next ayah is in the alignment: the next ayah's first word begins in the audio just after that word, and closing there throws that audio away, so the crossing can never be heard and the next take opens inside the word
- L388 `fun endsAfterThisWord(perWord: Boolean, heard: Int, ayahWords: Int): Boolean =`
- L398 `fun wordFailed(expected: AyahUnits, position: PhonemeFollower.Position, word: Int): Boolean {`: Whether [word] failed, by the one definition of "heard" the follower itself uses
- L412 `fun failure(`: The word the text comparison failed at, or null
- L471 `private fun firstWordFailure(expected: AyahUnits, position: PhonemeFollower.Position): Int? {`: The first word of the take, when the recitation opened on a different word: the alignment drops the tokens that match nothing, so on that one word it has nothing to say and the tokens themselves do
- L485 `sealed interface Verdict {`: What a finished take reports.
- L498 `fun verdicts(mismatchWord: Int?): List<Verdict> =`: What the take reports, in the order it reports it

# Unit tests — complete inventory

132 files under `app/src/test/` (131 contain `@Test`; `WordReferenceFixtures.kt` is a helper), 641 `@Test` cases. The first index listed only a subset and no `quranlab` tests; this list is complete.

- `AmbiguityReportTest.kt` — 1 test(s): `report`.
- `AppearanceTest.kt` — 6 test(s): `badTabOrderFallsBackToDefault`; `validReorderKept`; `settingsTabNeverInRow`; `presetIdsUnique`; `defaultAccentIsTheCalmGreen`; `freeAccentOverridesPreset`.
- `AsrTranscriptAuditTest.kt` — 1 test(s): `audit`.
- `AudioDownloaderTest.kt` — 9 test(s): `downloadsCompleteFileAndOnlyThenCountsAsLocal`; `partialFileIsNotLocalAndResumesWithRange`; `honorsRetryAfterOn429`; `givesUpAfterRepeated429`; `cancelKeepsPartialForResume`; `deleteRemovesOnlyThatSurahAndCountsBytes`; `manifestDeclaresNetworkStatePermission`; `downloadSurahNeverThrowsEvenIfConnectionBlowsUp`; `fetchTurnsUnexpectedExceptionIntoFailure`.
- `AyahSelectionTest.kt` — 5 test(s): `longPressStartsOneAyah`; `tappingLaterAyahExtendsTheRangeWithoutGaps`; `tappingEarlierAyahTruncatesEverythingAfterIt`; `selectedAyahsPlayFromTheEarliestMushafIndex`; `tappingBeforeStartMovesTheContiguousStartBackwards`.
- `AyahShareFormatTest.kt` — 3 test(s): `singleAyah`; `multiAyahSelection`; `acrossSurahs`.
- `BarsPolicyTest.kt` — 5 test(s): `tapAnywhereDuringActionTogglesByCurrentState`; `tapWithSelectionAndNoActionDoesNotToggle`; `actionStartHidesBars`; `anActionThatNeverStartedIsDetectedSoItCanBeReleased`; `tapsWorkAgainOnceTheStuckSelectionIsReleased`.
- `BasmalaRuleTest.kt` — 1 test(s): `basmalaAtSurahCrossingsExceptFatihaAndTawbah`.
- `BoundaryFlowTest.kt` — 39 test(s): `theBoundaryIsTheEndOfTheReferenceAndNothingBeforeIt`; `theNextTakeStartsAtTheFirstWordAfterABoundaryAndWhereHeStoppedOtherwise`; `aBoundaryBetweenWordsAccusesNothing`; `aBoundaryMidWordCannotConvictedTheFirstWord`; `aRepeatedLaterWordDoesNotExcuseAWrongFirstWord`; `aWrongFirstWordAfterACleanBoundaryIsStillRed`; `aBoundaryInsideTheFirstWordLeavesItUncertainAndNotRed`; `theOpeningEvidenceComesFromTheOpeningNotTheEnd`; `theRealBoundaryTokensAreNotConvicted`; `onlyWordsActuallyHeardCanBeFindings`; `theBoundaryRuleDoesNotProtectAnyOtherWord`; `aWrongOpeningWithTheRightEndingIsRed`; `aDifferentWordsOpeningIsNotExcused`; `aChunkThatRunsOnIntoTheNextWordIsExcused`; `aChunkThatRunsOnIsExcusedOnTheMovedBranchToo`; `theFollowerCannotReachPastTheAyahsLastWord`; `theWrongWordSaidAgainIsAccepted`; `startingAgainFromAnEarlierWordIsAcceptedAsAFreshStart`; `aWordPastTheAnchorIsStillRefused`; `theNextAyahsWordsAreRenumberedForTheNextAyah`; `withNothingPastTheBoundaryNothingMoves`; `anEmptyAyahSplitsNothing`; `theNextAyahsFirstWordIsAcceptedAndMarked`; `theNewTakeBeginsExactlyAtTheBoundary`; `theTimelineStartsAtTheCarryTheTakeOpenedWith`; `aWindowThatEndsBeforeTheBoundaryContributesNothing`; `aWindowThatBeginsAfterTheBoundaryCarriesAllOfIt`; `theWindowIsBounded`; `theBoundaryIsTheOnsetOfTheNextAyahNotTheEndOfTheLastToken`; `withoutATokenPastTheAyahTheLastTokenInsideItIsTheBoundary`; `withoutAnyAlignedTokenTheChunkStartIsTheBoundary`; `theChunkThatArrivesAfterTheAyahEndsIsCarried`; `millisecondsBecomeSamples`; `withoutABoundaryNothingIsCarried`; `startingFromAWordHidesAndUnmarksEverythingFromIt`; `startingFromTheFirstWordUnmarksTheWholeAyah`; `anOpeningAtAnEarlierWordStartsTheTakeThere`; `aLaterPublishAtAnEarlierWordDoesNotMoveTheCursor`; `aFreshStartNeverParksPastTheLastWord`.
- `BoundaryTakeTest.kt` — 2 test(s): `the next take hears word zero from the carry`; `a lost carry stops the recitation at word zero`.
- `ColorSchemeTest.kt` — 5 test(s): `selectedChipFollowsAccentNotDefaultLavender`; `containerIsLightEnoughForDarkText`; `surahsIsFirstByDefault`; `customOrderStillValid`; `memorizationTabIsGoneAndOldSavedOrderResets`.
- `ContentBackendTest.kt` — 6 test(s): `rangeRowBecomesOneFilePerAyahThatTheReadingPageCanParse`; `crossSurahRangeIsIgnored`; `pageFileParsesToWordsPerLineWithEndMarkers`; `urlsAreBuiltFromBase`; `liveHostServesTafsirAndPageWithTheKey`; `enforcedHostAcceptsTheBuildKeyAndRejectsNoKey`.
- `ContentPackTest.kt` — 8 test(s): `layoutRequestCountBeforeAndAfter`; `tafsirBookRequestCountBeforeAndAfter`; `cutOffTafsirArchiveLeavesNothingBehind`; `missingTafsirArchiveReportsNotPublished`; `layoutWithOneBrokenArchiveFailsAsAWholeAndKeepsNothing`; `layoutFallsBackToSinglePagesWhenArchivesAreNotPublished`; `archiveWithWrongRangeIsRejected`; `archiveRangesCoverEverything`.
- `CorrectionAudioTest.kt` — 6 test(s): `aLocalRecordingWinsOverTheWordReference`; `aBundledRecordingIsUsedWhenNothingIsDownloaded`; `theWordReferenceIsTheLastResort`; `thePlayerPreparedForAnAyahIsTheOneTheCorrectionAsksFor`; `thePlayerPreparedFromADownloadedFileIsTheOneTheCorrectionAsksFor`; `withNothingOnTheDeviceThereIsNothingToPrepare`.
- `CorrectionContinuationTest.kt` — 4 test(s): `theDecisionSaysWhenACorrectionHasASound`; `aWrongWordWithNoSoundKeepsTheTakeGoing`; `aWrongWordWithSoundIsPlayableAndTheTakeResumesAfterIt`; `heCanRestartFromThatWordOrFromAnEarlierWordInTheSameAyah`.
- `CorrectionSettingsTest.kt` — 4 test(s): `defaultsPreserveCurrentPolicy`; `normalizedClampsUnsafeValues`; `disabledWrongWordCorrectionStillEvaluatesButDoesNotRequestAudio`; `customThresholdUsesWholeAyahOnlyAtConfiguredCount`.
- `CrossingHandoverTest.kt` — 10 test(s): `theWordHeardInTheCrossingTakeKeepsItsColour`; `aRestartClearsAPendingCorrection`; `aCorrectionAfterTheRestartPointIsDropped`; `aCorrectionBeforeTheRestartPointIsKept`; `aWrongWordAtTheBoundaryIsNotMarkedByTheCrossingTake`; `theTakeStaysOpenOneChunkAfterItsLastWord`; `withoutTheLookaheadNothingIsHeld`; `aCrossingClosesTheTakeAtOnce`; `theTakeStaysOpenWhileTheAyahIsNotFinished`; `theCrossingIsRecognisedOnlyWhenTheNextAyahWasReached`.
- `CurrentAyahOnlyTest.kt` — 8 test(s): `a word heard after a skipped one does not pass the skipped word`; `a word of the next ayah never moves the cursor`; `finishing the ayah moves to the next one`; `a correct word does not keep a red mark from an earlier attempt`; `a finding for another ayah does not move the cursor`; `the take that cleared a word cannot convict it again`; `a later take can still convict the word`; `a finding ahead of the cursor marks nothing`.
- `DaggerAlifClassTest.kt` — 5 test(s): `spokenAlifMatches`; `writtenWawFormIsNotAccepted`; `trackerAcceptsSpokenAlifInAyah`; `realWawWithVowelIsNotTouched`; `waqfForms`.
- `EdgeSwipeTest.kt` — 2 test(s): `gestureThatScrolledThenHitTheEdgeDoesNotChangePage`; `separateSwipeAtTheEdgeChangesPage`.
- `FirstOpenSetupTest.kt` — 10 test(s): `staysForTheAnimationEvenWhenSetupIsInstant`; `streamThatNeverStartsIsNotWaitedFor`; `streamThatStartsButStallsIsCutAtEightSeconds`; `errorOrOfflineEndsTheWaitAtOnce`; `doesNotCloseWhileSetupIsStillRunning`; `aBarThatHasNotBeenSeenFullKeepsTheScreenUp`; `theBarWeighsTheThreePhasesFiftyTwentyFiveTwentyFive`; `allThreeDecideWhenItIsFinished`; `theCapLogNamesWhatWasUnfinished`; `hardCapNeedsNoProgressAtAll`.
- `FitFileSafetyTest.kt` — 7 test(s): `roundTrip`; `emptyFileIsDeletedAndIgnored`; `truncatedLineIsDeletedAndIgnored`; `garbageIsDeletedAndIgnored`; `nanAndNonNumbersAreRejected`; `leftoverMarkerTwiceDisablesThePass`; `firstLeftoverMarkerStillAllowsOneMoreTry`.
- `FormsSurviveUpdateTest.kt` — 4 test(s): `formsBuiltFromThePlainTextAcceptTheVariant`; `variantIsMatchedOnlyWhenTheFormsAreMerged`; `theLivePreviewDoesNotChangeTheFinalAlignment`; `theSavedCopySurvivesACacheRebuild`.
- `HamzaAsAlifTest.kt` — 8 test(s): `hamzaOnAlif`; `hamzaOnWaw`; `hamzaOnYa`; `hamzaAlone`; `hamzaOnTatweel`; `stillRejectsWrong`; `masuulan`; `finalAlifHa`.
- `HifzMushafLayoutRegressionTest.kt` — 7 test(s): `visibleModeShowsEveryWord`; `hideModeHidesUnsaidWords`; `hideModeRevealsMatchedAndWrongWordsWithTheCorrectText`; `hideModeOnTab0IsWholePage`; `pageSwipeMatchesReadingTab`; `wholeAyahOffOptionAndDefaultKept`; `pendingWordStaysHiddenJudgedWordShows`.
- `ImlaeiCorpusAuditTest.kt` — 1 test(s): `audit`.
- `JuzSurahsTest.kt` — 3 test(s): `juz1HasSurah1FullAndSurah2Partial`; `juz2StartsMidSurah`; `lastJuzRunsToEnd`.
- `LastWordAndRewindTest.kt` — 3 test(s): `the last word reached but not heard is judged`; `a last word he said is not judged`; `a last word he never reached is not judged`.
- `LineContainmentTest.kt` — 9 test(s): `fitForNeverExceedsWidthWhenMeasurementIsLinear`; `containShrinksOverwideLineAndLeavesFittingLine`; `lineViewUsesContainBeforeFirstFrame`; `onlyTheListedAyahEndLinesAreCentered`; `fitForInkNeverPassesTheRowEvenWhenTheFontStartsFarTooBig`; `centredShortLineStaysInsideTheRowAndMatchesTheJustifiedFontWhenItFits`; `afterTasmeeEndsNothingStaysHidden`; `tasmeeMarksAreDroppedAfterTheEnd`; `fatihaOnlyLastLineIsCentred`.
- `LineWordSpansTest.kt` — 2 test(s): `sharedWordsOfNeighbourAyahAreNotMasked`; `endAlignedWhenTheAyahEndsOnTheLine`.
- `LivePartialTrackerTest.kt` — 4 test(s): `eachPartialWordAdvancesTheHighlightBeforeTheFinal`; `partialNeverAcceptsAWordTheVerseDoesNotHaveAtThatPlace`; `finalOverridesALiveGuessThatTheRecognizerRevised`; `finalAlignmentIsIdenticalWithAndWithoutLivePreview`.
- `LivePreviewCorpusTest.kt` — 2 test(s): `realVerseTextAdvancesLiveAndEndsWithTheSameFinalAlignment`; `aWrongLiveWordIsCorrectedByTheFinal`.
- `LivePreviewTimingProbe.kt` — 1 test(s): `timePerPartial`.
- `LocalMemorizationProgressStoreTest.kt` — 5 test(s): `codecRoundTripPreservesStableLocationAndOpeningOption`; `malformedOrOldSchemaIsRejected`; `validationAcceptsWordEndAndRejectsUnknownOrOutOfRangeLocation`; `globalIndexIsDerivedFromAyahWordsAfterBasmalaSeparation`; `openingBasmalaOptionDoesNotChangeAyahWordBoundaries`.
- `LocalRecitationErrorStoreTest.kt` — 2 test(s): `codecRoundTripPreservesArabicAndCorrectionKind`; `codecRejectsUnknownSchemaAndMalformedRows`.
- `LogExportTest.kt` — 5 test(s): `xlsxHasPartsAndEscapes`; `docxHasRtlTable`; `emptyTableDocxStillHasRow`; `columnNames`; `logTablesCarryEveryLogSectionWithRows`.
- `MaddElasticTest.kt` — 6 test(s): `an exact word is heard`; `a madd held longer is still the word`; `a madd cut short is still the word`; `two units missing is not the word`; `a wrong consonant is not the word`; `a missing consonant is not the word`.
- `MeasuredSizesAssetTest.kt` — 2 test(s): `everyReciterRowHasAll114SurahsAndNoJunkValues`; `wordPagesAndTafsirRowsAreWellFormed`.
- `MicOfflineTest.kt` — 7 test(s): `theCodesUnderTestAreThePlatformOnes`; `networkErrorsEndTheSessionInsteadOfRetrying`; `ordinaryPausesStillRecover`; `anOfflineTapAsksForNothingAndStartsNothing`; `aFailedSessionBringsTheTextBack`; `aFailedSessionKeepsTheTextHiddenOnlyIfTheReaderHadHiddenIt`; `aSessionWithoutNetworkRunsWithoutARecognizerInsteadOfFailing`.
- `MuqattaatTest.kt` — 13 test(s): `everyCanonicalOccurrenceHasPronunciationUnits`; `pronunciationKeepsVisualTokenOneWordAndUsesLetterNames`; `fiveTwoLetterNamesAreExplicitlyNaturalMadd`; `separateLetterNamesMatchOneReferenceWord`; `partialMuqattaatSpeechDoesNotPrematurelyMarkWrong`; `longMaddInLetterNamesStillMatchesOneReferenceWord`; `longMaddAsRepeatedAlifLamMimTokensStillMatches`; `ordinaryAlamWordIsNotTreatedAsMuqattaat`; `keHaYaAinSadUsesAinNotHa`; `fullSpelledAndMaddFormsAreAcceptedForEveryOpening`; `truncatedOrWrongReadingsAreNotAccepted`; `truncatedReadingIsDetectedSoAnotherAlternativeCanBePreferred`; `fusedSpokenLetterNamesAreSplitButStillNeedEveryName`.
- `NoReaderFlashTest.kt` — 3 test(s): `scaffoldIsNotDrawnForTheReadingTab`; `immersiveReaderDrawsForTheReadingTab`; `oldMemorizationScreenIsGone`.
- `NoSubcomposeInIntrinsicTest.kt` — 3 test(s): `lineViewUsesBoxWithConstraintsOnlyBehindPreMeasure`; `sidewaysPageDisablesPreMeasure`; `enlargedPageUsesFixedWidthAndNoPerZoomPass`.
- `OpeningBasmalaProgressTrackerTest.kt` — 2 test(s): `omittedMiddleWordCreatesBarrierAndLeavesLaterWordUncertain`; `correctingMissingMiddleWordThenAllowsFollowingWord`.
- `OpeningBasmalaTest.kt` — 6 test(s): `completeOpeningBasmalaIsAnIndependentSentence`; `partialOpeningBasmalaStaysOutsideAyah`; `wrongOpeningBasmalaIsNotPassedAsAnAyahWord`; `omittedMiddleBasmalaWordNeverReleasesTheLaterWordToAyah`; `correctBasmalaAndFirstAyahCanArriveInOneRecognizerResult`; `firstAyahIsPassedInItsOwnSentenceAfterBasmala`.
- `OpeningPageJustifyTest.kt` — 3 test(s): `pageSurfaceNeverCentersWholePages`; `landscapeScaleHasNoOpeningPageSpecialCase`; `baqarahLine3IsNotACenteredLine`.
- `OpeningUnheardDisplayTest.kt` — 5 test(s): `theUnheardOpeningWordIsDrawnInsteadOfHidden`; `everyOtherUncertainWordIsStillHidden`; `theExceptionNeverDrawsTheWordAsCorrect`; `theExceptionIsOnlyForTheUncertainStatus`; `theMushafPageDrawsItToo`.
- `OriginalFormsRegressionTest.kt` — 1 test(s): `originals`.
- `OverlapCarryTest.kt` — 14 test(s): `the chunk that straddles the boundary is carried whole`; `a boundary on a chunk start carries nothing extra`; `a tail in front of word zero does not stop word zero being heard`; `audio that begins at word zero hears the same word`; `a word heard only from the carry is not heard`; `a word with any token of its own audio is heard`; `a token that ends after the boundary keeps its word`; `without a carry every heard word stays heard`; `a carried word leaves no trace in the position`; `a word the carry supplied cannot be convicted`; `a word zero the carry supplied and he did not say is not convicted`; `a word zero he said wrong is still convicted`; `his own audio as the end of word zero is not a failure`; `a correct partial first word at its start is not a failure`.
- `PageNavigationTest.kt` — 3 test(s): `leftSwipeGoesToPreviousPage`; `rightSwipeGoesToNextPage`; `swipeDoesNotLeavePageBounds`.
- `PrepGateTest.kt` — 5 test(s): `jitterNeverReruns`; `realChangeReruns`; `formulaFullLineAndShort`; `tableHitIsUsedWithoutMeasuring`; `missIsComputedBeforeDrawWithTheSameFormulaAndMemoised`.
- `PronunciationSpeechMatcherTest.kt` — 9 test(s): `validAlifMaddMayBeRepeated`; `repeatedConsonantWithoutMaddIsNotCollapsed`; `muqattaatLetterNamesAcceptLongMaddOnlyInNames`; `wholeAyahReferenceMatchesInOrder`; `constrainedMaddCollapseReturnsCanonicalSpelling`; `rawRecognizerTextAcceptsSpokenAndVisualRasmForms`; `pronouncedDaggerAlifStillRejectsMissingPronouncedAlif`; `wholeAyahAcceptsCanonicalVisualDaggerAlifForm`; `ordinaryWordDoesNotCollapseRepeatedNonMaddAlifInWholeAyah`.
- `QuranLayoutTest.kt` — 2 test(s): `parsesSourceWordKeyInSurahAyahWordOrder`; `rejectsMalformedSourceWordKey`.
- `QuranMetadataTest.kt` — 7 test(s): `rejectsDtdAndEntityDeclarationsBeforeParsing`; `parsesArabicSurasAndIgnoresEnglishPresentationFields`; `convertsMushafBoundariesToZeroBasedGlobalAyahMetadata`; `parsesSajdaTypesAndDoesNotInventSajdasForOtherAyahs`; `metadataPagesExposeExpectedCanonicalBoundaries`; `pageWordOffsetsUseTheCanonicalGlobalWordSequence`; `metadataIsCompatibleWithCanonicalAyahSequence`.
- `QuranPageLayoutTest.kt` — 1 test(s): `schemaV3ModelKeepsSourceItemsAndGlyphIdentity`.
- `QuranTextPresentationTest.kt` — 2 test(s): `overlaySpansPreserveCanonicalTextAndMarkRaisedHamza`; `markerLegendUsesTheAttachedReferenceMeaningsForKnownMarks`.
- `RecitationExitTest.kt` — 4 test(s): `leavingTheReaderRevealsTextHiddenByTasmee`; `aSessionThatEndedByItselfIsAlsoRevealed`; `aDeliberateHideSurvivesLeavingTheReader`; `visibleTextStaysVisible`.
- `RecitationMatcherTest.kt` — 26 test(s): `partialStreamIsUncertainNotMissing`; `finalStreamMarksMissingWord`; `skippedExpectedWordDoesNotShiftLaterWord`; `extraObservedWordDoesNotShiftLaterWords`; `partialSkippedWordIsMissingWhenLaterWordWasHeard`; `trailingPartialWordsRemainUncertain`; `repeatedPhraseUsesCurrentEarliestOccurrence`; `preferredCursorChoosesCurrentRepeatedOccurrence`; `previousJudgementsArePreservedWhenNewSegmentArrives`; `diacriticsDoNotBreakBasicMatching`; `hamzaSeatVariantOfIyyakaIsMatched`; `drawnAlifSpellingOfAlAlaminIsRequiredAndMatched`; `droppingDrawnAlifFromAlAlaminIsRejected`; `canonicalAlRahmanAndSpokenAlRahmanAreBothAcceptedInTypedMode`; `speechHaCanRepresentCanonicalTaMarbutaWithoutChangingDisplayedText`; `acceptedSpeechSpellingIsRenderedWithCanonicalTaMarbuta`; `silentFinalCarrierWordsAcceptSpeechRecognizerWrittenAlif`; `silentFinalCarrierWordsAcceptPronunciationWithoutWrittenCarrier`; `daggerAlifOverWawUsesTheSpokenAlifForAllEquivalentForms`; `acceptedDaggerAlifSpeechIsRenderedWithCanonicalQuranSpelling`; `silentFinalAlifWithSmallCircleIsNotPronounced`; `speechRecognizerWrittenFinalAlifIsAcceptedForSilentFinalCarrier`; `silentWawInUlaikaDoesNotDeleteTheLaterWrittenAlif`; `speechRecognizerWrittenFinalAlifIsAcceptedForLaqu`; `canonicalHamzaAboveAlifRemainsInVisibleTranscript`; `ordinaryHaIsNotAcceptedAsTaMarbuta`.
- `RecitationProgressTrackerTest.kt` — 36 test(s): `wrongWordProducesOneCorrectionForExpectedPosition`; `oneWrongWordRequestsWordOnlyCorrection`; `twoConsecutiveWrongWordsStillRequestWordOnlyCorrection`; `moreThanTwoConsecutiveWrongWordsRequestWholeAyahCorrection`; `skippedWordProducesCorrectionWithoutShiftingLaterMatch`; `wordsAfterAnErrorReturnToDefaultEvenIfTheyWerePreviouslyMatched`; `clearJumpKeepsImmediateNextAyahAsExpectedContext`; `rollbackWithinCurrentAyahIsAllowed`; `partialDoesNotAdvanceOrCreateCorrection`; `repeatedAyahUsesCurrentAyahNotLaterDuplicate`; `trackerComparesRawRecognizerTextWithSpokenReference`; `trackerDoesNotCorrectHamzaSeatVariant`; `trackerDoesNotCorrectMalikSpellingVariant`; `trackerDoesNotCorrectAlAlaminSpellingVariant`; `chainedWrongWordsKeepFirstCorrectionAndMarkEachWrongPosition`; `jumpBeforeAyahCompletionMarksRemainingCurrentAyah`; `resumeAcceptsAnyClearWordInsideCorrectionAyah`; `previousAyahCanBeSelectedAsNewSessionStart`; `automaticPreviousAyahStartsWhenTheReaderRepeatsPreviousAyah`; `automaticPreviousAyahDoesNotTriggerWhenFirstWordMatchesCurrentAyah`; `longWordPrefixDoesNotCreateCorrectionBeforeCompletedWordArrives`; `wholeAyahThresholdIsIndependentFromFirstWordPlaybackOrder`; `lastWrongWordLocksCurrentAyahUntilItIsCorrected`; `futureAyahWordsAreNotEvaluatedWhenReaderJumpsBeforeCurrentAyahIsGreen`; `ayahLockStillStopsFutureWordsWhenAutomaticCorrectionIsDisabled`; `correctingMissingWordsProducesHistoryEntriesAndUnlocksNextAyah`; `typedRecitationContractKeepsLaterWordsAndAyahUncertainAfterSkip`; `typedFinalSubmissionCompletesAyahAndAdvancesOnlyAfterAllWordsMatch`; `correctionKeyIsDeduplicatedUntilWordIsResolved`; `afterWrongWordLaterWordsAreNotAcceptedUntilItIsCorrect`; `restartFromAnyEarlierWordClearsLaterProgress`; `restartFromEarlierWordIsAllowedEvenWhileCurrentWordIsWrongAndClearsTheError`; `afterPlaybackResumeEarlierWordRestartsAndLaterWordsAreRejected`; `truncatedMaddMuqattaatIsNotAcceptedAndFullNamesAre`; `openingLettersAreSkippedWithoutBlockingWhenReaderContinues`; `openingLettersInsideAyahSkippedAndWrongWordAfterThemStillBlocks`.
- `RecitersTest.kt` — 2 test(s): `twelveUniqueRecitersAndDefaultIsV11Husary`; `reciterFilesAreSeparateAndDeleteIsPerReciter`.
- `RecognizerFormsIdentityTest.kt` — 1 test(s): `builtTableMatchesTheBackedUpFile`.
- `RecognizerFormsOfflineCostTest.kt` — 1 test(s): `costOfDroppingTheTable`.
- `RecognizerFormsTest.kt` — 6 test(s): `marksAndAnnotationSignsAreDropped`; `aStandaloneParticleIsJoinedToTheWordAfterIt`; `aCountThatAlreadyMatchesIsLeftAlone`; `anAyahThatCannotBeAlignedGivesNothing`; `onlyAyahsWithAWordCountAndAnAlignmentAreBuilt`; `joinedFormsAreTheOnesTheRecogniserNeeds`.
- `RecognizerSpacedFormsTest.kt` — 2 test(s): `twoTokenRecognizerSpellingIsJoinedAndMatches`; `standardSpellingWithoutDaggerAlifIsAcceptedWhenListed`.
- `RecognizerSpellingCorpusTest.kt` — 2 test(s): `everyWordAcceptedInSomePlainRecognizerSpelling`; `writtenSilentAlifSpellingIsAccepted`.
- `ReferenceAudioWindowTest.kt` — 3 test(s): `usesHalfOfMeasuredGapsToPreserveWordOnsetAndRelease`; `manualPaddingCannotCrossNeighbouringCanonicalSegment`; `firstAndLastWordNeverBecomeNegativeOrUseUnknownNeighbourAudio`.
- `ReferenceTimingFromSegmentsTest.kt` — 5 test(s): `oneWindowPerWordInOrder`; `repeatedWordKeepsFirstAndAyahMarkerIsIgnored`; `interiorMissingWordTakesTheGap`; `missingHeadStartsAtZeroAndMissingTailExtendsByThePreviousWindow`; `nothingUsableMeansNoTimings`.
- `ReminderSoundTest.kt` — 2 test(s): `channelSetsDefaultNotificationSoundExplicitly`; `oldSilentCapableChannelsAreDeleted`.
- `RepeatPublishTest.kt` — 3 test(s): `a word heard below the frontier is a repeat`; `no new word below the frontier means no repeat`; `a word at the frontier is not a repeat`.
- `RestartFromTest.kt` — 14 test(s): `he starts again from the second word`; `he starts again from the first word`; `a word split across two chunks is still found`; `a word from earlier in the buffer is not a restart`; `a pause on a word boundary fires no restart`; `reciting forward is not a restart`; `reciting across an ayah boundary is not a restart`; `the frontier word being spoken suppresses the restart`; `a chunk that opens with the tail of the frontier word is not a restart`; `an earlier word spelled the same as the frontier word is not a restart`; `a short earlier word inside the frontier word is not a restart`; `an earlier word that overlaps the frontier word without sitting inside it is a restart`; `a single unit is not evidence`; `a long ayah restarts from a word more than eight back`.
- `SegmentExpansionTest.kt` — 5 test(s): `mergedRowSplitsEvenlyAcrossBothWords`; `missingHeadWordTakesTheOpeningGap`; `interiorGapIsFilledBetweenNeighbours`; `everyWordHasOneWindowInTheKnownQfRows`; `malformedAndRepeatedRowsAreDropped`.
- `SelectionMarksTest.kt` — 2 test(s): `tintSkipsMarkedWords`; `noMarksTintsWholeRange`.
- `SessionGuardTest.kt` — 6 test(s): `a second session cannot be opened over an open one`; `closing frees the slot for the next recitation`; `closing when nothing is open is allowed`; `a start waits for a closing run instead of refusing`; `an explicit stop frees the slot without waiting for the close`; `a slot that never frees is taken after the bound rather than refusing for ever`.
- `SessionSummaryTest.kt` — 1 test(s): `latestOpenedSessionAppearsFirst`.
- `ShortLineJustifyTest.kt` — 2 test(s): `veryShortJustifiedLineIsStretchedByWordSpacingToTheRow`; `landscapeKeepsMarginFromTheFrame`.
- `SilentAlifInsideWordTest.kt` — 5 test(s): `mia`; `miatayn`; `tayasu`; `yayas`; `otherSameClass`.
- `StopRevealTest.kt` — 4 test(s): `readingTabStopNeverLeavesTextHidden`; `otherTabsKeepTheirHideSetting`; `stoppingASessionRestoresThePageItStartedFrom`; `aStopWithoutASessionLeavesTheHideSettingAlone`.
- `TafsirBackendFallbackTest.kt` — 3 test(s): `host403StillDownloadsTheSurahFromTheApi`; `host403ServesASingleAyahFromTheApi`; `aWorkingHostIsStillUsedAndTheApiIsNot`.
- `TafsirDownloadTest.kt` — 9 test(s): `groupedBookUsesOneChapterRequestPlusIndividualGapFetches`; `gapAyahIsStoredAsAbsentAndCountsAsResolved`; `offlineReadFromCacheAfterDownload`; `noNetworkReturnsFailedWhenNotCached`; `resumeSkipsWhatIsAlreadyDownloaded`; `deleteRemovesFiles`; `failureDoesNotCacheAndCanContinue`; `noNetworkAllowedStopsBeforeAnyRequest`; `pageViewOfGroupedDownloadShowsEachTextOnce`.
- `TafsirRowsTest.kt` — 6 test(s): `groupShownOnceThenMembers`; `groupStartingOnEarlierPageStillShowsText`; `groupNotListingAyahIsNotCovered`; `loadingAndFailure`; `cleansHtml`; `fiveSelectedBooksWithDefault`.
- `TimingGateTest.kt` — 4 test(s): `aFailedLoadReportsInsteadOfProceeding`; `aLoadedSurahProceeds`; `anUnloadedSurahIsFetched`; `aFailedLoadNeverProceedsSoTheCallerCannotReEnterItself`.
- `TimingWordMapperTest.kt` — 5 test(s): `ordinalMappingKeepsWordClipsBoundToTheirOwnTiming`; `tinyFirstCueWithLargeLeadingGapUsesEstimatedSpokenWindow`; `tinyLastCueWithLargeGapUsesPreviousSpokenBoundary`; `wholeAyahStartsAtFileOffsetZeroEvenWhenFirstWordCueStartsLater`; `emptyTimingsCannotProduceAWholeAyahOrWordClip`.
- `TrackerCorpusAuditTest.kt` — 1 test(s): `audit`.
- `VoiceStartRestarterTest.kt` — 6 test(s): `theRestartDoesNotRunInsideTheCallback`; `aSecondUpdateBeforeThePostRunsRestartsOnce`; `anOrdinaryUpdateRestartsNothing`; `aFreshStartAfterTheFirstOneRunsAgain`; `anOpeningAtAnEarlierWordAsksForARestartOnce`; `anOrdinaryPublishDoesNotAskForARestart`.
- `WaqfCorpusCoverageTest.kt` — 1 test(s): `coverage`.
- `WaqfFormsTest.kt` — 8 test(s): `taMarbutaMayBecomeHaOnStopping`; `arbitraryFinalLetterDropOrHaSubstitutionIsRejected`; `tanweenFathAlifMayBeOmittedWhenReadingOn`; `alifMaqsuraAndYaAreInterchangeable`; `realAssetTanweenFathCodepointAcceptsBothStopAndContinue`; `finalAlifWithRoundZeroAcceptsBothWaqfAndWaslForms`; `taMarbutaBothFormsWithTanweenAndRoundTrip`; `definiteDroppedYaAndMergedAnLaAreAccepted`.
- `WaqfRealPathTest.kt` — 3 test(s): `finalHaMidAyah`; `taMarbutaMidAyah`; `wrongEndingStillError`.
- `WaqfStopFormsTest.kt` — 3 test(s): `rectangularZeroAlif`; `fathatan`; `taMarbutaAsHa`.
- `WarmFirstCorrectionTest.kt` — 4 test(s): `timingsAreKeptWithoutDownloadedAudio`; `savedTimingsAreReadWithoutAFetch`; `warmedSurahIsSettledSoTheCorrectionSkipsTheFetch`; `aFailedLoadIsNotAvailabilityButIsNotRetriedAtOnceEither`.
- `WordDisplayRulesTest.kt` — 6 test(s): `colourRulesMatchV11`; `visibleModeAlwaysShowsCorrectText`; `hiddenModeWithDotsKeepsV11Behaviour`; `onlySpokenHidesUnsaidWordsAndShowsCorrectWordForErrors`; `wordsNotSaidYetStayHiddenEvenWhenTheyCarryTheUncertainStatus`; `dotsModeStillShowsDotsForUnsaidWords`.
- `WordPackTest.kt` — 3 test(s): `localWordOnlyWhenCountAndIdentityMatch`; `partialFileIsNeverUsed`; `countsBytesAndDeletesPerSurah`.
- `WordReferenceContentTest.kt` — 2 test(s): `fullWordReferenceHasCompleteOrderedModel`; `representativeAyahsRemainExactlyWordFaithful`.
- `WordReferenceFixtures.kt` — 0 test(s).
- `WordReferenceFixturesTest.kt` — 1 test(s): `canonicalFixturesPreserveWordOnlyMarksAndCarriers`.
- `WordReferenceLayoutTest.kt` — 1 test(s): `wordPageIndexKeepsSourceAyahKeysWithoutRewritingText`.
- `data/AyahMarkerDigitsTest.kt` — 4 test(s): `displayReversesOnlyMultiDigitNumbersAndKeepsOffsets`; `bundledLayoutNumbersAreStoredInCorrectOrderForAll6236`; `leadingMarkerLineAssignsTextToTheNextAyah`; `modelPagesOverrideDownloadedPagesOneAndTwoOnly`.
- `data/ConjunctionDropTest.kt` — 4 test(s): `normalReadingStillPasses`; `recognizerDropsConjunctionWord`; `trulyWrongWordStillCorrectedOnThatWord`; `skippedLongWordStillFlagged`.
- `data/CorrectionFlowSimTest.kt` — 1 test(s): `flow`.
- `data/KhatmaListLogicTest.kt` — 4 test(s): `migrateKeepsOneRecordPerKindAndCopiesState`; `activeRecordFallsBackToFirstOfItsKind`; `deleteRefusesTheLastRecordOfAKind`; `replaceUpdatesOrAppends`.
- `data/KhatmaTest.kt` — 8 test(s): `recordsCoverageAndToday`; `todayResetsOnNewDayButCoverageStays`; `completingResetsAndCounts`; `outOfRangeIgnoredAndCodecRoundTrip`; `estimateFromPaceAndTarget`; `estimateEmptyAndNoTarget`; `startResetsAfterCompletion`; `wirdUnitsConvertToAyahs`.
- `data/MispronunciationBoundaryTest.kt` — 1 test(s): `boundaries`.
- `data/Page2PrintLinesTest.kt` — 4 test(s): `bundledPage2MatchesPrint`; `previewPage2MatchesPrint`; `bundledFatihaMatchesPrint`; `previewFatihaMatchesPrint`.
- `data/ParsedCacheTest.kt` — 3 test(s): `quranRoundTripAndTiming`; `pronunciationAndLayoutRoundTrip`; `staleOrDamagedFilesFallBackToNull`.
- `data/QuranComAudioTest.kt` — 3 test(s): `referencesNameExactAyahAndWordInsteadOfEstimatedOffsets`; `normalizationOnlyAllowsHarakatAndAlefComparison`; `onlyObservedQuranAudioHostsAndHttpsAllowed`.
- `data/QuranComLayoutBuilderTest.kt` — 5 test(s): `ayahSpanningLinesSplitsWordsAndKeepsEndMarkerOnLastLine`; `suraHeaderAndBismillahFillGapLines`; `suraTitleAtBottomOfPreviousPageLeavesOnlyBismillahOnNextPage`; `mismatchedWordCountStillCoversEveryOurWordOnce`; `endMarkerReportedOnNextLineStartsThatLine`.
- `data/QuranSearchTest.kt` — 4 test(s): `wordCountsOccurrencesAndAyahs`; `phraseAndScope`; `substringFallback`; `emptyQuery`.
- `data/SaveMarksTest.kt` — 5 test(s): `everySaveAddsARecordNewestFirst`; `sameSessionDoesNotOverwrite`; `samePlaceAsNewestAddsNothing`; `kindsAreSeparateAndNotCappedAtThree`; `codecRoundTrip`.
- `data/TasmeeBenchmarkTest.kt` — 2 test(s): `perUpdateCost`; `mismatchingTokensCost`.
- `data/TasmeeRangesTest.kt` — 5 test(s): `spanOfPages`; `reversedIsSwapped`; `singlePage`; `outOfBounds`; `missingValue`.
- `data/WordFileUrlTest.kt` — 4 test(s): `usesPositionNotShiftedApiNumber`; `fullMediaUrl`; `resolveWithoutNetwork`; `arabicLocaleStillGivesAsciiDigits`.
- `data/quranlab/AyahUnitsFromWordTest.kt` — 3 test(s): `resumingInsideTheAyahStartsTheReferenceAtThatWord`; `resumingAtTheStartChangesNothing`; `resumingPastTheEndIsAnEmptyReference`.
- `data/quranlab/CorrectTakeAccusesNothingTest.kt` — 1 test(s): `aCorrectTakeFindsNothingAndFlagsNothing`.
- `data/quranlab/CumulativeWindowMeasurement.kt` — 1 test(s): `measure`.
- `data/quranlab/EngineInUseTest.kt` — 3 test(s): `theDefaultIsTheSystemEngine`; `theOnDeviceEngineNeedsAReadyModel`; `theSystemEngineIsChosenWhateverTheModelDoes`.
- `data/quranlab/EngineVectorsTest.kt` — 1 test(s): `everySiteEnumeratesWhatTheVendorRecords`.
- `data/quranlab/ExpectedWordFailedTest.kt` — 3 test(s): `theExpectedWordFailedWhenTheAlignmentWentPastIt`; `stillBeingSpokenIsNotAFailure`; `aFollowerThatHeardNothingHasFailedNothing`.
- `data/quranlab/FeedbackEngineTest.kt` — 6 test(s): `rescoringEqualsFullForward`; `correctRecitationIsNotFlagged`; `wrongVowelIsFoundOnItsWord`; `openingLettersMergeIntoOneAppWord`; `followerRevealsOnlyHeardWords`; `calibrationIsReadFromJson`.
- `data/quranlab/FindingPolicyTest.kt` — 5 test(s): `aCorrectTakeSaysNothingAndCorrectsNothing`; `maddIsShownAndNeverCorrectedOnItsOwn`; `anExperimentalFindingWaitsForTheOptIn`; `theEarliestValidatedSoundFindingIsTheOneReopened`; `theNoticeNeverNamesABehaviourOrAClass`.
- `data/quranlab/FusionVectorsTest.kt` — 2 test(s): `everyRecordedFusedValueReproduces`; `everyRecordedFlagOutcomeReproduces`.
- `data/quranlab/InstantAlertTest.kt` — 3 test(s): `offKeepsTheAyahRule`; `onEndsAfterEveryWord`; `nothingHeardNeverEndsATake`.
- `data/quranlab/LastWordOwnTokensTest.kt` — 8 test(s): `aLastWordWhoseFinalConsonantWasLeftAsAnInsertionIsHeard`; `aLastWordWithAUnitActuallyMissingIsStillConvicted`; `aSubstitutedConsonantIsStillConvicted`; `aSubstitutedConsonantLeftAsATrailingInsertionIsStillConvicted`; `aDroppedConsonantThatIsNotTheTrailingOneIsStillConvicted`; `twoUnitsShortIsStillConvicted`; `aLastWordHeSaidInFullIsNotJudged`; `aWrongFirstAttemptIsClearedByACorrectRepeat`.
- `data/quranlab/MaddVerdictTest.kt` — 7 test(s): `aMaddHeldOneCountShortIsNeverConvictedWhileHeIsOnIt`; `theSameMaddWordIsStillHeardOnceHeMovesOn`; `aDroppedConsonantIsStillConvicted`; `aSubstitutedConsonantIsStillConvicted`; `twoUnitsShortIsNotHeardAndTheLastWordRuleConvictsIt`; `theExactWordIsHeardAndNotConvicted`; `theFailureRuleNeverConvictsAWordTheFollowerAccepted`.
- `data/quranlab/ModelMessagesTest.kt` — 3 test(s): `everyFailureLineSaysRecitationStillWorks`; `theCodesWeKnowSayWhatHappened`; `theSizeIsArabicDigitsWithOneDecimal`.
- `data/quranlab/ReferenceFailureTest.kt` — 3 test(s): `aReferenceShorterThanTheAppsTextIsRefused`; `theReportNamesTheAyah`; `aMissingAyahStillGetsAReport`.
- `data/quranlab/ResumeFromPositionTest.kt` — 4 test(s): `heMayStartFromTheMiddleOfWhatHeAlreadyRecited`; `heMayStartFromTheErrorWordItself`; `heMayStartEarlierThanTheAnchor`; `jumpingPastTheWordHeReachedIsRefused`.
- `data/quranlab/TakeWindowTest.kt` — 2 test(s): `theTakeEndsWhenTheAyahsLastWordIsHeardWithoutAnySilence`; `onlyWordsHeActuallySaidCanBeFindings`.
- `data/quranlab/TextMismatchTest.kt` — 13 test(s): `aMatchingWordIsGreenAndAsksForNothing`; `aWordThatDoesNotMatchIsRedAndAsksForTheExpectedWord`; `aMismatchOnAWordOutsideTheAyahIsIgnored`; `stoppingAtAnAcceptedWordLeavesItGreen`; `aFindingOnAWordThatNeverMatchedStillLands`; `theTakeReportsTheMismatchBeforeTheCalibratedVerdict`; `aMismatchAndACalibratedFindingBothReachThePage`; `aRepeatedWordIsNotAMismatch`; `aRepeatedWordMidAyahIsNotAMismatchEither`; `alignmentMovementAloneIsNotAMismatch`; `aWordSaidAsSomethingElseIsAMismatch`; `nothingHeardIsNotAMismatchAndDoesNotCutTheTake`; `theFirstWordSaidAsAnotherWordIsAMismatch`.
- `data/quranlab/TrackerOnDeviceTest.kt` — 4 test(s): `heardWordsAdvanceOnlyInOrder`; `aFindingNeverReopensAWordHeAlreadyMatched`; `aFindingReopensTheBarrierOnAWordHeHasNotRecited`; `everyWordIsMatchedAndNoCorrectionIsAsked`.
- `data/quranlab/WindowFalseFlagMeasurement.kt` — 1 test(s): `measure`.
- `data/quranlab/WordReadoutCtcTest.kt` — 2 test(s): `theSpoiltWordIsTheOneConvicted`; `noWordBlockMeansNoReadout`.
- `data/quranlab/WordReadoutVectorsTest.kt` — 1 test(s): `everyRecordedWordScoreAndFlagReproduces`.
- `data/quranlab/WrongWordAnyAyahTest.kt` — 8 test(s): `theFirstWordOfAnAyahCanBeTheWrongOne`; `theMiddleWordOfAnAyahCanBeTheWrongOne`; `theLastWordOfAnAyahCanBeTheWrongOne`; `aLongAyahBehavesLikeAShortOne`; `anAyahFromAnotherSurahBehavesTheSame`; `theLastWordOfTheLastAyahIsHandled`; `theFirstAyahOfTheSurahIsHandled`; `aLongAyahEndsItsTakeOnItsOwnLastWord`.
- `data/quranlab/WrongWordInteractionTest.kt` — 5 test(s): `aConvictedWordIsShadedEvenWhenAutomaticCorrectionIsOff`; `theCorrectionIsShownAndPlayedWhateverTheSettingsSay`; `withoutTheRequestTheSettingStillDecides`; `aWrongWordInTheSecondAyahIsMarkedThereAndNotAtTheStart`; `aWrongWordInTheMiddleOfTheFirstAyahIsMarkedThere`.

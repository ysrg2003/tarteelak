package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.TajweedClient
import ai.quranlab.tajweedformer.TajweedError
import ai.quranlab.tajweedformer.TajweedModel
import android.content.Context
import android.net.ConnectivityManager
import com.example.quranoffline.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the on-device model is doing right now. The engine in use is decided from this, never from the preference. */
sealed interface ModelState {
    data object Unsupported : ModelState
    data object Absent : ModelState
    data object AwaitingConsent : ModelState
    data class Downloading(val done: Long, val total: Long) : ModelState
    data class Ready(val model: TajweedModel) : ModelState
    data class Failed(val code: String, val needs: String?) : ModelState
}

/**
 * The one client and the one model, process-wide.
 *
 * Two things the vendor's SDK does that the app must not do quietly:
 *
 * - It offers every learner a request to share their recitations. That is switched off here, at the client, with
 *   `sharing.isOn = false`, and the ask screens (`SharingCards`, `SharingDialogs`, `SharingSettingsView`) are never
 *   mounted anywhere in this app. Nothing inside the SDK asks on its own; the ask is the host app's to show.
 * - It sends its own anonymous usage statistics and failure reports, and the public API has no switch for that:
 *   `Telemetry.setEnabled` sits behind an internal accessor and `TajweedClientOptions` carries no flag. That is stated
 *   in the privacy text as it is, not hidden behind a phrase.
 *
 * No analytics call of ours is made anywhere: `TajweedAnalytics.reportChecks` is never invoked.
 */
object ModelManager {
    private var client: TajweedClient? = null
    private val lock = Mutex()
    private val _state = MutableStateFlow<ModelState>(ModelState.Absent)
    val state = _state.asStateFlow()

    /** The client, or null when this build carries no key: then the on-device option is hidden and nothing changes. */
    fun client(context: Context): TajweedClient? {
        if (QuranLabKey.value.isBlank()) return null
        return client ?: synchronized(this) {
            client ?: runCatching {
                // `TajweedClient(context, key)` is the SDK's Android factory — a top-level function, not the class
                // constructor, which is internal to the SDK.
                ai.quranlab.tajweedformer.TajweedClient(context.applicationContext, QuranLabKey.value).also { made ->
                    // Never ask a learner to share their recitation: the ask is the host app's to show, and this app
                    // does not show it.
                    runCatching { made.sharing.setOn(false) }
                    client = made
                }
            }.getOrNull()
        }
    }

    private fun onDisk(c: TajweedClient) = (c.storage["models"] as? List<*>)?.isNotEmpty() == true

    /**
     * Prepare the model. `allowMetered` is true only after the learner's own agreement: the SDK downloads on any
     * network, mobile data included, and does not wait for Wi-Fi.
     */
    suspend fun prepare(context: Context, allowMetered: Boolean = false) = lock.withLock {
        if (_state.value is ModelState.Ready) return@withLock
        val c = client(context)
        if (c == null) {
            // Two different things look alike here. A build with no key hides the on-device option entirely; a key the
            // provider refuses — an unregistered certificate, a key that was revoked — is not an unsupported device and
            // must not be reported as one, because the learner would be told their phone cannot do it when the truth is
            // that the app is not licensed yet.
            _state.value = if (QuranLabKey.value.isBlank()) {
                ModelState.Unsupported
            } else {
                ModelState.Failed("refused", null)
            }
            return@withLock
        }
        try {
            if (!onDisk(c)) {
                val network = context.getSystemService(ConnectivityManager::class.java)
                // No connection at all: stop before the SDK tries, and tell the learner a connection is needed rather
                // than letting a download fail in front of them. This is the state a new user meets after installing
                // in a mosque, so it is decided first and on its own rather than inferred from the metered flag.
                if (network == null || network.activeNetwork == null) {
                    _state.value = ModelState.AwaitingConsent
                    return@withLock
                }
                // A metered connection: ask, never spend their data on its own.
                if (network.isActiveNetworkMetered && !allowMetered) {
                    _state.value = ModelState.AwaitingConsent
                    return@withLock
                }
                var totalBytes = 0L
                c.prefetch { done, total ->
                    if (total > 0) totalBytes = total
                    _state.value = ModelState.Downloading(done, total)
                }
                // The size that was actually downloaded, kept for the settings line: a measured figure, not a claim.
                rememberBytes(context, totalBytes)
            }
            val model = c.model()
            // The reference is a separate download and is what the expected units come from; fetch it while we can.
            runCatching { model.reference?.fetch() }
            _state.value = ModelState.Ready(model)
        } catch (e: TajweedError) {
            _state.value = ModelState.Failed(e.code, e.errorCause?.needs)
        } catch (e: Throwable) {
            _state.value = ModelState.Failed("failed", null)
        }
    }

    /** Forget the model and fall back to the system engine: the app stays usable with nothing downloaded. */
    suspend fun remove(context: Context) = lock.withLock {
        runCatching { client(context)?.removeModels() }
        _state.value = ModelState.Absent
    }

    /** The ready model, or null: the caller then uses the system engine. */
    fun readyModel(): TajweedModel? = (_state.value as? ModelState.Ready)?.model

    private fun rememberBytes(context: Context, bytes: Long) {
        if (bytes > 0) {
            context.applicationContext.getSharedPreferences("recitation-engine", Context.MODE_PRIVATE)
                .edit().putLong("model-bytes", bytes).apply()
        }
    }

    /**
     * The size the SDK itself reported for the completed download, in bytes, or 0 when it has never completed here.
     * It is the measured figure, kept so the settings line states a number that came from a download rather than a
     * figure from a specification.
     */
    fun installedBytes(context: Context): Long =
        context.applicationContext.getSharedPreferences("recitation-engine", Context.MODE_PRIVATE)
            .getLong("model-bytes", 0L)
}

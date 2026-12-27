package com.example.quranoffline.data.quranlab

import ai.quranlab.tajweedformer.*
import android.content.Context
import android.net.ConnectivityManager
import com.example.quranoffline.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface ModelState {
    data object Unsupported : ModelState
    data object Absent : ModelState
    data object AwaitingConsent : ModelState
    data class Downloading(val done: Long, val total: Long) : ModelState
    data class Ready(val model: TajweedModel) : ModelState
    data class Failed(val code: String, val needs: String?) : ModelState
}

/** عميل واحد لكل عملية: إنشاء ثانٍ يعطي client_exists. */
object ModelManager {
    private var client: TajweedClient? = null
    private val lock = Mutex()
    private val _state = MutableStateFlow<ModelState>(ModelState.Absent)
    val state = _state.asStateFlow()

    fun client(context: Context): TajweedClient? {
        // Anything else (empty or a placeholder) would make the SDK throw.
        if (!BuildConfig.QURANLAB_KEY.startsWith("qlk_")) return null
        return client ?: synchronized(this) {
            client ?: TajweedClient(context.applicationContext, BuildConfig.QURANLAB_KEY).also { client = it }
        }
    }

    private fun onDisk(c: TajweedClient) = (c.storage["models"] as? List<*>).orEmpty().isNotEmpty()

    /** allowMetered = true فقط بعد موافقة المستخدم الصريحة. */
    suspend fun prepare(context: Context, allowMetered: Boolean = false) = lock.withLock {
        if (_state.value is ModelState.Ready) return@withLock
        try {
            val c = client(context) ?: run { _state.value = ModelState.Unsupported; return@withLock }
            if (!onDisk(c)) {
                val network = context.getSystemService(ConnectivityManager::class.java)
                if (network.isActiveNetworkMetered && !allowMetered) {
                    _state.value = ModelState.AwaitingConsent; return@withLock
                }
                c.prefetch { done, total -> _state.value = ModelState.Downloading(done, total) }
            }
            val model = c.model()
            model.reference?.fetch()
            _state.value = ModelState.Ready(model)
        } catch (e: TajweedError) {
            _state.value = ModelState.Failed(e.code, e.errorCause?.needs)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // A recognition problem must never take the app down: fall back to the system recognizer.
            _state.value = ModelState.Failed(e.javaClass.simpleName, null)
        }
    }

    suspend fun remove(context: Context) = lock.withLock {
        client(context)?.removeModels()
        _state.value = ModelState.Absent
    }
}

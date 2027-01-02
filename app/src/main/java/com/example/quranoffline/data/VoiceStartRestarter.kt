package com.example.quranoffline.data

/**
 * Restarts the engine after a start-from-an-earlier-word that arrived by voice.
 *
 * The update carrying those words is delivered from inside the engine's own coroutine, on the main thread. Stopping the
 * session there would stop the session that is delivering the update, which is how a microphone is left with no
 * consumer: the app goes deaf rather than restarting. So the restart is posted, and it runs after the callback that
 * asked for it has returned. [post] is the seam: the app hands it the main-thread handler, a test hands it a queue it
 * can run by hand.
 */
class VoiceStartRestarter(
    private val post: (() -> Unit) -> Unit,
    private val restart: () -> Unit,
) {
    private var pending = false

    /** True when the tracker says this update was an opening that moved the recitation back. */
    fun onHeard(freshStart: Boolean) {
        if (!freshStart || pending) return
        pending = true
        post {
            pending = false
            restart()
        }
    }
}

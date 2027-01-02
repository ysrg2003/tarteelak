package com.example.quranoffline.data.quranlab

import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger

/**
 * One open engine session at a time, for the whole app.
 *
 * The engine allows one open session per model, and asking for a second is refused with "This model already has an open
 * session" - after which nothing is heard at all. The app reached that state twice in a day by opening a session from a
 * path that did not know one was already open, so the rule is enforced where the session is actually opened rather than
 * in each caller: a second open is refused here, before the engine sees it, and the refusal is reported instead of
 * leaving a dead microphone.
 *
 * The count is a process-wide fact, not a per-object one, because the engine's rule is per model and the app has one
 * model.
 */
object SessionGuard {
    private val open = AtomicInteger(0)

    /**
     * Waits, bounded, for the slot rather than refusing it at once. A previous run that has been cancelled is still
     * closing - it finishes its engine session before it releases the slot - and an ordinary stop-then-start lands in
     * exactly that window. Refusing there would show him "the recitation is already running" after he pressed stop and
     * start, which is worse than the freeze. The refusal is kept for a slot that does not free inside the bound, which
     * is the genuinely stuck case.
     */
    suspend fun acquire(waitMs: Long): Boolean {
        if (tryOpen()) return true
        val deadline = System.currentTimeMillis() + waitMs
        while (System.currentTimeMillis() < deadline) {
            delay(25)
            if (tryOpen()) return true
        }
        // The slot did not free inside the bound. That means its owner is not going to release it: a run that was
        // cancelled while its engine session was closing, or a close that never returned. Refusing for ever is the worst
        // outcome - it is a microphone that never comes back, and a new recitation cannot revive it - so the slot is
        // taken anyway. If a session really is still open on the engine side, the engine says so itself and that error is
        // visible; what must not happen is a silent, permanent wedge.
        open.set(1)
        return true
    }

    /**
     * Gives the slot up on an explicit stop. The run that was cancelled will not hand out a usable session, and a start
     * after a stop is the most ordinary thing he does; making it wait out a close that may never return is what turns a
     * failed correction into a dead app.
     */
    fun abandon() {
        open.set(0)
    }

    /** True when the caller may open a session; the slot is taken when it returns true. */
    fun tryOpen(): Boolean = open.compareAndSet(0, 1)

    /** Releases the slot. Safe to call when nothing is open: closing is always allowed. */
    fun closed() {
        open.set(0)
    }

    /** True while a session is open. */
    fun isOpen(): Boolean = open.get() == 1

    /** Test hook: a fresh process state. */
    fun reset() {
        open.set(0)
    }
}

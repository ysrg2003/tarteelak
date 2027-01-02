package com.example.quranoffline

import com.example.quranoffline.data.quranlab.SessionGuard
import org.junit.After
import org.junit.Assert.assertFalse
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The engine allows one open session per model and refuses a second with "This model already has an open session",
 * after which nothing is heard. The app reached that state twice by opening from a path that did not know a session was
 * already open, so the rule is enforced where the session is opened. This test is the rule: the second open is refused,
 * and the slot is free again only after the first is closed.
 */
class SessionGuardTest {
    @Before
    fun fresh() = SessionGuard.reset()

    @After
    fun done() = SessionGuard.reset()

    @Test
    fun `a second session cannot be opened over an open one`() {
        assertTrue("the first open is allowed", SessionGuard.tryOpen())
        assertFalse("the second is refused", SessionGuard.tryOpen())
        assertTrue("and the slot is still held", SessionGuard.isOpen())
    }

    @Test
    fun `closing frees the slot for the next recitation`() {
        assertTrue(SessionGuard.tryOpen())
        SessionGuard.closed()
        assertFalse(SessionGuard.isOpen())
        assertTrue("a new session may open once the first is closed", SessionGuard.tryOpen())
    }

    @Test
    fun `closing when nothing is open is allowed`() {
        SessionGuard.closed()
        assertFalse(SessionGuard.isOpen())
        assertTrue(SessionGuard.tryOpen())
    }

    /** A start that finds the slot taken waits for it instead of refusing, because the previous run is still closing. */
    @Test
    fun `a start waits for a closing run instead of refusing`() = kotlinx.coroutines.runBlocking {
        assertTrue(SessionGuard.tryOpen())
        val closer = kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.delay(150)
            SessionGuard.closed()
        }
        assertTrue("the slot is waited for, not refused", SessionGuard.acquire(2_000))
        assertTrue(SessionGuard.isOpen())
    }


    /**
     * The wedge he hit: a run cancelled while its engine session was closing never released the slot, so every later
     * recitation waited and then refused - a microphone that never comes back. An explicit stop frees the slot at once.
     */
    @Test
    fun `an explicit stop frees the slot without waiting for the close`() {
        assertTrue(SessionGuard.tryOpen())
        SessionGuard.abandon()
        assertFalse(SessionGuard.isOpen())
        assertTrue("the next recitation may open at once", SessionGuard.tryOpen())
    }

    /** And a slot that never frees is taken rather than refused: a silent permanent wedge is the worst outcome. */
    @Test
    fun `a slot that never frees is taken after the bound rather than refusing for ever`() = kotlinx.coroutines.runBlocking {
        assertTrue(SessionGuard.tryOpen())
        assertTrue("the slot is taken when it does not free", SessionGuard.acquire(300))
        assertTrue(SessionGuard.isOpen())
    }
}

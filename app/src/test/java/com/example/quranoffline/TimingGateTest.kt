package com.example.quranoffline

import com.example.quranoffline.data.TimingGate
import com.example.quranoffline.data.timingGate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The recursion that ended the app in 1.0.23: with no timings on the device, a correction asked for them, the fetch list
 * came back empty because the last attempt had failed, the caller was called straight away, and it asked again until the
 * stack ran out. The gate is the single decision in front of every timing path, and [TimingGate.REPORT] is the case that
 * stops it.
 */
class TimingGateTest {

    @Test
    fun aFailedLoadReportsInsteadOfProceeding() {
        assertEquals(TimingGate.REPORT, timingGate(listOf(1), isSettled = { false }, recentlyFailed = { true }))
        // A second call inside the failure window takes the same branch: nothing loaded, nothing to fetch.
        assertEquals(TimingGate.REPORT, timingGate(listOf(1), isSettled = { false }, recentlyFailed = { true }))
    }

    @Test
    fun aLoadedSurahProceeds() {
        assertEquals(TimingGate.PROCEED, timingGate(listOf(1), isSettled = { true }, recentlyFailed = { false }))
    }

    @Test
    fun anUnloadedSurahIsFetched() {
        assertEquals(TimingGate.LOAD, timingGate(listOf(1), isSettled = { false }, recentlyFailed = { false }))
    }

    @Test
    fun aFailedLoadNeverProceedsSoTheCallerCannotReEnterItself() {
        var entries = 0
        fun caller() {
            entries++
            when (timingGate(listOf(1), isSettled = { false }, recentlyFailed = { true })) {
                // This is exactly what recursed in 1.0.23: the caller being entered again from its own "then".
                TimingGate.PROCEED -> caller()
                TimingGate.LOAD -> caller()
                TimingGate.REPORT -> return
            }
        }
        caller()
        assertEquals("the caller is entered once, never re-entered", 1, entries)
    }
}

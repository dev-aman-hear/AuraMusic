package com.aman.auramusic.online.player

import com.aman.auramusic.online.player.StreamRecovery.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamRecoveryTest {
    @Test fun interruptedStreamGetsOneReconnectAndOneRefresh() {
        val policy = StreamRecovery()
        assertEquals(Step.RECONNECT, policy.next(true))
        assertEquals(Step.REFRESH, policy.next(true))
        repeat(5) { assertEquals(Step.STOP, policy.next(true)) }
    }

    @Test fun staleUrlDoesNotRetrySameUrlOrReopenBudget() {
        val policy = StreamRecovery()
        assertEquals(Step.REFRESH, policy.next(false))
        assertEquals(Step.STOP, policy.next(true))
        assertEquals(Step.STOP, policy.next(false))
        assertEquals(Step.RECONNECT, StreamRecovery().next(true))
    }

    @Test fun callbacksRequireTheExactLiveAttemptEvenWhenRetryingTheSameSong() {
        val first = StreamAttempt(10, "track")
        assertTrue(first.owns(first, 10, "track"))
        assertFalse(first.owns(null, 10, "track"))
        assertFalse(first.owns(StreamAttempt(10, "track"), 10, "track"))
        assertFalse(first.owns(first, 11, "track"))
        assertFalse(first.owns(first, 10, "other"))
        assertFalse(first.owns(first, 10, null))
    }
}

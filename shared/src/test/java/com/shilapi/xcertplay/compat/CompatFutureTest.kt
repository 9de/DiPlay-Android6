package com.shilapi.xcertplay.compat

import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatFutureTest {
    @Test
    fun completeAndGetNowMatchCompletableFuture() {
        val future = CompatFuture<Int>()
        assertFalse(future.isDone)
        assertEquals(-1, future.getNow(-1))
        assertTrue(future.complete(7))
        assertFalse(future.complete(8))
        assertTrue(future.isDone)
        assertEquals(7, future.getNow(-1))
        assertEquals(7, future.get())
        assertEquals(7, future.get(1, TimeUnit.SECONDS))
    }

    @Test
    fun getTimesOutAndWakesWhenCompleted() {
        val future = CompatFuture<String>()
        try {
            future.get(10, TimeUnit.MILLISECONDS)
            throw AssertionError("expected TimeoutException")
        } catch (_: TimeoutException) {
        }
        val thread = Thread { future.complete("answer") }
        thread.start()
        assertEquals("answer", future.get(2, TimeUnit.SECONDS))
        thread.join()
    }

    @Test
    fun exceptionalCompletionWrapsInExecutionException() {
        val future = CompatFuture<Int>()
        val failure = IllegalStateException("boom")
        assertTrue(future.completeExceptionally(failure))
        assertFalse(future.complete(1))
        assertNull(future.getNow(null))
        try {
            future.get()
            throw AssertionError("expected ExecutionException")
        } catch (e: ExecutionException) {
            assertTrue(e.cause === failure)
        }
    }

    @Test
    fun cancelReportsCancellation() {
        val future = CompatFuture<Int>()
        assertTrue(future.cancel(false))
        assertTrue(future.isCancelled)
        try {
            future.get()
            throw AssertionError("expected CancellationException")
        } catch (_: CancellationException) {
        }
    }

    @Test
    fun callbacksRunSynchronouslyAndChain() {
        val future = CompatFuture<Int>()
        val seen = AtomicReference<Int?>()
        future.thenApply { it + 1 }.whenComplete { value, error ->
            assertNull(error)
            seen.set(value)
        }
        assertNull(seen.get())
        future.complete(41)
        assertEquals(42, seen.get())

        val handled = CompatFuture<Int>().apply { completeExceptionally(IllegalStateException()) }
            .handle { _, error -> error == null }
        assertEquals(false, handled.get())

        val composed = CompatFuture<Boolean>().apply { complete(true) }
            .thenCompose { ok -> CompatFuture<Int>().apply { complete(if (ok) 1 else 0) } }
        assertEquals(1, composed.get())
    }

    @Test
    fun failedThenApplyPropagatesWithoutRunningMapper() {
        var ran = false
        val failure = IllegalArgumentException("bad")
        val chained = CompatFuture<Int>().apply { completeExceptionally(failure) }
            .thenApply { ran = true; it }
        assertFalse(ran)
        try {
            chained.get()
            throw AssertionError("expected ExecutionException")
        } catch (e: ExecutionException) {
            assertTrue(e.cause === failure)
        }
    }
}

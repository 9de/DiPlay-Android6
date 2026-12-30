package com.shilapi.xcertplay.compat

import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Minimal one-shot future covering the CompletableFuture methods DiPlay uses.
 *
 * java.util.concurrent.CompletableFuture arrived in Android 7.0 (API 24) and is NOT
 * backported by desugar_jdk_libs 2.1.5 (its desugar configuration contains no
 * CompletableFuture entries), so the iQ 5 port cannot use the platform class on
 * Android 6.0. This class mirrors the relevant behaviour: synchronous completions and
 * callbacks, cancel(), blocking get()/get(timeout, unit), and getNow(default).
 */
class CompatFuture<T> {
    private val lock = Any()
    private val done = CountDownLatch(1)
    private var finished = false
    private var value: T? = null
    private var failure: Throwable? = null
    private var wasCancelled = false
    private val continuations = ArrayList<(T?, Throwable?) -> Unit>()

    val isDone: Boolean get() = synchronized(lock) { finished }

    val isCancelled: Boolean get() = synchronized(lock) { wasCancelled }

    fun complete(value: T): Boolean {
        val callbacks = finish(value, null, cancelled = false) ?: return false
        callbacks.forEach { runCatching { it(value, null) } }
        return true
    }

    fun completeExceptionally(error: Throwable): Boolean {
        val callbacks = finish(null, error, cancelled = false) ?: return false
        callbacks.forEach { runCatching { it(null, error) } }
        return true
    }

    fun cancel(mayInterruptIfRunning: Boolean): Boolean {
        val cancelled = CancellationException("cancelled")
        val callbacks = finish(null, cancelled, cancelled = true) ?: return false
        callbacks.forEach { runCatching { it(null, cancelled) } }
        return true
    }

    private fun finish(v: T?, e: Throwable?, cancelled: Boolean): List<(T?, Throwable?) -> Unit>? {
        val callbacks: List<(T?, Throwable?) -> Unit>
        synchronized(lock) {
            if (finished) return null
            finished = true
            value = v
            failure = e
            wasCancelled = cancelled
            callbacks = continuations.toList()
            continuations.clear()
            done.countDown()
        }
        return callbacks
    }

    /** Returns the value or null if not completed normally. Never blocks. */
    fun getNow(valueIfAbsent: T?): T? = synchronized(lock) {
        if (!finished || wasCancelled || failure != null) valueIfAbsent else value
    }

    @Throws(InterruptedException::class, ExecutionException::class, CancellationException::class)
    fun get(): T {
        done.await()
        return result()
    }

    @Throws(InterruptedException::class, ExecutionException::class, TimeoutException::class, CancellationException::class)
    fun get(timeout: Long, unit: TimeUnit): T {
        if (!done.await(timeout, unit)) throw TimeoutException()
        return result()
    }

    private fun result(): T = synchronized(lock) {
        if (wasCancelled) throw CancellationException("cancelled")
        val error = failure
        if (error != null) throw ExecutionException(error)
        @Suppress("UNCHECKED_CAST")
        value as T
    }

    fun whenComplete(action: (T?, Throwable?) -> Unit): CompatFuture<T> {
        var runNow = false
        var v: T? = null
        var e: Throwable? = null
        synchronized(lock) {
            if (finished) {
                runNow = true
                v = value
                e = failure
            } else {
                continuations.add(action)
            }
        }
        if (runNow) runCatching { action(v, e) }
        return this
    }

    fun <R> handle(fn: (T?, Throwable?) -> R): CompatFuture<R> {
        val result = CompatFuture<R>()
        whenComplete { v, e ->
            val mapped = runCatching { fn(v, e) }
            mapped.onSuccess { result.complete(it) }.onFailure { result.completeExceptionally(it) }
        }
        return result
    }

    fun <R> thenApply(fn: (T) -> R): CompatFuture<R> {
        val result = CompatFuture<R>()
        whenComplete { v, e ->
            if (e != null) {
                result.completeExceptionally(e)
            } else {
                @Suppress("UNCHECKED_CAST")
                runCatching { fn(v as T) }.onSuccess { result.complete(it) }.onFailure { result.completeExceptionally(it) }
            }
        }
        return result
    }

    fun <R> thenCompose(fn: (T) -> CompatFuture<R>): CompatFuture<R> {
        val result = CompatFuture<R>()
        whenComplete { v, e ->
            if (e != null) {
                result.completeExceptionally(e)
            } else {
                try {
                    @Suppress("UNCHECKED_CAST")
                    val next = fn(v as T)
                    next.whenComplete { nv, ne ->
                        if (ne != null) result.completeExceptionally(ne)
                        else {
                            @Suppress("UNCHECKED_CAST")
                            result.complete(nv as R)
                        }
                    }
                } catch (t: Throwable) {
                    result.completeExceptionally(t)
                }
            }
        }
        return result
    }

    companion object {
        fun <T> completedFuture(value: T): CompatFuture<T> = CompatFuture<T>().apply { complete(value) }

        fun <T> failedFuture(error: Throwable): CompatFuture<T> = CompatFuture<T>().apply { completeExceptionally(error) }
    }
}

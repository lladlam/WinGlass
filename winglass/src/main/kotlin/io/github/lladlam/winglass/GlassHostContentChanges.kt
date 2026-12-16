package io.github.lladlam.winglass

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Watches the app-owned content only while a consumer needs change notifications.
 * Recording the root again is not itself a content change. In particular, an
 * overlay repaint must not recursively invalidate the root and its overlay.
 */
internal class GlassHostContentChanges(private val scope: CoroutineScope) : AutoCloseable {
    private val listeners = linkedSetOf<() -> Unit>()
    private val count = mutableIntStateOf(0)
    private val requested = mutableLongStateOf(0)
    private var revision = 0L
    private var seen = 0L
    private var pending: Job? = null
    private var running = false

    private val watch = SnapshotStateObserver { dispatch -> scope.launch { dispatch() } }
    private val onChanged: (GlassHostContentChanges) -> Unit = {
        if (it.running) it.requested.longValue = ++it.revision
    }

    fun attach(listener: () -> Unit): () -> Unit {
        listeners += listener
        if (!running) {
            running = true
            watch.start()
        }
        count.intValue = listeners.size
        return {
            listeners -= listener
            count.intValue = listeners.size
            if (listeners.isEmpty()) stop()
        }
    }

    fun record(content: () -> Unit) {
        if (count.intValue > 0) {
            requested.longValue
            watch.observeReads(this, onChanged, content)
        } else content()
    }

    /** Called after the new host snapshot is installed and ready for sampling. */
    fun publish() {
        if (seen == revision || !running) return
        seen = revision
        if (pending?.isActive != true) pending = scope.launch {
            yield()
            if (running) listeners.toList().forEach { it() }
        }
    }

    private fun stop() {
        if (running) {
            running = false
            watch.stop()
            watch.clear()
        }
        pending?.cancel()
        pending = null
        seen = revision
    }

    override fun close() {
        stop()
        listeners.clear()
        count.intValue = 0
    }
}

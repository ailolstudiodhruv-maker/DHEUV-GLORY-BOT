package com.dhruv.glorybot

import android.os.Handler
import android.os.Looper

/** Shared console buffer: Python writes here, the activity shows it. */
object ConsoleBus {
    interface Listener {
        fun onReplay(history: String)
        fun onText(text: String)
        fun onState(running: Boolean)
    }

    private const val MAX_HISTORY = 200_000
    private const val CLEAR = "\u001b[2J"

    private val lock = Any()
    private val handler = Handler(Looper.getMainLooper())
    private val history = StringBuilder()
    private val pending = StringBuilder()
    private var listener: Listener? = null
    private var scheduled = false

    @Volatile
    var running = false
        private set

    private val flushRunnable = Runnable {
        val snap: Pair<String?, Listener?> = synchronized(lock) {
            scheduled = false
            val t = if (pending.isNotEmpty()) pending.toString() else null
            pending.setLength(0)
            Pair(t, listener)
        }
        val text = snap.first
        if (text != null) snap.second?.onText(text)
    }

    /** Called from the Python thread (and from Kotlin). */
    fun write(s: String) {
        synchronized(lock) {
            val idx = s.lastIndexOf(CLEAR)
            if (idx >= 0) {
                history.setLength(0)
                pending.setLength(0)
            }
            val part = if (idx >= 0) s.substring(idx) else s
            history.append(part)
            pending.append(part)
            if (history.length > MAX_HISTORY) {
                val cut = history.indexOf("\n", history.length - MAX_HISTORY / 2)
                if (cut >= 0) history.delete(0, cut + 1)
            }
            if (listener != null && !scheduled) {
                scheduled = true
                handler.postDelayed(flushRunnable, 100)
            }
        }
    }

    fun attach(l: Listener) {
        val h: String
        synchronized(lock) {
            listener = l
            pending.setLength(0)
            h = history.toString()
        }
        l.onReplay(h)
        l.onState(running)
    }

    fun detach() {
        synchronized(lock) { listener = null }
    }

    fun setRunning(r: Boolean) {
        running = r
        handler.post { synchronized(lock) { listener }?.onState(r) }
    }
}

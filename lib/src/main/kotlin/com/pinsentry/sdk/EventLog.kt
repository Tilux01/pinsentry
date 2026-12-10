package com.pinsentry.sdk

import java.util.ArrayDeque
import java.util.concurrent.CopyOnWriteArrayList

class EventLog(private val capacity: Int) {
    private val buffer = ArrayDeque<SecurityEvent>()
    private val listeners = CopyOnWriteArrayList<SecurityListener>()

    fun addListener(listener: SecurityListener?) {
        if (listener != null) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: SecurityListener?) {
        if (listener != null) {
            listeners.remove(listener)
        }
    }

    fun record(category: String?, outcome: String?, detail: String?) {
        val event = SecurityEvent(System.currentTimeMillis(), category, outcome, detail)
        synchronized(buffer) {
            buffer.addFirst(event)
            while (buffer.size > capacity) {
                buffer.removeLast()
            }
        }
        for (listener in listeners) {
            listener.onSecurityEvent(event)
        }
    }

    fun snapshot(): List<SecurityEvent> = synchronized(buffer) {
        buffer.toList()
    }

    fun clear() {
        synchronized(buffer) {
            buffer.clear()
        }
    }
}

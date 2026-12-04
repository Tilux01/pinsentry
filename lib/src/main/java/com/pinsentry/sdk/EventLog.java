package com.pinsentry.sdk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EventLog {
    private final Deque<SecurityEvent> buffer = new ArrayDeque<>();
    private final List<SecurityListener> listeners = new CopyOnWriteArrayList<>();
    private final int capacity;

    public EventLog(int capacity) {
        this.capacity = capacity;
    }

    public void addListener(SecurityListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(SecurityListener listener) {
        listeners.remove(listener);
    }

    public void record(String category, String outcome, String detail) {
        SecurityEvent event = new SecurityEvent(System.currentTimeMillis(), category, outcome, detail);
        synchronized (buffer) {
            buffer.addFirst(event);
            while (buffer.size() > capacity) {
                buffer.removeLast();
            }
        }
        for (SecurityListener listener : listeners) {
            listener.onSecurityEvent(event);
        }
    }

    public List<SecurityEvent> snapshot() {
        synchronized (buffer) {
            return Collections.unmodifiableList(new ArrayList<>(buffer));
        }
    }

    public void clear() {
        synchronized (buffer) {
            buffer.clear();
        }
    }
}

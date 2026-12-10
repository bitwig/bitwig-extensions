package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.List;

import com.bitwig.extension.callback.StringValueChangedCallback;

public class ValueSet {

    private int currentIndex = 0;
    private final List<StringValueChangedCallback> listeners = new ArrayList<>();
    private final List<Entry> values = new ArrayList<>();

    private record Entry(String display, double value) {

    }

    public void addValueObserver(final StringValueChangedCallback callback) {
        listeners.add(callback);
    }

    public ValueSet add(final String valStr, final double value) {
        values.add(new Entry(valStr, value));
        return this;
    }

    public void setSelectedIndex(final int index) {
        if (index >= 0 && index < values.size()) {
            currentIndex = index;
            listeners.forEach(listener -> listener.valueChanged(values.get(currentIndex).display));
        }
    }

    /**
     * Moves the selection by the given amount, stops at the first and last entry.
     */
    public void increment(final int inc) {
        final int next = Math.max(0, Math.min(values.size() - 1, currentIndex + inc));
        if (next != currentIndex) {
            setSelectedIndex(next);
        }
    }

    public int getSelectedIndex() {
        return currentIndex;
    }

    public int size() {
        return values.size();
    }

    public String getDisplayValue() {
        return values.get(currentIndex).display;
    }

    public double getValue() {
        return values.get(currentIndex).value;
    }
}

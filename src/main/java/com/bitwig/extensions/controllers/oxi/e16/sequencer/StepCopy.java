package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Snapshot of the notes of a step with all their properties. It does not depend on the page, clip or track it was
 * taken from, so it can be pasted anywhere.
 */
public final class StepCopy {
    
    /** Properties of the notes by key, lowest first. */
    private final SortedMap<Integer, NoteProperties> notes;
    
    StepCopy(final SortedMap<Integer, NoteProperties> notes) {
        this.notes = Collections.unmodifiableSortedMap(new TreeMap<>(notes));
    }
    
    /**
     * @return the keys of the notes from low to high
     */
    public List<Integer> getKeys() {
        return new ArrayList<>(notes.keySet());
    }
    
    /**
     * @param laneKey the key of the lane, -1 if there is no lane
     * @return the notes to place, in a lane only the lowest note moved to the lane key
     */
    SortedMap<Integer, NoteProperties> notesFor(final int laneKey) {
        if (laneKey == -1 || notes.isEmpty()) {
            return notes;
        }
        final SortedMap<Integer, NoteProperties> lane = new TreeMap<>();
        lane.put(laneKey, notes.get(notes.firstKey()));
        return lane;
    }
}

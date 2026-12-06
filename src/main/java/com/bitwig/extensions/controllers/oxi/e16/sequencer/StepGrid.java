package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntConsumer;

import com.bitwig.extension.controller.api.NoteStep;

/**
 * The notes of the clip as seen through the step window, and their assignment to the slots of the current page.
 * <p>
 * The clip reports notes per window step x. The window is the page, and a note offset lies within half a step of
 * its grid position, so window step x is slot x. In lane mode the slots only hold the notes of a single key.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
class StepGrid {
    
    private final int viewSteps;
    /**
     * The notes (key = y) as reported by the clip, per window step x.
     */
    private final List<Map<Integer, NoteStep>> gridNotes = new ArrayList<>();
    /**
     * The keys that are sustained by a note started earlier, per window step x.
     */
    private final List<Set<Integer>> gridSustains = new ArrayList<>();
    /**
     * Per slot of the current page: the notes (key = y, lowest first) that belong to it.
     */
    private final List<Map<Integer, NoteStep>> stepSlots = new ArrayList<>();
    /**
     * Per slot of the current page: true if a note is sustained through the grid position of the slot.
     */
    private final boolean[] sustainSlots;
    /**
     * Per slot of the current page: true if it holds notes outside the lane, always false without lane.
     */
    private final boolean[] otherNoteSlots;
    
    private int page = 0;
    /**
     * Clip step of window step x = 0, the first step of the page.
     */
    private int windowStart = 0;
    /**
     * Length of the clip loop in steps.
     */
    private int loopSteps = 0;
    /**
     * Slot of the playing step, -1 if the playing step is not on the page.
     */
    private int playingIndex = -1;
    /**
     * The only key shown and edited in lane mode, -1 shows all keys.
     */
    private int laneKey = -1;
    /**
     * True if the notes are not shown, e.g. because the cursor clip is not the clip of the focused slot.
     */
    private boolean hidden = true;
    /**
     * Slot whose notes are limited to {@link #noteFilterKey}, -1 if none, see {@link #setNoteFilter(int, int)}.
     */
    private int noteFilterIndex = -1;
    private int noteFilterKey = -1;
    private IntConsumer stepChangeListener;
    
    StepGrid(final int viewSteps) {
        this.viewSteps = viewSteps;
        for (int i = 0; i < viewSteps; i++) {
            stepSlots.add(new TreeMap<>());
        }
        for (int i = 0; i < viewSteps; i++) {
            gridNotes.add(new TreeMap<>());
            gridSustains.add(new HashSet<>());
        }
        sustainSlots = new boolean[viewSteps];
        otherNoteSlots = new boolean[viewSteps];
    }
    
    /**
     * @return a key identifying window step x and key y, to remember things about a note until the clip reports it
     */
    static int gridKey(final int x, final int y) {
        return x * 128 + y;
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Updates
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * Records a note step reported by the clip. The slots are not rebuilt, call {@link #rebuild()} afterwards.
     *
     * @return true if the step is inside the window
     */
    boolean update(final NoteStep noteStep) {
        final int x = noteStep.x();
        if (x < 0 || x >= viewSteps) {
            return false;
        }
        final Map<Integer, NoteStep> notes = gridNotes.get(x);
        final Set<Integer> sustains = gridSustains.get(x);
        switch (noteStep.state()) {
            case NoteOn -> {
                notes.put(noteStep.y(), noteStep);
                sustains.remove(noteStep.y());
            }
            case NoteSustain -> {
                // A cell holds a single state, so the clip alternates between NoteOn and NoteSustain while a note off
                // the grid position shares its cell with the tail of an earlier note. The note stays. A note the
                // sequencer removed or moved away is forgotten before, see forget(), so the sustain that is left of
                // the cell is not taken for this alternation.
                final NoteStep existing = notes.get(noteStep.y());
                if (existing != null && existing != noteStep && existing.offset() != 0) {
                    return true;
                }
                notes.remove(noteStep.y());
                sustains.add(noteStep.y());
            }
            case Empty -> {
                notes.remove(noteStep.y());
                sustains.remove(noteStep.y());
            }
        }
        return true;
    }
    
    /**
     * Forgets the note of a cell that is about to be removed from the clip or moved to another cell. The cell may
     * report a sustain afterwards, the tail of an earlier note, which {@link #update(NoteStep)} would otherwise
     * ignore as long as it holds a note off the grid position. The slots keep the note until the clip reports the change.
     */
    void forget(final int x, final int y) {
        if (x >= 0 && x < viewSteps) {
            gridNotes.get(x).remove(y);
        }
    }

    /**
     * Reassigns the notes of the window to the slots of the page and notifies the step change listener for every
     * slot.
     */
    void rebuild() {
        stepSlots.forEach(Map::clear);
        Arrays.fill(otherNoteSlots, false);
        if (!hidden) {
            for (int slot = 0; slot < viewSteps; slot++) {
                for (final NoteStep note : gridNotes.get(slot).values()) {
                    if (isInLane(note.y())) {
                        stepSlots.get(slot).put(note.y(), note);
                    } else {
                        otherNoteSlots[slot] = true;
                    }
                }
            }
        }
        for (int i = 0; i < viewSteps; i++) {
            final Set<Integer> sustains = gridSustains.get(i);
            sustainSlots[i] = !hidden && (laneKey == -1 ? !sustains.isEmpty() : sustains.contains(laneKey));
        }
        if (stepChangeListener != null) {
            for (int i = 0; i < viewSteps; i++) {
                stepChangeListener.accept(i);
            }
        }
    }
    
    /**
     * Moves the window to the given page and rebuilds the slots.
     */
    void setPage(final int page) {
        this.page = page;
        windowStart = page * viewSteps;
        rebuild();
    }
    
    void setLoopSteps(final int loopSteps) {
        this.loopSteps = loopSteps;
    }
    
    void setPlayingIndex(final int index) {
        playingIndex = index;
    }
    
    /**
     * Hides or shows all notes, rebuilds the slots.
     */
    void setHidden(final boolean hidden) {
        this.hidden = hidden;
        rebuild();
    }
    
    /**
     * Limits the slots to the notes of a single key, -1 to show all keys. Notes on other keys keep blocking the grid
     * positions they occupy.
     */
    void setLaneKey(final int key) {
        if (key != laneKey) {
            laneKey = key;
            rebuild();
        }
    }
    
    int getLaneKey() {
        return laneKey;
    }

    /**
     * Limits the notes of one slot to the note on a single key, so the edits of a step only affect that note of a
     * chord. Only meant for the duration of an edit, the slots are not rebuilt.
     *
     * @param index the slot, -1 to remove the filter
     */
    void setNoteFilter(final int index, final int key) {
        noteFilterIndex = index;
        noteFilterKey = key;
    }
    
    void setStepChangeListener(final IntConsumer stepChangeListener) {
        this.stepChangeListener = stepChangeListener;
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Window geometry
    // ------------------------------------------------------------------------------------------------------------
    
    int getViewSteps() {
        return viewSteps;
    }
    
    int getWindowStart() {
        return windowStart;
    }
    
    /**
     * @return number of slots of the page inside the clip loop, can be more than the page or negative
     */
    int getPageLastStep() {
        return loopSteps - page * viewSteps;
    }
    
    private boolean isInLane(final int key) {
        return laneKey == -1 || key == laneKey;
    }
    
    // ------------------------------------------------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------------------------------------------------
    
    /**
     * @return true if the slot is on the page and inside the clip loop
     */
    boolean isEditable(final int index) {
        return index >= 0 && index < viewSteps && index < getPageLastStep();
    }
    
    /**
     * @return the notes of the slot (key = y, lowest first), empty if the slot is not on the page
     */
    Map<Integer, NoteStep> notes(final int index) {
        if (index < 0 || index >= viewSteps) {
            return Collections.emptyMap();
        }
        if (index == noteFilterIndex) {
            final NoteStep note = stepSlots.get(index).get(noteFilterKey);
            return note == null ? Collections.emptyMap() : Collections.singletonMap(noteFilterKey, note);
        }
        return Collections.unmodifiableMap(stepSlots.get(index));
    }
    
    /**
     * @return the notes of the slot (key = y, lowest first), empty if the slot is outside the page or the loop
     */
    Map<Integer, NoteStep> editableNotes(final int index) {
        return isEditable(index) ? notes(index) : Collections.emptyMap();
    }
    
    /**
     * @return the lowest note of the slot, null if there is none or the slot is not on the page
     */
    NoteStep lowestNote(final int index) {
        final Map<Integer, NoteStep> notes = notes(index);
        return notes.isEmpty() ? null : notes.values().iterator().next();
    }
    
    /**
     * @return the lowest note of a slot inside the clip loop, null if there is none
     */
    NoteStep lowestEditableNote(final int index) {
        return isEditable(index) ? lowestNote(index) : null;
    }
    
    /**
     * @return true if the slot holds notes of other keys than the lane key, always false without lane
     */
    boolean hasOtherNotes(final int index) {
        return index >= 0 && index < viewSteps && otherNoteSlots[index];
    }
    
    /**
     * @return the key of the lowest note in the slot, -1 if the slot has no notes
     */
    int getLowestKey(final int index) {
        final NoteStep note = lowestNote(index);
        return note == null ? -1 : note.y();
    }
    
    /**
     * @return all notes in the slots of the page inside the clip loop
     */
    List<NoteStep> allEditableNotes() {
        final List<NoteStep> result = new ArrayList<>();
        for (int i = 0; i < viewSteps && i < getPageLastStep(); i++) {
            result.addAll(stepSlots.get(i).values());
        }
        return result;
    }
    
    /**
     * @return the note on key y at window step x, null if there is none
     */
    NoteStep noteAt(final int x, final int y) {
        return gridNotes.get(x).get(y);
    }

    
    /**
     * @return bit mask of the pitch classes (bit 0 = C) of the notes in the slot
     */
    int getPitchClassMask(final int index) {
        int mask = 0;
        for (final int key : notes(index).keySet()) {
            mask |= 1 << (key % 12);
        }
        return mask;
    }
    
    StepState getStepState(final int index) {
        if (index >= getPageLastStep()) {
            return StepState.OUT_PATTERN;
        }
        if (stepSlots.get(index).isEmpty()) {
            if (playingIndex == index) {
                return StepState.RUN;
            }
            return sustainSlots[index] ? StepState.DURATION : StepState.EMPTY;
        }
        return playingIndex == index ? StepState.RUN_NOTE : StepState.NOTE;
    }
}

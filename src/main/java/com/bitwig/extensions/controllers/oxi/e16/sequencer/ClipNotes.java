package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.bitwig.extension.controller.api.NoteStep;

/**
 * The notes of the whole clip, as reported by a clip window that starts at the first step and is
 * {@link #WINDOW_STEPS} steps wide. The step window of the page, see {@link StepGrid}, only knows the notes of the
 * page. Notes after the window are not known.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
class ClipNotes {

    /**
     * Width of the clip window in steps, 32 bars of 4/4 at a grid of 1/16.
     */
    static final int WINDOW_STEPS = 512;

    /**
     * The notes as reported by the clip, key see {@link StepGrid#gridKey(int, int)}, in the order of the steps.
     */
    private final Map<Integer, NoteStep> notes = new TreeMap<>();

    /**
     * Records a note step reported by the clip.
     */
    void update(final NoteStep noteStep) {
        final int cell = StepGrid.gridKey(noteStep.x(), noteStep.y());
        switch (noteStep.state()) {
            case NoteOn -> notes.put(cell, noteStep);
            case NoteSustain -> {
                // Like in the step grid: the cell of a note off the grid position alternates with the tail of an
                // earlier note
                final NoteStep existing = notes.get(cell);
                if (existing == null || existing == noteStep || existing.offset() == 0) {
                    notes.remove(cell);
                }
            }
            case Empty -> notes.remove(cell);
        }
    }

    /**
     * Forgets the note of a cell that was moved to another cell, the clip may report the note at its new cell first.
     */
    void forget(final int cell) {
        notes.remove(cell);
    }

    /**
     * @return the notes behind the clip loop, e.g. of a clip that was longer before
     */
    List<NoteStep> behindLoop(final int loopSteps) {
        return notes.values().stream().filter(note -> note.x() >= loopSteps).toList();
    }

    /**
     * @param loopSteps length of the clip loop in steps
     * @param laneKey   the only key to return, -1 for all keys
     * @return the notes of the steps inside the clip loop, in the order of the steps and from low to high
     */
    List<NoteStep> editable(final int loopSteps, final int laneKey) {
        final List<NoteStep> result = new ArrayList<>();
        for (final NoteStep note : notes.values()) {
            if (note.x() < loopSteps && (laneKey == -1 || note.y() == laneKey)) {
                result.add(note);
            }
        }
        return result;
    }
}

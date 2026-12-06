package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Finds the chords of a clip for the chord slots. Keeps the notes a clip window reports, see
 * {@link #update(int, int, State, double)}, and on {@link #capture(double, double, double)} groups the notes that
 * start together into chords:
 * <ul>
 *     <li>Notes starting within {@link #TOLERANCE} beats of the first note of a group belong to it, so a slightly
 *     humanized chord still counts. Strummed notes further apart are separate.</li>
 *     <li>Groups of a single key are skipped, a bass line or a melody fills no slot.</li>
 *     <li>A chord keeps its lowest {@link ChordSlots#MAX_INTERVALS} keys.</li>
 *     <li>Each chord counts once, in the order it first appears, so repeats fill no further slot.</li>
 *     <li>At most {@link ChordSlots#SLOT_COUNT} chords, later ones are ignored.</li>
 * </ul>
 * The intervals are from C3 (60), so a captured chord plays its own keys with root key C in octave 3.
 * <p>
 * Pure bookkeeping: nothing here talks to the clip.
 */
public final class ChordCapture {

    /** The state of a cell as the clip reports it, like the note step states of the API. */
    public enum State {
        EMPTY, NOTE_ON, NOTE_SUSTAIN
    }

    /** Key the intervals of the captured chords are measured from, C3. */
    public static final int BASE_KEY = 60;
    /** Notes starting at most this many beats after the first note of a chord belong to it. */
    public static final double TOLERANCE = 0.1;
    /** Notes may end up in floating point noise just before the loop start. */
    private static final double EPSILON = 1e-6;

    /** Start of a note as reported: the step and the offset in it as a fraction of the step size. */
    private record Note(int x, int key, double offset) {
    }

    /** The notes as reported, key x * 128 + key, so in the order of the steps. */
    private final Map<Integer, Note> notes = new TreeMap<>();

    /**
     * Records a cell reported by the clip window.
     *
     * @param offset the offset of a starting note in the step, as a fraction of the step size
     */
    public void update(final int x, final int key, final State state, final double offset) {
        final int cell = x * 128 + key;
        switch (state) {
            case NOTE_ON -> notes.put(cell, new Note(x, key, offset));
            case NOTE_SUSTAIN -> {
                // As in the step grid: the cell of a note off the grid position alternates with the tail of an
                // earlier note, the tail must not remove the note
                final Note existing = notes.get(cell);
                if (existing == null || existing.offset() == 0) {
                    notes.remove(cell);
                }
            }
            case EMPTY -> notes.remove(cell);
        }
    }

    public void clear() {
        notes.clear();
    }

    /**
     * @param loopStart  start of the loop in beats, only notes starting in the loop count
     * @param loopLength length of the loop in beats
     * @param stepSize   step size of the clip window in beats
     * @return the chords as intervals from {@link #BASE_KEY}, from low to high, at most
     * {@link ChordSlots#SLOT_COUNT}
     */
    public List<int[]> capture(final double loopStart, final double loopLength, final double stepSize) {
        final List<double[]> starts = new ArrayList<>();
        for (final Note note : notes.values()) {
            final double start = (note.x() + note.offset()) * stepSize;
            if (start >= loopStart - EPSILON && start < loopStart + loopLength - EPSILON) {
                starts.add(new double[] {start, note.key()});
            }
        }
        starts.sort((a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        return chordsOf(starts);
    }

    /**
     * @param starts start in beats and key of each note, in the order of the starts
     */
    private static List<int[]> chordsOf(final List<double[]> starts) {
        final List<int[]> chords = new ArrayList<>();
        int i = 0;
        while (i < starts.size() && chords.size() < ChordSlots.SLOT_COUNT) {
            final double groupStart = starts.get(i)[0];
            final TreeSet<Integer> keys = new TreeSet<>();
            while (i < starts.size() && starts.get(i)[0] - groupStart <= TOLERANCE + EPSILON) {
                keys.add((int) starts.get(i)[1]);
                i++;
            }
            if (keys.size() < 2) {
                continue;
            }
            final int[] chord = keys.stream().limit(ChordSlots.MAX_INTERVALS).mapToInt(key -> key - BASE_KEY)
                    .toArray();
            if (chords.stream().noneMatch(known -> Arrays.equals(known, chord))) {
                chords.add(chord);
            }
        }
        return chords;
    }
}

package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * The intervals of a chord above its root, to place the same chord on another root.
 * <p>
 * Each note is stored as scale degrees above the root plus a chromatic offset for a note outside the scale, so a
 * chord placed on another root stays in the scale: A C E becomes C E G on C in C major. The semitone offsets are kept
 * as well, a chord stored or placed on a root outside the scale uses them. So does a chord stored or placed with
 * the scale filter off: every key is in the scale then and a degree is a semitone, which would not be the degrees of
 * the scale once the filter is on again.
 */
public final class ChordShape {

    /**
     * A note above the root.
     *
     * @param degrees   scale degrees from the root to the scale key at or below the note, -1 if the root was outside
     *                  the scale or the scale filter was off
     * @param chromatic semitones from that scale key to the note
     * @param semitones semitones from the root to the note
     */
    private record Interval(int degrees, int chromatic, int semitones) {
    }

    private final List<Interval> intervals;

    private ChordShape(final List<Interval> intervals) {
        this.intervals = List.copyOf(intervals);
    }

    /**
     * @param keys the keys of the chord from low to high, the first is the root
     */
    public static ChordShape of(final List<Integer> keys, final SequencerScale scale) {
        final List<Interval> intervals = new ArrayList<>();
        if (keys.isEmpty()) {
            return new ChordShape(intervals);
        }
        final int root = keys.get(0);
        final boolean rootInScale = scale.getFilterOn().get() && scale.isInScale(root);
        for (int i = 1; i < keys.size(); i++) {
            final int key = keys.get(i);
            if (!rootInScale) {
                intervals.add(new Interval(-1, 0, key - root));
                continue;
            }
            int degrees = 0;
            int scaleKey = root;
            for (int next = scale.transpose(root, 1); next <= key; next = scale.transpose(next, 1)) {
                degrees++;
                scaleKey = next;
            }
            intervals.add(new Interval(degrees, key - scaleKey, key - root));
        }
        return new ChordShape(intervals);
    }

    /**
     * @return the keys of the chord on the given root from low to high, without notes beyond 127
     */
    public List<Integer> keysOn(final int root, final SequencerScale scale) {
        final TreeSet<Integer> keys = new TreeSet<>();
        keys.add(root);
        final boolean inScale = scale.getFilterOn().get() && scale.isInScale(root);
        for (final Interval interval : intervals) {
            final int key = inScale && interval.degrees() >= 0
                ? scale.transpose(root, interval.degrees()) + interval.chromatic()
                : root + interval.semitones();
            if (key <= 127) {
                keys.add(key);
            }
        }
        return new ArrayList<>(keys);
    }

    /**
     * @return the number of notes of the chord, the root included
     */
    public int size() {
        return intervals.size() + 1;
    }
}

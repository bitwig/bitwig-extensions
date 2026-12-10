package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The chords of the 16 encoders of the chords layout, slot 1 on the bottom left encoder and on like the keys of the
 * notes layout: to the right and row by row upwards. A chord is a list of 1-8 intervals in semitones from the root
 * key, e.g. 0, 4, 7 for a major triad, -12, -7, 24 or 2, 5, 9 for the minor triad on the second.
 * <p>
 * As text the intervals of a chord are separated by commas and the chords by semicolons, e.g. "0,4,7;0,3,7". Reading
 * the text is lenient: spaces, invalid numbers and duplicates are ignored, intervals beyond the 8th are left out. A
 * slot without a valid interval only plays the root key, slots missing at the end keep their default.
 */
public final class ChordSlots {

    public static final int SLOT_COUNT = 16;
    public static final int MAX_INTERVALS = 8;
    /** Intervals beyond can never reach a key from 0 to 127. */
    private static final int MAX_INTERVAL = 127;
    private static final String INTERVAL_SEPARATOR = ",";
    private static final String CHORD_SEPARATOR = ";";

    /**
     * The chords of a new project, the notes rise from the bottom left to the top right.
     */
    private static final int[][] DEFAULT_CHORDS = { //
        {0, 7, 12}, // C5
        {0, 4, 7}, // C
        {0, 3, 7}, // Cm
        {0, 5, 9}, // F/C
        {0, 3, 8}, // Ab/C
        {0, 4, 7, 11}, // Cmaj7
        {0, 3, 7, 10}, // Cm7
        {0, 4, 7, 10}, // C7
        {0, 5, 7, 10}, // C7sus4
        {0, 4, 7, 14}, // Cadd9
        {0, 7, 10, 15}, // Cm7
        {0, 7, 11, 16}, // Cmaj7
        {0, 7, 10, 14, 16}, // C9
        {0, 7, 11, 14, 16}, // Cmaj9
        {-12, 0, 7, 10, 14, 15}, // Cm9
        {-12, 0, 7, 12, 16, 19, 24}}; // C

    public static final String DEFAULT_TEXT = toText(DEFAULT_CHORDS);

    private final int[][] chords = new int[SLOT_COUNT][];

    public ChordSlots() {
        setText(DEFAULT_TEXT);
    }

    /**
     * @param slot 0-15
     * @return the 1-8 intervals of the chord from low to high
     */
    public int[] intervalsOf(final int slot) {
        return chords[slot].clone();
    }

    /**
     * Sets the chord of a slot.
     *
     * @param intervals 1-8 intervals, in any order, duplicates are merged and those beyond the 8th left out, no
     *                  interval gives the root key alone
     */
    public void setIntervals(final int slot, final int[] intervals) {
        chords[slot] = toChord(Arrays.stream(intervals).boxed().toList());
    }

    /**
     * Sets the chords from their text, see the class description for the format.
     */
    public void setText(final String text) {
        final String[] parts = text == null ? new String[0] : text.split(CHORD_SEPARATOR, -1);
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            chords[slot] = slot < parts.length ? parseChord(parts[slot]) : DEFAULT_CHORDS[slot].clone();
        }
    }

    /**
     * @return the chords as text, see the class description for the format
     */
    public String toText() {
        return toText(chords);
    }

    private static String toText(final int[][] chords) {
        return Arrays.stream(chords)
            .map(chord -> Arrays.stream(chord).mapToObj(Integer::toString)
                .collect(Collectors.joining(INTERVAL_SEPARATOR)))
            .collect(Collectors.joining(CHORD_SEPARATOR));
    }

    private static int[] parseChord(final String text) {
        final List<Integer> intervals = new ArrayList<>();
        for (final String part : text.split(INTERVAL_SEPARATOR)) {
            try {
                intervals.add(Integer.parseInt(part.strip()));
            } catch (final NumberFormatException exception) {
                // Ignored, the chord is made of the valid intervals
            }
        }
        return toChord(intervals);
    }

    private static int[] toChord(final List<Integer> intervals) {
        final TreeSet<Integer> chord = new TreeSet<>();
        for (final int interval : intervals) {
            if (chord.size() == MAX_INTERVALS) {
                break;
            }
            if (Math.abs(interval) <= MAX_INTERVAL) {
                chord.add(interval);
            }
        }
        if (chord.isEmpty()) {
            chord.add(0);
        }
        return chord.stream().mapToInt(Integer::intValue).toArray();
    }
}

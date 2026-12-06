package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.ArrayList;
import java.util.List;

import com.bitwig.extension.controller.api.NoteOccurrence;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordName;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;

/**
 * Formats the values shown in the overlays of the sequencer.
 */
public final class OverlayText {
    
    /**
     * Number of characters that fit in a row of the overlay.
     */
    private static final int ROW_LENGTH = 17;
    
    private OverlayText() {
    }
    
    /**
     * @param keys the keys of a chord from low to high
     * @return the notes of the chord from low to high in one row, e.g. "C3 E3 G3". A chord too long for one row
     * continues in the next rows
     */
    public static String[] chord(final List<Integer> keys) {
        return chord(keys, false);
    }

    /**
     * @param flats true to name the black keys with flats
     * @see #chord(List)
     */
    public static String[] chord(final List<Integer> keys, final boolean flats) {
        final List<String> rows = new ArrayList<>();
        final StringBuilder row = new StringBuilder();
        for (final int key : keys) {
            final String name = SequencerScale.keyName(key, flats);
            if (!row.isEmpty() && row.length() + 1 + name.length() > ROW_LENGTH) {
                rows.add(row.toString());
                row.setLength(0);
            }
            row.append(row.isEmpty() ? "" : " ").append(name);
        }
        if (!row.isEmpty()) {
            rows.add(row.toString());
        }
        return rows.toArray(String[]::new);
    }
    
    /**
     * @param keys the keys of a chord from low to high
     * @return the name of a recognized chord in the first row, e.g. "Am7", followed by its notes as in
     * {@link #chord(List)}
     */
    public static String[] namedChord(final List<Integer> keys) {
        return namedChord(keys, false);
    }

    /**
     * @param flats true to name the black keys with flats
     * @see #namedChord(List)
     */
    public static String[] namedChord(final List<Integer> keys, final boolean flats) {
        final String[] notes = chord(keys, flats);
        final ChordName name = ChordName.of(keys);
        if (name == null) {
            return notes;
        }
        final String[] rows = new String[notes.length + 1];
        rows[0] = name.full(flats);
        System.arraycopy(notes, 0, rows, 1, notes.length);
        return rows;
    }
    
    /**
     * @param keys the keys of a chord from low to high
     * @return the first notes of the chord and the number of the others, e.g. "C3 E3+2"
     */
    public static String chordShort(final List<Integer> keys) {
        final List<String> names = new ArrayList<>();
        for (int i = 0; i < Math.min(2, keys.size()); i++) {
            names.add(SequencerScale.keyName(keys.get(i)));
        }
        final String rest = keys.size() > 2 ? "+" + (keys.size() - 2) : "";
        return String.join(" ", names) + rest;
    }
    
    /**
     * @return a number of steps without decimals if it is whole, e.g. "2" or "2.25"
     */
    public static String steps(final double steps) {
        return steps == Math.rint(steps) ? Integer.toString((int) steps) : Double.toString(steps);
    }
    
    /**
     * @return a duration as number of steps of the grid resolution, e.g. "2.25 x 1/16"
     */
    public static String duration(final double steps, final String grid) {
        return "%s x %s".formatted(steps(steps), grid);
    }
    
    /**
     * @return the range of durations in steps of the grid resolution, a single value if both are the same
     */
    public static String durationRange(final double shortest, final double longest, final String grid) {
        final String value =
            shortest == longest ? steps(shortest) : "%s - %s".formatted(steps(shortest), steps(longest));
        return "%s x %s".formatted(value, grid);
    }
    
    /**
     * @return a fraction as rounded percent, e.g. "35%"
     */
    public static String percent(final double fraction) {
        return "%d%%".formatted(Math.round(fraction * 100));
    }
    
    /**
     * @return a range of fractions as rounded percent, a single value if both round to the same
     */
    public static String percentRange(final double low, final double high) {
        final long lowPercent = Math.round(low * 100);
        final long highPercent = Math.round(high * 100);
        return lowPercent == highPercent
            ? "%d%%".formatted(lowPercent)
            : "%d%% - %d%%".formatted(lowPercent, highPercent);
    }
    
    /**
     * @return a bipolar fraction as signed rounded percent, e.g. "+25%", "-5%" or "0%"
     */
    public static String signedPercent(final double fraction) {
        final long percent = Math.round(fraction * 100);
        return "%s%d%%".formatted(percent > 0 ? "+" : "", percent);
    }
    
    /**
     * @return the loop passes of a recurrence, 'X' for passes that play, '-' for the others, e.g. "X-X-"
     */
    public static String recurrenceSlots(final int length, final int mask) {
        final StringBuilder slots = new StringBuilder();
        for (int i = 0; i < length; i++) {
            slots.append((mask & (1 << i)) != 0 ? 'X' : '-');
        }
        return slots.toString();
    }
    
    /**
     * @return the occurrence condition in at most 5 characters, for the chord grid
     */
    public static String occurrenceShort(final NoteOccurrence occurrence) {
        return switch (occurrence) {
            case ALWAYS -> "Alw";
            case FIRST -> "1st";
            case NOT_FIRST -> "!1st";
            case PREV -> "PrPl";
            case NOT_PREV -> "PrSk";
            case PREV_CHANNEL -> "PCPl";
            case NOT_PREV_CHANNEL -> "PCSk";
            case PREV_KEY -> "PKPl";
            case NOT_PREV_KEY -> "PKSk";
            case FILL -> "Fill";
            case NOT_FILL -> "!Fill";
        };
    }
    
    public static String occurrence(final NoteOccurrence occurrence) {
        return switch (occurrence) {
            case ALWAYS -> "Always";
            case FIRST -> "First pass";
            case NOT_FIRST -> "Not first pass";
            case PREV -> "Prev played";
            case NOT_PREV -> "Prev skipped";
            case PREV_CHANNEL -> "Prev chan played";
            case NOT_PREV_CHANNEL -> "Prev chan skipped";
            case PREV_KEY -> "Prev key played";
            case NOT_PREV_KEY -> "Prev key skipped";
            case FILL -> "Fill";
            case NOT_FILL -> "Not fill";
        };
    }
}

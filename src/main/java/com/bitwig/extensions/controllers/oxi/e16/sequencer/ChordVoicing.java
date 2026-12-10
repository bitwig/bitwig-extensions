package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.List;
import java.util.function.IntBinaryOperator;

/**
 * The key arithmetic of the chord grid: the notes of a chord are sorted from low to high, the first is the root.
 * <p>
 * Pure functions on lists of keys, nothing here talks to the clip. A result has one entry per note of the chord: the
 * new key, or {@link #REMOVED} for a note that leaves the chord.
 */
public final class ChordVoicing {

    /**
     * Maximum number of notes of a chord in the chord grid.
     */
    public static final int MAX_NOTES = 8;
    /**
     * New key of a note that leaves the chord.
     */
    public static final int REMOVED = -1;

    private ChordVoicing() {
    }

    /**
     * Moves a note other than the root by one unit per increment. A note that reaches its neighbour pushes it one unit
     * beyond itself, so the notes never pass each other. The root is never pushed: a move down that would reach it is
     * blocked. A note pushed above 127 leaves the chord, the turned note itself never leaves it.
     *
     * @param keys the keys of the chord from low to high
     * @param slot the index of the note to move, 1 or more
     * @param inc  number of units to move, negative moves down
     * @param unit moves a key by one unit in a direction (1 or -1), e.g. one scale degree or one semitone
     * @return the new keys, {@link #REMOVED} for notes pushed out, null if the move is blocked from the first unit
     */
    public static int[] moveNote(final List<Integer> keys, final int slot, final int inc, final IntBinaryOperator unit) {
        if (slot < 1 || slot >= keys.size() || inc == 0) {
            return null;
        }
        final int direction = Integer.signum(inc);
        int[] result = toArray(keys);
        boolean moved = false;
        for (int i = 0; i < Math.abs(inc) && result[slot] != REMOVED; i++) {
            final int[] next = moveNoteOnce(result, slot, direction, unit);
            if (next == null) {
                break;
            }
            result = next;
            moved = true;
        }
        return moved ? result : null;
    }

    private static int[] moveNoteOnce(final int[] keys, final int slot, final int direction,
        final IntBinaryOperator unit) {
        final int[] result = keys.clone();
        int previous = unit.applyAsInt(keys[slot], direction);
        if (previous < 0 || previous > 127) {
            return null;
        }
        result[slot] = previous;
        for (int i = slot + direction; i >= 0 && i < keys.length && keys[i] != REMOVED; i += direction) {
            final boolean reached = direction > 0 ? keys[i] <= previous : keys[i] >= previous;
            if (!reached) {
                break;
            }
            if (i == 0) {
                return null;
            }
            previous = unit.applyAsInt(previous, direction);
            if (previous > 127) {
                for (int j = i; j < keys.length; j++) {
                    result[j] = REMOVED;
                }
                break;
            }
            result[i] = previous;
        }
        return result;
    }

    /**
     * Moves the root alone by one unit per increment. Moving up stops one unit before the second note, so the root
     * never reaches or passes it, moving down is only limited by the MIDI range. The other notes stay.
     *
     * @param keys the keys of the chord from low to high
     * @param inc  number of units to move, negative moves down
     * @param unit moves a key by one unit in a direction (1 or -1)
     * @return the new keys, null if the root cannot move a single unit
     */
    public static int[] moveRoot(final List<Integer> keys, final int inc, final IntBinaryOperator unit) {
        if (keys.isEmpty() || inc == 0) {
            return null;
        }
        final int direction = Integer.signum(inc);
        final int limit = keys.size() > 1 ? keys.get(1) : Integer.MAX_VALUE;
        int key = keys.get(0);
        for (int i = 0; i < Math.abs(inc); i++) {
            final int next = unit.applyAsInt(key, direction);
            if (next < 0 || next > 127 || next >= limit) {
                break;
            }
            key = next;
        }
        if (key == keys.get(0)) {
            return null;
        }
        final int[] result = toArray(keys);
        result[0] = key;
        return result;
    }

    /**
     * Moves all notes of the chord by the given number of units. Notes that end up on the same key are merged into
     * the lower one.
     *
     * @param keys the keys of the chord from low to high
     * @param unit moves a key by one unit in a direction (1 or -1)
     * @return the new keys, {@link #REMOVED} for merged notes, null if a note would leave the 0-127 range
     */
    public static int[] transpose(final List<Integer> keys, final int inc, final IntBinaryOperator unit) {
        if (keys.isEmpty() || inc == 0) {
            return null;
        }
        final int direction = Integer.signum(inc);
        final int[] result = new int[keys.size()];
        int last = REMOVED;
        for (int i = 0; i < keys.size(); i++) {
            int key = keys.get(i);
            for (int j = 0; j < Math.abs(inc); j++) {
                key = unit.applyAsInt(key, direction);
            }
            if (key < 0 || key > 127) {
                return null;
            }
            result[i] = key == last ? REMOVED : key;
            last = key;
        }
        return result;
    }

    /**
     * A chord quality of the dial: the intervals above the root in semitones, root included.
     */
    private record DialChord(String name, int... intervals) {
        int mask() {
            int mask = 0;
            for (final int interval : intervals) {
                mask |= 1 << interval;
            }
            return mask;
        }
    }

    /**
     * The short list of qualities turning the held step of a chord selects from, in this order.
     */
    private static final List<DialChord> DIAL = List.of( //
        new DialChord("", 0, 4, 7), //
        new DialChord("m", 0, 3, 7), //
        new DialChord("dim", 0, 3, 6), //
        new DialChord("aug", 0, 4, 8), //
        new DialChord("sus2", 0, 2, 7), //
        new DialChord("sus4", 0, 5, 7), //
        new DialChord("5", 0, 7), //
        new DialChord("6", 0, 4, 7, 9), //
        new DialChord("m6", 0, 3, 7, 9), //
        new DialChord("7", 0, 4, 7, 10), //
        new DialChord("maj7", 0, 4, 7, 11), //
        new DialChord("m7", 0, 3, 7, 10), //
        new DialChord("m7b5", 0, 3, 6, 10), //
        new DialChord("dim7", 0, 3, 6, 9), //
        new DialChord("add9", 0, 2, 4, 7), //
        new DialChord("9", 0, 2, 4, 7, 10));

    /**
     * @param keys the keys of the chord from low to high, the lowest is the root
     * @return the index in the dial of the quality the keys have above their lowest note, -1 if none matches
     */
    public static int dialIndex(final List<Integer> keys) {
        if (keys.isEmpty()) {
            return -1;
        }
        final int root = keys.get(0);
        int mask = 0;
        for (final int key : keys) {
            mask |= 1 << Math.floorMod(key - root, 12);
        }
        for (int i = 0; i < DIAL.size(); i++) {
            if (DIAL.get(i).mask() == mask) {
                return i;
            }
        }
        return -1;
    }

    /**
     * @param current the current index in the dial, -1 if the chord has no quality of the dial
     * @param inc     number of qualities to move, negative moves back
     * @return the new index, limited to the ends of the dial. Without current quality turning up gives the first one
     * and turning down the last one.
     */
    public static int nextDialIndex(final int current, final int inc) {
        final int size = DIAL.size();
        final int index = current == -1 ? (inc > 0 ? inc - 1 : size + inc) : current + inc;
        return Math.max(0, Math.min(size - 1, index));
    }

    /**
     * @return the name of a quality of the dial, e.g. "m7", empty for major
     */
    public static String dialName(final int index) {
        return DIAL.get(index).name();
    }

    /**
     * @return the keys of the quality above the root from low to high, null if a key would be above 127
     */
    public static int[] dialKeys(final int root, final int index) {
        final int[] intervals = DIAL.get(index).intervals();
        final int[] keys = new int[intervals.length];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = root + intervals[i];
            if (keys[i] > 127) {
                return null;
            }
        }
        return keys;
    }

    /**
     * @param keys the keys of the chord from low to high
     * @return the next scale key above the highest note, -1 if the chord is full or no key fits
     */
    public static int nextNote(final List<Integer> keys, final SequencerScale scale) {
        if (keys.isEmpty() || keys.size() >= MAX_NOTES) {
            return -1;
        }
        final int key = scale.transpose(keys.get(keys.size() - 1), 1);
        return key > 127 ? -1 : key;
    }

    private static int[] toArray(final List<Integer> keys) {
        final int[] result = new int[keys.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = keys.get(i);
        }
        return result;
    }
}

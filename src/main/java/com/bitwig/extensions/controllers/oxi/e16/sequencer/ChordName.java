package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The name of a chord, recognized from its pitch classes, e.g. "Am7" or "C/E" for a chord whose lowest note is not
 * its root.
 *
 * @param root         pitch class of the root, 0 = C
 * @param quality      the quality, e.g. "m7", empty for a major triad
 * @param shortQuality the quality in at most 3 characters, for a grid cell
 * @param bass         pitch class of the lowest note
 */
public record ChordName(int root, String quality, String shortQuality, int bass) {

    /**
     * A chord quality: its intervals above the root as bit mask (bit 0 = root).
     */
    private record Quality(int mask, String name, String shortName) {
    }

    /**
     * The recognized qualities, the first that matches wins. Seventh chords without fifth follow the full ones.
     */
    private static final List<Quality> QUALITIES = List.of( //
        quality("", "", 0, 4, 7), //
        quality("m", "m", 0, 3, 7), //
        quality("dim", "o", 0, 3, 6), //
        quality("aug", "+", 0, 4, 8), //
        quality("sus4", "s4", 0, 5, 7), //
        quality("sus2", "s2", 0, 2, 7), //
        quality("5", "5", 0, 7), //
        quality("7", "7", 0, 4, 7, 10), //
        quality("maj7", "M7", 0, 4, 7, 11), //
        quality("m7", "m7", 0, 3, 7, 10), //
        quality("mMaj7", "mM7", 0, 3, 7, 11), //
        quality("m7b5", "m7-", 0, 3, 6, 10), //
        quality("dim7", "o7", 0, 3, 6, 9), //
        quality("7sus4", "7s4", 0, 5, 7, 10), //
        quality("6", "6", 0, 4, 7, 9), //
        quality("m6", "m6", 0, 3, 7, 9), //
        quality("add9", "a9", 0, 2, 4, 7), //
        quality("madd9", "ma9", 0, 2, 3, 7), //
        quality("9", "9", 0, 2, 4, 7, 10), //
        quality("maj9", "M9", 0, 2, 4, 7, 11), //
        quality("m9", "m9", 0, 2, 3, 7, 10), //
        quality("7", "7", 0, 4, 10), //
        quality("maj7", "M7", 0, 4, 11), //
        quality("m7", "m7", 0, 3, 10));

    private static Quality quality(final String name, final String shortName, final int... intervals) {
        int mask = 0;
        for (final int interval : intervals) {
            mask |= 1 << interval;
        }
        return new Quality(mask, name, shortName);
    }

    /**
     * Recognizes the chord of the keys. The lowest note is tried as root first, then the other notes from low to
     * high, so an inversion is named after its root with the lowest note as bass, e.g. "C/E".
     *
     * @param keys the keys of the chord from low to high
     * @return the name, null for a single note or a chord without a known quality
     */
    public static ChordName of(final List<Integer> keys) {
        return keys.isEmpty() ? null : of(keys, keys.get(0));
    }

    /**
     * Recognizes the chord of the keys like {@link #of(List)}, but tries the given root first, then the other notes
     * from low to high. A chord with notes below its root is so named after that root with the lowest note as bass
     * rather than after another reading of the same notes, e.g. A C E G on C is "C6/A" rather than "Am7".
     *
     * @param keys the keys of the chord from low to high
     * @param root the key to try as root first, ignored if its pitch class is not in the chord
     * @return the name, null for a single note or a chord without a known quality
     */
    public static ChordName of(final List<Integer> keys, final int root) {
        final Set<Integer> pitchClasses = new LinkedHashSet<>();
        if (keys.stream().anyMatch(key -> key % 12 == root % 12)) {
            pitchClasses.add(root % 12);
        }
        keys.forEach(key -> pitchClasses.add(key % 12));
        if (pitchClasses.size() < 2) {
            return null;
        }
        final int bass = keys.get(0) % 12;
        final List<Integer> roots = new ArrayList<>(pitchClasses);
        for (final int candidate : roots) {
            int mask = 0;
            for (final int pitchClass : pitchClasses) {
                mask |= 1 << Math.floorMod(pitchClass - candidate, 12);
            }
            for (final Quality quality : QUALITIES) {
                if (quality.mask() == mask) {
                    return new ChordName(candidate, quality.name(), quality.shortName(), bass);
                }
            }
        }
        return null;
    }

    private static final String[] INTERVALS = {"P8", "m2", "M2", "m3", "M3", "P4", "TT", "P5", "m6", "M6", "m7", "M7"};

    /**
     * The name of the interval between two notes, e.g. "m6" for C and G#. Intervals wider than an octave are named
     * like their simple interval, a multiple of 12 semitones is "P8".
     *
     * @param keys the keys of the notes
     * @return the name, null unless there are exactly two different keys
     */
    public static String intervalName(final List<Integer> keys) {
        if (keys.size() != 2 || keys.get(0).equals(keys.get(1))) {
            return null;
        }
        return INTERVALS[Math.abs(keys.get(1) - keys.get(0)) % 12];
    }

    /**
     * The interval of a chord of two pitch classes, octaves and doublings left aside, measured up from the pitch class
     * of the lowest note, e.g. "M2" for F G G an octave apart.
     *
     * @param keys the keys of the chord from low to high
     * @return the name, null unless the keys have exactly two pitch classes
     */
    public static String pitchClassInterval(final List<Integer> keys) {
        final Set<Integer> pitchClasses = new LinkedHashSet<>();
        keys.forEach(key -> pitchClasses.add(Math.floorMod(key, 12)));
        if (pitchClasses.size() != 2) {
            return null;
        }
        final List<Integer> classes = new ArrayList<>(pitchClasses);
        return INTERVALS[Math.floorMod(classes.get(1) - classes.get(0), 12)];
    }

    /**
     * @return the full name, e.g. "Am7", with the bass after a slash if it is not the root, e.g. "C/E"
     */
    public String full() {
        return full(false);
    }

    /**
     * @param flats true to spell the black keys with flats, e.g. "Eb/G" instead of "D#/G"
     */
    public String full(final boolean flats) {
        final String name = SequencerScale.noteName(root, flats) + quality;
        return bass == root ? name : name + "/" + SequencerScale.noteName(bass, flats);
    }

    /**
     * @return the root with the short quality and without the bass, e.g. "C#M7", at most 5 characters
     */
    public String compact() {
        return compact(false);
    }

    /**
     * @param flats true to spell the black keys with flats, e.g. "DbM7" instead of "C#M7"
     */
    public String compact(final boolean flats) {
        return SequencerScale.noteName(root, flats) + shortQuality;
    }
}

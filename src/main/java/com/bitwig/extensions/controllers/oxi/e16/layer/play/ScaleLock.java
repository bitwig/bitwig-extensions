package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Keeps a chord on the root key inside the scale while the scale lock of the chords mode is on. Each key outside the
 * scale keeps its role in the chord and takes the size the scale gives it: in a scale of 7 keys a third stays the
 * third of the scale, a seventh the seventh of the scale and so on, so major and minor chords follow the key. The
 * keys between two degrees count as flat: a minor second as second, a tritone as (diminished) fifth, a minor sixth
 * as sixth.
 * <p>
 * Other scales (pentatonic, blues, whole tone, triads, diminished) have no such degrees, there a key outside the
 * scale moves to the nearest scale key, the lower one of two equally near. Keys that end up the same are merged.
 */
public final class ScaleLock {

    /** The degree, 0-6, of each interval 0-11 above the root in a scale of 7 keys, the flat reading in between. */
    private static final int[] DEGREES = {0, 1, 1, 2, 2, 3, 4, 4, 5, 5, 6, 6};
    private static final int DEGREE_COUNT = 7;
    private static final int ALL_KEYS = 0xFFF;

    private ScaleLock() {
    }

    /**
     * @param intervals the intervals of the chord from the root key of the scale, from low to high
     * @param scaleMask the intervals of the scale above its root, bit 0 = root, see
     *                  {@link com.bitwig.extensions.framework.values.BitwigScale#getMask()}
     * @return the intervals inside the scale, from low to high without duplicates
     */
    public static int[] lock(final int[] intervals, final int scaleMask) {
        final int mask = scaleMask & ALL_KEYS;
        if (mask == ALL_KEYS || (mask & 1) == 0) {
            return intervals.clone();
        }
        final List<Integer> scaleKeys = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            if ((mask & (1 << i)) != 0) {
                scaleKeys.add(i);
            }
        }
        final TreeSet<Integer> result = new TreeSet<>();
        for (final int interval : intervals) {
            result.add(lockInterval(interval, mask, scaleKeys));
        }
        return result.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int lockInterval(final int interval, final int mask, final List<Integer> scaleKeys) {
        final int pitchClass = Math.floorMod(interval, 12);
        if ((mask & (1 << pitchClass)) != 0) {
            return interval;
        }
        if (scaleKeys.size() == DEGREE_COUNT) {
            // The degree's key lies in the same octave: the first degree is the root, the last below the octave
            return interval - pitchClass + scaleKeys.get(DEGREES[pitchClass]);
        }
        for (int distance = 1; distance < 12; distance++) {
            if ((mask & (1 << Math.floorMod(pitchClass - distance, 12))) != 0) {
                return interval - distance;
            }
            if ((mask & (1 << Math.floorMod(pitchClass + distance, 12))) != 0) {
                return interval + distance;
            }
        }
        return interval;
    }
}

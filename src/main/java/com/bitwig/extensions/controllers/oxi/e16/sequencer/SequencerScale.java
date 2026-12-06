package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import com.bitwig.extensions.framework.values.BitwigScale;
import com.bitwig.extensions.framework.values.BooleanValueObject;
import com.bitwig.extensions.framework.values.ValueObject;

/**
 * The scale and root key of the sequencer, and the key arithmetic within them.
 * <p>
 * The scale is one of the {@link BitwigScale}s, a scale filter turns it on and off. With the filter off the
 * sequencer is chromatic, all keys are in the scale.
 */
public class SequencerScale {
    
    private static final String[] NOTE_NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String[] FLAT_NAMES = {"C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"};
    /**
     * Major keys from the fewest accidentals up, the first with the most notes in common wins.
     */
    private static final int[] SIGNATURE_ORDER = {0, 7, 5, 2, 10, 9, 3, 4, 8, 11, 1, 6};
    private static final java.util.Set<Integer> FLAT_TONICS = java.util.Set.of(5, 10, 3, 8, 1);
    /**
     * Name of the scale with the filter off.
     */
    public static final String CHROMATIC = "Chromatic";
    
    private final ValueObject<BitwigScale> scale =
        new ValueObject<>(BitwigScale.MAJOR, SequencerScale::incrementScale, BitwigScale::getDisplayName);
    /**
     * True if the keys are limited to the scale, false for chromatic.
     */
    private final BooleanValueObject filterOn = new BooleanValueObject(false);
    private final ValueObject<Integer> rootKey =
        new ValueObject<>(0, (key, inc) -> Math.floorMod(key + inc, 12), SequencerScale::noteName);
    
    private static BitwigScale incrementScale(final BitwigScale current, final int inc) {
        return BitwigScale.fromIndex(Math.max(0, Math.min(BitwigScale.COUNT - 1, current.ordinal() + inc)));
    }
    
    /**
     * @return the name of the pitch class (0 = C)
     */
    public static String noteName(final int pitchClass) {
        return NOTE_NAMES[pitchClass % 12];
    }

    /**
     * @param flats true to name the black keys with flats, e.g. "Eb", otherwise with sharps, e.g. "D#"
     * @return the name of the pitch class (0 = C)
     */
    public static String noteName(final int pitchClass, final boolean flats) {
        return flats ? FLAT_NAMES[pitchClass % 12] : NOTE_NAMES[pitchClass % 12];
    }

    /**
     * The key signature of the scale decides how black keys are spelled: the major key that holds most of the notes of
     * the scale gives the signature, a tie goes to the one with the fewer accidentals. C minor belongs to Eb major, so
     * it uses flats. Always sharps with the filter off.
     *
     * @return true if the black keys are named with flats
     */
    public boolean usesFlats() {
        if (!filterOn.get()) {
            return false;
        }
        final int notes = getMask();
        int best = 0;
        int bestOutside = Integer.MAX_VALUE;
        for (final int tonic : SIGNATURE_ORDER) {
            final int outside = Integer.bitCount(notes & ~majorMask(tonic));
            if (outside < bestOutside) {
                bestOutside = outside;
                best = tonic;
            }
        }
        return FLAT_TONICS.contains(best);
    }

    private static int majorMask(final int tonic) {
        final int intervals = BitwigScale.MAJOR.getMask();
        return ((intervals << tonic) | (intervals >>> (12 - tonic))) & 0xFFF;
    }
    
    /**
     * @return the name of the key with its octave, e.g. "C#3" for 61
     */
    public static String keyName(final int key) {
        return keyName(key, false);
    }

    /**
     * @param flats true to name the black keys with flats, e.g. "Db3" instead of "C#3"
     * @return the name of the key with its octave
     */
    public static String keyName(final int key, final boolean flats) {
        return noteName(key % 12, flats) + (key / 12 - 2);
    }
    
    /**
     * @return the selected scale, also while the filter is off
     */
    public ValueObject<BitwigScale> getScale() {
        return scale;
    }
    
    /**
     * @return true if the keys are limited to the scale, false for chromatic
     */
    public BooleanValueObject getFilterOn() {
        return filterOn;
    }
    
    /**
     * @return the name of the scale, {@link #CHROMATIC} with the filter off
     */
    public String getName() {
        return filterOn.get() ? scale.get().getDisplayName() : CHROMATIC;
    }
    
    /**
     * @return the root key as pitch class, 0 = C
     */
    public ValueObject<Integer> getRootKey() {
        return rootKey;
    }
    
    /**
     * @return bit mask of the pitch classes (bit 0 = C) of the current scale at the current root key, all with the
     * filter off
     */
    public int getMask() {
        if (!filterOn.get()) {
            return 0xFFF;
        }
        final int intervals = scale.get().getMask();
        final int root = rootKey.get();
        return ((intervals << root) | (intervals >>> (12 - root))) & 0xFFF;
    }
    
    /**
     * @return the key moved by the given number of scale degrees, limited to the 0-127 range, the key itself if the
     * move would leave the range
     */
    public int shiftKey(final int key, final int degrees) {
        final int result = transpose(key, degrees);
        return result < 0 || result > 127 ? key : result;
    }
    
    /**
     * Moves the key by the given number of scale degrees. A key outside the scale first moves to the nearest scale
     * key in the direction of the move.
     *
     * @return the moved key, can be outside the 0-127 range
     */
    public int transpose(final int key, final int degrees) {
        final int direction = Integer.signum(degrees);
        int result = key;
        for (int i = 0; i < Math.abs(degrees); i++) {
            do {
                result += direction;
            }
            while (!isInScale(result));
        }
        return result;
    }
    
    public boolean isInScale(final int key) {
        return !filterOn.get() || scale.get().inScale(Math.floorMod(key - rootKey.get(), 12));
    }
}

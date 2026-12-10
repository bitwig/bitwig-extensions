package com.bitwig.extensions.framework.values;

/**
 * The scales of Bitwig in the order of the scale parameter of the transport, see {@link #fromIndex(int)}. Bitwig has
 * no chromatic scale, a controller that offers one needs a way to turn the scale off.
 */
public enum BitwigScale {
    MAJOR("Major", "Major", 0, 2, 4, 5, 7, 9, 11),
    MINOR("Minor", "Minor", 0, 2, 3, 5, 7, 8, 10),
    DORIAN("Dorian", "Dori", 0, 2, 3, 5, 7, 9, 10),
    PHRYGIAN("Phrygian", "Phry", 0, 1, 3, 5, 7, 8, 10),
    LYDIAN("Lydian", "Lyd", 0, 2, 4, 6, 7, 9, 11),
    MIXOLYDIAN("Mixolydian", "Mixo", 0, 2, 4, 5, 7, 9, 10),
    LOCRIAN("Locrian", "Locr", 0, 1, 3, 5, 6, 8, 10),
    HARMONIC_MAJOR("Harmonic Major", "HMaj", 0, 2, 4, 5, 7, 8, 11),
    HARMONIC_MINOR("Harmonic Minor", "HMin", 0, 2, 3, 5, 7, 8, 11),
    OVERTONE("Overtone Scale", "Ovrt", 0, 2, 4, 6, 7, 9, 10),
    JAZZ_MINOR("Jazz Minor", "JzMin", 0, 2, 3, 5, 7, 9, 11),
    BLUES_MAJOR("Blues Major", "BlMaj", 0, 2, 3, 4, 7, 9),
    BLUES_MINOR("Blues Minor", "BlMin", 0, 3, 5, 6, 7, 10),
    DOUBLE_HARMONIC_MAJOR("Double Harmonic Major", "DHMaj", 0, 1, 4, 5, 7, 8, 11),
    DOUBLE_HARMONIC_MINOR("Double Harmonic Minor", "DHMin", 0, 2, 3, 6, 7, 8, 11),
    WHOLE_TONE("Whole Tone", "Whole", 0, 2, 4, 6, 8, 10),
    HALF_DIMINISHED("Half-diminished", "HDim", 0, 2, 3, 5, 6, 8, 10),
    DIMINISHED_WH("Diminished WH", "DimWH", 0, 2, 3, 5, 6, 8, 9, 11),
    DIMINISHED_HW("Diminished HW", "DimHW", 0, 1, 3, 4, 6, 7, 9, 10),
    MAJOR_PENTATONIC("Major Pentatonic", "MPent", 0, 2, 4, 7, 9),
    MINOR_PENTATONIC("Minor Pentatonic", "mPent", 0, 3, 5, 7, 10),
    MAJOR_TRIAD("Major Triad", "MTri", 0, 4, 7),
    MINOR_TRIAD("Minor Triad", "mTri", 0, 3, 7);

    /**
     * Number of scales, the range of the scale parameter of the transport.
     */
    public static final int COUNT = values().length;

    private final String displayName;
    private final String shortName;
    /**
     * Bit mask of the intervals above the root, bit 0 = root.
     */
    private final int mask;

    BitwigScale(final String displayName, final String shortName, final int... intervals) {
        this.displayName = displayName;
        this.shortName = shortName;
        int bits = 0;
        for (final int interval : intervals) {
            bits |= 1 << interval;
        }
        this.mask = bits;
    }

    /**
     * @return the scale at the index of the scale parameter of the transport, the first for an index out of range
     */
    public static BitwigScale fromIndex(final int index) {
        return index >= 0 && index < COUNT ? values()[index] : MAJOR;
    }

    /**
     * @return the name as Bitwig shows it
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * @return the name in at most 5 characters, for a cell
     */
    public String getShortName() {
        return shortName;
    }

    /**
     * @param interval semitones above the root, 0-11
     */
    public boolean inScale(final int interval) {
        return (mask & (1 << interval)) != 0;
    }

    /**
     * @return bit mask of the intervals above the root, bit 0 = root
     */
    public int getMask() {
        return mask;
    }
}

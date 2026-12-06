package com.bitwig.extensions.controllers.oxi.e16.sequencer;

/**
 * Bar based changes of the loop length of a clip, all lengths in beats.
 */
public final class LoopLength {
    
    private static final double EPSILON = 1e-9;
    
    private LoopLength() {
    }
    
    /**
     * @return the length of a bar in beats, 4/4 is assumed for 0/0 that Bitwig reports until the time signature is
     * known
     */
    public static double barLength(final int numerator, final int denominator) {
        return numerator > 0 && denominator > 0 ? numerator * 4.0 / denominator : 4.0;
    }
    
    /**
     * Moves the length to the next whole bars in the direction of the increment, e.g. 5 beats in 4/4 to 8 beats
     * turning up and to 4 turning down. The length never gets shorter than one bar by this, a length of one bar or
     * less stays as it is turning down.
     *
     * @return the new length in beats
     */
    public static double stepBars(final double length, final int inc, final double barLength) {
        final double bars = length / barLength;
        if (inc > 0) {
            return (Math.floor(bars + EPSILON) + inc) * barLength;
        }
        if (inc < 0) {
            final double target = Math.max(1, Math.ceil(bars - EPSILON) + inc) * barLength;
            return target < length ? target : length;
        }
        return length;
    }
}

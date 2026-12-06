package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state that fills the ring from the top: a positive amount clockwise from the LED right of the top, a
 * negative amount counterclockwise from the LED left of the top. Each direction fills at most half of the ring.
 * Unlike {@link OxiRingBipolarState} there is no center mark.
 */
public class OxiRingDirectionalFillState extends OxiRingPatternState {

    /** The two LEDs at the top of the ring, the ring runs clockwise with increasing index. */
    private static final int TOP_LEFT_LED = 7;
    private static final int TOP_RIGHT_LED = 8;

    private final OxiRgbColor background;
    private final OxiRgbColor color;
    /** Number of filled LEDs, positive clockwise, negative counterclockwise. */
    private final int filledLeds;

    /**
     * @param leds number of LEDs to fill, positive clockwise, negative counterclockwise, limited to half the ring
     */
    public OxiRingDirectionalFillState(final OxiRgbColor background, final OxiRgbColor color, final int leds) {
        this.background = background;
        this.color = color;
        this.filledLeds = Math.max(-RING_LEDS / 2, Math.min(RING_LEDS / 2, leds));
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        if (filledLeds > 0) {
            return Math.floorMod(ledIndex - TOP_RIGHT_LED, RING_LEDS) < filledLeds ? color : background;
        }
        if (filledLeds < 0) {
            return Math.floorMod(TOP_LEFT_LED - ledIndex, RING_LEDS) < -filledLeds ? color : background;
        }
        return background;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingDirectionalFillState that)) {
            return false;
        }
        return filledLeds == that.filledLeds && background.equals(that.background) && color.equals(that.color);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, color, filledLeds);
    }
}

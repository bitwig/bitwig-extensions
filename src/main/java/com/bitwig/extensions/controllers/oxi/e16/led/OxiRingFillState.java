package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state that fills the 16 LEDs of an encoder ring from the start up to an amount (0 to 1) on top of a
 * background color.
 */
public class OxiRingFillState extends OxiRingPatternState {

    private final OxiRgbColor background;
    private final OxiRgbColor fillColor;
    private final int filledLeds;
    private final int startLed;
    /** First LED right of the top of the ring, the ring runs clockwise with increasing index. */
    public static final int TOP_LED = 8;

    /**
     * @param amount 0 to 1, a negative value fills nothing
     */
    public OxiRingFillState(final OxiRgbColor background, final OxiRgbColor fillColor, final double amount) {
        this(background, fillColor, amount, 0);
    }

    /**
     * @param amount   0 to 1, a negative value fills nothing
     * @param startLed the LED the fill starts at, it runs clockwise from there around the ring
     */
    public OxiRingFillState(final OxiRgbColor background, final OxiRgbColor fillColor, final double amount,
        final int startLed) {
        this.startLed = startLed;
        this.background = background;
        this.fillColor = fillColor;
        this.filledLeds = amount < 0 ? 0 : (int) Math.round(Math.min(1.0, amount) * RING_LEDS);
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        return Math.floorMod(ledIndex - startLed, RING_LEDS) < filledLeds ? fillColor : background;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingFillState that)) {
            return false;
        }
        return filledLeds == that.filledLeds && startLed == that.startLed && background.equals(that.background)
            && fillColor.equals(that.fillColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, fillColor, filledLeds, startLed);
    }
}

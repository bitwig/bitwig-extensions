package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state that marks a single position (0 to 1 exclusive) on the 16 LEDs of an encoder ring on top of a
 * background color.
 */
public class OxiRingPositionState extends OxiRingPatternState {

    private final OxiRgbColor background;
    private final OxiRgbColor positionColor;
    private final int ledIndex;

    /**
     * @param position 0 to 1 exclusive, a negative value shows no position
     */
    public OxiRingPositionState(final OxiRgbColor background, final OxiRgbColor positionColor,
        final double position) {
        this.background = background;
        this.positionColor = positionColor;
        this.ledIndex = position < 0 ? -1 : Math.min(RING_LEDS - 1, (int) (position * RING_LEDS));
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        return ledIndex == this.ledIndex ? positionColor : background;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingPositionState that)) {
            return false;
        }
        return ledIndex == that.ledIndex && background.equals(that.background)
            && positionColor.equals(that.positionColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, positionColor, ledIndex);
    }
}

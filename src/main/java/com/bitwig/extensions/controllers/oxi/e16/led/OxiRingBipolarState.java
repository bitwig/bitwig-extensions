package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state for a bipolar value (-1 to 1) on top of a background color, like the device's own bipolar mode:
 * the two top LEDs are white when the value is centered, otherwise the ring fills from the top towards the side of
 * the value. The top LED on the other side stays white as center mark.
 */
public class OxiRingBipolarState extends OxiRingPatternState {
    /** The two LEDs at the top of the ring, the ring runs clockwise with increasing index. */
    private static final int TOP_LEFT_LED = 7;
    private static final int TOP_RIGHT_LED = 8;
    private static final int LEDS_PER_SIDE = 8;

    private final OxiRgbColor background;
    private final OxiRgbColor color;
    private final OxiRgbColor centerColor;
    /** Number of filled LEDs, positive to the right (clockwise), negative to the left. */
    private final int fill;
    private final boolean showValue;

    /**
     * @param value -1 to 1, NaN shows only the background
     */
    public OxiRingBipolarState(final OxiRgbColor background, final OxiRgbColor color, final double value) {
        this.background = background;
        this.color = color;
        this.centerColor = OxiRgbColor.WHITE;
        this.showValue = !Double.isNaN(value);
        this.fill = showValue ? (int) Math.round(Math.max(-1, Math.min(1, value)) * LEDS_PER_SIDE) : 0;
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        if (!showValue) {
            return background;
        }
        if (fill > 0) {
            if (ledIndex >= TOP_RIGHT_LED && ledIndex < TOP_RIGHT_LED + fill) {
                return color;
            }
        } else if (fill < 0) {
            if (ledIndex <= TOP_LEFT_LED && ledIndex > TOP_LEFT_LED + fill) {
                return color;
            }
        }
        if (ledIndex == TOP_LEFT_LED || ledIndex == TOP_RIGHT_LED) {
            return centerColor;
        }
        return background;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingBipolarState that)) {
            return false;
        }
        return fill == that.fill && showValue == that.showValue && background.equals(that.background)
            && color.equals(that.color);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, color, fill, showValue);
    }
}

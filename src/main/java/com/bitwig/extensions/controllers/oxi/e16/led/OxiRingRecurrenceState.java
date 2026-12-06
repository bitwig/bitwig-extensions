package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state for the recurrence of a step: LEDs 5 to 12 are the slots of the recurrence cycle, the remaining
 * LEDs show the background color.
 */
public class OxiRingRecurrenceState extends OxiRingPatternState {
    /** LED index of the first slot. */
    private static final int FIRST_SLOT_LED = 4;
    public static final int SLOTS = 8;

    private final OxiRgbColor background;
    private final OxiRgbColor setColor;
    private final OxiRgbColor unsetColor;
    private final OxiRgbColor outsideColor;
    private final int length;
    private final int mask;

    /**
     * @param setColor     color of the slots within the length whose mask bit is set
     * @param unsetColor   color of the slots within the length whose mask bit is not set
     * @param outsideColor color of the slots beyond the length, dimly lit so that the bleed of the neighboring
     *                     LEDs does not make them look like slots of the cycle
     * @param length       recurrence length, 0 to leave all slots off
     * @param mask         bit 0 = first slot
     */
    public OxiRingRecurrenceState(final OxiRgbColor background, final OxiRgbColor setColor,
        final OxiRgbColor unsetColor, final OxiRgbColor outsideColor, final int length, final int mask) {
        this.background = background;
        this.setColor = setColor;
        this.unsetColor = unsetColor;
        this.outsideColor = outsideColor;
        this.length = length;
        this.mask = mask;
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        final int slot = ledIndex - FIRST_SLOT_LED;
        if (slot < 0 || slot >= SLOTS) {
            return background;
        }
        if (length == 0) {
            return OxiRgbColor.OFF;
        }
        if (slot >= length) {
            return outsideColor;
        }
        return (mask & (1 << slot)) != 0 ? setColor : unsetColor;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingRecurrenceState that)) {
            return false;
        }
        return length == that.length && mask == that.mask && background.equals(that.background)
            && setColor.equals(that.setColor) && unsetColor.equals(that.unsetColor)
            && outsideColor.equals(that.outsideColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, setColor, unsetColor, outsideColor, length, mask);
    }
}

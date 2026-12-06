package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state that marks pitch classes on the 16 LEDs of an encoder ring on top of a background color.
 */
public class OxiRingNoteState extends OxiRingPatternState {
    private static final int PITCH_CLASSES = 12;

    private final OxiRgbColor background;
    private final OxiRgbColor noteColor;
    private final int pitchClassMask;
    private final int ledMask;

    public OxiRingNoteState(final OxiRgbColor background, final OxiRgbColor noteColor, final int pitchClassMask) {
        this.background = background;
        this.noteColor = noteColor;
        this.pitchClassMask = pitchClassMask;
        int leds = 0;
        for (int pc = 0; pc < PITCH_CLASSES; pc++) {
            if ((pitchClassMask & (1 << pc)) != 0) {
                leds |= 1 << ledForPitchClass(pc);
            }
        }
        this.ledMask = leds;
    }

    /**
     * Spreads the 12 pitch classes over the 16 LEDs, C being the first LED.
     */
    public static int ledForPitchClass(final int pitchClass) {
        return Math.round(pitchClass * (float) RING_LEDS / PITCH_CLASSES) % RING_LEDS;
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        return (ledMask & (1 << ledIndex)) != 0 ? noteColor : background;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingNoteState that)) {
            return false;
        }
        return pitchClassMask == that.pitchClassMask && background.equals(that.background)
            && noteColor.equals(that.noteColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(background, noteColor, pitchClassMask);
    }
}

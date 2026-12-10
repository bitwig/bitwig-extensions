package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

/**
 * Ring light state that marks the pitch classes of a scale, the root in its own color.
 */
public class OxiRingScaleState extends OxiRingPatternState {

    private final OxiRgbColor scaleColor;
    private final OxiRgbColor rootColor;
    private final int pitchClassMask;
    private final int rootPitchClass;
    private final int scaleLedMask;
    private final int rootLed;

    public OxiRingScaleState(final OxiRgbColor scaleColor, final OxiRgbColor rootColor, final int pitchClassMask,
        final int rootPitchClass) {
        this.scaleColor = scaleColor;
        this.rootColor = rootColor;
        this.pitchClassMask = pitchClassMask;
        this.rootPitchClass = rootPitchClass;
        int leds = 0;
        for (int pc = 0; pc < 12; pc++) {
            if ((pitchClassMask & (1 << pc)) != 0) {
                leds |= 1 << OxiRingNoteState.ledForPitchClass(pc);
            }
        }
        this.scaleLedMask = leds;
        this.rootLed = OxiRingNoteState.ledForPitchClass(rootPitchClass);
    }

    @Override
    protected OxiRgbColor colorAt(final int ledIndex) {
        if (ledIndex == rootLed) {
            return rootColor;
        }
        return (scaleLedMask & (1 << ledIndex)) != 0 ? scaleColor : OxiRgbColor.OFF;
    }

    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRingScaleState that)) {
            return false;
        }
        return pitchClassMask == that.pitchClassMask && rootPitchClass == that.rootPitchClass
            && scaleColor.equals(that.scaleColor) && rootColor.equals(that.rootColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(scaleColor, rootColor, pitchClassMask, rootPitchClass);
    }
}

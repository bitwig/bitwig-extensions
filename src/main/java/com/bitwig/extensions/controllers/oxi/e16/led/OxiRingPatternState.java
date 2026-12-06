package com.bitwig.extensions.controllers.oxi.e16.led;

import com.bitwig.extension.controller.api.HardwareLightVisualState;
import com.bitwig.extension.controller.api.InternalHardwareLightState;

/**
 * Ring light state that sets the color of each of the 16 LEDs of an encoder ring individually.
 */
public abstract class OxiRingPatternState extends InternalHardwareLightState {
    public static final int RING_LEDS = 16;

    protected abstract OxiRgbColor colorAt(int ledIndex);

    /**
     * @return the pattern data (encoder index, LED index, r, g, b for each LED) for the given encoder
     */
    public byte[] toPattern(final int encoderIndex) {
        final byte[] raw = new byte[5 * RING_LEDS];
        for (int i = 0; i < RING_LEDS; i++) {
            final OxiRgbColor color = colorAt(i);
            final int offset = i * 5;
            raw[offset] = (byte) encoderIndex;
            raw[offset + 1] = (byte) i;
            raw[offset + 2] = (byte) color.getRed();
            raw[offset + 3] = (byte) color.getGreen();
            raw[offset + 4] = (byte) color.getBlue();
        }
        return raw;
    }

    @Override
    public HardwareLightVisualState getVisualState() {
        return null;
    }
}

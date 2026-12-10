package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.Objects;

import com.bitwig.extension.controller.api.HardwareLightVisualState;
import com.bitwig.extension.controller.api.InternalHardwareLightState;

public class OxiRgbColor extends InternalHardwareLightState {
    private static int MAX_INTENSITY = 44;
    private static int LOW_INTENSITY = 04;
    
    /** Two thirds of the full intensity, red LEDs look brighter than the other colors. */
    public static OxiRgbColor RED = new OxiRgbColor(MAX_INTENSITY * 2 / 3, 0, 0);
    public static OxiRgbColor RED_DIM = new OxiRgbColor(LOW_INTENSITY, 0, 0);
    public static OxiRgbColor BLUE = new OxiRgbColor(0, 0, MAX_INTENSITY + 10);
    public static OxiRgbColor BLUE_DIM = new OxiRgbColor(0, 0, LOW_INTENSITY);
    public static OxiRgbColor WHITE = new OxiRgbColor(MAX_INTENSITY, MAX_INTENSITY, MAX_INTENSITY);
    public static OxiRgbColor WHITE_DIM = new OxiRgbColor(LOW_INTENSITY, LOW_INTENSITY, LOW_INTENSITY);
    /**
     * Faintest visible light with a slight blue tint, for steps a note is sustained through.
     */
    public static final OxiRgbColor SUSTAIN_DIM = new OxiRgbColor(1, 1, 2);
    /**
     * Dimmest gray that is still lit, for empty clip launcher slots.
     */
    public static final OxiRgbColor GRAY_DIMMEST = new OxiRgbColor(1, 1, 1);
    public static final OxiRgbColor WHITE_MID =
        new OxiRgbColor(MAX_INTENSITY / 2, MAX_INTENSITY / 2, MAX_INTENSITY / 2);
    public static OxiRgbColor OFF = new OxiRgbColor(0, 0, 0);
    public static final OxiRgbColor GREEN = new OxiRgbColor(0, MAX_INTENSITY, 0);
    public static final OxiRgbColor GREEN_MID = new OxiRgbColor(0, MAX_INTENSITY / 2, 0);
    /**
     * Play button while the transport is stopped.
     */
    public static final OxiRgbColor GREEN_DIM = new OxiRgbColor(0, LOW_INTENSITY, 0);
    public static final OxiRgbColor GREEN_DARK = new OxiRgbColor(0, MAX_INTENSITY, MAX_INTENSITY / 4);
    public static final OxiRgbColor YELLOW = new OxiRgbColor(MAX_INTENSITY, MAX_INTENSITY, 0);
    public static final OxiRgbColor YELLOW_DIM = new OxiRgbColor(LOW_INTENSITY, LOW_INTENSITY, 0);
    /**
     * Yellow with a share of white, distinct from {@link #YELLOW}.
     */
    public static final OxiRgbColor PALE_YELLOW = new OxiRgbColor(MAX_INTENSITY, MAX_INTENSITY, MAX_INTENSITY / 3);
    public static final OxiRgbColor ORANGE = new OxiRgbColor(MAX_INTENSITY, MAX_INTENSITY / 4, 0);
    public static final OxiRgbColor ORANGE_DIM = new OxiRgbColor(LOW_INTENSITY, LOW_INTENSITY / 4, 0);
    /**
     * Red with a hint of blue, distinct from {@link #RED}.
     */
    public static final OxiRgbColor CRIMSON = new OxiRgbColor(MAX_INTENSITY, 0, MAX_INTENSITY / 8);
    /**
     * {@link #CRIMSON} with more blue, slightly different from it.
     */
    public static final OxiRgbColor CRIMSON_ROSE = new OxiRgbColor(MAX_INTENSITY, 0, MAX_INTENSITY / 3);
    /**
     * Softer red-orange, less intense than {@link #RED}.
     */
    public static final OxiRgbColor CORAL =
        new OxiRgbColor(MAX_INTENSITY * 2 / 3, MAX_INTENSITY / 6, MAX_INTENSITY / 10);
    /**
     * Mild red, less intense than {@link #RED} with a touch of warmth, for the note modes.
     */
    public static final OxiRgbColor MILD_RED =
        new OxiRgbColor(MAX_INTENSITY * 7 / 12, MAX_INTENSITY / 18, MAX_INTENSITY / 24);
    /**
     * Yellow-orange, between {@link #YELLOW} and {@link #ORANGE}.
     */
    public static final OxiRgbColor AMBER = new OxiRgbColor(MAX_INTENSITY, MAX_INTENSITY * 5 / 8, 0);
    public static final OxiRgbColor TEAL = new OxiRgbColor(0, MAX_INTENSITY * 3 / 4, MAX_INTENSITY / 3);
    public static final OxiRgbColor INDIGO = new OxiRgbColor(MAX_INTENSITY / 4, 0, MAX_INTENSITY);
    public static final OxiRgbColor LIME = new OxiRgbColor(MAX_INTENSITY / 2, MAX_INTENSITY, 0);
    public static final OxiRgbColor PINK = new OxiRgbColor(MAX_INTENSITY, 0, MAX_INTENSITY / 2);
    public static final OxiRgbColor PURPLE = new OxiRgbColor(MAX_INTENSITY - 10, 2, MAX_INTENSITY + 10);
    /**
     * Blue-green, for copy.
     */
    public static final OxiRgbColor TURQUOISE = new OxiRgbColor(0, MAX_INTENSITY, MAX_INTENSITY * 2 / 3);
    public static final OxiRgbColor CYAN = new OxiRgbColor(0, MAX_INTENSITY * 3 / 4, MAX_INTENSITY + 10);
    public static final OxiRgbColor CYAN_DIM = new OxiRgbColor(0, LOW_INTENSITY / 2, LOW_INTENSITY);
    
    public static final OxiRgbColor REMOTES_COLORS[] = {
        OxiRgbColor.RED, OxiRgbColor.ORANGE, OxiRgbColor.YELLOW, OxiRgbColor.GREEN, OxiRgbColor.GREEN_DARK,
        OxiRgbColor.BLUE, OxiRgbColor.PURPLE, OxiRgbColor.PINK
    };
    
    private final int red;
    private final int green;
    private final int blue;
    
    public OxiRgbColor(final int red, final int green, final int blue) {
        this.red = Math.max(0, Math.min(127, red));
        this.green = Math.max(0, Math.min(127, green));
        this.blue = Math.max(0, Math.min(127, blue));
    }
    
    /**
     * @return the color scaled down to the dim intensity, channels that are not off stay at least 1
     */
    public OxiRgbColor dim() {
        return new OxiRgbColor(dimChannel(red), dimChannel(green), dimChannel(blue));
    }
    
    /**
     * @return the color at half its intensity, channels that are not off stay at least 1
     */
    public OxiRgbColor half() {
        return new OxiRgbColor(halfChannel(red), halfChannel(green), halfChannel(blue));
    }
    
    private static int halfChannel(final int value) {
        return value == 0 ? 0 : Math.max(1, value / 2);
    }
    
    private static int dimChannel(final int value) {
        return value == 0 ? 0 : Math.max(1, value * LOW_INTENSITY / MAX_INTENSITY);
    }
    
    public static OxiRgbColor fromRgbDirect(final float r, final float g, final float b) {
        return new OxiRgbColor(Math.round(r * 127), Math.round(g * 127), Math.round(b * 127));
    }
    
    private static boolean equalEpsilon(float a, float b) {
        return Math.abs(a - b) < 0.02;
    }
    
    private static final double GAMMA_R = 1.0;   // red is accurate
    private static final double GAMMA_G = 2.5;   // green too bright at low values
    private static final double GAMMA_B = 1.8;   // blue too bright at low values
    
    private static final float BRIGHTNESS = 0.3f; // adjust if overall too bright/dark
    
    public static OxiRgbColor fromRgb(final float red, final float green, final float blue) {
        // Per-channel gamma correction
        if (equalEpsilon(red, green) && equalEpsilon(green, blue)) {
            return new OxiRgbColor(
                Math.round(red * 127 * BRIGHTNESS), Math.round(green * 127 * BRIGHTNESS),
                Math.round(blue * 127 * BRIGHTNESS));
        }
        
        float r = (float) Math.pow(red, GAMMA_R);
        float g = (float) Math.pow(green, GAMMA_G);
        float b = (float) Math.pow(blue, GAMMA_B);
        
        // Clamp to [0, 1]
        r = Math.max(0f, Math.min(1f, r * BRIGHTNESS));
        g = Math.max(0f, Math.min(1f, g * BRIGHTNESS));
        b = Math.max(0f, Math.min(1f, b * BRIGHTNESS));
        
        return new OxiRgbColor(Math.round(r * 127), Math.round(g * 127), Math.round(b * 127));
    }
    
    public static OxiRgbColor fromRgb(final float red, final float green, final float blue, OxiRgbColor stdColor) {
        // Per-channel gamma correction
        if (equalEpsilon(red, 0.29f) && equalEpsilon(green, 0.29f) && equalEpsilon(blue, 0.29f)) {
            return stdColor;
        }
        if (equalEpsilon(red, green) && equalEpsilon(green, blue)) {
            return new OxiRgbColor(
                Math.round(red * 127 * BRIGHTNESS), Math.round(green * 127 * BRIGHTNESS),
                Math.round(blue * 127 * BRIGHTNESS));
        }
        
        float r = (float) Math.pow(red, GAMMA_R);
        float g = (float) Math.pow(green, GAMMA_G);
        float b = (float) Math.pow(blue, GAMMA_B);
        
        // Clamp to [0, 1]
        r = Math.max(0f, Math.min(1f, r * BRIGHTNESS));
        g = Math.max(0f, Math.min(1f, g * BRIGHTNESS));
        b = Math.max(0f, Math.min(1f, b * BRIGHTNESS));
        
        return new OxiRgbColor(Math.round(r * 127), Math.round(g * 127), Math.round(b * 127));
    }
    
    public int getRed() {
        return red;
    }
    
    public int getGreen() {
        return green;
    }
    
    
    public int getBlue() {
        return blue;
    }
    
    
    @Override
    public HardwareLightVisualState getVisualState() {
        return null;
    }
    
    @Override
    public boolean equals(final Object o) {
        if (!(o instanceof final OxiRgbColor that)) {
            return false;
        }
        return red == that.red && green == that.green && blue == that.blue;
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(red, green, blue);
    }
}

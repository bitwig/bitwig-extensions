package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;

/**
 * What pressing the encoders of the play layer plays.
 */
public enum PlayMode {
    NOTES("Notes", OxiStaticImages.SEQ_MODE_NOTE_LARGE, OxiStaticImages.SEQ_MODE_NOTE, OxiRgbColor.MILD_RED),
    CHORDS("Chords", OxiStaticImages.PLAY_MODE_CHORD_LARGE, OxiStaticImages.PLAY_MODE_CHORD, OxiRgbColor.TEAL);

    private final String displayName;
    private final OxiImage icon;
    private final OxiImage titleIcon;
    private final OxiRgbColor color;
    private final OxiRgbColor dimColor;

    PlayMode(final String displayName, final OxiImage icon, final OxiImage titleIcon, final OxiRgbColor color) {
        this.displayName = displayName;
        this.icon = icon;
        this.titleIcon = titleIcon;
        this.color = color;
        this.dimColor = color.dim();
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * @return icon for a grid cell (12 pixels high)
     */
    public OxiImage getIcon() {
        return icon;
    }

    /**
     * @return icon for the title bar (8 pixels high)
     */
    public OxiImage getTitleIcon() {
        return titleIcon;
    }

    public OxiRgbColor getColor() {
        return color;
    }

    public OxiRgbColor getDimColor() {
        return dimColor;
    }
}

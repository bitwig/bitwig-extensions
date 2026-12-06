package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;

/**
 * What kind of sequencer the step encoders show.
 */
public enum SequencerType {
    /** All notes of the clip. */
    MELODY("Melody", OxiStaticImages.SEQ_TYPE_MELODY, OxiRgbColor.WHITE_MID),
    /** Only the focus note, like a lane of a drum sequencer, shown to the user as "Drum". */
    LANE("Drum", OxiStaticImages.SEQ_TYPE_LANE, OxiRgbColor.ORANGE),
    /** All notes of the clip, each step a chord whose notes are edited one by one. */
    CHORD("Chord", OxiStaticImages.SEQ_TYPE_CHORD, OxiRgbColor.TEAL);

    private final String displayName;
    private final OxiImage icon;
    private final OxiRgbColor color;

    SequencerType(final String displayName, final OxiImage icon, final OxiRgbColor color) {
        this.displayName = displayName;
        this.icon = icon;
        this.color = color;
    }

    /**
     * @return the type a click on the focus note encoder selects: melody, lane, chord and back to melody
     */
    public SequencerType next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /**
     * @return true for the types that show all notes of the clip
     */
    public boolean isMelodic() {
        return this != LANE;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * @return icon for a grid cell and the title bar (8 pixels high)
     */
    public OxiImage getIcon() {
        return icon;
    }

    public OxiRgbColor getColor() {
        return color;
    }
}

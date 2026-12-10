package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValue;

/**
 * What the step encoders of the sequencer edit.
 */
public enum SequencerMode {
    NOTE("Note", OxiStaticImages.SEQ_MODE_NOTE_LARGE, OxiStaticImages.SEQ_MODE_NOTE, OxiRgbColor.MILD_RED, null),
    COPY("Copy", OxiStaticImages.SEQ_MODE_COPY_LARGE, OxiStaticImages.SEQ_MODE_COPY, OxiRgbColor.TURQUOISE, null),
    DURATION("Length", OxiStaticImages.SEQ_MODE_DURATION_LARGE, OxiStaticImages.SEQ_MODE_DURATION,
        OxiRgbColor.GREEN, NoteValue.DURATION),
    OFFSET("Offset", OxiStaticImages.SEQ_MODE_OFFSET_LARGE, OxiStaticImages.SEQ_MODE_OFFSET, OxiRgbColor.ORANGE,
        NoteValue.OFFSET),
    RANDOM("Chance", OxiStaticImages.SEQ_MODE_RANDOM_LARGE, OxiStaticImages.SEQ_MODE_RANDOM, OxiRgbColor.PURPLE,
        NoteValue.CHANCE),
    RECURRENCE("Recurrence", OxiStaticImages.SEQ_MODE_RECURRENCE_LARGE, OxiStaticImages.SEQ_MODE_RECURRENCE,
        OxiRgbColor.CYAN, null),
    OCCURRENCE("Occurrence", OxiStaticImages.SEQ_MODE_OCCURRENCE_LARGE, OxiStaticImages.SEQ_MODE_OCCURRENCE,
        OxiRgbColor.AMBER, null),
    VELOCITY("Velocity", OxiStaticImages.SEQ_MODE_VELOCITY_LARGE, OxiStaticImages.SEQ_MODE_VELOCITY,
        OxiRgbColor.CORAL, NoteValue.VELOCITY),
    TIMBRE("Timbre", OxiStaticImages.SEQ_MODE_TIMBRE_LARGE, OxiStaticImages.SEQ_MODE_TIMBRE, OxiRgbColor.PINK,
        NoteValue.TIMBRE),
    PRESSURE("Pressure", OxiStaticImages.SEQ_MODE_PRESSURE_LARGE, OxiStaticImages.SEQ_MODE_PRESSURE,
        OxiRgbColor.GREEN_DARK, NoteValue.PRESSURE),
    RELEASE_VELOCITY("Release Velocity", OxiStaticImages.SEQ_MODE_RELEASE_VELOCITY_LARGE,
        OxiStaticImages.SEQ_MODE_RELEASE_VELOCITY, OxiRgbColor.LIME, NoteValue.RELEASE_VELOCITY),
    VELOCITY_SPREAD("Velocity Spread", OxiStaticImages.SEQ_MODE_VELOCITY_SPREAD_LARGE,
        OxiStaticImages.SEQ_MODE_VELOCITY_SPREAD, OxiRgbColor.INDIGO, NoteValue.VELOCITY_SPREAD),
    REPEAT("Repeat", OxiStaticImages.SEQ_MODE_REPEAT_LARGE, OxiStaticImages.SEQ_MODE_REPEAT, OxiRgbColor.YELLOW,
        null),
    REPEAT_CURVE("Repeat Curve", OxiStaticImages.SEQ_MODE_REPEAT_CURVE_LARGE, OxiStaticImages.SEQ_MODE_REPEAT_CURVE,
        OxiRgbColor.WHITE, NoteValue.REPEAT_CURVE),
    REPEAT_VELOCITY("Repeat Velocity End", OxiStaticImages.SEQ_MODE_REPEAT_VELOCITY_LARGE,
        OxiStaticImages.SEQ_MODE_REPEAT_VELOCITY, OxiRgbColor.CRIMSON, NoteValue.REPEAT_VELOCITY),
    REPEAT_VELOCITY_CURVE("Repeat Velocity Curve", OxiStaticImages.SEQ_MODE_REPEAT_VELOCITY_CURVE_LARGE,
        OxiStaticImages.SEQ_MODE_REPEAT_VELOCITY_CURVE, OxiRgbColor.TEAL, NoteValue.REPEAT_VELOCITY_CURVE);

    private final String displayName;
    private final OxiImage icon;
    private final OxiImage titleIcon;
    private final OxiRgbColor color;
    private final OxiRgbColor dimColor;
    private final NoteValue noteValue;

    SequencerMode(final String displayName, final OxiImage icon, final OxiImage titleIcon,
        final OxiRgbColor color, final NoteValue noteValue) {
        this.displayName = displayName;
        this.icon = icon;
        this.titleIcon = titleIcon;
        this.color = color;
        this.dimColor = color.dim();
        this.noteValue = noteValue;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * @return name of at most 8 characters for the header of the sequencer screen
     */
    /**
     * @return the name for an overlay, short enough to fit
     */
    public String getOverlayName() {
        return switch (this) {
            case RELEASE_VELOCITY -> "Release Vel";
            case REPEAT_VELOCITY -> "Rpt Vel End";
            case REPEAT_VELOCITY_CURVE -> "Rpt Vel Crv";
            case VELOCITY_SPREAD -> "Vel Spread";
            default -> displayName;
        };
    }

    public String getHeaderName() {
        return switch (this) {
            case RECURRENCE -> "Recc";
            case OCCURRENCE -> "Occur";
            case RELEASE_VELOCITY -> "RelVel";
            case VELOCITY_SPREAD -> "VelSprd";
            case REPEAT_CURVE -> "RptCurve";
            case REPEAT_VELOCITY -> "RptVelEnd";
            case REPEAT_VELOCITY_CURVE -> "RptVCurv";
            default -> displayName;
        };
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
    
    /**
     * @return the note value the step encoders edit, null for the note, copy, recurrence and repeat mode
     */
    public NoteValue getNoteValue() {
        return noteValue;
    }
}

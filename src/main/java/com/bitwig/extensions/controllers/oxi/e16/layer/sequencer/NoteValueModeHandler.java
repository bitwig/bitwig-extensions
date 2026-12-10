package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingBipolarState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingFillState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValue;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValueEditor;

/**
 * A mode that edits a {@link NoteValue} of the steps: turning changes the value. For a value with a default a click
 * on a step places a note if it has none, removes the notes if they have the default, otherwise resets them to the
 * default. Without a default pressing places a step. The subclasses add overlays and the presses of their mode.
 */
public class NoteValueModeHandler implements StepModeHandler {
    
    protected final StepModeContext context;
    protected final SequencerMode mode;
    protected final NoteValue noteValue;
    
    public NoteValueModeHandler(final StepModeContext context, final SequencerMode mode) {
        this.context = context;
        this.mode = mode;
        this.noteValue = mode.getNoteValue();
    }
    
    /**
     * @return the handler for the mode of a note value
     */
    public static NoteValueModeHandler create(final StepModeContext context, final SequencerMode mode) {
        return switch (mode.getNoteValue()) {
            case DURATION -> new DurationModeHandler(context, mode);
            case OFFSET -> new OffsetModeHandler(context, mode);
            case VELOCITY -> new VelocityModeHandler(context, mode);
            case CHANCE -> new ChanceModeHandler(context, mode);
            case REPEAT_CURVE, REPEAT_VELOCITY, REPEAT_VELOCITY_CURVE -> new SignedValueModeHandler(context, mode);
            default -> new NoteValueModeHandler(context, mode);
        };
    }
    
    @Override
    public boolean handlesPress() {
        return noteValue.hasDefault();
    }

    @Override
    public boolean placesOnEmptyClick() {
        return noteValue.hasDefault();
    }

    @Override
    public void onPress(final int index, final boolean pressed) {
        if (context.presses().isClickRelease(pressed, index)) {
            onStepClick(index);
        }
    }

    /**
     * Places a note on a step without notes, removes the notes of a step with the default value, otherwise resets
     * the value to the default.
     */
    @Override
    public void onStepClick(final int index) {
        if (!context.hasNotes(index) || context.valueEditor().hasDefaultValue(noteValue, index)) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Resets the value of the note to the default, in the chord grid the click of a slot.
     */
    @Override
    public void onNoteClick(final int index) {
        final double value = context.valueEditor().resetNoteValue(noteValue, index);
        if (!Double.isNaN(value)) {
            showValue(value);
        }
    }
    
    @Override
    public void onTurn(final int index, final int inc) {
        onNoteTurn(index, inc, context.presses().isPressedTurn(index));
    }
    
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        context.valueEditor().changeNoteValue(noteValue, index, inc);
    }
    
    /**
     * Velocity as 1-127, the length in steps, the offset and the bipolar values as signed percent of their range,
     * all others as percent.
     */
    @Override
    public String valueText(final int index) {
        return format(context.valueEditor().getNoteValue(noteValue, index));
    }

    /**
     * Shows the value of the mode in an overlay, formatted like {@link #valueText(int)}.
     */
    protected void showValue(final double value) {
        context.overlay().notifyOverlay(mode.getOverlayName(), format(value));
    }

    private String format(final double value) {
        return switch (noteValue) {
            case VELOCITY -> Long.toString(Math.max(1, Math.round(value * 127)));
            case DURATION -> OverlayText.steps(Math.round(value * NoteValueEditor.MAX_DURATION_STEPS * 100) / 100.0);
            case OFFSET, TIMBRE, REPEAT_CURVE, REPEAT_VELOCITY, REPEAT_VELOCITY_CURVE ->
                OverlayText.signedPercent(value);
            default -> OverlayText.percent(value);
        };
    }
    
    /**
     * Offset and the signed values are shown as bipolar ring, all others fill the ring up to the value, at half
     * brightness except on the playing step.
     */
    @Override
    public InternalHardwareLightState light(final int index) {
        final boolean hasNotes = context.hasNotes(index);
        final OxiRgbColor background = context.stepLight(index);
        final double value = context.valueEditor().getNoteValue(noteValue, index);
        return switch (noteValue) {
            // Offset goes from -1/2 to almost 1/2 step
            case OFFSET -> new OxiRingBipolarState(background, mode.getColor(), hasNotes ? value * 2 : Double.NaN);
            case TIMBRE, REPEAT_CURVE, REPEAT_VELOCITY, REPEAT_VELOCITY_CURVE ->
                new OxiRingBipolarState(background, mode.getColor(), hasNotes ? value : Double.NaN);
            default -> new OxiRingFillState(background, context.valueColor(index, mode.getColor()),
                hasNotes ? value : -1);
        };
    }
}

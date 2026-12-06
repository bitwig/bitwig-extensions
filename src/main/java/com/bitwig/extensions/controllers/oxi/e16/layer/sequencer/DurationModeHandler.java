package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;

/**
 * Duration mode: turning changes the duration in quarter steps, turning while pressed in 1/32 steps. The last
 * duration dialed is the length of the notes placed afterwards. A click on a step:
 * <ul>
 * <li>without notes places a note of that length,</li>
 * <li>with notes of one step length removes them,</li>
 * <li>with notes of another length sets it to one step, and notes placed afterwards are one step long again.</li>
 * </ul>
 */
public class DurationModeHandler extends NoteValueModeHandler {

    /** Length of placed notes in steps until another duration is dialed, one step of the grid. */
    static final double DEFAULT_STEP_LENGTH = 1.0;

    public DurationModeHandler(final StepModeContext context, final SequencerMode mode) {
        super(context, mode);
    }

    @Override
    public boolean handlesPress() {
        return true;
    }

    @Override
    public boolean placesOnEmptyClick() {
        return true;
    }

    @Override
    public void onPress(final int index, final boolean pressed) {
        if (context.presses().isClickRelease(pressed, index)) {
            onStepClick(index);
        }
    }

    @Override
    public void onStepClick(final int index) {
        if (!context.hasNotes(index)) {
            context.placeStep(index);
            show(context.sequencer().getInputStepLength());
        } else if (context.valueEditor().hasGridDuration(index)) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Sets the duration of the note to one step, in the chord grid the click of a slot. Notes placed afterwards are
     * one step long again, like the duration dialed last.
     */
    @Override
    public void onNoteClick(final int index) {
        if (context.valueEditor().resetDuration(index)) {
            context.sequencer().setInputStepLength(DEFAULT_STEP_LENGTH);
            show(DEFAULT_STEP_LENGTH);
        }
    }

    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final double steps = context.valueEditor().changeDuration(index, inc, pressed);
        if (steps > 0) {
            context.sequencer().setInputStepLength(steps);
            show(steps);
        }
    }

    /**
     * Shows the duration as number of steps of the grid resolution, e.g. "2.25 x 1/16".
     */
    private void show(final double steps) {
        if (steps > 0) {
            context.overlay().notifyOverlay("Length",
                OverlayText.duration(steps, context.sequencer().getGridValue().getDisplayValue()));
        }
    }
}

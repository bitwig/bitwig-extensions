package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;

/**
 * Offset mode: turning moves the notes before or after the grid position. A click on a step:
 * <ul>
 * <li>without notes places a note,</li>
 * <li>with notes on the grid position removes them,</li>
 * <li>with moved notes puts them back on the grid position.</li>
 * </ul>
 */
public class OffsetModeHandler extends NoteValueModeHandler {

    public OffsetModeHandler(final StepModeContext context, final SequencerMode mode) {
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
        if (!context.hasNotes(index) || !context.valueEditor().hasOffset(index)) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Puts the note back on the grid position, in the chord grid the click of a slot.
     */
    @Override
    public void onNoteClick(final int index) {
        context.valueEditor().resetOffset(index);
    }
}

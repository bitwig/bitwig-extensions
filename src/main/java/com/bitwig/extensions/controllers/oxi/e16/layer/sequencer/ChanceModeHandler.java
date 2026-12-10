package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValue;

/**
 * Chance (random) mode: turning changes the chance in 5% increments, turning while pressed in 1% increments. A click
 * on a step places a note if it has none, removes the notes if their chance is 100%, otherwise sets it to 100%.
 */
public class ChanceModeHandler extends NoteValueModeHandler {
    
    public ChanceModeHandler(final StepModeContext context, final SequencerMode mode) {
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

    /**
     * Places a note on a step without notes, removes the notes of a step with a chance of 100%, otherwise sets the
     * chance to 100%.
     */
    @Override
    public void onStepClick(final int index) {
        if (!context.hasNotes(index) || context.valueEditor().hasFullChance(index)) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Toggles the chance of the note between 100% and 0%, in the chord grid the click of a slot, which can't remove
     * the note.
     */
    @Override
    public void onNoteClick(final int index) {
        show(index, context.valueEditor().toggleChance(index));
    }
    
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final int resolution = pressed ? 100 : NoteValue.CHANCE.getIncrements();
        show(index, context.valueEditor().changeNoteValue(NoteValue.CHANCE, index, inc, resolution));
    }
    
    /**
     * Shows the step number within the clip, the note of the step and the new chance in percent.
     */
    private void show(final int index, final double chance) {
        if (!Double.isNaN(chance)) {
            context.overlay().notifyOverlay(context.stepTitle("Chance", index),
                "%s %s".formatted(context.sequencer().getStepLabel(index), OverlayText.percent(chance)));
        }
    }
}

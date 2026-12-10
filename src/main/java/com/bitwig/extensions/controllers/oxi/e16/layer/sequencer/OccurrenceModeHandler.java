package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.NoteOccurrence;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingPositionState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteSettings;

/**
 * Occurrence mode: turning steps through the occurrence conditions of a step. A click on a step places a note if it
 * has none, removes the notes if their condition is Always, otherwise sets it back to Always.
 */
public class OccurrenceModeHandler implements StepModeHandler {
    
    private final StepModeContext context;
    private final NoteSettings settings;
    
    public OccurrenceModeHandler(final StepModeContext context) {
        this.context = context;
        this.settings = context.noteSettings();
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
     * Places a note on a step without notes, removes the notes of a step with the condition Always, otherwise sets
     * the condition back to Always.
     */
    @Override
    public void onStepClick(final int index) {
        if (!context.hasNotes(index) || settings.getOccurrence(index) == NoteOccurrence.ALWAYS) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Sets the condition of the note back to Always, in the chord grid the click of a slot.
     */
    @Override
    public void onNoteClick(final int index) {
        if (settings.resetOccurrence(index)) {
            context.sequencer().setNewNoteSetting(null);
            show(index, NoteOccurrence.ALWAYS);
        }
    }

    /**
     * Notes placed in this mode get the condition last dialed. Leaving the mode forgets it.
     */
    @Override
    public void exit() {
        context.sequencer().setNewNoteSetting(null);
    }
    
    @Override
    public void onTurn(final int index, final int inc) {
        // Marks the turn even if nothing changes, so the release is no click that resets the occurrence
        onNoteTurn(index, inc, context.presses().isPressedTurn(index));
    }
    
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final NoteOccurrence occurrence = settings.changeOccurrence(index, inc);
        if (occurrence != null) {
            context.sequencer().setNewNoteSetting(NoteSettings.occurrenceFor(occurrence));
            show(index, occurrence);
        }
    }
    
    /**
     * One point on the ring marks the occurrence, no point for a step without notes.
     */
    @Override
    public InternalHardwareLightState light(final int index) {
        final NoteOccurrence occurrence = settings.getOccurrence(index);
        final double position =
            occurrence == null ? -1 : (double) occurrence.ordinal() / NoteOccurrence.values().length;
        return new OxiRingPositionState(context.stepLight(index), SequencerMode.OCCURRENCE.getColor(), position);
    }
    
    @Override
    public String valueText(final int index) {
        final NoteOccurrence occurrence = settings.getOccurrence(index);
        return occurrence == null ? "" : OverlayText.occurrenceShort(occurrence);
    }
    
    private void show(final int index, final NoteOccurrence occurrence) {
        context.overlay().notifyOverlay(context.stepTitle("Occurrence", index), OverlayText.occurrence(occurrence));
    }
}

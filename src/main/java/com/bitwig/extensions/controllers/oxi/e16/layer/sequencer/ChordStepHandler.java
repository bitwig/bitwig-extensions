package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;

/**
 * Adds the chord grid to a mode other than Note and Copy. In the melody and lane sequencer the mode works as its
 * handler does. In the chord sequencer holding a step with notes opens the chord grid with the values of the mode
 * for each note, a click on a step places or removes notes in the modes that place them on press, the other modes
 * do what their click does.
 */
public class ChordStepHandler implements StepModeHandler {
    
    private final StepModeContext context;
    private final StepModeHandler handler;
    private final ChordGrid chordGrid;
    
    public ChordStepHandler(final StepModeContext context, final StepModeHandler handler, final ChordGrid chordGrid) {
        this.context = context;
        this.handler = handler;
        this.chordGrid = chordGrid;
    }
    
    @Override
    public void onPress(final int index, final boolean pressed) {
        if (context.isChord()) {
            chordGrid.onStepPress(index, pressed, handler, this::clickStep);
        } else if (handler.handlesPress()) {
            handler.onPress(index, pressed);
        } else if (pressed) {
            context.placeStep(index);
        }
    }
    
    /**
     * A click on a step of the chord sequencer: the click of the mode, or in the modes that place notes the last
     * edited chord on an empty step.
     */
    private void clickStep(final int index) {
        if (handler.handlesPress() && handler.placesOnEmptyClick() && !context.hasNotes(index)) {
            chordGrid.toggleChord(index);
        } else if (handler.handlesPress()) {
            handler.onStepClick(index);
        } else {
            chordGrid.toggleChord(index);
        }
    }
    
    /**
     * While the chord grid is open the steps do nothing.
     */
    @Override
    public void onTurn(final int index, final int inc) {
        if (!chordGrid.isOpen()) {
            handler.onTurn(index, inc);
        }
    }
    
    @Override
    public InternalHardwareLightState light(final int index) {
        return handler.light(index);
    }
    
    @Override
    public void bindSlots(final OxiEncoder encoder, final int index) {
        handler.bindSlots(encoder, index);
    }
    
    @Override
    public void reset() {
        handler.reset();
        chordGrid.reset();
    }
    
    @Override
    public void exit() {
        handler.exit();
    }
}

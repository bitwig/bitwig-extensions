package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.framework.Layer;

/**
 * What the 16 step encoders do in one sequencer mode: pressing, turning and the ring light of each step.
 */
public interface StepModeHandler {
    
    /**
     * Binds a step encoder in the layer of the mode.
     */
    default void bind(final OxiEncoder encoder, final int index, final Layer layer) {
        if (handlesPress()) {
            encoder.getPushButton().bindIsPressed(layer, pressed -> onPress(index, pressed));
        }
        encoder.bindIncrement(layer, inc -> onTurn(index, inc));
        encoder.bindLight(layer, () -> light(index));
        bindSlots(encoder, index);
    }

    /**
     * Binds the encoder in the layers of an editor that uses the encoders of the other half while a step is held,
     * e.g. the recurrence slots.
     */
    default void bindSlots(final OxiEncoder encoder, final int index) {
    }

    /**
     * Turning the slot of a note in the chord grid, called while the edits of the step only affect that note, see
     * {@link com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer#forNote}.
     *
     * @param pressed true if the slot encoder is pressed while turning
     */
    default void onNoteTurn(final int index, final int inc, final boolean pressed) {
    }

    /**
     * A click on the slot of a note in the chord grid, or on a step of the chord sequencer in a mode that does not
     * place notes. Does what a click on a step does in the mode.
     */
    default void onNoteClick(final int index) {
    }

    /**
     * A click on a step in a mode that handles presses. Does what {@link #onNoteClick(int)} does unless the mode
     * works differently on the step than on a note of a chord.
     */
    default void onStepClick(final int index) {
        onNoteClick(index);
    }

    /**
     * @return true if a click on a step without notes places notes in this mode, the chord sequencer then places its
     * chord
     */
    default boolean placesOnEmptyClick() {
        return false;
    }

    /**
     * @return the value of the step in the mode for the chord grid, at most 5 characters, empty if the mode shows
     * none
     */
    default String valueText(final int index) {
        return "";
    }
    
    /**
     * @return true if the mode handles the presses of the step encoders, otherwise a press places a step
     */
    default boolean handlesPress() {
        return true;
    }
    
    default void onPress(final int index, final boolean pressed) {
    }
    
    void onTurn(int index, int inc);
    
    InternalHardwareLightState light(int index);
    
    /**
     * Ends an edit in progress, called when shift is pressed, the mode changes or the sequencer is left.
     */
    default void reset() {
    }
    
    /**
     * Called when another mode gets selected, after {@link #reset()}.
     */
    default void exit() {
    }
}

package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;

/**
 * Modes of the bipolar repeat values (repeat curve, repeat velocity end and curve): turning changes the value of
 * the step, shown as signed percent. A click resets the value to 0, see {@link NoteValueModeHandler}.
 */
public class SignedValueModeHandler extends NoteValueModeHandler {
    
    public SignedValueModeHandler(final StepModeContext context, final SequencerMode mode) {
        super(context, mode);
    }
    
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final double value = context.valueEditor().changeNoteValue(noteValue, index, inc);
        if (!Double.isNaN(value)) {
            showValue(value);
        }
    }
}

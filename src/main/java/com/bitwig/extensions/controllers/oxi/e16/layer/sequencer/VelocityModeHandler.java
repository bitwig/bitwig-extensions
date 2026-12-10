package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;

/**
 * Velocity mode: turning changes the velocity of the step, the velocity is remembered for the steps placed
 * afterwards. Turning an empty step only changes the velocity of new steps.
 */
public class VelocityModeHandler extends NoteValueModeHandler {
    
    public VelocityModeHandler(final StepModeContext context, final SequencerMode mode) {
        super(context, mode);
    }
    
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final int velocity = context.valueEditor().changeVelocity(index, inc);
        if (velocity != -1) {
            context.overlay().notifyOverlay("Velocity", Integer.toString(velocity));
        }
    }
}

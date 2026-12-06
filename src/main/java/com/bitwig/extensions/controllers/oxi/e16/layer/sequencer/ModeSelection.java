package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.Arrays;

import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;

/**
 * The current sequencer mode and the modes offered by the mode encoders of the shift layer.
 * <p>
 * Each mode encoder offers one or more modes and shows one of them. Pressing selects the shown mode, pressing the
 * encoder of the current mode shows its next mode. The shown mode of an encoder follows the current mode if the
 * encoder offers it.
 */
public class ModeSelection {

    /**
     * The modes of the mode encoders, encoders 9-16 of the shift layer.
     */
    private static final SequencerMode[][] ENCODER_MODES = {
        {SequencerMode.RANDOM},
        {SequencerMode.REPEAT, SequencerMode.REPEAT_CURVE, SequencerMode.REPEAT_VELOCITY,
            SequencerMode.REPEAT_VELOCITY_CURVE},
        {SequencerMode.RECURRENCE, SequencerMode.OCCURRENCE},
        {SequencerMode.TIMBRE, SequencerMode.PRESSURE},
        // Copy mode is hidden for now, its handler stays: {SequencerMode.NOTE, SequencerMode.COPY}
        {SequencerMode.NOTE},
        {SequencerMode.DURATION},
        {SequencerMode.OFFSET},
        {SequencerMode.VELOCITY, SequencerMode.VELOCITY_SPREAD, SequencerMode.RELEASE_VELOCITY}
    };

    /**
     * Per mode encoder: index of the shown mode in {@link #ENCODER_MODES}.
     */
    private final int[] shown = new int[ENCODER_MODES.length];
    private SequencerMode mode = SequencerMode.NOTE;

    /**
     * @return number of mode encoders
     */
    public int size() {
        return ENCODER_MODES.length;
    }

    public SequencerMode getMode() {
        return mode;
    }

    /**
     * @return the mode the encoder currently shows
     */
    public SequencerMode getShown(final int encoder) {
        return ENCODER_MODES[encoder][shown[encoder]];
    }

    /**
     * Pressing an encoder selects its shown mode. If that mode is already selected, the next mode of the encoder is
     * shown instead, after the last one the first.
     *
     * @return the mode to select
     */
    public SequencerMode press(final int encoder) {
        final SequencerMode[] modes = ENCODER_MODES[encoder];
        if (getShown(encoder) == mode && modes.length > 1) {
            shown[encoder] = (shown[encoder] + 1) % modes.length;
        }
        return getShown(encoder);
    }

    /**
     * Makes the mode the current mode, the encoder offering it shows it.
     *
     * @return true if the mode changed
     */
    public boolean select(final SequencerMode newMode) {
        if (newMode == mode) {
            return false;
        }
        mode = newMode;
        for (int i = 0; i < ENCODER_MODES.length; i++) {
            final int option = Arrays.asList(ENCODER_MODES[i]).indexOf(mode);
            if (option != -1) {
                shown[i] = option;
            }
        }
        return true;
    }
}

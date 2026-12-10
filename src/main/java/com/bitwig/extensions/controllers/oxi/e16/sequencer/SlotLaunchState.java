package com.bitwig.extensions.controllers.oxi.e16.sequencer;

/**
 * The state of the focused clip launcher slot, as the clip launcher shows it.
 */
public enum SlotLaunchState {
    /** The slot holds no clip. */
    EMPTY,
    /** A clip that is not playing. */
    IDLE,
    /** Launch is queued. */
    QUEUED,
    /** The clip plays, its stop is queued. */
    STOP_QUEUED,
    /** The clip plays, the track is queued to stop. */
    STOPPING,
    PLAYING,
    /** Recording is queued. */
    RECORD_QUEUED,
    RECORDING;

    /**
     * @return true if pressing stops the track instead of launching the slot
     */
    public boolean isRunning() {
        return this == PLAYING || this == STOP_QUEUED || this == STOPPING || this == RECORDING;
    }
}

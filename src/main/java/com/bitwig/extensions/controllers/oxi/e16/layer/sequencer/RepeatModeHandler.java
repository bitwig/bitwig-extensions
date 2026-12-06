package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingDirectionalFillState;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingPatternState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteSettings;

/**
 * Repeat mode: turning changes the repeats of a step, see {@link NoteSettings#repeatValue}. A click on a step places
 * a note if it has none, removes the notes if they have no repeats, otherwise turns the repeats off.
 */
public class RepeatModeHandler implements StepModeHandler {
    
    /** Hits or rate at which the ring is full. */
    private static final int RING_FULL = 16;
    /** Ring color of the rates, the hits use the mode color. */
    private static final OxiRgbColor RATE_COLOR = OxiRgbColor.PALE_YELLOW;
    /** Ring color of the rates below 1/{@link #RING_FULL}, the hits above use crimson. */
    private static final OxiRgbColor RATE_BEYOND_COLOR = OxiRgbColor.CRIMSON_ROSE;

    private final StepModeContext context;
    private final NoteSettings settings;
    
    public RepeatModeHandler(final StepModeContext context) {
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
     * Places a note on a step without notes, removes the notes of a step without repeats, otherwise turns the repeats
     * off.
     */
    @Override
    public void onStepClick(final int index) {
        if (!context.hasNotes(index) || settings.getRepeatValue(index) == 0) {
            context.placeStep(index);
        } else {
            onNoteClick(index);
        }
    }

    /**
     * Turns the repeats of the note off, in the chord grid the click of a slot.
     */
    @Override
    public void onNoteClick(final int index) {
        if (settings.resetRepeats(index)) {
            show(index, 0);
        }
    }

    /**
     * Turning right adds hits, turning left from no repeats goes to the rates, 1/2, 1/3 and so on. Turning while
     * pressed changes in bigger steps.
     */
    @Override
    public void onTurn(final int index, final int inc) {
        // Marks the turn even if nothing changes, so the release is no click that resets the repeats
        onNoteTurn(index, inc, context.presses().isPressedTurn(index));
    }

    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        settings.changeRepeatValue(index, inc, pressed).ifPresent(value -> show(index, value));
    }

    @Override
    public String valueText(final int index) {
        return NoteSettings.repeatText(settings.getRepeatValue(index));
    }

    /**
     * The ring fills half of the ring from the top, one LED for two hits or two steps of the rate: the hits clockwise
     * in the mode color, full at {@link #RING_FULL}, the rates counterclockwise in pale yellow, full at
     * 1/{@link #RING_FULL}. Beyond that the half is crimson, a more bluish crimson for the rates. A note without repeats lights one LED clockwise.
     */
    @Override
    public InternalHardwareLightState light(final int index) {
        final OxiRgbColor background = context.stepLight(index);
        if (!context.hasNotes(index)) {
            return new OxiRingDirectionalFillState(background, SequencerMode.REPEAT.getColor(), 0);
        }
        final int value = settings.getRepeatValue(index);
        // The hits, or the denominator of the rate, -1 being 1/2
        final int amount = value < 0 ? 1 - value : value + 1;
        final int half = OxiRingPatternState.RING_LEDS / 2;
        final int leds = Math.min(half, Math.ceilDiv(amount * half, RING_FULL)) * (value < 0 ? -1 : 1);
        final OxiRgbColor color = value < 0
            ? (amount > RING_FULL ? RATE_BEYOND_COLOR : RATE_COLOR)
            : (amount > RING_FULL ? OxiRgbColor.CRIMSON : SequencerMode.REPEAT.getColor());
        return new OxiRingDirectionalFillState(background, color, leds);
    }

    /**
     * Shows the step number within the clip, the note of the step and the repeats, e.g. "C3 4x".
     */
    private void show(final int index, final int value) {
        context.overlay().notifyOverlay(context.stepTitle("Repeat", index),
            "%s %s".formatted(context.sequencer().getStepLabel(index), NoteSettings.repeatText(value)));
    }
}

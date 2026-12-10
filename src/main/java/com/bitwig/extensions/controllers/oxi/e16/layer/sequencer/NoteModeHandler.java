package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.Arrays;
import java.util.List;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingNoteState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;

/**
 * Note mode: a click places or removes a step, turning transposes it. The ring shows the pitch classes of the step.
 * <p>
 * In a melody a step with notes held for {@link #COPY_SOURCE_TIME} ms is a copy source like in copy mode: the
 * steps pressed while it is held get a copy of its notes.
 */
public class NoteModeHandler implements StepModeHandler {
    
    /**
     * Time in ms a step has to be held before pressing another step copies it, so that two quick clicks that
     * overlap still place two steps.
     */
    public static final long COPY_SOURCE_TIME = 150;
    
    private final StepModeContext context;
    private final StepNavigation navigation;
    /**
     * Takes over the presses of the steps in the chord sequencer.
     */
    private final ChordGrid chordGrid;
    /**
     * Step held first, a copy source if it has notes, -1 if none.
     */
    private int heldStep = -1;
    /**
     * Per step: a copy was made with it as source or target, so its release is no click.
     */
    private final boolean[] ignoreRelease = new boolean[16];
    
    public NoteModeHandler(final StepModeContext context, final StepNavigation navigation, final ChordGrid chordGrid) {
        this.context = context;
        this.navigation = navigation;
        this.chordGrid = chordGrid;
    }

    /**
     * A step is only placed on a click. Pressing a step while a copy source is held copies it there instead. In the
     * chord sequencer holding a step opens the chord grid.
     */
    @Override
    public void onPress(final int index, final boolean pressed) {
        if (context.isChord()) {
            chordGrid.onStepPress(index, pressed);
            return;
        }
        if (pressed) {
            ignoreRelease[index] = false;
            if (heldStep == -1) {
                heldStep = index;
            } else if (heldStep != index && copyHeldStep(index)) {
                ignoreRelease[index] = true;
                ignoreRelease[heldStep] = true;
            }
        } else if (index == heldStep) {
            heldStep = -1;
        }
        final boolean click = context.presses().isClickRelease(pressed, index);
        if (!pressed && ignoreRelease[index]) {
            ignoreRelease[index] = false;
        } else if (click) {
            context.placeStep(index);
        }
    }
    
    /**
     * Copies the held step to the given step, the notes as they are now, after a transpose while held.
     *
     * @return true if the held step is a copy source
     */
    private boolean copyHeldStep(final int index) {
        if (!isCopySource(heldStep, context.presses().pressedTime(heldStep))) {
            return false;
        }
        final OxiSequencer sequencer = context.sequencer();
        if (sequencer.pasteStep(sequencer.copyOf(heldStep), index)) {
            context.overlay().notifyOverlay("Copy", "Step %d to %d".formatted(
                sequencer.getClipStepNumber(heldStep), sequencer.getClipStepNumber(index)));
        }
        return true;
    }
    
    private boolean isCopySource(final int index, final long heldTime) {
        return index == heldStep && !context.isLane() && !context.isChord() && heldTime >= COPY_SOURCE_TIME
            && context.sequencer().getLowestKey(index) != -1;
    }
    
    /**
     * Turning transposes in the scale, turning while pressed by octaves. A chord shows its notes in the overlay.
     * A lane does not transpose, the note would leave the lane, it only navigates. While a chord grid is open the
     * steps do nothing.
     */
    @Override
    public void onTurn(final int index, final int inc) {
        final boolean pressed = context.presses().isPressedTurn(index);
        if (chordGrid.isOpen()) {
            chordGrid.turnQuality(index, inc);
            return;
        }
        if (context.isLane()) {
            navigation.turn(index, inc);
            return;
        }
        final OxiSequencer sequencer = context.sequencer();
        final List<Integer> oldKeys = sequencer.getKeys(index);
        final List<Integer> newKeys = pressed ? sequencer.transposeOctave(index, inc) : sequencer.transpose(index, inc);
        final List<Integer> keys = newKeys.isEmpty() ? oldKeys : newKeys;
        if (!keys.isEmpty()) {
            context.focusNote().set(keys.get(0));
        }
        if (oldKeys.size() > 1) {
            context.overlay().notifyOverlay(OverlayText.namedChord(keys, context.scale().usesFlats()));
        }
    }
    
    /**
     * Like in copy mode the ring of a held copy source blinks, but not while it is turned to transpose it.
     */
    @Override
    public InternalHardwareLightState light(final int index) {
        final boolean bright = isCopySource(index, context.presses().heldTime(index))
            && context.ping().getAsInt() % 4 < 2;
        return new OxiRingNoteState(context.stepLight(index),
            bright ? OxiRgbColor.WHITE : SequencerMode.NOTE.getColor(), context.pitchClassMask(index));
    }
    
    @Override
    public void reset() {
        heldStep = -1;
        Arrays.fill(ignoreRelease, false);
        chordGrid.reset();
    }
}

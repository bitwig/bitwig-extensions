package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingNoteState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.StepCopy;

/**
 * Copy mode: the first held step with notes is the source, the steps pressed while it is held get a copy of its
 * notes.
 * <p>
 * Holding a step with notes for {@link #BUFFER_HOLD_TIME} ms without pressing another step puts a copy of it into
 * the buffer, holding an empty step that long clears the buffer. While the buffer is full a click on a step pastes
 * it there. The buffer is kept across pages, clips and tracks until another mode gets selected.
 * <p>
 * Turning only navigates, see {@link StepNavigation}.
 */
public class CopyModeHandler implements StepModeHandler {

    /**
     * Time in ms a step has to be held to fill or clear the buffer.
     */
    public static final long BUFFER_HOLD_TIME = 500;

    /**
     * A step within a clip, to find a copied step again after scrolling or selecting another clip.
     *
     * @param clipVersion see {@link OxiSequencer#getClipVersion()}
     * @param stepNumber  number of the step within the clip
     */
    private record StepPosition(int clipVersion, int stepNumber) {
    }

    private final StepModeContext context;
    private final StepNavigation navigation;
    private final Runnable bufferListener;
    /**
     * Step held first, the source of a copy, -1 if none.
     */
    private int heldStep = -1;
    /**
     * Notes of the held step, null if it is empty.
     */
    private StepCopy heldCopy;
    private StepPosition heldPosition;
    /**
     * True if another step was pressed while the held step is held.
     */
    private boolean otherPressed;
    /**
     * Per step: pressed while another step was held, so its release does nothing.
     */
    private final boolean[] ignoreRelease = new boolean[16];
    private StepCopy buffer;
    private StepPosition bufferPosition;

    /**
     * @param bufferListener notified when the buffer gets filled or cleared
     */
    public CopyModeHandler(final StepModeContext context, final StepNavigation navigation,
        final Runnable bufferListener) {
        this.context = context;
        this.navigation = navigation;
        this.bufferListener = bufferListener;
    }

    @Override
    public void onPress(final int index, final boolean pressed) {
        if (pressed) {
            handlePress(index);
        } else {
            handleRelease(index);
        }
    }

    /**
     * The first held step with notes is the source, a press while it is held copies it to the pressed step. An
     * empty held step gives way to the next step pressed.
     */
    private void handlePress(final int index) {
        context.presses().isClickRelease(true, index);
        ignoreRelease[index] = false;
        if (heldStep != -1 && heldStep != index) {
            otherPressed = true;
            if (heldCopy != null) {
                ignoreRelease[index] = true;
                copyHeldStep(index);
                return;
            }
            ignoreRelease[heldStep] = true;
        }
        final OxiSequencer sequencer = context.sequencer();
        heldStep = index;
        heldCopy = sequencer.copyOf(index);
        heldPosition = position(index);
        otherPressed = false;
    }

    private void copyHeldStep(final int index) {
        final OxiSequencer sequencer = context.sequencer();
        if (sequencer.pasteStep(heldCopy, index)) {
            context.overlay().notifyOverlay("Copy", "Step %d to %d".formatted(
                heldPosition.stepNumber(), sequencer.getClipStepNumber(index)));
        }
    }

    /**
     * A long hold of the held step fills or clears the buffer, a click pastes the buffer.
     */
    private void handleRelease(final int index) {
        final long heldTime = context.presses().heldTime(index);
        final boolean click = context.presses().isClickRelease(false, index);
        if (ignoreRelease[index]) {
            ignoreRelease[index] = false;
            return;
        }
        if (index != heldStep) {
            return;
        }
        final boolean wasSource = otherPressed;
        final StepCopy copy = heldCopy;
        final StepPosition copyPosition = heldPosition;
        forgetHeldStep();
        if (wasSource) {
            return;
        }
        if (heldTime >= BUFFER_HOLD_TIME) {
            if (copy != null) {
                fillBuffer(copy, copyPosition);
            } else if (buffer != null) {
                clearBuffer();
                context.overlay().notifyOverlay("Buffer", "Cleared");
            }
        } else if (click && buffer != null && context.sequencer().pasteStep(buffer, index)) {
            context.overlay().notifyOverlay("Paste", "Step %d".formatted(context.sequencer().getClipStepNumber(index)));
        }
    }

    private void fillBuffer(final StepCopy copy, final StepPosition position) {
        buffer = copy;
        bufferPosition = position;
        final List<String> rows = new ArrayList<>(List.of("Copied to buffer"));
        rows.addAll(List.of(OverlayText.chord(copy.getKeys())));
        context.overlay().notifyOverlay(rows.toArray(String[]::new));
        bufferListener.run();
    }

    private void clearBuffer() {
        buffer = null;
        bufferPosition = null;
        bufferListener.run();
    }

    /**
     * @return the notes in the buffer for the screen, e.g. "C3 E3+2", null if the buffer is empty
     */
    public String getBufferLabel() {
        if (buffer == null) {
            return null;
        }
        final List<Integer> keys = buffer.getKeys();
        return keys.size() == 1 && context.isLane()
            ? context.drumPadNames().getLabel(keys.get(0), 6)
            : OverlayText.chordShort(keys);
    }

    private StepPosition position(final int index) {
        final OxiSequencer sequencer = context.sequencer();
        return new StepPosition(sequencer.getClipVersion(), sequencer.getClipStepNumber(index));
    }

    @Override
    public void onTurn(final int index, final int inc) {
        context.presses().isPressedTurn(index);
        navigation.turn(index, inc);
    }

    /**
     * Like the note ring, the rings of the source step and of the step in the buffer blink. Once a step is held long
     * enough to fill the buffer its ring lights up in the color of the mode.
     */
    @Override
    public InternalHardwareLightState light(final int index) {
        final int mask = context.pitchClassMask(index);
        if (index == heldStep && heldCopy != null && !otherPressed
            && context.presses().heldTime(index) >= BUFFER_HOLD_TIME) {
            return new OxiRingNoteState(SequencerMode.COPY.getColor(), OxiRgbColor.WHITE, mask);
        }
        final StepPosition stepPosition = position(index);
        final boolean source = heldCopy != null && stepPosition.equals(heldPosition)
            || buffer != null && stepPosition.equals(bufferPosition);
        final boolean bright = source && context.ping().getAsInt() % 4 < 2;
        return new OxiRingNoteState(context.stepLight(index),
            bright ? OxiRgbColor.WHITE : SequencerMode.COPY.getColor(), mask);
    }

    private void forgetHeldStep() {
        heldStep = -1;
        heldCopy = null;
        heldPosition = null;
        otherPressed = false;
    }

    /**
     * Forgets the held steps, the buffer is kept.
     */
    @Override
    public void reset() {
        forgetHeldStep();
        Arrays.fill(ignoreRelease, false);
    }

    /**
     * Leaving the mode clears the buffer.
     */
    @Override
    public void exit() {
        if (buffer != null) {
            clearBuffer();
        }
    }
}

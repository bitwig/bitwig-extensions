package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.function.IntSupplier;

import com.bitwig.extensions.controllers.oxi.e16.DrumPadNames;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerType;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteSettings;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteValueEditor;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.StepState;
import com.bitwig.extensions.framework.values.BasicIntegerValue;
import com.bitwig.extensions.framework.values.ValueObject;

/**
 * What the {@link StepModeHandler}s share: the sequencer and its parts, the overlay, the press tracking of the step
 * encoders and the focus note.
 *
 * @param focusNote     key of new notes: the lowest note of the step last pressed or transposed
 * @param sequencerType melody, lane or chord sequencer, a lane only shows and edits the focus note
 * @param ping          counter that drives blinking
 */
public record StepModeContext(OxiSequencer sequencer, NoteValueEditor valueEditor, NoteSettings noteSettings,
                              SequencerScale scale, ScreenOverlay overlay, StepPressTracker presses,
                              DrumPadNames drumPadNames, BasicIntegerValue focusNote,
                              ValueObject<SequencerType> sequencerType, IntSupplier ping) {
    
    /**
     * Maximum length of a drum pad name in an overlay.
     */
    public static final int OVERLAY_PAD_LENGTH = 12;
    
    /**
     * @return the background light of a step: off outside the loop and for empty steps, white for the playing
     * step, dim white for steps with notes
     */
    public OxiRgbColor stepLight(final int index) {
        return switch (sequencer.getStepState(index)) {
            case OUT_PATTERN, EMPTY -> OxiRgbColor.OFF;
            case NOTE, SELECTED -> OxiRgbColor.WHITE_DIM;
            case RUN, RUN_NOTE -> OxiRgbColor.WHITE;
            case DURATION -> OxiRgbColor.SUSTAIN_DIM;
        };
    }
    
    /**
     * @return true if the step is the one currently playing
     */
    public boolean isRunning(final int index) {
        final StepState state = sequencer.getStepState(index);
        return state == StepState.RUN || state == StepState.RUN_NOTE;
    }
    
    /**
     * The color of a value that can fill the whole ring and so hide the background that marks the playing step:
     * half as bright, the full color on the playing step.
     */
    public OxiRgbColor valueColor(final int index, final OxiRgbColor color) {
        return isRunning(index) ? color : color.half();
    }
    
    /**
     * @return true if the step has notes
     */
    public boolean hasNotes(final int index) {
        final StepState state = sequencer.getStepState(index);
        return state == StepState.NOTE || state == StepState.RUN_NOTE;
    }
    
    /**
     * @return the pitch classes of the notes of the step, none outside the loop
     */
    public int pitchClassMask(final int index) {
        return sequencer.getStepState(index) != StepState.OUT_PATTERN ? sequencer.getPitchClassMask(index) : 0;
    }
    
    /**
     * Toggles the focus note on the step. A step with notes first makes its lowest note the focus note, so pressing
     * it removes its notes.
     */
    public void placeStep(final int index) {
        final int lowestKey = sequencer.getLowestKey(index);
        if (lowestKey != -1) {
            focusNote.set(lowestKey);
        }
        sequencer.toggleStep(focusNote.get(), index);
    }
    
    /**
     * Sets the focus note and shows it, nothing happens if it is already the focus note.
     */
    public void changeFocusNote(final int key) {
        if (key != focusNote.get()) {
            focusNote.set(key);
            overlay.notifyOverlay("Focus Note", drumPadNames.getLabel(key, OVERLAY_PAD_LENGTH));
        }
    }
    
    public boolean isLane() {
        return sequencerType.get() == SequencerType.LANE;
    }

    public boolean isChord() {
        return sequencerType.get() == SequencerType.CHORD;
    }
    
    /**
     * @return title for an overlay about a step, e.g. "Chance Step 5" with the step number within the clip
     */
    public String stepTitle(final String name, final int index) {
        return "%s Step %d".formatted(name, sequencer.getClipStepNumber(index));
    }
}

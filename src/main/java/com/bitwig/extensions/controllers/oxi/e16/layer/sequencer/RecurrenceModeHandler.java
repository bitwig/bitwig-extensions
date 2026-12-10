package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingRecurrenceState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.NoteSettings;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;

/**
 * Recurrence mode: turning a step steps through the recurrence masks of its length. Holding a step with notes shows
 * its recurrence slots on the other half of the encoders, pressing one toggles the slot, turning the first slot
 * changes the length. Only one step can be edited at a time.
 */
public class RecurrenceModeHandler implements StepModeHandler {
    
    private final StepModeContext context;
    private final NoteSettings settings;
    /**
     * Recurrence slots on encoders 1-8, while a step of the lower half is held.
     */
    private final Layer topLayer;
    /**
     * Recurrence slots on encoders 9-16, while a step of the upper half is held.
     */
    private final Layer bottomLayer;
    /**
     * Step whose recurrence slots are edited, -1 if none.
     */
    private int editStep = -1;
    /**
     * Per step: true if it was pressed while another step was held, its release does nothing.
     */
    private final boolean[] ignored = new boolean[OxiRingRecurrenceState.SLOTS * 2];

    /**
     * Creates the slot layers, which override the layer of the mode if they are created after it.
     */
    public RecurrenceModeHandler(final StepModeContext context, final Layers layers) {
        this.context = context;
        this.settings = context.noteSettings();
        topLayer = new Layer(layers, "RECURRENCE_TOP");
        bottomLayer = new Layer(layers, "RECURRENCE_BOTTOM");
    }
    
    /**
     * Binds the encoder as recurrence slot in the slot layer of its half.
     */
    @Override
    public void bindSlots(final OxiEncoder encoder, final int index) {
        final int slot = index % OxiRingRecurrenceState.SLOTS;
        final Layer slotLayer = index < OxiRingRecurrenceState.SLOTS ? topLayer : bottomLayer;
        encoder.getPushButton().bindIsPressed(slotLayer, pressed -> {
            if (pressed) {
                toggleSlot(slot);
            }
        });
        if (slot == 0) {
            encoder.bindIncrement(slotLayer, this::changeLength);
        } else {
            encoder.bindEmptyIncrement(slotLayer);
        }
        encoder.bindLight(slotLayer, () -> slotLight(slot));
    }
    
    @Override
    public boolean placesOnEmptyClick() {
        return true;
    }

    /**
     * A click on a step places a note on an empty step and removes the notes of a step with notes.
     */
    @Override
    public void onStepClick(final int index) {
        context.placeStep(index);
    }

    /**
     * Pressing a step with notes shows its recurrence slots while it is held, a click also removes the notes. A click
     * on a step without notes places a note. Steps pressed while another is held are ignored.
     */
    @Override
    public void onPress(final int index, final boolean pressed) {
        final boolean click = context.presses().isClickRelease(pressed, index);
        if (pressed) {
            if (editStep != -1) {
                ignored[index] = true;
            } else if (settings.getRecurrenceLength(index) > 0) {
                editStep = index;
                final boolean upperHalf = index < OxiRingRecurrenceState.SLOTS;
                bottomLayer.setIsActive(upperHalf);
                topLayer.setIsActive(!upperHalf);
                show(index);
            }
        } else if (ignored[index]) {
            ignored[index] = false;
        } else {
            if (editStep == index) {
                endEdit();
            }
            if (click) {
                onStepClick(index);
            }
        }
    }

    /**
     * Turning a step while none is held steps through the masks of its length, turning the held step changes the
     * length. Any turn of a pressed step makes its release no click.
     */
    @Override
    public void onTurn(final int index, final int inc) {
        context.presses().isPressedTurn(index);
        if (editStep == index) {
            changeLength(inc);
        } else if (editStep == -1 && settings.changeRecurrenceMask(index, inc) != -1) {
            showChanged(index);
        }
    }
    
    /**
     * A note of the chord grid: turning steps through the masks, pressed turning changes the length.
     */
    @Override
    public void onNoteTurn(final int index, final int inc, final boolean pressed) {
        final int changed = pressed ? settings.changeRecurrenceLength(index, inc)
            : settings.changeRecurrenceMask(index, inc);
        if (changed != -1) {
            showChanged(index);
        }
    }

    /**
     * Turns the recurrence off, the notes play in every loop pass. New notes get none either.
     */
    @Override
    public void onNoteClick(final int index) {
        if (settings.resetRecurrence(index)) {
            context.sequencer().setNewNoteSetting(null);
            show(index);
        }
    }

    /**
     * Notes placed in this mode get the recurrence last dialed. Leaving the mode forgets it.
     */
    @Override
    public void exit() {
        context.sequencer().setNewNoteSetting(null);
    }
    
    /**
     * The loop passes as in the overlay up to 5 passes, the number of passes played and the length above.
     */
    @Override
    public String valueText(final int index) {
        final int length = settings.getRecurrenceLength(index);
        final int mask = settings.getRecurrenceMask(index);
        return length <= 5
            ? OverlayText.recurrenceSlots(length, mask)
            : "%d/%d".formatted(Integer.bitCount(mask), length);
    }
    
    @Override
    public InternalHardwareLightState light(final int index) {
        return new OxiRingRecurrenceState(context.stepLight(index), SequencerMode.RECURRENCE.getColor(),
            OxiRgbColor.CYAN_DIM, OxiRgbColor.YELLOW_DIM, settings.getRecurrenceLength(index),
            settings.getRecurrenceMask(index));
    }
    
    @Override
    public void reset() {
        endEdit();
        java.util.Arrays.fill(ignored, false);
    }

    private void endEdit() {
        editStep = -1;
        topLayer.setIsActive(false);
        bottomLayer.setIsActive(false);
    }
    
    /**
     * Turning the encoder of the first slot changes the recurrence length of the held step.
     */
    private void changeLength(final int inc) {
        markEdited();
        if (editStep != -1 && settings.changeRecurrenceLength(editStep, inc) != -1) {
            showChanged(editStep);
        }
    }

    private void toggleSlot(final int slot) {
        markEdited();
        if (editStep != -1 && settings.toggleRecurrenceSlot(editStep, slot) != -1) {
            showChanged(editStep);
        }
    }

    /**
     * An edit of the slots of the held step makes its release no click, which would remove its notes.
     */
    private void markEdited() {
        if (editStep != -1) {
            context.presses().isPressedTurn(editStep);
        }
    }

    /**
     * Remembers the recurrence of the step for the notes placed next and shows it.
     */
    private void showChanged(final int index) {
        context.sequencer().setNewNoteSetting(
            NoteSettings.recurrenceFor(settings.getRecurrenceLength(index), settings.getRecurrenceMask(index)));
        show(index);
    }
    
    private OxiRgbColor slotLight(final int slot) {
        if (editStep == -1 || slot >= settings.getRecurrenceLength(editStep)) {
            return OxiRgbColor.OFF;
        }
        final boolean set = (settings.getRecurrenceMask(editStep) & (1 << slot)) != 0;
        return set ? SequencerMode.RECURRENCE.getColor() : OxiRgbColor.CYAN_DIM;
    }
    
    /**
     * Shows the step number within the clip and the recurrence slots, e.g. "X-X-" for every other loop pass.
     */
    private void show(final int index) {
        context.overlay().notifyOverlay(context.stepTitle("Recurrence", index),
            OverlayText.recurrenceSlots(settings.getRecurrenceLength(index), settings.getRecurrenceMask(index)));
    }
}

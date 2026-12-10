package com.bitwig.extensions.controllers.oxi.e16.sequencer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

import com.bitwig.extension.controller.api.Clip;
import com.bitwig.extension.controller.api.ClipLauncherSlot;
import com.bitwig.extension.controller.api.ClipLauncherSlotBank;
import com.bitwig.extension.controller.api.TimeSignatureValue;

/**
 * Creates a clip when a step is pressed while the focused slot is empty, and places the pressed steps once the clip
 * exists.
 * <p>
 * Creating a clip is asynchronous: the slot gets the clip and is selected, the cursor clip follows the selection.
 * Only then can steps be set. {@link #placePendingNotes()} has to be called whenever one of those states changes;
 * it places the notes as soon as all of them are reached. Steps pressed while waiting are collected and placed
 * together. After {@link #CLIP_CREATE_TIMEOUT} ms a pending clip is given up.
 */
class ClipCreator {
    
    /**
     * Maximum time in ms to wait for a created clip, a step pressed earlier is not placed anymore.
     */
    static final long CLIP_CREATE_TIMEOUT = 2000;
    
    /**
     * @param slot          index of the slot the clip is created in
     * @param createdLength length in beats the clip is created with
     * @param notes         notes to place once the clip exists
     */
    private record PendingClip(int slot, double createdLength, long time, List<PendingNote> notes) {
        /**
         * Adds the note, or removes it if it is already pending, like pressing a step toggles it.
         */
        void toggle(final PendingNote note) {
            if (!notes.remove(note)) {
                notes.add(note);
            }
        }
    }
    
    /**
     * @param position position in beats within the clip, independent of the page and grid at the time it is placed
     */
    private record PendingNote(int note, double position) {
    }
    
    private final Clip cursorClip;
    private final ClipLauncherSlotBank slotBank;
    private final TimeSignatureValue timeSignature;
    private final StepGrid grid;
    private final DoubleSupplier gridSize;
    private final IntSupplier velocity;
    private final DoubleSupplier stepLength;
    private final LongSupplier clock;
    /**
     * Clip being created for pressed steps, null if none.
     */
    private PendingClip pendingClip;
    
    /**
     * @param gridSize   length of a step in beats
     * @param velocity   velocity (0-127) of placed notes
     * @param stepLength duration of placed notes in steps
     */
    ClipCreator(final Clip cursorClip, final ClipLauncherSlotBank slotBank, final TimeSignatureValue timeSignature,
        final StepGrid grid, final DoubleSupplier gridSize, final IntSupplier velocity,
        final DoubleSupplier stepLength) {
        this(cursorClip, slotBank, timeSignature, grid, gridSize, velocity, stepLength, System::currentTimeMillis);
    }
    
    ClipCreator(final Clip cursorClip, final ClipLauncherSlotBank slotBank, final TimeSignatureValue timeSignature,
        final StepGrid grid, final DoubleSupplier gridSize, final IntSupplier velocity, final DoubleSupplier stepLength,
        final LongSupplier clock) {
        this.cursorClip = cursorClip;
        this.slotBank = slotBank;
        this.timeSignature = timeSignature;
        this.grid = grid;
        this.gridSize = gridSize;
        this.velocity = velocity;
        this.stepLength = stepLength;
        this.clock = clock;
    }
    
    /**
     * Creates a clip in the selected slot of the cursor track, or in its first empty slot if none is selected, one
     * bar long or as many bars as needed to contain the step. The slot gets selected, so the cursor clip follows it.
     * The step is placed once the cursor clip is the new clip, see {@link #placePendingNotes()}. Steps pressed while
     * the clip is being created are placed along with it.
     *
     * @param note     the key of the note
     * @param position position of the step in beats within the clip
     * @return true if a clip is created for the step or one is already being created
     */
    boolean createClipFor(final int note, final double position) {
        final PendingNote pendingNote = new PendingNote(note, position);
        if (pendingClip != null && clock.getAsLong() - pendingClip.time() < CLIP_CREATE_TIMEOUT) {
            pendingClip.toggle(pendingNote);
            return true;
        }
        final int slotIndex = findClipSlot();
        if (slotIndex == -1) {
            return false;
        }
        // Clips can only be created in whole beats, in e.g. 7/8 the length is set to the bars once the clip exists
        final double end = pendingNote.position() + gridSize.getAsDouble();
        final int createdLength = (int) Math.ceil(clipLengthFor(end) - 1e-9);
        final List<PendingNote> notes = new ArrayList<>(List.of(pendingNote));
        pendingClip = new PendingClip(slotIndex, createdLength, clock.getAsLong(), notes);
        final ClipLauncherSlot slot = slotBank.getItemAt(slotIndex);
        slot.createEmptyClip(createdLength);
        slot.select();
        return true;
    }
    
    /**
     * Creates an empty clip of one bar in the selected slot of the cursor track, or in its first empty slot if none
     * is selected, selects the slot and launches it. Launching the empty slot instead would start a recording on an
     * armed track.
     *
     * @return true if a clip is created or one is already being created
     */
    boolean createEmptyClipAndLaunch() {
        if (pendingClip != null && clock.getAsLong() - pendingClip.time() < CLIP_CREATE_TIMEOUT) {
            return true;
        }
        final int slotIndex = findClipSlot();
        if (slotIndex == -1) {
            return false;
        }
        // Clips can only be created in whole beats, in e.g. 7/8 the length is set to the bar once the clip exists
        final int createdLength = (int) Math.ceil(clipLengthFor(0) - 1e-9);
        pendingClip = new PendingClip(slotIndex, createdLength, clock.getAsLong(), new ArrayList<>());
        final ClipLauncherSlot slot = slotBank.getItemAt(slotIndex);
        slot.createEmptyClip(createdLength);
        slot.select();
        slot.launch();
        return true;
    }

    /**
     * Adds a note to the clip that is being created, e.g. a further note of a chord. Unlike a pressed step it does
     * not toggle, a note that is already pending stays.
     *
     * @param position position of the step in beats within the clip
     * @return true if a clip is being created and the note is placed along with it
     */
    boolean addPendingNote(final int note, final double position) {
        if (pendingClip == null || clock.getAsLong() - pendingClip.time() >= CLIP_CREATE_TIMEOUT) {
            return false;
        }
        final PendingNote pendingNote = new PendingNote(note, position);
        if (!pendingClip.notes().contains(pendingNote)) {
            pendingClip.notes().add(pendingNote);
        }
        return true;
    }

    /**
     * Places the pending notes once their slot has the clip and is selected and the cursor clip exists, and sets the
     * clip to the whole bars needed for them.
     */
    void placePendingNotes() {
        if (pendingClip == null) {
            return;
        }
        if (clock.getAsLong() - pendingClip.time() >= CLIP_CREATE_TIMEOUT) {
            pendingClip = null;
            return;
        }
        final ClipLauncherSlot slot = slotBank.getItemAt(pendingClip.slot());
        if (!cursorClip.exists().get() || !slot.hasContent().get() || !slot.isSelected().get()) {
            return;
        }
        final PendingClip clip = pendingClip;
        pendingClip = null;
        if (clip.notes().isEmpty()) {
            // An empty clip, see createEmptyClipAndLaunch(), is one bar long
            final double bar = clipLengthFor(0);
            if (clip.createdLength() - bar > 1e-9 && clip.createdLength() - bar < 1) {
                cursorClip.getLoopLength().set(bar);
                cursorClip.getPlayStop().set(bar);
            }
            return;
        }
        final double step = gridSize.getAsDouble();
        final double end = clip.notes().stream().mapToDouble(PendingNote::position).max().getAsDouble() + step;
        final double length = clipLengthFor(end);
        if (Math.abs(length - clip.createdLength()) > 1e-9) {
            cursorClip.getLoopLength().set(length);
            cursorClip.getPlayStop().set(length);
        }
        // The clip is new and empty, the step slots may still hold the previous clip, so the notes are set directly
        final int windowStart = grid.getWindowStart();
        for (final PendingNote note : clip.notes()) {
            final int clipStep = (int) Math.round(note.position() / step);
            final int x = clipStep - windowStart;
            final double duration = stepLength.getAsDouble() * step;
            if (x >= 0 && x < grid.getViewSteps()) {
                cursorClip.setStep(x, note.note(), velocity.getAsInt(), duration);
            } else {
                // The page changed while the clip was created
                cursorClip.scrollToStep(clipStep);
                cursorClip.setStep(0, note.note(), velocity.getAsInt(), duration);
                cursorClip.scrollToStep(windowStart);
            }
        }
    }
    
    /**
     * @return length in beats of the whole bars needed to reach the given position in beats, at least one bar
     */
    private double clipLengthFor(final double end) {
        final double barLength =
            LoopLength.barLength(timeSignature.numerator().get(), timeSignature.denominator().get());
        final int bars = Math.max(1, (int) Math.ceil(end / barLength - 1e-9));
        return bars * barLength;
    }
    
    /**
     * @return the selected slot if it is empty, the first empty slot if none is selected, -1 otherwise
     */
    private int findClipSlot() {
        int firstEmpty = -1;
        for (int i = 0; i < slotBank.getSizeOfBank(); i++) {
            final ClipLauncherSlot slot = slotBank.getItemAt(i);
            if (!slot.exists().get()) {
                break;
            }
            if (slot.isSelected().get()) {
                return slot.hasContent().get() ? -1 : i;
            }
            if (firstEmpty == -1 && !slot.hasContent().get()) {
                firstEmpty = i;
            }
        }
        return firstEmpty;
    }
}

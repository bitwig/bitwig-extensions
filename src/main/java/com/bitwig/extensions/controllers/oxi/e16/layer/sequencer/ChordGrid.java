package com.bitwig.extensions.controllers.oxi.e16.layer.sequencer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.ChordGridPanel;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.layer.SequencerMode;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingNoteState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordName;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordNote;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordShape;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordVoicing;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.OxiSequencer;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.StepState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;

/**
 * The chord grid of the chord sequencer: holding a step shows its notes on the 8 encoders of the other half, like the
 * recurrence slots. Only one step can be edited at a time.
 * <p>
 * In Note mode slot 1 is the root and moves alone, pressed it transposes the chord, the other slots move their note with the push rule of
 * {@link ChordVoicing}, a click adds or removes a note. The notes of the held step are tracked here, so quick edits do
 * not depend on the clip having reported the previous ones.
 * <p>
 * In the other modes each slot edits the value of the mode for its note only, with the handler of the mode limited to
 * that note, see {@link OxiSequencer#forNote}. Notes are not added or removed.
 */
public class ChordGrid {

    private static final int SLOTS = ChordGridPanel.SLOTS;
    /**
     * Time in ms a step has to be held before its grid is shown, shorter than a click.
     */
    public static final long SHOW_DELAY = 200;

    private final StepModeContext context;
    private final ChordGridPanel panel;
    /**
     * Shows why a note cannot be added, the overlays of the edits are not shown while the grid is open.
     */
    private final ScreenOverlay messages;
    /**
     * Slots on encoders 1-8, while a step of the lower half is held.
     */
    private final Layer topLayer;
    /**
     * Slots on encoders 9-16, while a step of the upper half is held.
     */
    private final Layer bottomLayer;
    /**
     * Step whose chord is edited, -1 if none.
     */
    private int editStep = -1;
    /**
     * True once the grid of the held step is shown, see {@link #tick()}.
     */
    private boolean shown;
    /**
     * The notes of the edited step from low to high.
     */
    private final List<ChordNote> notes = new ArrayList<>();
    /**
     * True if the chord was placed or changed while held, so the release of the step does not remove it.
     */
    private boolean edited;
    /**
     * True if notes were moved, added or removed while held, so the chord becomes the shape of new chords.
     */
    private boolean keysEdited;
    /**
     * The chord placed on an empty step, null for a single note until the first chord was edited.
     */
    private ChordShape shape;
    /**
     * The handler of the mode whose values the slots edit, null in Note mode.
     */
    private StepModeHandler valueHandler;
    /**
     * What a click on a step does in the mode of {@link #valueHandler}.
     */
    private IntConsumer stepClick;
    /**
     * Per encoder: true while it is pressed as slot. If the grid closes meanwhile its release reaches the layer of
     * the mode, where it is no click on a step.
     */
    private final boolean[] slotPressed = new boolean[SLOTS * 2];

    /**
     * Creates the slot layers, which override the layer of the mode if they are created after it.
     */
    public ChordGrid(final StepModeContext context, final Layers layers, final ChordGridPanel panel,
        final ScreenOverlay messages) {
        this.context = context;
        this.panel = panel;
        this.messages = messages;
        topLayer = new Layer(layers, "CHORD_TOP");
        bottomLayer = new Layer(layers, "CHORD_BOTTOM");
    }

    /**
     * Binds the encoder as chord slot in the slot layer of its half.
     */
    public void bind(final OxiEncoder encoder, final int index) {
        final int slot = index % SLOTS;
        final Layer slotLayer = index < SLOTS ? topLayer : bottomLayer;
        encoder.getPushButton().bindIsPressed(slotLayer, pressed -> {
            slotPressed[index] = pressed;
            if (context.presses().isClickRelease(pressed, index)) {
                clickSlot(slot);
            }
        });
        encoder.bindIncrement(slotLayer, inc -> turnSlot(slot, inc, context.presses().isPressedTurn(index)));
        encoder.bindLight(slotLayer, () -> slotLight(slot));
    }

    public boolean isOpen() {
        return editStep != -1;
    }

    /**
     * Pressing a step opens its chord, an empty step first gets the focus note. The grid is shown once the step is
     * held for {@link #SHOW_DELAY}, see {@link #tick()}. A click (released within
     * {@link StepPressTracker#CLICK_TIME} without editing) on a step with notes removes them. Steps pressed while
     * a chord is open are ignored.
     */
    public void onStepPress(final int index, final boolean pressed) {
        onStepPress(index, pressed, null, context::placeStep);
    }
    
    /**
     * Pressing a step with notes opens its chord with the values of the mode of the handler. A click (released within
     * {@link StepPressTracker#CLICK_TIME} without editing) on a step does what a click does in the mode. Steps pressed
     * while a chord is open are ignored.
     *
     * @param handler   the handler of the mode, null for Note mode
     * @param stepClick what a click on a step does in the mode
     */
    public void onStepPress(final int index, final boolean pressed, final StepModeHandler handler,
        final IntConsumer stepClick) {
        final boolean click = context.presses().isClickRelease(pressed, index);
        if (pressed) {
            slotPressed[index] = false;
            if (editStep == -1) {
                open(index, handler, stepClick);
            }
        } else if (slotPressed[index]) {
            slotPressed[index] = false;
        } else if (index == editStep) {
            if (keysEdited) {
                shape = ChordShape.of(keys(), context.scale());
            }
            final boolean clicked = click && !edited;
            final IntConsumer action = this.stepClick;
            reset();
            if (clicked) {
                action.accept(index);
            }
        } else if (editStep == -1 && click) {
            stepClick.accept(index);
        }
    }

    private void open(final int index, final StepModeHandler handler, final IntConsumer click) {
        final OxiSequencer sequencer = context.sequencer();
        if (sequencer.getStepState(index) == StepState.OUT_PATTERN) {
            return;
        }
        notes.clear();
        notes.addAll(sequencer.getChordNotes(index));
        if (handler != null && notes.isEmpty()) {
            return;
        }
        valueHandler = handler;
        stepClick = click;
        edited = notes.isEmpty();
        keysEdited = false;
        if (notes.isEmpty()) {
            notes.addAll(placeChord(index));
            if (notes.isEmpty()) {
                return;
            }
        } else {
            context.focusNote().set(notes.get(0).key());
        }
        editStep = index;
    }
    
    /**
     * Removes the notes of a step with notes, places the last edited chord shape on an empty step.
     */
    public void toggleChord(final int index) {
        if (context.sequencer().getLowestKey(index) != -1) {
            context.placeStep(index);
        } else {
            placeChord(index);
        }
    }
    
    /**
     * Places the last edited chord shape with its root on the focus note.
     *
     * @return the placed notes from low to high
     */
    private List<ChordNote> placeChord(final int index) {
        final OxiSequencer sequencer = context.sequencer();
        final int rootKey = context.focusNote().get();
        final ChordNote root = new ChordNote(index, rootKey);
        context.placeStep(index);
        final List<ChordNote> placed = new ArrayList<>(List.of(root));
        if (shape == null) {
            return placed;
        }
        for (final int key : shape.keysOn(rootKey, context.scale())) {
            if (key != rootKey && (sequencer.addChordNote(root, key) || sequencer.addPendingChordNote(index, key))) {
                placed.add(root.withKey(key));
            }
        }
        return placed;
    }
    
    /**
     * Shows the grid of the held step once it is held longer than a click, so setting steps with clicks does not
     * flicker the grid. Call it regularly, e.g. on every ping.
     */
    public void tick() {
        if (editStep == -1 || shown || context.presses().pressedTime(editStep) < SHOW_DELAY) {
            return;
        }
        shown = true;
        final boolean upperHalf = editStep < SLOTS;
        bottomLayer.setIsActive(upperHalf);
        topLayer.setIsActive(!upperHalf);
        updatePanel();
        panel.setVisible(true);
    }

    /**
     * Closes the chord grid.
     */
    public void reset() {
        editStep = -1;
        notes.clear();
        valueHandler = null;
        if (shown) {
            messages.clearTitle();
        }
        shown = false;
        topLayer.setIsActive(false);
        bottomLayer.setIsActive(false);
        panel.setVisible(false);
    }

    /**
     * Slot 1 moves the root in the scale, stopping before the second note, pressed it transposes the whole chord in
     * the scale. The other slots move their note in the scale, pressed by semitones.
     */
    void turnSlot(final int slot, final int inc, final boolean pressed) {
        if (editStep == -1 || slot >= notes.size() || context.sequencer().isClipMissing()) {
            return;
        }
        if (valueHandler != null) {
            forNote(slot, () -> valueHandler.onNoteTurn(editStep, inc, pressed));
            edited = true;
            updatePanel();
            return;
        }
        final SequencerScale scale = context.scale();
        final IntBinaryOperator inScale = scale::transpose;
        final List<Integer> keys = keys();
        final int[] newKeys;
        if (slot == 0) {
            newKeys = pressed ? ChordVoicing.transpose(keys, inc, inScale) : ChordVoicing.moveRoot(keys, inc, inScale);
        } else {
            newKeys = ChordVoicing.moveNote(keys, slot, inc, pressed ? (key, dir) -> key + dir : inScale);
        }
        if (newKeys == null) {
            return;
        }
        context.sequencer().moveChordNotes(new ArrayList<>(notes), newKeys);
        final List<ChordNote> moved = new ArrayList<>();
        for (int i = 0; i < notes.size(); i++) {
            if (newKeys[i] != ChordVoicing.REMOVED) {
                moved.add(notes.get(i).withKey(newKeys[i]));
            }
        }
        notes.clear();
        notes.addAll(moved);
        edited = true;
        keysEdited = true;
        context.focusNote().set(notes.get(0).key());
        updatePanel();
    }

    /**
     * Turning the held step of a chord in the chord sequencer selects the quality of the chord from the dial of
     * {@link ChordVoicing}, starting from the quality of the current notes. The lowest note stays the root, the other
     * notes are replaced by the intervals of the quality. Nothing changes if a note would land above 127.
     */
    void turnQuality(final int index, final int inc) {
        if (editStep != index || valueHandler != null || !context.isChord() || notes.isEmpty() || inc == 0
            || context.sequencer().isClipMissing()) {
            return;
        }
        final List<Integer> keys = keys();
        final int current = ChordVoicing.dialIndex(keys);
        final int next = ChordVoicing.nextDialIndex(current, inc);
        if (next == current) {
            return;
        }
        final ChordNote root = notes.get(0);
        final int[] target = ChordVoicing.dialKeys(root.key(), next);
        if (target == null) {
            messages.notifyTitle("Chord: No key above");
            return;
        }
        final List<ChordNote> result = new ArrayList<>(List.of(root));
        for (int i = 1; i < notes.size(); i++) {
            final ChordNote note = notes.get(i);
            if (contains(target, note.key())) {
                result.add(note);
            } else {
                context.sequencer().removeChordNote(note);
            }
        }
        for (final int key : target) {
            if (key != root.key() && !keys.contains(key) && context.sequencer().addChordNote(root, key)) {
                result.add(root.withKey(key));
            }
        }
        result.sort(Comparator.comparingInt(ChordNote::key));
        notes.clear();
        notes.addAll(result);
        edited = true;
        keysEdited = true;
        updatePanel();
    }

    private static boolean contains(final int[] keys, final int key) {
        for (final int value : keys) {
            if (value == key) {
                return true;
            }
        }
        return false;
    }

    /**
     * A click on the next empty slot, the one that is lit, adds the next scale note above the chord, a click on a
     * note other than the root removes it. The further empty slots do nothing.
     */
    void clickSlot(final int slot) {
        if (editStep != -1 && valueHandler != null && slot < notes.size()) {
            forNote(slot, () -> valueHandler.onNoteClick(editStep));
            edited = true;
            updatePanel();
            return;
        }
        if (editStep == -1 || valueHandler != null || slot == 0 || slot > notes.size()
            || context.sequencer().isClipMissing()) {
            return;
        }
        if (slot < notes.size()) {
            context.sequencer().removeChordNote(notes.remove(slot));
            edited = true;
            keysEdited = true;
            updatePanel();
            return;
        }
        final int key = ChordVoicing.nextNote(keys(), context.scale());
        final ChordNote root = notes.get(0);
        if (key == -1) {
            messages.notifyTitle("Chord: No key above");
        } else if (context.sequencer().addChordNote(root, key)) {
            notes.add(root.withKey(key));
            edited = true;
            keysEdited = true;
            updatePanel();
        }
    }

    /**
     * Shows the values of the notes again, e.g. after the clip reported the changes of an edit.
     */
    public void refresh(final int index) {
        if (shown && index == editStep) {
            updatePanel();
        }
    }
    
    private void forNote(final int slot, final Runnable edit) {
        forNote(slot, () -> {
            edit.run();
            return null;
        });
    }
    
    private <T> T forNote(final int slot, final Supplier<T> edit) {
        return context.sequencer().forNote(editStep, notes.get(slot).key(), edit);
    }
    
    private List<Integer> keys() {
        return notes.stream().map(ChordNote::key).toList();
    }

    /**
     * Note mode: slot 1 shows the root, the other notes their offset to the root in semitones above the note, the next
     * empty slot a "+". Other modes: the note above its value.
     */
    private void updatePanel() {
        if (shown) {
            messages.holdTitle(chordTitle());
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            if (valueHandler != null) {
                final boolean hasNote = slot < notes.size();
                final String value = hasNote ? forNote(slot, () -> valueHandler.valueText(editStep)) : "";
                panel.setSlot(slot, hasNote ? SequencerScale.keyName(notes.get(slot).key()) : "", value);
            } else if (slot < notes.size()) {
                final int key = notes.get(slot).key();
                final String first = slot == 0 ? "Root" : "+" + (key - notes.get(0).key());
                panel.setSlot(slot, first, SequencerScale.keyName(key));
            } else {
                panel.setSlot(slot, slot == notes.size() ? "+" : "", "");
            }
        }
    }

    /**
     * @return the title shown while the step is held: the name of the chord, e.g. "Chord: Am7" or "Chord: C/E", the
     * interval of two notes, e.g. "Chord: C-m6", otherwise the lowest note, followed by a dot if there are more
     */
    private String chordTitle() {
        final List<Integer> keys = keys();
        if (keys.isEmpty()) {
            return "";
        }
        final boolean flats = context.scale().usesFlats();
        final ChordName chord = ChordName.of(keys);
        if (chord != null) {
            return "Chord: " + chord.full(flats);
        }
        final String interval = ChordName.intervalName(keys);
        if (interval != null) {
            return "Chord: " + SequencerScale.noteName(keys.get(0) % 12, flats) + "-" + interval;
        }
        final String lowest = SequencerScale.keyName(keys.get(0), flats);
        return "Chord: " + (keys.size() > 1 ? lowest + "." : lowest);
    }

    /**
     * Note mode: pitch class of the root bright, of the other notes in the mode color, the next empty slot dim.
     * Other modes: the ring of the mode for the note.
     */
    InternalHardwareLightState slotLight(final int slot) {
        if (!shown) {
            return OxiRgbColor.OFF;
        }
        if (valueHandler != null) {
            return slot < notes.size() ? forNote(slot, () -> valueHandler.light(editStep)) : OxiRgbColor.OFF;
        }
        if (slot < notes.size()) {
            final OxiRgbColor color = slot == 0 ? OxiRgbColor.WHITE : SequencerMode.NOTE.getColor();
            return new OxiRingNoteState(OxiRgbColor.OFF, color, 1 << (notes.get(slot).key() % 12));
        }
        return slot == notes.size() ? OxiRgbColor.GRAY_DIMMEST : OxiRgbColor.OFF;
    }
}

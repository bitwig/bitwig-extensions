package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.function.IntSupplier;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.ChordGridPanel;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.layer.PlayMode;
import com.bitwig.extensions.controllers.oxi.e16.layer.sequencer.StepPressTracker;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingNoteState;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordName;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordVoicing;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;

/**
 * Edits the {@link ChordSlots} in the chord edit mode of the play layer, like the chord grid of the chord sequencer
 * edits a step. Pressing an encoder plays its chord, holding it longer than a click shows its notes on the 8 encoders of
 * the other half, slot 1 the lowest note. Only one chord can be edited at a time.
 * <p>
 * Slot 1 turned transposes the chord in the scale, turned while pressed it moves alone in the scale, stopping before
 * the second note. The other slots move their note in the scale, pressed by semitones, with the push rule of
 * {@link ChordVoicing}. A click on the next empty slot adds the next scale key above the chord, a click on a note other
 * than the lowest removes it. Turning the held encoder selects the quality of the chord above its lowest note. Every
 * edit strikes the chord again, see {@link #restrike()}.
 */
public class ChordSlotEditor {

    /**
     * Gets the chord edits, e.g. to keep the chords in the document.
     */
    public interface ChangeListener {
        void chordChanged(int slot);
    }

    private static final int SLOTS = ChordGridPanel.SLOTS;
    private static final int ENCODER_COUNT = SLOTS * 2;
    /** Time in ms an encoder has to be held before its notes are shown, shorter than a click. */
    public static final long SHOW_DELAY = 200;

    private final ChordSlots slots;
    private final SequencerScale scale;
    private final KeyVoices voices;
    private final ChordGridPanel panel;
    private final ScreenOverlay messages;
    private final StepPressTracker presses;
    private final IntSupplier rootKey;
    private final IntSupplier velocity;
    private final ChangeListener listener;
    /** Slots on encoders 1-8, while a chord of the lower half is held. */
    private final Layer topLayer;
    /** Slots on encoders 9-16, while a chord of the upper half is held. */
    private final Layer bottomLayer;
    /** Encoder whose chord is edited, -1 if none. */
    private int editIndex = -1;
    /** True once the notes of the held chord are shown, see {@link #tick()}. */
    private boolean shown;
    /** True if the edited chord was released to be struck again on the next {@link #tick()}. */
    private boolean strikePending;
    /**
     * Per encoder: true while it is pressed as slot. If the grid closes meanwhile its release reaches the layer of
     * the chords, where it is no release of a chord.
     */
    private final boolean[] slotPressed = new boolean[ENCODER_COUNT];

    /**
     * Creates the slot layers, which override the edit layer if they are created after it.
     *
     * @param rootKey  the root key of the selected octave, the chords are on it
     * @param velocity the velocity of the played chords
     */
    public ChordSlotEditor(final Layers layers, final ChordSlots slots, final SequencerScale scale,
        final KeyVoices voices, final ChordGridPanel panel, final ScreenOverlay messages, final IntSupplier rootKey,
        final IntSupplier velocity, final ChangeListener listener) {
        this.slots = slots;
        this.scale = scale;
        this.voices = voices;
        this.panel = panel;
        this.messages = messages;
        this.rootKey = rootKey;
        this.velocity = velocity;
        this.listener = listener;
        this.presses = new StepPressTracker(ENCODER_COUNT);
        topLayer = new Layer(layers, "PLAY_CHORD_EDIT_TOP");
        bottomLayer = new Layer(layers, "PLAY_CHORD_EDIT_BOTTOM");
    }

    /**
     * Binds the encoder as chord in the edit layer and as slot in the slot layer of its half.
     */
    public void bind(final OxiEncoder encoder, final int index, final Layer editLayer) {
        encoder.getPushButton().bindIsPressed(editLayer, pressed -> pressChord(index, pressed));
        encoder.bindIncrement(editLayer, inc -> turnChord(index, inc));
        final int slot = index % SLOTS;
        final Layer slotLayer = index < SLOTS ? topLayer : bottomLayer;
        encoder.getPushButton().bindIsPressed(slotLayer, pressed -> {
            slotPressed[index] = pressed;
            if (presses.isClickRelease(pressed, index)) {
                clickSlot(slot);
            }
        });
        encoder.bindIncrement(slotLayer, inc -> turnSlot(slot, inc, presses.isPressedTurn(index)));
        encoder.bindLight(slotLayer, () -> slotLight(slot));
    }

    public boolean isOpen() {
        return editIndex != -1;
    }

    /**
     * @return the encoder whose chord is held, -1 if none
     */
    public int getEditIndex() {
        return editIndex;
    }

    /**
     * Pressing an encoder plays its chord and opens it, releasing ends both. Encoders pressed while a chord is open
     * are ignored.
     */
    void pressChord(final int index, final boolean pressed) {
        presses.isClickRelease(pressed, index);
        if (pressed) {
            slotPressed[index] = false;
            if (editIndex == -1) {
                editIndex = index;
                strike();
            }
        } else if (slotPressed[index]) {
            slotPressed[index] = false;
        } else if (index == editIndex) {
            voices.release(index);
            reset();
        }
    }

    /**
     * Shows the notes of the held chord once it is held longer than a click and strikes an edited chord again. Call it
     * regularly, e.g. on every ping.
     */
    public void tick() {
        if (strikePending && editIndex != -1) {
            strikePending = false;
            strike();
        }
        if (editIndex == -1 || shown || presses.pressedTime(editIndex) < SHOW_DELAY) {
            return;
        }
        shown = true;
        final boolean upperHalf = editIndex < SLOTS;
        bottomLayer.setIsActive(upperHalf);
        topLayer.setIsActive(!upperHalf);
        updatePanel();
        panel.setVisible(true);
    }

    /**
     * Closes the held chord without releasing its keys, see {@link KeyVoices#releaseAll()}.
     */
    public void reset() {
        editIndex = -1;
        strikePending = false;
        if (shown) {
            messages.clearTitle();
        }
        shown = false;
        presses.clear();
        topLayer.setIsActive(false);
        bottomLayer.setIsActive(false);
        panel.setVisible(false);
    }

    /**
     * Turning the held encoder selects the quality of the chord above its lowest note from the dial of
     * {@link ChordVoicing}, the other notes are replaced by those of the quality.
     */
    void turnChord(final int index, final int inc) {
        if (index != editIndex || inc == 0) {
            return;
        }
        presses.isPressedTurn(index);
        final List<Integer> keys = keys();
        final int current = ChordVoicing.dialIndex(keys);
        final int next = ChordVoicing.nextDialIndex(current, inc);
        if (next == current) {
            return;
        }
        final int[] target = ChordVoicing.dialKeys(keys.get(0), next);
        if (target == null) {
            messages.notifyTitle("Chord: No key above");
            return;
        }
        apply(target);
    }

    /**
     * Slot 1 transposes the chord in the scale, pressed it moves the lowest note alone in the scale. The other slots
     * move their note in the scale, pressed by semitones.
     */
    void turnSlot(final int slot, final int inc, final boolean pressed) {
        final List<Integer> keys = keys();
        if (editIndex == -1 || slot >= keys.size()) {
            return;
        }
        final IntBinaryOperator inScale = scale::transpose;
        final int[] newKeys;
        if (slot == 0) {
            newKeys = pressed ? ChordVoicing.moveRoot(keys, inc, inScale) : ChordVoicing.transpose(keys, inc, inScale);
        } else {
            newKeys = ChordVoicing.moveNote(keys, slot, inc, pressed ? (key, dir) -> key + dir : inScale);
        }
        if (newKeys != null) {
            apply(Arrays.stream(newKeys).filter(key -> key != ChordVoicing.REMOVED).toArray());
        }
    }

    /**
     * A click on the next empty slot, the one that is lit, adds the next scale key above the chord, a click on a note
     * other than the lowest removes it. The further empty slots do nothing.
     */
    void clickSlot(final int slot) {
        final List<Integer> keys = keys();
        if (editIndex == -1 || slot == 0 || slot > keys.size()) {
            return;
        }
        if (slot < keys.size()) {
            apply(keys.stream().filter(key -> !key.equals(keys.get(slot))).mapToInt(Integer::intValue).toArray());
            return;
        }
        final int key = ChordVoicing.nextNote(keys, scale);
        if (key == -1) {
            messages.notifyTitle(keys.size() >= ChordSlots.MAX_INTERVALS ? "Chord: Full" : "Chord: No key above");
            return;
        }
        final int[] newKeys = Arrays.copyOf(keys.stream().mapToInt(Integer::intValue).toArray(), keys.size() + 1);
        newKeys[keys.size()] = key;
        apply(newKeys);
    }

    /**
     * Stores the keys as intervals from the root key and strikes the chord again.
     */
    private void apply(final int[] newKeys) {
        final int root = rootKey.getAsInt();
        slots.setIntervals(slotOf(editIndex), Arrays.stream(newKeys).map(key -> key - root).toArray());
        // Sound and display first, they must not depend on the listener storing the chord
        restrike();
        updatePanel();
        listener.chordChanged(slotOf(editIndex));
    }

    /**
     * Ends the notes of the edited chord now and strikes it again on the next {@link #tick()}. A note off and a note
     * on of the same key sent at once can reach the instrument in either order or not at all, so the notes that stay
     * in the chord would not sound again.
     */
    private void restrike() {
        voices.release(editIndex);
        strikePending = true;
    }

    /**
     * Plays the chord of the edited encoder from the start, keys outside 0-127 are left out.
     */
    private void strike() {
        voices.press(editIndex, keys().stream().mapToInt(Integer::intValue).toArray(), velocity.getAsInt());
    }

    /**
     * @return the keys of the edited chord from low to high, those outside 0-127 included
     */
    private List<Integer> keys() {
        if (editIndex == -1) {
            return List.of();
        }
        final int root = rootKey.getAsInt();
        return Arrays.stream(slots.intervalsOf(slotOf(editIndex))).map(interval -> root + interval).boxed().toList();
    }

    private static int slotOf(final int index) {
        return PlayLayout.Chords.slotOf(index);
    }

    /**
     * The slots show the interval from the root key above the key, the next empty slot a "+".
     */
    private void updatePanel() {
        if (!shown) {
            return;
        }
        final List<Integer> keys = keys();
        messages.holdTitle(chordTitle(keys));
        final int root = rootKey.getAsInt();
        final boolean flats = scale.usesFlats();
        for (int slot = 0; slot < SLOTS; slot++) {
            if (slot < keys.size()) {
                final int key = keys.get(slot);
                final int interval = key - root;
                final String keyName = key >= 0 && key <= 127 ? SequencerScale.keyName(key, flats) : "--";
                panel.setSlot(slot, interval == 0 ? "0" : "%+d".formatted(interval), keyName);
            } else {
                panel.setSlot(slot, slot == keys.size() && slot < ChordSlots.MAX_INTERVALS ? "+" : "", "");
            }
        }
    }

    /**
     * @return the title shown while the chord is held: its name, e.g. "Chord: Am7", recognized with the root key as
     * root first, otherwise the interval of two notes or the lowest note
     */
    private String chordTitle(final List<Integer> keys) {
        final List<Integer> inRange = keys.stream().filter(key -> key >= 0 && key <= 127).toList();
        if (inRange.isEmpty()) {
            return "Chord: --";
        }
        final boolean flats = scale.usesFlats();
        final ChordName chord = ChordName.of(inRange, rootKey.getAsInt());
        if (chord != null) {
            return "Chord: " + chord.full(flats);
        }
        final String interval = ChordName.pitchClassInterval(inRange);
        if (interval != null) {
            return "Chord: " + SequencerScale.noteName(inRange.get(0) % 12, flats) + "-" + interval;
        }
        final String lowest = SequencerScale.keyName(inRange.get(0), flats);
        return "Chord: " + (inRange.size() > 1 ? lowest + "." : lowest);
    }

    /**
     * Pitch class of the lowest note bright, of the other notes in the chords color, the next empty slot dim.
     */
    InternalHardwareLightState slotLight(final int slot) {
        final List<Integer> keys = keys();
        if (!shown) {
            return OxiRgbColor.OFF;
        }
        if (slot < keys.size()) {
            final OxiRgbColor color = slot == 0 ? OxiRgbColor.WHITE : PlayMode.CHORDS.getColor();
            return new OxiRingNoteState(OxiRgbColor.OFF, color, 1 << Math.floorMod(keys.get(slot), 12));
        }
        return slot == keys.size() && slot < ChordSlots.MAX_INTERVALS ? OxiRgbColor.GRAY_DIMMEST : OxiRgbColor.OFF;
    }
}

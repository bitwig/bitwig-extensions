package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.bitwig.extensions.controllers.oxi.e16.sequencer.ChordName;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;

/**
 * What the 16 encoders of the play layer play: the keys of an encoder and the name shown in its cell.
 */
public interface PlayLayout {

    int ENCODER_COUNT = 16;

    /**
     * @param index  the encoder, 0-15 left to right and top to bottom
     * @param octave the selected octave, 3 holds middle C
     * @return the keys of the encoder from low to high, empty if it plays nothing
     */
    int[] keysOf(int index, int octave);

    /**
     * @return the text of the cell of the encoder, empty if it plays nothing
     */
    String labelOf(int index, int octave);

    /**
     * @return the key the encoder is built on, the root of a chord, -1 if it has none in 0-127
     */
    default int rootOf(final int index, final int octave) {
        final int[] keys = keysOf(index, octave);
        return keys.length == 0 ? -1 : keys[0];
    }

    /**
     * @return the key at the position counted from the bottom left, one scale key per position (one semitone with the
     * scale off), -1 above 127
     */
    static int keyAt(final SequencerScale scale, final int index, final int octave) {
        final int position = (3 - index / 4) * 4 + index % 4;
        final int base = (octave + 2) * 12 + scale.getRootKey().get();
        final int key = scale.transpose(base, position);
        return key >= 0 && key <= 127 ? key : -1;
    }

    /**
     * One key per encoder.
     */
    record Notes(SequencerScale scale) implements PlayLayout {
        @Override
        public int[] keysOf(final int index, final int octave) {
            final int key = keyAt(scale, index, octave);
            return key == -1 ? new int[0] : new int[] {key};
        }

        @Override
        public String labelOf(final int index, final int octave) {
            final int key = keyAt(scale, index, octave);
            return key == -1 ? "" : SequencerScale.keyName(key, scale.usesFlats());
        }
    }

    /**
     * The chords of the {@link ChordSlots}, all on the root key of the selected octave: slot 1 on the bottom left
     * encoder, to the right and row by row upwards. Keys outside 0-127 are left out. The cell shows the name of the
     * chord, see {@link #label}. While the scale lock is on and the scale filter on, the chords are kept inside the
     * scale, see {@link ScaleLock}.
     *
     * @param scaleLock true while the chords are to be kept inside the scale
     */
    record Chords(SequencerScale scale, ChordSlots slots, BooleanSupplier scaleLock) implements PlayLayout {

        /** Characters of the tiny font that fit in a cell. */
        private static final int MAX_LABEL_LENGTH = 8;

        /**
         * The chords as stored, never locked to the scale.
         */
        public Chords(final SequencerScale scale, final ChordSlots slots) {
            this(scale, slots, () -> false);
        }

        @Override
        public int[] keysOf(final int index, final int octave) {
            final int root = rootKey(octave);
            final int[] intervals = slots.intervalsOf(slotOf(index));
            final int[] played = scaleLock.getAsBoolean() && scale.getFilterOn().get()
                ? ScaleLock.lock(intervals, scale.getScale().get().getMask())
                : intervals;
            return Arrays.stream(played)
                .map(interval -> root + interval)
                .filter(key -> key >= 0 && key <= 127)
                .toArray();
        }

        @Override
        public int rootOf(final int index, final int octave) {
            final int root = rootKey(octave);
            return root <= 127 ? root : -1;
        }

        @Override
        public String labelOf(final int index, final int octave) {
            final int[] keys = keysOf(index, octave);
            return keys.length == 0 ? "" : label(Arrays.stream(keys).boxed().toList(), rootKey(octave),
                scale.usesFlats());
        }

        /**
         * The name of the chord, recognized with the root key as root first, e.g. "Am7", with the bass if it is not
         * the root and fits, e.g. "Ab/C". A chord without a known name shows the interval of its two pitch classes
         * from the lowest note, e.g. "F-M2", a single pitch class its name, otherwise the lowest key with a dot, e.g.
         * "G1.".
         *
         * @param keys the keys of the chord from low to high, not empty
         */
        static String label(final List<Integer> keys, final int root, final boolean flats) {
            final ChordName name = ChordName.of(keys, root);
            if (name != null) {
                final String compact = name.compact(flats);
                final String withBass = compact + "/" + SequencerScale.noteName(name.bass(), flats);
                return name.bass() == name.root() || withBass.length() > MAX_LABEL_LENGTH ? compact : withBass;
            }
            final String lowest = SequencerScale.noteName(keys.get(0) % 12, flats);
            final String interval = ChordName.pitchClassInterval(keys);
            if (interval != null) {
                return lowest + "-" + interval;
            }
            final boolean single = keys.stream().allMatch(key -> key % 12 == keys.get(0) % 12);
            return single ? lowest : SequencerScale.keyName(keys.get(0), flats) + ".";
        }

        private int rootKey(final int octave) {
            return (octave + 2) * 12 + scale.getRootKey().get();
        }

        /**
         * @return the slot of the encoder, counted like the keys of the notes layout from the bottom left
         */
        static int slotOf(final int index) {
            return (3 - index / 4) * 4 + index % 4;
        }
    }
}

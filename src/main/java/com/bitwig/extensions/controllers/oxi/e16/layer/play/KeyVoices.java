package com.bitwig.extensions.controllers.oxi.e16.layer.play;

import java.util.Arrays;

/**
 * The keys the encoders of the play layer hold down. Several owners (encoders) can hold the same key, as chords on
 * neighbouring encoders do: the key starts with the first owner and ends with the release of the last one, so letting
 * go of one chord never cuts a note another chord still holds. A key that is already sounding is not struck again.
 */
public final class KeyVoices {

    /**
     * Where the note events go.
     */
    public interface KeySink {
        void noteOn(int key, int velocity);

        void noteOff(int key);
    }

    private static final int KEY_COUNT = 128;

    private final KeySink sink;
    private final int[] holdCount = new int[KEY_COUNT];
    private final int[][] heldKeys;

    public KeyVoices(final KeySink sink, final int ownerCount) {
        this.sink = sink;
        this.heldKeys = new int[ownerCount][];
        Arrays.fill(heldKeys, new int[0]);
    }

    /**
     * Lets the owner hold the keys, ending what it held before. Keys outside 0-127 and duplicates are ignored.
     */
    public void press(final int owner, final int[] keys, final int velocity) {
        release(owner);
        final int[] distinct = Arrays.stream(keys).filter(key -> key >= 0 && key < KEY_COUNT).distinct().toArray();
        heldKeys[owner] = distinct;
        for (final int key : distinct) {
            if (holdCount[key]++ == 0) {
                sink.noteOn(key, velocity);
            }
        }
    }

    /**
     * Ends the keys of the owner, those no other owner holds stop sounding.
     */
    public void release(final int owner) {
        final int[] keys = heldKeys[owner];
        heldKeys[owner] = new int[0];
        for (final int key : keys) {
            if (--holdCount[key] == 0) {
                sink.noteOff(key);
            }
        }
    }

    public void releaseAll() {
        for (int owner = 0; owner < heldKeys.length; owner++) {
            release(owner);
        }
    }
}

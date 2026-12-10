package com.bitwig.extensions.controllers.oxi.e16.sequencer;

/**
 * A note of a chord as it sits in the clip window.
 *
 * @param x   window step of the note, the step index on the page
 * @param key the key of the note
 */
public record ChordNote(int x, int key) {

    public ChordNote withKey(final int newKey) {
        return new ChordNote(x, newKey);
    }
}

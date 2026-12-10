package com.bitwig.extensions.controllers.oxi.e16;

import java.util.Arrays;

import com.bitwig.extension.controller.api.DrumPad;
import com.bitwig.extension.controller.api.DrumPadBank;
import com.bitwig.extension.controller.api.PinnableCursorDevice;
import com.bitwig.extensions.controllers.oxi.e16.sequencer.SequencerScale;

/**
 * Knows the names of all 128 pads of the drum device on the track and which of them are empty.
 */
public class DrumPadNames {
    private static final int PAD_COUNT = 128;
    
    private final String[] names = new String[PAD_COUNT];
    private final boolean[] exists = new boolean[PAD_COUNT];
    private boolean hasDrumPads = false;
    private Runnable changeListener;
    
    public DrumPadNames(final PinnableCursorDevice primaryDevice) {
        Arrays.fill(names, "");
        final DrumPadBank bank = primaryDevice.createDrumPadBank(PAD_COUNT);
        // The bank is not guaranteed to stay at position 0 when the drum device is replaced or loaded with another
        // preset. The index of an item is relative to the scroll position, so keep the bank at 0 to make the item
        // index equal to the key.
        bank.scrollPosition().addValueObserver(position -> {
            if (position != 0) {
                bank.scrollPosition().set(0);
            }
        });
        for (int i = 0; i < PAD_COUNT; i++) {
            final int index = i;
            final DrumPad pad = bank.getItemAt(i);
            pad.name().addValueObserver(name -> {
                names[index] = name;
                notifyChanged();
            });
            pad.exists().addValueObserver(padExists -> {
                exists[index] = padExists;
                notifyChanged();
            });
        }
        primaryDevice.hasDrumPads().addValueObserver(hasPads -> {
            hasDrumPads = hasPads;
            if (hasPads) {
                bank.scrollPosition().set(0);
            }
            notifyChanged();
        });
    }
    
    public void setChangeListener(final Runnable changeListener) {
        this.changeListener = changeListener;
    }
    
    private void notifyChanged() {
        if (changeListener != null) {
            changeListener.run();
        }
    }
    
    public boolean hasDrumPads() {
        return hasDrumPads;
    }
    
    /**
     * @return the shortened name of the pad of a drum device, the name of the key if the pad is empty or the track has
     *     no drum device
     */
    public String getLabel(final int key, final int maxLength) {
        if (hasDrumPads && key >= 0 && key < PAD_COUNT && exists[key] && !names[key].isBlank()) {
            return StringUtil.shorten(names[key], maxLength);
        }
        return SequencerScale.keyName(key);
    }
}

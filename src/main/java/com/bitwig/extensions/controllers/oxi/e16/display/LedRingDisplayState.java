package com.bitwig.extensions.controllers.oxi.e16.display;

import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;

public class LedRingDisplayState {
    
    private boolean active;
    private final OxiE16MidiProcessor midiProcessor;
    private final Slot[] slots = new Slot[16];
    
    private static class Slot {
        private boolean needsUpdate = true;
        private OxiRgbColor color = OxiRgbColor.OFF;
        
        public void setColor(final OxiRgbColor color) {
            if (!color.equals(this.color)) {
                this.color = color;
                needsUpdate = true;
            }
        }
        
        public boolean collectUpdate() {
            if (needsUpdate) {
                needsUpdate = false;
                return true;
            }
            return false;
        }
    }
    
    public LedRingDisplayState(OxiE16MidiProcessor midiProcessor) {
        this.midiProcessor = midiProcessor;
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new Slot();
        }
    }
    
    public void setColor(int row, int col, OxiRgbColor color) {
        slots[row * 4 + col].setColor(color);
    }
    
    public void update() {
        if (!active) {
            return;
        }
    }
    
    public boolean isActive() {
        return active;
    }
    
    public void setActive(final boolean active) {
        this.active = active;
        if (isActive()) {
            midiProcessor.getScreen().setRingDisplayState(this);
        }
    }
    
    
}

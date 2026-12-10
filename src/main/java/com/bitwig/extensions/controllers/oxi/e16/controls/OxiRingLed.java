package com.bitwig.extensions.controllers.oxi.e16.controls;

import com.bitwig.extension.controller.api.MultiStateHardwareLight;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;

public class OxiRingLed {
    
    private OxiRgbColor color = OxiRgbColor.OFF;
    private final OxiE16MidiProcessor midiProcessor;
    private boolean isBipolar = false;
    private int value = 0;
    private final int index;
    private final MultiStateHardwareLight light;
    
    public OxiRingLed(int index, OxiE16MidiProcessor midiProcessor, MultiStateHardwareLight light) {
        this.midiProcessor = midiProcessor;
        this.index = index;
        this.light = light;
    }
    
    public MultiStateHardwareLight getLight() {
        return light;
    }
    
    public void setColor(final OxiRgbColor color) {
        this.color = color;
    }
    
    public int getIndex() {
        return index;
    }
    
    public OxiRgbColor getColor() {
        return color;
    }
    
    public int getValue() {
        return value;
    }
    
    public void setValue(final int value) {
        this.value = value;
    }
    
    public void updateFullRingValue(final int value, OxiRgbColor color, boolean bipolar) {
        this.value = value;
        this.color = color;
        this.isBipolar = bipolar;
        midiProcessor.updateEncoderRing(index, color, value, bipolar);
    }
    
    public void updateFullRingValue(OxiRgbColor color) {
        this.value = 16383;
        this.color = color;
        this.isBipolar = false;
        midiProcessor.updateEncoderRing(index, color, this.value, false);
    }
    
    
    public void updatePatternValue(final byte[] pattern) {
        midiProcessor.updateEncoderPattern(pattern);
    }
}

package com.bitwig.extensions.controllers.oxi.e16;

import java.util.ArrayList;
import java.util.List;

import com.bitwig.extension.controller.api.AbsoluteHardwareKnob;
import com.bitwig.extension.controller.api.HardwareSurface;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.framework.di.Component;

@Component
public class OxiHwElements {
    
    private List<OxiEncoder> encoders = new ArrayList<>();
    private final OxiButton shiftButton;
    
    public OxiHwElements(HardwareSurface surface, OxiE16MidiProcessor midiProcessor) {
        for (int i = 0; i < 16; i++) {
            final OxiButton button = new OxiButton(i, surface, midiProcessor);
            final OxiEncoder encoder = new OxiEncoder(i, surface, button, midiProcessor);
            encoders.add(encoder);
        }
        for (int i = 0; i < 110; i++) {
            int index = 17 + i;
            AbsoluteHardwareKnob remoteKnob = surface.createAbsoluteHardwareKnob("Remote CC %02d".formatted(17 + i));
            remoteKnob.setAdjustValueMatcher(midiProcessor.getMidiIn().createAbsoluteCCValueMatcher(0, i + 17));
            remoteKnob.targetValue().addValueObserver(value -> handleRemoteValue(value, index, midiProcessor));
        }
        shiftButton = new OxiButton("SHIFT_BUTTON", 0x10, surface, midiProcessor);
        
    }
    
    private void handleRemoteValue(final double value, final int index, final OxiE16MidiProcessor midiProcessor) {
        midiProcessor.sendMidiCc(0, index, (int) Math.round(value * 127));
    }
    
    public List<OxiEncoder> getEncoders() {
        return encoders;
    }
    
    public OxiButton getShiftButton() {
        return shiftButton;
    }
    
}

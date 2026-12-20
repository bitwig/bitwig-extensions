package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingPatternBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.CellScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.led.FixedPattern;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;

public class ModeControlLayer extends Layer {
    
    private final CellScreenConfiguration screenConfiguration;
    
    public ModeControlLayer(final Layers layers, final OxiHwElements hwElements,
        final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection) {
        super(layers, "MODE");
        screenConfiguration = new CellScreenConfiguration(midiProcessor.getScreen());
        OxiEncoder encoder1 = hwElements.getEncoders().get(0);
        encoder1.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.MIXER));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder1.getRingLED()));
        
        OxiEncoder encoder2 = hwElements.getEncoders().get(1);
        encoder2.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.REMOTES));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder2.getRingLED()));
        
        OxiEncoder encoder3 = hwElements.getEncoders().get(2);
        encoder3.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.TRACK_REMOTES));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder3.getRingLED()));
        
        OxiEncoder encoder4 = hwElements.getEncoders().get(3);
        encoder4.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.LAUNCHER));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder4.getRingLED()));
        
        OxiEncoder encoder5 = hwElements.getEncoders().get(4);
        encoder5.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.SEQUENCER));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder5.getRingLED()));
        
        OxiEncoder encoder6 = hwElements.getEncoders().get(5);
        encoder6.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.PLAY));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder6.getRingLED()));
        
        OxiEncoder encoder7 = hwElements.getEncoders().get(6);
        encoder7.getPushButton().bindPressed(this, () -> layerCollection.switchLayer(OxiLayerId.STEM));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.WHITE_LED, encoder7.getRingLED()));
        
        OxiEncoder encoder8 = hwElements.getEncoders().get(7);
        encoder8.getPushButton().bindPressed(
            this, () -> {
                this.setIsActive(false);
                layerCollection.exitDawMode();
            });
        midiProcessor.addRestoreModeListener(() -> setIsActive(true));
        this.addBinding(new EncoderRingPatternBinding(FixedPattern.RED_LED, encoder8.getRingLED()));
        disable(hwElements, 8, 9, 10, 11, 12, 13, 14, 15);
    }
    
    
    private void disable(OxiHwElements hwElements, int... which) {
        for (int index : which) {
            final OxiEncoder encoder = hwElements.getEncoders().get(index);
            encoder.bindIncrement(
                this, inc -> {
                });
            this.addBinding(new EncoderRingPatternBinding(FixedPattern.OFF, encoder.getRingLED()));
            
        }
    }
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        screenConfiguration.setActive(false);
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
        screenConfiguration.setActive(true);
    }
    
}

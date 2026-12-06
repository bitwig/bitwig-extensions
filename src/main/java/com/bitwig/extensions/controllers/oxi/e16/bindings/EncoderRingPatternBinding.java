package com.bitwig.extensions.controllers.oxi.e16.bindings;


import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.led.LedPattern;
import com.bitwig.extensions.framework.Binding;

public class EncoderRingPatternBinding extends Binding<LedPattern, OxiRingLed> {
    
    private byte[] pattern;
    
    public EncoderRingPatternBinding(final LedPattern source, final OxiRingLed target) {
        super(target.getLight(), source, target);
        source.addChangeListener(this::updatePattern);
        pattern = source.getPatternData(target.getIndex());
    }
    
    private void updatePattern() {
        this.pattern = getSource().getPatternData(getTarget().getIndex());
        handleUpdate();
    }
    
    
    private void handleUpdate() {
        if (isActive()) {
            getTarget().updatePatternValue(pattern);
        }
    }
    
    @Override
    protected void deactivate() {
        
    }
    
    @Override
    protected void activate() {
        getTarget().updatePatternValue(pattern);
    }
}

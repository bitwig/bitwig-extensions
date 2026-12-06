package com.bitwig.extensions.controllers.oxi.e16.bindings;


import com.bitwig.extension.controller.api.BooleanValue;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Binding;

public class EncoderBooleanFullBinding extends Binding<BooleanValue, OxiRingLed> {
    
    private final OxiRgbColor onColor;
    private final OxiRgbColor offColor;
    private boolean state;
    
    public EncoderBooleanFullBinding(final BooleanValue source, final OxiRingLed target, OxiRgbColor onColor,
        OxiRgbColor offOxiRgbColor) {
        super(target.getLight(), source, target);
        source.markInterested();
        this.onColor = onColor;
        this.offColor = offOxiRgbColor;
        this.state = source.get();
        source.addValueObserver(this::handleValueUpdate);
    }
    
    private void handleValueUpdate(boolean on) {
        this.state = on;
        handleUpdate();
    }
    
    private void handleUpdate() {
        if (isActive()) {
            getTarget().updateFullRingValue(this.state ? onColor : offColor);
        }
    }
    
    @Override
    protected void deactivate() {
        
    }
    
    @Override
    protected void activate() {
        getTarget().updateFullRingValue(this.state ? onColor : offColor);
    }
}

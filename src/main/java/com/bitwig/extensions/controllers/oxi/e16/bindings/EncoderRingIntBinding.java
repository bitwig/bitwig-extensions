package com.bitwig.extensions.controllers.oxi.e16.bindings;


import com.bitwig.extension.controller.api.IntegerValue;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Binding;
import com.bitwig.extensions.framework.values.ValueObject;

public class EncoderRingIntBinding extends Binding<IntegerValue, OxiRingLed> {
    
    private int value;
    private boolean isBipolar;
    private OxiRgbColor color;
    
    public EncoderRingIntBinding(final IntegerValue source, final OxiRingLed target, ValueObject<OxiRgbColor> color) {
        super(target.getLight(), source, target);
        source.addValueObserver(this::updateValue);
        color.addValueObserver(this::handleColorChange);
        this.color = color.get();
        this.value = source.get();
    }
    
    private void handleColorChange(OxiRgbColor oxiRgbColor) {
        this.color = oxiRgbColor;
        handleUpdate();
    }
    
    private void updateValue(int value) {
        if (value != this.value) {
            this.value = value;
            handleUpdate();
        }
    }
    
    private void handleUpdate() {
        if (isActive()) {
            getTarget().updateFullRingValue(value, color, isBipolar);
        }
    }
    
    
    @Override
    protected void deactivate() {
        
    }
    
    @Override
    protected void activate() {
        getTarget().updateFullRingValue(value, color, isBipolar);
    }
}

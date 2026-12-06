package com.bitwig.extensions.controllers.oxi.e16.bindings;


import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Binding;
import com.bitwig.extensions.framework.values.ValueObject;

public class EncoderRingParameterBinding extends Binding<Parameter, OxiRingLed> {
    
    private int value;
    private boolean isBipolar;
    private OxiRgbColor color;
    
    public EncoderRingParameterBinding(final Parameter source, final OxiRingLed target,
        ValueObject<OxiRgbColor> color) {
        super(target.getLight(), source, target);
        source.value().addValueObserver(16384, this::updateValue);
        source.value().getOrigin().addValueObserver(this::handleOrigin);
        color.addValueObserver(this::handleColorChange);
        this.color = color.get();
    }
    
    private void handleOrigin(double v) {
        this.isBipolar = v == 0.5;
        handleUpdate();
    }
    
    private void handleColorChange(OxiRgbColor oxiRgbColor) {
        this.color = oxiRgbColor;
        handleUpdate();
    }
    
    private void handleUpdate() {
        if (isActive()) {
            getTarget().updateFullRingValue(value, color, isBipolar);
        }
    }
    
    private void updateValue(int value) {
        if (value != this.value) {
            this.value = value;
            handleUpdate();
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

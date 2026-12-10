package com.bitwig.extensions.controllers.oxi.e16.bindings;

import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extensions.controllers.oxi.e16.display.PanIndicator;
import com.bitwig.extensions.framework.Binding;

public class ValueDisplayBinding extends Binding<Parameter, PanIndicator> {
    
    private final Runnable updateCallback;
    
    public ValueDisplayBinding(Parameter parameter, PanIndicator indicator, Runnable updateCallback) {
        super(parameter, indicator);
        parameter.value().addValueObserver(this::handleValueChange);
        this.updateCallback = updateCallback;
    }
    
    private void handleValueChange(double value) {
        getTarget().setValue(value);
        if (isActive()) {
            updateCallback.run();
        }
    }
    
    @Override
    protected void deactivate() {
    
    }
    
    @Override
    protected void activate() {
    
    }
}

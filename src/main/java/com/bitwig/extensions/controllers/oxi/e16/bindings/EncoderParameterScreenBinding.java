package com.bitwig.extensions.controllers.oxi.e16.bindings;

import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.StringValue;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.framework.Binding;

public class EncoderParameterScreenBinding extends Binding<Parameter, OxiEncoder> {
    
    private String displayValue;
    private final ScreenOverlay screen;
    private String parameterName;
    private String contextName;
    
    public EncoderParameterScreenBinding(final Parameter source, final OxiEncoder target, StringValue contextString,
        StringValue name, ScreenOverlay screen) {
        super(source, target);
        this.screen = screen;
        source.displayedValue().addValueObserver(this::handleValueChange);
        name.addValueObserver(this::handleParameterName);
        if (contextString != null) {
            contextString.addValueObserver(this::handleContextString);
            this.contextName = contextString.get();
        }
        this.parameterName = name.get();
        target.getEncoder().isUpdatingTargetValue().addValueObserver(this::handleUpdating);
    }
    
    private void handleContextString(String contextName) {
        this.contextName = contextName;
    }
    
    private void handleParameterName(String name) {
        if (this.contextName != null && contextName.isBlank()) {
            this.parameterName = StringUtil.shorten(name, 3);
        } else {
            this.parameterName = StringUtil.shorten(name, 14);
        }
    }
    
    private void handleValueChange(String displayValue) {
        this.displayValue = displayValue;
    }
    
    private void handleUpdating(boolean updating) {
        if (updating && isActive()) {
            if (contextName != null && contextName.length() > 0) {
                screen.notifyOverlay(contextName, parameterName, displayValue);
            } else {
                screen.notifyOverlay(parameterName, displayValue);
            }
        }
    }
    
    @Override
    protected void deactivate() {
        
    }
    
    @Override
    protected void activate() {
        
    }
}

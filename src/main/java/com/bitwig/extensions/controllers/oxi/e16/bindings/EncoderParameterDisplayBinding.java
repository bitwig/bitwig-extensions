package com.bitwig.extensions.controllers.oxi.e16.bindings;

import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.StringValue;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiScreen;
import com.bitwig.extensions.framework.Binding;

public class EncoderParameterDisplayBinding extends Binding<Parameter, OxiEncoder> {
    
    private String displayValue;
    private final OxiScreen screen;
    private String parameterName;
    
    public EncoderParameterDisplayBinding(final Parameter source, final OxiEncoder target, StringValue name,
        OxiScreen screen) {
        super(source, target);
        this.screen = screen;
        source.displayedValue().addValueObserver(this::handleValueChange);
        name.addValueObserver(this::handleParameterName);
        target.getEncoder().isUpdatingTargetValue().addValueObserver(this::handleUpdating);
    }
    
    private void handleParameterName(String name) {
        this.parameterName = name;
    }
    
    private void handleValueChange(String displayValue) {
        this.displayValue = displayValue;
    }
    
    private void handleUpdating(boolean updating) {
        if (updating && isActive()) {
            screen.clearScreen();
            screen.drawStringFramed(
                3, 20, "%s %s".formatted(parameterName, displayValue), OxiFonts.LARGE_FONT, true, 3);
            screen.update();
        }
    }
    
    @Override
    protected void deactivate() {
    
    }
    
    @Override
    protected void activate() {
    
    }
}

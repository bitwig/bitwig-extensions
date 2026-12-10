package com.bitwig.extensions.controllers.oxi.e16;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.bitwig.extension.controller.ControllerExtension;
import com.bitwig.extension.controller.ControllerExtensionDefinition;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.HardwareSurface;
import com.bitwig.extensions.framework.di.Context;

public class OxiE16ControlExtension extends ControllerExtension {
    private static ControllerHost debugHost;
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("hh:mm:ss SSS");
    
    private HardwareSurface surface;
    private Context diContext;
    private OxiE16MidiProcessor midiProcessor;
    
    public static void println(final String format, final Object... args) {
        if (debugHost != null) {
            final LocalDateTime now = LocalDateTime.now();
            debugHost.println(now.format(DF) + " > " + String.format(format, args));
        }
    }
    
    protected OxiE16ControlExtension(final ControllerExtensionDefinition definition, final ControllerHost host) {
        super(definition, host);
    }
    
    @Override
    public void init() {
        debugHost = getHost();
        diContext = new Context(this);
        surface = diContext.getService(HardwareSurface.class);
        midiProcessor = new OxiE16MidiProcessor(getHost());
        diContext.registerService(OxiE16MidiProcessor.class, midiProcessor);
        
        midiProcessor.init();
        diContext.activate();
    }
    
    @Override
    public void exit() {
        diContext.deactivate();
        midiProcessor.exit();
    }
    
    @Override
    public void flush() {
        surface.updateHardware();
    }
    
}

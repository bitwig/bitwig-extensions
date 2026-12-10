package com.bitwig.extensions.controllers.oxi.e16.controls;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import com.bitwig.extension.controller.api.HardwareSurface;
import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.MultiStateHardwareLight;
import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.RelativeHardwareKnob;
import com.bitwig.extension.controller.api.StringValue;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderParameterScreenBinding;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingParameterBinding;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingPatternBinding;
import com.bitwig.extensions.controllers.oxi.e16.bindings.RelativeValueBinding;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.led.FixedPattern;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingPatternState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class OxiEncoder {
    
    private final RelativeHardwareKnob encoder;
    private final OxiButton pushButton;
    private final int index;
    private final OxiE16MidiProcessor midiProcessor;
    private final OxiRingLed ringLED;
    private final MultiStateHardwareLight ringLight;
    
    public OxiEncoder(final int index, final HardwareSurface surface, OxiButton pushButton,
        final OxiE16MidiProcessor midiProcessor) {
        this.index = index;
        this.midiProcessor = midiProcessor;
        this.pushButton = pushButton;
        encoder = surface.createRelativeHardwareKnob("ENCODER_" + (index + 1));
        ringLight = surface.createMultiStateHardwareLight("ENCODE_LIGHT_%d".formatted(index + 1));
        ringLight.state().onUpdateHardware(this::updateState);
        this.ringLED = new OxiRingLed(index, midiProcessor, ringLight);
        encoder.setAdjustValueMatcher(midiProcessor.createEncoderMatcher(index + 1));
        encoder.setStepSize(0.05);
    }
    
    private void updateState(final InternalHardwareLightState internalHardwareLightState) {
        if (internalHardwareLightState instanceof final OxiRgbColor colorState) {
            midiProcessor.updateEncoderRing(index, colorState);
        } else if (internalHardwareLightState instanceof final OxiRingPatternState patternState) {
            midiProcessor.updateEncoderPattern(patternState.toPattern(index));
        }
    }
    
    public RelativeHardwareKnob getEncoder() {
        return encoder;
    }
    
    public OxiButton getPushButton() {
        return pushButton;
    }
    
    public OxiRingLed getRingLED() {
        return ringLED;
    }
    
    public void bindParameter(final Layer layer, final Parameter parameter) {
        final RelativeValueBinding binding = new RelativeValueBinding(encoder, parameter);
        layer.addBinding(binding);
    }
    
    public void bindParameter(final Layer layer, final Parameter parameter, StringValue trackName,
        String fixedParamValue, ScreenOverlay screenOverlay) {
        final RelativeValueBinding binding = new RelativeValueBinding(encoder, parameter);
        layer.addBinding(binding);
        layer.addBinding(
            new EncoderParameterScreenBinding(
                parameter, this, trackName, new BasicStringValue(fixedParamValue), screenOverlay));
    }
    
    public void bindParameter(final Layer layer, final Parameter parameter, ValueObject<OxiRgbColor> color) {
        final RelativeValueBinding binding = new RelativeValueBinding(encoder, parameter);
        layer.addBinding(binding);
        layer.addBinding(new EncoderRingParameterBinding(parameter, this.ringLED, color));
    }
    
    public void bindTrackParameter(final Layer layer, final Parameter parameter, StringValue trackName,
        String fixedParamValue, ValueObject<OxiRgbColor> color, ScreenOverlay screenOverlay) {
        final RelativeValueBinding binding = new RelativeValueBinding(encoder, parameter);
        layer.addBinding(binding);
        layer.addBinding(new EncoderRingParameterBinding(parameter, this.ringLED, color));
        layer.addBinding(
            new EncoderParameterScreenBinding(
                parameter, this, trackName, new BasicStringValue(fixedParamValue), screenOverlay));
    }
    
    public void bindTrackParameter(final Layer layer, final Parameter parameter, StringValue trackName,
        OxiRgbColor color, ScreenOverlay screenOverlay) {
        bindTrackParameter(layer, parameter, trackName, new ValueObject<>(color), screenOverlay);
    }
    
    public void bindTrackParameter(final Layer layer, final Parameter parameter, StringValue trackName,
        ValueObject<OxiRgbColor> color, ScreenOverlay screenOverlay) {
        final RelativeValueBinding binding = new RelativeValueBinding(encoder, parameter);
        layer.addBinding(binding);
        layer.addBinding(new EncoderRingParameterBinding(parameter, this.ringLED, color));
        layer.addBinding(
            new EncoderParameterScreenBinding(parameter, this, trackName, parameter.name(), screenOverlay));
    }
    
    /**
     * @return the layer of the second parameter, active while the encoder is pressed
     */
    public Layer bindDualParameter(int index, Layer layer, Parameter parameter1, Parameter parameter2,
        ValueObject<OxiRgbColor> colorSource1, ValueObject<OxiRgbColor> colorSource2, ScreenOverlay screenOverlay,
        StringValue headerName) {
        return bindDualParameter(index, layer, parameter1, parameter2, colorSource1, colorSource2, screenOverlay,
            headerName, () -> true);
    }

    /**
     * @param secondEnabled false while a press must not switch to the second parameter, e.g. on a SHIFT page whose
     *                      layer is below the layer of the second parameter
     * @return the layer of the second parameter, active while the encoder is pressed
     */
    public Layer bindDualParameter(int index, Layer layer, Parameter parameter1, Parameter parameter2,
        ValueObject<OxiRgbColor> colorSource1, ValueObject<OxiRgbColor> colorSource2, ScreenOverlay screenOverlay,
        StringValue headerName, BooleanSupplier secondEnabled) {
        final Layer shiftLayer = new Layer(layer.getLayers(), "%s_%d".formatted(layer.getName(), index));
        final RelativeValueBinding binding1 = new RelativeValueBinding(encoder, parameter1);
        EncoderParameterScreenBinding overlayBinding1 =
            new EncoderParameterScreenBinding(parameter1, this, headerName, parameter1.name(), screenOverlay);
        final EncoderRingParameterBinding ringBinding1 =
            new EncoderRingParameterBinding(parameter1, ringLED, colorSource1);
        
        layer.addBinding(binding1);
        layer.addBinding(ringBinding1);
        layer.addBinding(overlayBinding1);
        this.pushButton.bindIsPressed(layer, pressed -> shiftLayer.setIsActive(pressed && secondEnabled.getAsBoolean()));
        
        final RelativeValueBinding binding2 = new RelativeValueBinding(encoder, parameter2);
        EncoderParameterScreenBinding overlayBinding2 =
            new EncoderParameterScreenBinding(parameter2, this, headerName, parameter2.name(), screenOverlay);
        final EncoderRingParameterBinding ringBinding2 =
            new EncoderRingParameterBinding(parameter2, ringLED, colorSource2);
        shiftLayer.addBinding(binding2);
        shiftLayer.addBinding(ringBinding2);
        shiftLayer.addBinding(overlayBinding2);
        return shiftLayer;
    }
    
    
    public void bindDualParameter(int index, final Layer layer, StringValue headLineName, final Parameter parameter1,
        final Parameter parameter2, OxiRgbColor color1, OxiRgbColor color2, ScreenOverlay screenOverlay) {
        final RelativeValueBinding binding1 = new RelativeValueBinding(encoder, parameter1);
        EncoderRingParameterBinding ringBinding1 =
            new EncoderRingParameterBinding(parameter1, this.ringLED, new ValueObject<>(color1));
        EncoderParameterScreenBinding overlayBinding1 =
            new EncoderParameterScreenBinding(parameter1, this, headLineName, parameter1.name(), screenOverlay);
        
        final Layer shiftLayer = new Layer(layer.getLayers(), "%s_%d".formatted(layer.getName(), index));
        layer.addBinding(binding1);
        layer.addBinding(ringBinding1);
        layer.addBinding(overlayBinding1);
        this.pushButton.bindIsPressed(layer, pressed -> shiftLayer.setIsActive(pressed));
        
        final RelativeValueBinding binding2 = new RelativeValueBinding(encoder, parameter2);
        EncoderRingParameterBinding ringBinding2 =
            new EncoderRingParameterBinding(parameter2, this.ringLED, new ValueObject<>(color2));
        EncoderParameterScreenBinding overlayBinding2 =
            new EncoderParameterScreenBinding(parameter2, this, headLineName, parameter2.name(), screenOverlay);
        shiftLayer.addBinding(binding2);
        shiftLayer.addBinding(ringBinding2);
        shiftLayer.addBinding(overlayBinding2);
    }
    
    public void bindIncrement(final Layer layer, IntConsumer action) {
        layer.bind(encoder, midiProcessor.createIncHandler(action));
    }
    
    
    public void bindEmptyIncrement(final Layer layer) {
        layer.bind(
            encoder, midiProcessor.createIncHandler(inc -> {
            
            }));
    }
    
    public void bindLight(final Layer layer, Supplier<InternalHardwareLightState> lightStateSupplier) {
        layer.bindLightState(lightStateSupplier, ringLight);
    }
    
    public void bindEmpty(Layer layer) {
        bindIncrement(layer, inc -> {});
        layer.addBinding(new EncoderRingPatternBinding(FixedPattern.OFF, ringLED));
    }
    
    public void bindEmptyAll(Layer layer) {
        bindIncrement(layer, inc -> {});
        layer.addBinding(new EncoderRingPatternBinding(FixedPattern.OFF, ringLED));
        getPushButton().bindPressed(layer, () -> {});
    }
    
}

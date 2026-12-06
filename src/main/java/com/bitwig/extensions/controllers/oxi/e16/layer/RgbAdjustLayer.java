package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.List;

import com.bitwig.extension.controller.api.Track;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingIntBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.display.LineScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicDoubleValue;
import com.bitwig.extensions.framework.values.BasicIntegerValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class RgbAdjustLayer extends Layer {
    
    private final LineScreenConfiguration screenConfiguration;
    private final BasicDoubleValue factorRed = new BasicDoubleValue();
    private final BasicDoubleValue factorGreen = new BasicDoubleValue();
    private final BasicDoubleValue factorBlue = new BasicDoubleValue();
    private final BasicDoubleValue brightness = new BasicDoubleValue();
    private final ValueObject<OxiRgbColor> compareColor;
    private final ValueObject<OxiRgbColor> trackColor;
    private final ValueObject<OxiRgbColor> adjustColor;
    
    public RgbAdjustLayer(final Layers layers, OxiViewControl viewControl, OxiHwElements hwElements,
        OxiE16MidiProcessor midiProcessor) {
        super(layers, "RGB_LAYER");
        screenConfiguration = new LineScreenConfiguration(midiProcessor.getScreen());
        screenConfiguration.setTitle("RGB Adjustment");
        final List<OxiEncoder> encoders = hwElements.getEncoders();
        
        final OxiEncoder redEncoder = encoders.get(8);
        final OxiEncoder greenEncoder = encoders.get(9);
        final OxiEncoder blueEncoder = encoders.get(10);
        final OxiEncoder brightNessEncoder = encoders.get(11);
        
        final OxiButton button = redEncoder.getPushButton();
        button.bindPressed(this, this::resetFactor);
        final TrackBank trackBank = viewControl.getTrackBank();
        final Track track = trackBank.getItemAt(0);
        trackColor = new ValueObject<>(OxiRgbColor.OFF);
        compareColor = new ValueObject<>(OxiRgbColor.OFF);
        adjustColor = new ValueObject<>(OxiRgbColor.OFF);
        track.color().addValueObserver((r, g, b) -> {
            trackColor.set(OxiRgbColor.fromRgbDirect(r, g, b));
            adjustColor.set(OxiRgbColor.fromRgb(r, g, b));
            update();
        });
        
        trackColor.addValueObserver(newColor -> update());
        
        final OxiRingLed trackRing = encoders.get(12).getRingLED();
        final OxiRingLed compareRing = encoders.get(13).getRingLED();
        final OxiRingLed modeRing = encoders.get(15).getRingLED();
        
        this.addBinding(new EncoderRingIntBinding(new BasicIntegerValue(16000), trackRing, trackColor));
        this.addBinding(new EncoderRingIntBinding(new BasicIntegerValue(16000), compareRing, compareColor));
        this.addBinding(new EncoderRingIntBinding(new BasicIntegerValue(16000), modeRing, adjustColor));
        
        factorRed.set(1.0);
        factorGreen.set(1.0);
        factorBlue.set(1.0);
        brightness.set(1.0);
        redEncoder.bindIncrement(
            this, inc -> {
                factorRed.inc(inc * 0.05);
                update();
            });
        greenEncoder.bindIncrement(
            this, inc -> {
                factorGreen.inc(inc * 0.05);
                update();
            });
        blueEncoder.bindIncrement(
            this, inc -> {
                factorBlue.inc(inc * 0.05);
                update();
            });
        brightNessEncoder.bindIncrement(
            this, inc -> {
                brightness.inc(inc * 0.05);
                update();
            });
    }
    
    private void resetFactor() {
        factorRed.set(1);
        factorBlue.set(1);
        factorGreen.set(1);
        brightness.set(1);
        update();
    }
    
    public void update() {
        OxiRgbColor col = trackColor.get();
        int red = (int) (col.getRed() * factorRed.get() * brightness.get());
        int green = (int) (col.getGreen() * factorGreen.get() * brightness.get());
        int blue = (int) (col.getBlue() * factorBlue.get() * brightness.get());
        compareColor.set(new OxiRgbColor(red, green, blue));
        screenConfiguration.setLine(0, "SRC %03d %03d %03d".formatted(col.getRed(), col.getGreen(), col.getBlue()));
        screenConfiguration.setLine(
            1, "%1.2f %1.2f %1.2f  %1.2f".formatted(
                factorRed.get(), factorGreen.get(), factorBlue.get(),
                brightness.get()));
        screenConfiguration.setLine(
            3, "RES %03d %03d %03d ".formatted(
                compareColor.get().getRed(), compareColor.get().getGreen(),
                compareColor.get().getBlue()));
        screenConfiguration.paint();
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

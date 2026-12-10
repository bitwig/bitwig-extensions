package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.List;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.Track;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderBooleanFullBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class MixerLayerLegacy extends OxiLayer {
    
    private final TrackBank trackBank;
    private final ScreenLayer armStopLayer;
    private final ScreenLayer muteSoloLayer;
    private ButtonMode buttonMode = ButtonMode.MUTE_SOLO;
    
    private enum ButtonMode {
        MUTE_SOLO,
        ARM_STOP
    }
    
    public MixerLayerLegacy(final Layers layers, OxiViewControl viewControl, OxiHwElements hwElements,
        OxiE16MidiProcessor midiProcessor, LayerCollection layerCollection) {
        super(layers, "MIXER", layerCollection, midiProcessor.getScreen());
        muteSoloLayer = new ScreenLayer(layers, "SHIFT_BUTTON_LAYER", midiProcessor.getScreen());
        armStopLayer = new ScreenLayer(layers, "%_STOP_LAYER", midiProcessor.getScreen());
        
        final OxiButton shiftButton = hwElements.getShiftButton();
        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);
        
        trackBank = viewControl.getTrackBank();
        trackBank.setShouldShowClipLauncherFeedback(true);
        final List<OxiEncoder> encoders = hwElements.getEncoders();
        
        viewControl.getChanelIndex().addValueObserver(this::updateChannelIndex);
        setTitleIcon(OxiStaticImages.MINI_MIX);
        
        for (int i = 0; i < 4; i++) {
            int trackIndex = i;
            final Track track = trackBank.getItemAt(i);
            final ValueObject<OxiRgbColor> trackColor = new ValueObject<OxiRgbColor>(OxiRgbColor.OFF);
            track.name().addValueObserver(name -> updateTrackName(trackIndex, name));
            BasicStringValue overlayTrackName = new BasicStringValue();
            track.name().addValueObserver(name -> overlayTrackName.set(StringUtil.shorten(name, 10)));
            track.color().addValueObserver((r, g, b) -> trackColor.set(OxiRgbColor.fromRgb(r, g, b)));
            applyFont(3, i, OxiFonts.STD_FONT);
            
            final OxiEncoder fx1Encoder = encoders.get(0 + i);
            fx1Encoder.bindTrackParameter(
                this, track.sendBank().getItemAt(0), overlayTrackName,
                new ValueObject<>(OxiRgbColor.YELLOW), this);
            
            final OxiEncoder fx2Encoder = encoders.get(4 + i);
            fx2Encoder.bindTrackParameter(
                this, track.sendBank().getItemAt(1), overlayTrackName,
                new ValueObject<>(OxiRgbColor.YELLOW), this);
            
            final OxiEncoder panEncoder = encoders.get(8 + i);
            panEncoder.bindTrackParameter(
                this, track.pan(), overlayTrackName, new ValueObject<>(OxiRgbColor.ORANGE), this);
            final OxiEncoder volumeEncoder = encoders.get(12 + i);
            
            volumeEncoder.bindTrackParameter(this, track.volume(), overlayTrackName, "Vol", trackColor, this);
            
            fx2Encoder.getPushButton().bindPressed(muteSoloLayer, () -> track.solo().toggleUsingPreferences(false));
            muteSoloLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.solo(), fx2Encoder.getRingLED(), OxiRgbColor.YELLOW, OxiRgbColor.YELLOW_DIM));
            
            panEncoder.getPushButton().bindPressed(muteSoloLayer, () -> track.mute().toggle());
            muteSoloLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.mute(), panEncoder.getRingLED(), OxiRgbColor.ORANGE, OxiRgbColor.ORANGE_DIM));
            track.mute().addValueObserver(muted -> this.handleMute(trackIndex, muted));
            track.solo().addValueObserver(soloed -> this.handleSolo(trackIndex, soloed));
            
            fx2Encoder.getPushButton().bindPressed(armStopLayer, () -> track.arm().toggle());
            armStopLayer.addBinding(new EncoderBooleanFullBinding(
                track.arm(), fx2Encoder.getRingLED(), OxiRgbColor.RED,
                OxiRgbColor.RED_DIM));
            track.arm().addValueObserver(armed -> this.handleArm(trackIndex, armed));
            
            armStopLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.isStopped(), panEncoder.getRingLED(), OxiRgbColor.OFF,
                    OxiRgbColor.WHITE_DIM));
            
            track.isStopped().addValueObserver(stopped -> this.handleStop(trackIndex, stopped));
            panEncoder.getPushButton().bindPressed(armStopLayer, () -> track.stop());
        }
        final MatrixScreenConfiguration muteSoloScreen = muteSoloLayer.getScreenConfig();
        muteSoloScreen.setIcon(0, 3, OxiStaticImages.TRK_NAV_ICON);
        muteSoloScreen.setIcon(0, 2, OxiStaticImages.SCENE_NAV_ICON);
        muteSoloScreen.setIcon(0, 0, OxiStaticImages.TO_ARM_STOP);
        muteSoloScreen.setTitle("Solo/Mute");
        armStopLayer.getScreenConfig().setTitle("Arm/Stop");
        armStopLayer.getScreenConfig().setIcon(0, 3, OxiStaticImages.TRK_NAV_ICON);
        armStopLayer.getScreenConfig().setIcon(0, 2, OxiStaticImages.SCENE_NAV_ICON);
        armStopLayer.getScreenConfig().setIcon(0, 0, OxiStaticImages.TO_MUTE_SOLO);
        
        final OxiEncoder modeChangeEncoder = encoders.get(0);
        modeChangeEncoder.bindIncrement(shiftLayer, inc -> stepButtonMode(1));
        modeChangeEncoder.getPushButton().bindPressed(shiftLayer, () -> stepButtonMode(1));
        modeChangeEncoder.bindLight(shiftLayer, () -> getMuteModeState());
        
        encoders.get(1).bindEmpty(shiftLayer);
        encoders.get(2).bindEmpty(shiftLayer);
        setUpTrackNavigation(shiftLayer, hwElements.getEncoders().get(3), viewControl, true);
        setSceneNavigation(shiftLayer, encoders.get(2), viewControl, true);
        //setUpTrackBankNavigation(shiftLayer, viewControl, encoders.get(3));
    }
    
    private InternalHardwareLightState getMuteModeState() {
        if (buttonMode == ButtonMode.MUTE_SOLO) {
            return OxiRgbColor.ORANGE_DIM;
        }
        return OxiRgbColor.RED;
    }
    
    private void stepButtonMode(final int dir) {
        if (buttonMode == ButtonMode.MUTE_SOLO) {
            buttonMode = ButtonMode.ARM_STOP;
        } else {
            buttonMode = ButtonMode.MUTE_SOLO;
        }
        armStopLayer.setIsActive(buttonMode == ButtonMode.ARM_STOP);
        muteSoloLayer.setIsActive(buttonMode == ButtonMode.MUTE_SOLO);
    }
    
    protected ScreenConfiguration getCurrentScreen() {
        if (shiftLayer.isActive()) {
            if (buttonMode == ButtonMode.MUTE_SOLO) {
                return muteSoloLayer.getScreenConfig();
            }
            return armStopLayer.getScreenConfig();
        }
        return screenConfig;
    }
    
    
    private void handleStop(final int trackIndex, final boolean stopped) {
        armStopLayer.getScreenConfig() //
            .getCell(2, trackIndex) //
            .setText(null) //
            .setImage(stopped ? OxiStaticImages.STOP_TRACK : OxiStaticImages.PLAY_TRACK);
        armStopLayer.getScreenConfig().markDirty();
    }
    
    private void handleArm(final int trackIndex, final boolean armed) {
        armStopLayer.getScreenConfig() //
            .getCell(1, trackIndex) //
            .setText(null) //
            .setImage(armed ? OxiStaticImages.ARM_SELECT : OxiStaticImages.ARM_SMALL);
        armStopLayer.getScreenConfig().markDirty();
    }
    
    private void handleMute(final int trackIndex, final boolean muted) {
        muteSoloLayer.getScreenConfig() //
            .getCell(2, trackIndex) //
            .setText(null) //
            .setImage(muted ? OxiStaticImages.MUTE_SMALL_SELECT : OxiStaticImages.MUTE_SMALL);
        muteSoloLayer.getScreenConfig().markDirty();
    }
    
    private void handleSolo(final int trackIndex, final boolean soloed) {
        muteSoloLayer.getScreenConfig() //
            .getCell(1, trackIndex) //
            .setText(null) //
            .setImage(soloed ? OxiStaticImages.SOLO_SMALL_SELECT : OxiStaticImages.SOLO_SMALL);
        muteSoloLayer.getScreenConfig().markDirty();
    }
    
    private void setTitleIcon(OxiImage icon) {
        screenConfig.setTitleIcon(icon);
        muteSoloLayer.getScreenConfig().setTitleIcon(icon);
        armStopLayer.getScreenConfig().setTitleIcon(icon);
    }
    
    private void applyFont(int row, int trackIndex, OxiFonts font) {
        screenConfig.setFont(3, trackIndex, OxiFonts.STD_FONT);
        armStopLayer.getScreenConfig().setFont(3, trackIndex, OxiFonts.STD_FONT);
        muteSoloLayer.getScreenConfig().setFont(3, trackIndex, OxiFonts.STD_FONT);
    }
    
    private void setFx1Value(int trackIndex, String fxValue) {
        screenConfig.setValue(0, trackIndex, fxValue);
    }
    
    private void setFx2Value(int trackIndex, String fxValue) {
        screenConfig.setValue(1, trackIndex, fxValue);
    }
    
    private void setPan(int trackIndex, OxiImage image) {
        screenConfig.setIcon(2, trackIndex, image);
    }
    
    private void updateChannelIndex(String channelIndex) {
        screenConfig.setTitle("Mixer %s".formatted(channelIndex));
    }
    
    private void handleShiftPressed(boolean shiftPressed) {
        shiftLayer.setIsActive(shiftPressed);
        shiftLayer.getScreenConfig().setActive(false);
        screenConfig.setActive(!shiftPressed);
        if (shiftPressed) {
            armStopLayer.setIsActive(buttonMode == ButtonMode.ARM_STOP);
            muteSoloLayer.setIsActive(buttonMode == ButtonMode.MUTE_SOLO);
        } else {
            armStopLayer.setIsActive(false);
            muteSoloLayer.setIsActive(false);
        }
    }
    
    private void updateTrackName(final int trackIndex, final String name) {
        String shortName = StringUtil.shorten(name, 5);
        screenConfig.setValue(3, trackIndex, shortName);
        shiftLayer.getScreenConfig().setValue(3, trackIndex, shortName);
        muteSoloLayer.getScreenConfig().setValue(3, trackIndex, shortName);
        armStopLayer.getScreenConfig().setValue(3, trackIndex, shortName);
    }
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        screenConfig.setActive(false);
        shiftLayer.setIsActive(false);
        muteSoloLayer.setIsActive(false);
        armStopLayer.setIsActive(false);
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
    }
}

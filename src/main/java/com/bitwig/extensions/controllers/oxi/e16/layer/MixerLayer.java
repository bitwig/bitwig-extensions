package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.ArrayList;
import java.util.List;

import com.bitwig.extension.controller.api.InternalHardwareLightState;
import com.bitwig.extension.controller.api.Send;
import com.bitwig.extension.controller.api.SendBank;
import com.bitwig.extension.controller.api.Track;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderBooleanFullBinding;
import com.bitwig.extensions.controllers.oxi.e16.bindings.ValueDisplayBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiImage;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.PanIndicator;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class MixerLayer extends OxiLayer {
    
    private final TrackBank trackBank;
    private final ScreenLayer armStopLayer;
    private final ScreenLayer muteSoloLayer;
    /** The layers of the second send of the send encoders, active while an encoder is pressed. */
    private final List<Layer> sendPushLayers = new ArrayList<>();
    private ButtonMode buttonMode = ButtonMode.MUTE_SOLO;
    private boolean modeEncoderPressed;

    private enum ButtonMode {
        MUTE_SOLO,
        ARM_STOP
    }
    
    public MixerLayer(final Layers layers, OxiViewControl viewControl, OxiHwElements hwElements,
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
            track.addIsSelectedInMixerObserver(selected -> updateTrackSelectionState(trackIndex, selected));
            BasicStringValue overlayTrackName = new BasicStringValue();
            track.name().addValueObserver(name -> overlayTrackName.set(StringUtil.shorten(name, 10)));
            track.color().addValueObserver((r, g, b) -> trackColor.set(OxiRgbColor.fromRgb(r, g, b)));
            //track.exists().addValueObserver(exits -> this.handleTrackExists(trackIndex, exits));
            applyFont(3, i, OxiFonts.STD_FONT);
            
            final OxiEncoder fx1Encoder = encoders.get(0 + i);
            final OxiEncoder fx2Encoder = encoders.get(4 + i);
            final OxiEncoder fx3Encoder = encoders.get(8 + i);
            final SendBank sendBank = track.sendBank();
            if (trackIndex == 0) {
                bindSendBankDisplay(sendBank);
            }
            sendPushLayers.add(fx1Encoder.bindDualParameter(
                trackIndex, this, sendBank.getItemAt(0), sendBank.getItemAt(3), sendColor(sendBank.getItemAt(0)),
                sendColor(sendBank.getItemAt(3)), this, track.name(), () -> !shiftLayer.isActive()));
            sendPushLayers.add(fx2Encoder.bindDualParameter(
                trackIndex, this, sendBank.getItemAt(1), sendBank.getItemAt(4), sendColor(sendBank.getItemAt(1)),
                sendColor(sendBank.getItemAt(4)), this, track.name(), () -> !shiftLayer.isActive()));
            sendPushLayers.add(fx3Encoder.bindDualParameter(
                trackIndex, this, sendBank.getItemAt(2), sendBank.getItemAt(5), sendColor(sendBank.getItemAt(2)),
                sendColor(sendBank.getItemAt(5)), this, track.name(), () -> !shiftLayer.isActive()));
            
            final OxiEncoder volumeEncoder = encoders.get(12 + i);
            
            volumeEncoder.bindDualParameter(
                trackIndex, this, track.volume(), track.pan(), trackColor,
                new ValueObject<>(OxiRgbColor.ORANGE), this, track.name());
            
            
            fx2Encoder.getPushButton().bindPressed(muteSoloLayer, () -> track.solo().toggleUsingPreferences(false));
            muteSoloLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.solo(), fx2Encoder.getRingLED(), OxiRgbColor.YELLOW, OxiRgbColor.YELLOW_DIM));
            
            fx3Encoder.getPushButton().bindPressed(muteSoloLayer, () -> track.mute().toggle());
            muteSoloLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.mute(), fx3Encoder.getRingLED(), OxiRgbColor.ORANGE, OxiRgbColor.ORANGE_DIM));
            track.mute().addValueObserver(muted -> this.handleMute(trackIndex, muted));
            track.solo().addValueObserver(soloed -> this.handleSolo(trackIndex, soloed));
            
            fx2Encoder.getPushButton().bindPressed(armStopLayer, () -> track.arm().toggle());
            armStopLayer.addBinding(new EncoderBooleanFullBinding(
                track.arm(), fx2Encoder.getRingLED(), OxiRgbColor.RED,
                OxiRgbColor.RED_DIM));
            track.arm().addValueObserver(armed -> this.handleArm(trackIndex, armed));
            
            armStopLayer.addBinding(
                new EncoderBooleanFullBinding(
                    track.isStopped(), fx3Encoder.getRingLED(), OxiRgbColor.OFF, OxiRgbColor.WHITE_DIM));
            
            track.isStopped().addValueObserver(stopped -> this.handleStop(trackIndex, stopped));
            fx3Encoder.getPushButton().bindPressed(armStopLayer, () -> track.stop());
            PanIndicator panIndicator = new PanIndicator();
            screenConfig.getCell(3, trackIndex).addAddon(panIndicator);
            armStopLayer.getScreenConfig().getCell(3, trackIndex).addAddon(panIndicator);
            muteSoloLayer.getScreenConfig().getCell(3, trackIndex).addAddon(panIndicator);
            this.addBinding(new ValueDisplayBinding(track.pan(), panIndicator, this::handleDisplayUpdate));
        }
        final MatrixScreenConfiguration muteSoloScreen = muteSoloLayer.getScreenConfig();
        muteSoloScreen.setIcon(0, 2, OxiStaticImages.SCENE_NAV_ICON);
        muteSoloScreen.setIcon(0, 0, OxiStaticImages.TO_ARM_STOP);
        muteSoloScreen.setTitle("Solo/Mute");
        armStopLayer.getScreenConfig().setTitle("Arm/Stop");
        armStopLayer.getScreenConfig().setIcon(0, 2, OxiStaticImages.SCENE_NAV_ICON);
        armStopLayer.getScreenConfig().setIcon(0, 0, OxiStaticImages.TO_MUTE_SOLO);
        
        final OxiEncoder modeChangeEncoder = encoders.get(0);
        modeChangeEncoder.bindEmpty(shiftLayer);
        modeChangeEncoder.getPushButton().bindIsPressed(shiftLayer, pressed -> {
            modeEncoderPressed = pressed;
            if (pressed) {
                stepButtonMode(1);
            }
        });
        // Fixed color, lit while pressed, it does not reflect the mode
        modeChangeEncoder.bindLight(
            shiftLayer, () -> modeEncoderPressed ? OxiRgbColor.WHITE : OxiRgbColor.WHITE_DIM);
        
        encoders.get(1).bindEmpty(shiftLayer);
        encoders.get(2).bindEmpty(shiftLayer);
        for (int i = 4; i < 12; i++) { // send encoders are inactive on the shift page
            encoders.get(i).bindEmpty(shiftLayer);
        }
        // Turning selects the track, turning while pressed moves the track bank, as in the clip launcher
        configureTrackEncoder(shiftLayer, encoders.get(3), viewControl,
            List.of(muteSoloScreen, armStopLayer.getScreenConfig()), 0, 3,
            OxiStaticImages.TRK_SEL, OxiStaticImages.TRK_NAV_ICON);
        setSceneNavigation(shiftLayer, encoders.get(2), viewControl, true);
        //setUpTrackBankNavigation(shiftLayer, viewControl, encoders.get(3));
    }
    
    public void handleDisplayUpdate() {
        armStopLayer.getScreenConfig().markDirty();
        screenConfig.markDirty();
        muteSoloLayer.getScreenConfig().markDirty();
    }
    
    /** Ring color of a send: cyan when the send is pre-fader, yellow otherwise. */
    private static ValueObject<OxiRgbColor> sendColor(final Send send) {
        final ValueObject<OxiRgbColor> color = new ValueObject<>(OxiRgbColor.YELLOW);
        send.isPreFader().markInterested();
        send.isPreFader().addValueObserver(pre -> color.set(pre ? OxiRgbColor.CYAN : OxiRgbColor.YELLOW));
        return color;
    }
    
    private void bindSendBankDisplay(final SendBank sendBank) {
        for (int i = 0; i < 3; i++) {
            final int index = i;
            final Send send1 = sendBank.getItemAt(i);
            final Send send2 = sendBank.getItemAt(i + 3);
            send1.name().addValueObserver(name -> {
                screenConfig.setRow(index, combine(name, send2.name().get()));
            });
            send2.name().addValueObserver(name -> {
                screenConfig.setRow(index, combine(send1.name().get(), name));
            });
        }
    }
    
    private String combine(String name1, String name2) {
        if (name2.isBlank()) {
            return name1;
        }
        return name1 + "/" + name2;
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
    
    private void updateChannelIndex(String channelIndex) {
        screenConfig.setTitle("Mixer %s".formatted(channelIndex));
    }
    
    private void handleShiftPressed(boolean shiftPressed) {
        if (!shiftPressed) {
            releaseTrackViewLayers();
        }
        // A send push layer outranks the shift layer: none on the shift page, also not one pressed before SHIFT
        sendPushLayers.forEach(layer -> layer.setIsActive(false));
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
    
    private void updateTrackSelectionState(final int trackIndex, boolean selected) {
        screenConfig.getCell(3, trackIndex).setSelected(selected);
        shiftLayer.getScreenConfig().getCell(3, trackIndex).setSelected(selected);
        muteSoloLayer.getScreenConfig().getCell(3, trackIndex).setSelected(selected);
        armStopLayer.getScreenConfig().getCell(3, trackIndex).setSelected(selected);
    }
    
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        screenConfig.setActive(false);
        shiftLayer.setIsActive(false);
        sendPushLayers.forEach(layer -> layer.setIsActive(false));
        muteSoloLayer.setIsActive(false);
        armStopLayer.setIsActive(false);
        releaseTrackViewLayers();
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
    }
}

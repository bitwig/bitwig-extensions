package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.List;

import com.bitwig.extension.controller.api.CursorRemoteControlsPage;
import com.bitwig.extension.controller.api.RemoteControl;
import com.bitwig.extension.controller.api.Track;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.TrackSpecControl;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderBooleanFullBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.values.DualCellList;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class TrackRemoteControlLayer extends OxiLayer {
    
    private final DualCellList paramNames;
    
    public TrackRemoteControlLayer(final Layers layers, OxiViewControl viewControl, final OxiHwElements hwElements,
        final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection) {
        super(layers, "TRACK_REMOTES", layerCollection, midiProcessor.getScreen());
        screenConfig.setTitle("Track Remotes %s".formatted(viewControl.getChanelIndex().get()));
        final OxiButton shiftButton = hwElements.getShiftButton();
        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);
        
        final List<TrackSpecControl> specControls = viewControl.getSpecControls();
        viewControl.getChanelIndex().addValueObserver(this::updateChannelIndex);
        paramNames = new DualCellList(16);
        shiftLayer.getScreenConfig().setTitle("Track Remotes");
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        final List<OxiEncoder> encoders = hwElements.getEncoders();
        
        for (int i = 0; i < 4; i++) {
            int trackIndex = i;
            final TrackSpecControl trackSpecs = specControls.get(i);
            final Track track = viewControl.getTrackBank().getItemAt(i);
            track.name().addValueObserver(name -> updateTrackName(trackIndex, name));
            track.addIsSelectedInMixerObserver(selected -> updateTrackSelectionState(trackIndex, selected));
            final CursorRemoteControlsPage remotes = trackSpecs.getTrackRemotes();
            BasicStringValue overlayTrackName = new BasicStringValue();
            track.name().addValueObserver(name -> overlayTrackName.set(StringUtil.shorten(name, 10)));
            assignRemotes(hwElements, i, remotes, overlayTrackName);
            shiftScreen.setFont(3, trackIndex, OxiFonts.STD_FONT);
            
            final ValueObject<OxiRgbColor> trackColor = new ValueObject<>(OxiRgbColor.OFF);
            track.color().addValueObserver((r, g, b) -> trackColor.set(OxiRgbColor.fromRgb(r, g, b)));
            final OxiEncoder volumeEncoder = encoders.get(12 + i);
            volumeEncoder.bindDualParameter(
                trackIndex, shiftLayer, track.volume(), track.pan(), trackColor,
                new ValueObject<>(OxiRgbColor.ORANGE), this, overlayTrackName);

            // Like the Solo/Mute page of the mix mode: row 2 toggles solo, row 3 mute
            final OxiEncoder soloEncoder = encoders.get(4 + i);
            soloEncoder.bindEmptyIncrement(shiftLayer);
            soloEncoder.getPushButton().bindPressed(shiftLayer, () -> track.solo().toggleUsingPreferences(false));
            shiftLayer.addBinding(new EncoderBooleanFullBinding(
                track.solo(), soloEncoder.getRingLED(), OxiRgbColor.YELLOW, OxiRgbColor.YELLOW_DIM));
            track.solo().addValueObserver(soloed -> {
                shiftScreen.setIcon(1, trackIndex,
                    soloed ? OxiStaticImages.SOLO_SMALL_SELECT : OxiStaticImages.SOLO_SMALL);
            });

            final OxiEncoder muteEncoder = encoders.get(8 + i);
            muteEncoder.bindEmptyIncrement(shiftLayer);
            muteEncoder.getPushButton().bindPressed(shiftLayer, () -> track.mute().toggle());
            shiftLayer.addBinding(new EncoderBooleanFullBinding(
                track.mute(), muteEncoder.getRingLED(), OxiRgbColor.ORANGE, OxiRgbColor.ORANGE_DIM));
            track.mute().addValueObserver(muted -> {
                shiftScreen.setIcon(2, trackIndex,
                    muted ? OxiStaticImages.MUTE_SMALL_SELECT : OxiStaticImages.MUTE_SMALL);
            });
        }
        paramNames.addListener(this::updateCell);
        hwElements.getEncoders().get(0).bindEmptyAll(shiftLayer);
        hwElements.getEncoders().get(1).bindEmpty(shiftLayer);
        hwElements.getEncoders().get(2).bindEmpty(shiftLayer);
        
        setSceneNavigation(shiftLayer, hwElements.getEncoders().get(2), viewControl, true);
        configureTrackEncoder(shiftLayer, hwElements.getEncoders().get(3), viewControl, shiftScreen.getCell(0, 3),
            OxiStaticImages.TRK_SEL, OxiStaticImages.TRK_NAV_ICON);
        shiftScreen.setIcon(0, 2, OxiStaticImages.SCENE_NAV_ICON);
    }
    
    private void assignRemotes(final OxiHwElements hwElements, final int trackIndex,
        final CursorRemoteControlsPage remotes, final BasicStringValue overlayTrackName) {
        for (int row = 0; row < 4; row++) {
            final OxiEncoder encoder = hwElements.getEncoders().get(row * 4 + trackIndex);
            final RemoteControl param1 = remotes.getParameter(row);
            final RemoteControl param2 = remotes.getParameter(row + 4);
            final int cellIndex = row * 4 + trackIndex;
            encoder.bindDualParameter(
                cellIndex, this, overlayTrackName, param1, param2,
                OxiRgbColor.REMOTES_COLORS[row], OxiRgbColor.REMOTES_COLORS[row + 4], this);
            param1.name().addValueObserver(name -> paramNames.setSet1(cellIndex, StringUtil.shorten(name, 4)));
            param2.name().addValueObserver(name -> paramNames.setSet2(cellIndex, StringUtil.shorten(name, 4)));
            encoder.getPushButton().bindIsPressed(this, pressed -> paramNames.setLayer2Active(cellIndex, pressed));
        }
    }
    
    private void updateCell(final int cellIndex, final String value) {
        int row = cellIndex / 4;
        int col = cellIndex % 4;
        screenConfig.setFont(row, col, OxiFonts.STD_FONT);
        screenConfig.setValue(row, col, value);
    }
    
    private void handleShiftPressed(boolean shiftPressed) {
        if (!shiftPressed) {
            releaseTrackViewLayers();
        }
        shiftLayer.setIsActive(shiftPressed);
        screenConfig.setActive(!shiftPressed);
    }
    
    private void updateChannelIndex(String channelIndex) {
        screenConfig.setTitle("Tr.Remotes %s".formatted(channelIndex));
    }
    
    private void updateTrackName(final int trackIndex, final String name) {
        String shortName = StringUtil.shorten(name, 5);
        shiftLayer.getScreenConfig().setValue(3, trackIndex, shortName);
    }
    
    private void updateTrackSelectionState(final int trackIndex, boolean selected) {
        shiftLayer.getScreenConfig().getCell(3, trackIndex).setSelected(selected);
    }
    
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        shiftLayer.setIsActive(false);
        releaseTrackViewLayers();
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
    }
    
    
}

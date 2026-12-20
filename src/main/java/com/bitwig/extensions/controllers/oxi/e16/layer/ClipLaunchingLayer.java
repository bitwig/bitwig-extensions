package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extension.controller.api.*;
import com.bitwig.extensions.controllers.oxi.e16.LauncherColumnNavigation;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingScrollBinding;
import com.bitwig.extensions.controllers.oxi.e16.bindings.LauncherColumnValueBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixCell;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRingFillState;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.LayoutType;
import com.bitwig.extensions.framework.values.ValueObject;

public class ClipLaunchingLayer extends OxiLayer {

    private static final OxiRgbColor PLAY_COLOR = OxiRgbColor.GREEN_MID;
    private static final OxiRgbColor REC_COLOR = OxiRgbColor.RED_DIM;
    private static final OxiRgbColor PLAY_SCENE_COLOR = OxiRgbColor.GREEN_MID;
    /**
     * The encoders that scroll the scenes and the tracks without SHIFT, the last two of the first row.
     */
    private static final int SCENE_SCROLL_ENCODER = 2;
    private static final int TRACK_SCROLL_ENCODER = 3;

    private final OxiRgbColor[][] clipColors = new OxiRgbColor[4][4];
    private final OxiRgbColor[] sceneColors = new OxiRgbColor[4];
    private final Transport transport;
    private boolean clipLauncherOverdub;
    private int pingValue;
    private final OxiViewControl viewControl;

    private final ScreenLayer arrangerLayer;
    private final ScreenLayer arrangerShiftLayer;

    public ClipLaunchingLayer(final Layers layers, OxiViewControl viewControl, OxiHwElements hwElements,
                              OxiE16MidiProcessor midiProcessor, LayerCollection layerCollection) {
        super(layers, "MIXER", layerCollection, midiProcessor.getScreen());
        arrangerLayer = new ScreenLayer(layers, "Arranger_layer", midiProcessor.getScreen());
        screenConfig.setTitleIcon(OxiStaticImages.MINI_LAUNCH);
        arrangerShiftLayer = new ScreenLayer(layers, "Arranger_SHIFT_layer", midiProcessor.getScreen());

        shiftLayer.getScreenConfig().setTitleIcon(OxiStaticImages.MINI_LAUNCH);

        screenConfig.setTitle("Clip Launch");
        arrangerLayer.getScreenConfig().setTitle("Clip Launch");
        arrangerLayer.getScreenConfig().setTitleIcon(OxiStaticImages.MINI_LAUNCH);
        arrangerShiftLayer.getScreenConfig().setTitle("Scene Launch");
        shiftLayer.getScreenConfig().setTitle("Scene Launch");
        this.viewControl = viewControl;
        this.viewControl.getPanelLayout().addValueObserver(layoutType -> handleLayoutChange(layoutType));
        this.transport = viewControl.getTransport();
        this.transport.isPlaying().markInterested();
        this.transport.isClipLauncherOverdubEnabled().addValueObserver(overdub -> this.clipLauncherOverdub = overdub);
        final LauncherColumnBank columnLauncherBank = viewControl.getColumnLauncherBank();
        for (int i = 0; i < 4; i++) {
            final int trackIndex = i;
            final LauncherColumnBankItem column = columnLauncherBank.getItemAt(i);
            column.launcherClipProgress().markInterested();
            column.isQueuedForStop().markInterested();
            column.isAutomationLane().markInterested();

            // The column is a track or an automation lane, the track only exists while it is a track
            final Track track = column.track();
            column.name().addValueObserver(name -> updateTrackName(trackIndex, name));
            track.addIsSelectedInMixerObserver(selected -> updateTrackSelectionState(trackIndex, selected));

            this.addBinding(new LauncherColumnValueBinding(
                    hwElements.getEncoders().get(12 + trackIndex).getEncoder(), column, this));
            arrangerLayer.addBinding(new LauncherColumnValueBinding(
                    hwElements.getEncoders().get(trackIndex * 4).getEncoder(), column, this));

            for (int j = 0; j < 4; j++) {
                int sceneIndex = j;
                clipColors[i][j] = OxiRgbColor.OFF;
                final ClipLauncherSlot slot = column.clipLauncherSlotBank().getItemAt(sceneIndex);
                prepareClipSlot(slot, trackIndex, sceneIndex);

                final OxiEncoder encoder = hwElements.getEncoders().get(sceneIndex * 4 + trackIndex);
                bindTurn(this, hwElements, sceneIndex * 4 + trackIndex);
                encoder.getPushButton()
                        .bindIsPressed(this, pressed -> handleLaunch(pressed, slot, trackIndex, sceneIndex));
                encoder.bindLight(this, () -> getColorState(slot, trackIndex, sceneIndex, column));
                screenConfig.setFont(3, trackIndex, OxiFonts.STD_FONT);

                final OxiEncoder arrangerEncoder = hwElements.getEncoders().get(trackIndex * 4 + sceneIndex);
                bindTurn(arrangerLayer, hwElements, trackIndex * 4 + sceneIndex);
                arrangerEncoder.getPushButton()
                        .bindIsPressed(arrangerLayer, pressed -> handleLaunch(pressed, slot, trackIndex, sceneIndex));
                arrangerEncoder.bindLight(arrangerLayer, () -> getColorState(slot, trackIndex, sceneIndex, column));
                arrangerLayer.getScreenConfig().setFont(trackIndex, 0, OxiFonts.STD_FONT);
                arrangerLayer.getScreenConfig().getCell(trackIndex, 0).setCentered(false).setXOffset(2)
                        .setSelectionXOffset(-2);
            }
        }
        midiProcessor.addPingListener(this::handlePingValue);
        final OxiButton shiftButton = hwElements.getShiftButton();

        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);


        configureSceneLaunching(hwElements, columnLauncherBank);
        configureShiftLayer(shiftLayer, hwElements);
        configureShiftArrangerLayer(arrangerShiftLayer, hwElements);
    }

    /**
     * Turning a clip encoder does nothing, except for the two that scroll the tracks and the scenes. They show no
     * overlay, it would cover the track names.
     */
    private void bindTurn(final Layer layer, final OxiHwElements hwElements, final int encoderIndex) {
        final OxiEncoder encoder = hwElements.getEncoders().get(encoderIndex);
        if (encoderIndex == TRACK_SCROLL_ENCODER) {
            encoder.bindIncrement(layer, viewControl.getColumnNavigation()::scrollBy);
        } else if (encoderIndex == SCENE_SCROLL_ENCODER) {
            encoder.bindIncrement(layer, viewControl::scrollSceneView);
        } else {
            encoder.bindEmptyIncrement(layer);
        }
    }

    private void configureSceneLaunching(final OxiHwElements hwElements, final LauncherColumnBank columnBank) {
        final SceneBank scenes = columnBank.sceneBank();
        for (int i = 0; i < scenes.getSizeOfBank(); i++) {
            int sceneIndex = i;
            sceneColors[i] = OxiRgbColor.OFF;
            final OxiEncoder encoder = hwElements.getEncoders().get(i * 4);
            final Scene scene = scenes.getItemAt(i);
            scene.color().addValueObserver(
                    (r, g, b) -> sceneColors[sceneIndex] = OxiRgbColor.fromRgb(r, g, b, PLAY_SCENE_COLOR));
            encoder.getPushButton().bindPressed(shiftLayer, () -> scene.launch());
            encoder.bindLight(shiftLayer, () -> getSceneColorState(sceneIndex));
            scene.name().addValueObserver(name -> {
                shiftLayer.getScreenConfig().getCell(sceneIndex, 0).setText(StringUtil.shorten(name, 7));
                shiftLayer.getScreenConfig().markDirty();
                arrangerShiftLayer.getScreenConfig().getCell(0, sceneIndex).setText(StringUtil.shorten(name, 5));
                arrangerShiftLayer.getScreenConfig().markDirty();
            });
            arrangerShiftLayer.getScreenConfig().getCell(0, sceneIndex).setFont(OxiFonts.STD_FONT).setCentered(false);

            shiftLayer.getScreenConfig().getCell(sceneIndex, 0) //
                    .setFont(OxiFonts.STD_FONT) //
                    .setCentered(false) //
                    .setImage(OxiStaticImages.LAUNCH_ARROW_7);

            final OxiEncoder arrangerEncoder = hwElements.getEncoders().get(i);
            arrangerEncoder.getPushButton().bindPressed(arrangerShiftLayer, () -> scene.launch());
            arrangerEncoder.bindLight(arrangerShiftLayer, () -> getSceneColorState(sceneIndex));
        }
    }

    private void configureShiftLayer(ScreenLayer layer, OxiHwElements hwElements) {
        final MatrixCell sceneSel = layer.getScreenConfig().getCell(0, 2);
        sceneSel.setImage(OxiStaticImages.SCENE_NAV_ICON).setXOffset(15);
        layer.getScreenConfig().markDirty();

        setSceneNavigation(layer, hwElements.getEncoders().get(2), viewControl, false);
        configureTrackEncoder(layer, hwElements.getEncoders().get(3), viewControl,
                layer.getScreenConfig().getCell(0, 3),
                OxiStaticImages.TRK_SEL, OxiStaticImages.TRK_NAV_ICON);
        hwElements.getEncoders().get(1).bindEmptyAll(layer);

        mapStopAll(layer, hwElements);
        mapPlayFunction(hwElements.getEncoders().get(11), viewControl, layer, 15);
        hwElements.getEncoders().get(9).bindEmptyAll(layer);
        mapRestoreAutomation(layer, hwElements);

        hwElements.getEncoders().get(5).bindEmptyAll(layer);
        hwElements.getEncoders().get(6).bindEmptyAll(layer);
        hwElements.getEncoders().get(7).bindEmptyAll(layer);
        hwElements.getEncoders().get(13).bindEmptyAll(layer);
        hwElements.getEncoders().get(14).bindEmptyAll(layer);
    }

    private void configureShiftArrangerLayer(ScreenLayer layer, OxiHwElements hwElements) {
        final MatrixCell sceneSel = layer.getScreenConfig().getCell(1, 2);
        sceneSel.setImage(OxiStaticImages.SCENE_NAV_ICON_HOR).setXOffset(15);
        layer.getScreenConfig().markDirty();

        setSceneNavigation(layer, hwElements.getEncoders().get(6), viewControl, false);
        configureTrackEncoder(layer, hwElements.getEncoders().get(7), viewControl,
                layer.getScreenConfig().getCell(1, 3),
                OxiStaticImages.TRK_SEL_VERT, OxiStaticImages.TRACK_NAV_ICON_VERT);
        hwElements.getEncoders().get(5).bindEmptyAll(layer);

        mapStopAll(layer, hwElements);
        hwElements.getEncoders().get(9).bindEmptyAll(layer);
        mapRestoreAutomation(layer, hwElements);
        mapPlayFunction(hwElements.getEncoders().get(11), viewControl, layer, 15);

        // These scene encoders scroll without SHIFT
        hwElements.getEncoders().get(SCENE_SCROLL_ENCODER).bindEmptyIncrement(layer);
        hwElements.getEncoders().get(TRACK_SCROLL_ENCODER).bindEmptyIncrement(layer);
        hwElements.getEncoders().get(4).bindEmptyAll(layer);
        hwElements.getEncoders().get(8).bindEmptyAll(layer);
        hwElements.getEncoders().get(12).bindEmptyAll(layer);

        hwElements.getEncoders().get(13).bindEmptyAll(layer);
        hwElements.getEncoders().get(14).bindEmptyAll(layer);
    }

    /**
     * Returns overridden automation to playback, e.g. after turning the encoder of an automation lane. Lit while there
     * is something to restore.
     */
    private void mapRestoreAutomation(final ScreenLayer layer, final OxiHwElements hwElements) {
        final OxiEncoder encoder = hwElements.getEncoders().get(10);
        final BooleanValue overridden = transport.isAutomationOverrideActive();
        encoder.bindEmptyIncrement(layer);
        encoder.getPushButton().bindPressed(layer, () -> transport.resetAutomationOverrides());
        encoder.bindLight(layer, () -> overridden.get() ? OxiRgbColor.ORANGE : OxiRgbColor.OFF);
        final MatrixCell cell = layer.getScreenConfig().getCell(2, 2)
                .setImage(OxiStaticImages.RESTORE_AUTOMATION).setXOffset(15);
        overridden.addValueObserver(active -> {
            cell.setImage(active ? OxiStaticImages.RESTORE_AUTOMATION_SELECT : OxiStaticImages.RESTORE_AUTOMATION);
            layer.getScreenConfig().markDirty();
        });
    }

    private void mapStopAll(final ScreenLayer layer, final OxiHwElements hwElements) {
        final OxiEncoder stopEncoder = hwElements.getEncoders().get(15);
        stopEncoder.getPushButton().bindPressed(layer, () -> viewControl.getRootTrack().stop());
        stopEncoder.bindLight(layer, () -> OxiRgbColor.WHITE_DIM);
        layer.getScreenConfig().getCell(3, 3).setImage(OxiStaticImages.STOP_ALL).setXOffset(10);
    }

    private void handleLayoutChange(final LayoutType layoutType) {
        if (isActive()) {
            setPanelMode(layoutType);
        }
    }

    private InternalHardwareLightState getSceneColorState(final int sceneIndex) {
        if (viewControl.hasQueuedClips(sceneIndex)) {
            return blinkMid(sceneColors[sceneIndex]);
        }
        return sceneColors[sceneIndex];
    }

    private void handlePingValue(int pingCount) {
        this.pingValue = pingCount;
    }

    @Override
    protected ScreenConfiguration getCurrentScreen() {
        if (viewControl.getPanelLayout().get() == LayoutType.LAUNCHER) {
            if (shiftLayer.isActive()) {
                return shiftLayer.getScreenConfig();
            }
            return screenConfig;
        } else {
            if (arrangerShiftLayer.isActive()) {
                return arrangerShiftLayer.getScreenConfig();
            }
            return arrangerLayer.getScreenConfig();
        }
    }

    private void prepareClipSlot(final ClipLauncherSlot slot, final int trackIndex, final int sceneIndex) {
        slot.hasContent().markInterested();
        slot.isPlaying().markInterested();
        slot.isStopQueued().markInterested();
        slot.isRecordingQueued().markInterested();
        slot.isRecording().markInterested();
        slot.isPlaybackQueued().markInterested();
        slot.isSelected().markInterested();
        slot.color().addValueObserver((r, g, b) -> clipColors[trackIndex][sceneIndex] = OxiRgbColor.fromRgb(r, g, b));
    }

    private void handleLaunch(boolean pressed, final ClipLauncherSlot slot, final int trackIndex,
                              final int sceneIndex) {
        if (pressed) {
            slot.launch();
        }
    }

    private void updateTrackName(final int trackIndex, final String name) {
        String shortName = StringUtil.shorten(name, 4);
        screenConfig.setValue(3, trackIndex, shortName);
        arrangerLayer.getScreenConfig().setValue(trackIndex, 0, shortName);
    }

    private void updateTrackSelectionState(final int trackIndex, boolean selected) {
        screenConfig.getCell(3, trackIndex).setSelected(selected);
        arrangerLayer.getScreenConfig().getCell(trackIndex, 0).setSelected(selected);
    }

    /**
     * Scrolls the launcher columns instead of the tracks, to reach the automation lanes between them.
     */
    @Override
    protected void setUpTrackBankNavigation(final Layer layer, final OxiViewControl viewControl,
                                            final OxiEncoder trackNavEncoder) {
        final LauncherColumnNavigation columns = viewControl.getColumnNavigation();
        columns.getNames().addChangeListener(this::updateTrackList);
        trackNavEncoder.bindIncrement(layer, inc -> {
            columns.scrollBy(inc);
            overlayEventTime = System.currentTimeMillis();
        });
        layer.addBinding(new EncoderRingScrollBinding(
                columns.getScroll(), trackNavEncoder.getRingLED(), new ValueObject<>(OxiRgbColor.BLUE_DIM),
                OxiRgbColor.WHITE_DIM, EncoderRingScrollBinding.Mode.SCROLL, 4));
    }

    private static boolean isArmed(final LauncherColumnBankItem column) {
        return !column.isAutomationLane().get() && column.track().arm().get();
    }

    private InternalHardwareLightState getColorState(final ClipLauncherSlot slot, final int trackIndex,
                                                     final int sceneIndex, LauncherColumnBankItem column) {

        final OxiRgbColor color = clipColors[trackIndex][sceneIndex];
        if (slot.hasContent().get()) {
            if (slot.isRecordingQueued().get()) {
                return blinkMid(REC_COLOR); // MpkColor.RED.variant(MpkMonoState.BLINK1_8);
            } else if (slot.isRecording().get()) {
                return blinkMid(REC_COLOR, color); // .variant(MpkMonoState.PULSE1_4);
            } else if (slot.isPlaybackQueued().get()) {
                return blinkFast(color); // .variant(MpkMonoState.BLINK1_4);
            } else if (slot.isStopQueued().get()) {
                return blinkFast(PLAY_COLOR, color); //.variant(MpkMonoState.BLINK1_8);
            } else if (slot.isPlaying().get() && column.isQueuedForStop().get()) {
                return PLAY_COLOR; //.variant(MpkMonoState.BLINK1_8);
            } else if (slot.isPlaying().get()) {
                if (clipLauncherOverdub && isArmed(column)) {
                    return REC_COLOR; //.variant(MpkMonoState.PULSE1_4);
                } else {
                    if (transport.isPlaying().get()) {
                        return new OxiRingFillState(color.dim(), PLAY_COLOR,
                                column.launcherClipProgress().get(), OxiRingFillState.TOP_LED);
                    }
                    return PLAY_COLOR;
                }
            }
            return color;
        }
        if (slot.isRecordingQueued().get()) {
            return blinkFast(REC_COLOR); //.variant(MpkMonoState.PULSE1_8);
        } else if (isArmed(column)) {
            return REC_COLOR; //.variant(MpkMonoState.SOLID_25);
        } else if (slot.isPlaybackQueued().get()) {
            return color; // .variant(MpkMonoState.BLINK1_16);
        }
        return OxiRgbColor.OFF;
    }

    public OxiRgbColor blinkFast(final OxiRgbColor color) {
        if (pingValue % 4 < 2) {
            return color;
        }
        return OxiRgbColor.OFF;
    }

    public OxiRgbColor blinkFast(final OxiRgbColor color, final OxiRgbColor color2) {
        if (pingValue % 4 < 2) {
            return color;
        }
        return color2;
    }

    public OxiRgbColor pulse(final OxiRgbColor color) {
        if (pingValue % 16 < 14) {
            return color;
        }
        return OxiRgbColor.OFF;
    }

    public OxiRgbColor pulse(final OxiRgbColor color, final OxiRgbColor color2) {
        if (pingValue % 16 < 14) {
            return color;
        }
        return color2;
    }

    public OxiRgbColor blinkMid(final OxiRgbColor color) {
        if (pingValue % 8 < 4) {
            return color;
        }
        return OxiRgbColor.OFF;
    }

    public OxiRgbColor blinkMid(final OxiRgbColor color, final OxiRgbColor color2) {
        if (pingValue % 8 < 4) {
            return color;
        }
        return color2;
    }

    private void handleShiftPressed(boolean shiftActive) {
        if (shiftActive) {
            // The SHIFT page navigates and launches the focused scene
            viewControl.focusVisibleScene();
        } else {
            releaseTrackViewLayers();
        }
        if (viewControl.getPanelLayout().get() == LayoutType.LAUNCHER) {
            shiftLayer.setIsActive(shiftActive);
            screenConfig.setActive(!shiftActive);
        } else {
            shiftLayer.setIsActive(false);
            arrangerShiftLayer.setIsActive(shiftActive);
            arrangerLayer.setIsActive(!shiftActive);
        }
    }

    private void setPanelMode(LayoutType layout) {
        arrangerLayer.setIsActive(layout == LayoutType.ARRANGER);
        screenConfig.setActive(layout == LayoutType.LAUNCHER);
        // TODO Take into account that the layout can change while holding SHIFT
    }

    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        screenConfig.setActive(false);
        shiftLayer.setIsActive(false);
        arrangerLayer.setIsActive(false);
        arrangerShiftLayer.setIsActive(false);
        releaseTrackViewLayers();
    }

    @Override
    protected void onActivate() {
        super.onActivate();
        setPanelMode(viewControl.getPanelLayout().get());
    }
}

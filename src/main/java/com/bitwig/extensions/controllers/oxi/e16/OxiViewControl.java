package com.bitwig.extensions.controllers.oxi.e16;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.bitwig.extension.controller.api.Application;
import com.bitwig.extension.controller.api.BeatTimeFormatter;
import com.bitwig.extension.controller.api.Clip;
import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorDeviceFollowMode;
import com.bitwig.extension.controller.api.CursorRemoteControlsPage;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.DetailEditor;
import com.bitwig.extension.controller.api.DeviceBank;
import com.bitwig.extension.controller.api.DrumPad;
import com.bitwig.extension.controller.api.DrumPadBank;
import com.bitwig.extension.controller.api.LauncherColumnBank;
import com.bitwig.extension.controller.api.LauncherCursorSlot;
import com.bitwig.extension.controller.api.PinnableCursorDevice;
import com.bitwig.extension.controller.api.Scene;
import com.bitwig.extension.controller.api.TimelineStepInputTool;
import com.bitwig.extension.controller.api.SceneBank;
import com.bitwig.extension.controller.api.TimeSignatureValue;
import com.bitwig.extension.controller.api.Track;
import com.bitwig.extension.controller.api.TrackBank;
import com.bitwig.extension.controller.api.Transport;
import com.bitwig.extensions.controllers.akai.mpkmk4.display.MpkColor;
import com.bitwig.extensions.controllers.oxi.e16.layer.RemotesPageControl;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.values.ObserveList;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.di.Component;
import com.bitwig.extensions.framework.values.BasicIntegerValue;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.LayoutType;
import com.bitwig.extensions.framework.values.ValueObject;
import com.bitwig.extensions.framework.view.OverviewGrid;

@Component
public class OxiViewControl {
    
    private final TrackBank trackBank;
    private final CursorTrack cursorTrack;
    private final Track rootTrack;
    private final Clip cursorClip;
    private final LauncherCursorSlot cursorSlot;
    private final MpkColor[] trackColors = new MpkColor[8];
    private final PinnableCursorDevice cursorDevice;
    private final TrackBank focusTrackBank;
    private final PinnableCursorDevice primaryDevice;
    private final DrumPadBank focusDrumPad;
    private final DrumPadBank padBank;
    private final DrumPadNames drumPadNames;
    
    private int padBankScrollPosition;
    private final Clip arrangerCursorClip;
    private final List<TrackSpecControl> specControls = new ArrayList<>();
    private ObserveList<String> trackNameList;
    private BasicStringValue sceneState = new BasicStringValue();
    private BasicStringValue chanelIndex = new BasicStringValue();
    private final RemotesPageControl devicePageControl;
    private final RemotesPageControl trackPageControl;
    private final RemotesPageControl projectPageControl;
    private final DeviceBank deviceBank;
    private final ValueObject<PageState> trackScroll = new ValueObject<>(new PageState(0, 0));
    private final ValueObject<PageState> sceneScroll = new ValueObject<>(new PageState(0, 0));
    private final ValueObject<PageState> trackBankScroll = new ValueObject<>(new PageState(0, 0));
    private final ValueObject<OxiRgbColor> cursorTrackColor = new ValueObject<>(OxiRgbColor.OFF);
    private final ValueObject<LayoutType> panelLayout = new ValueObject<>(LayoutType.LAUNCHER);
    private final BasicIntegerValue selectedTrackIndex = new BasicIntegerValue();
    private final Transport transport;
    private final BeatTimeFormatter formatter;
    private final OverviewGrid overviewGrid;
    private int pos;
    
    private final Application application;
    private final LauncherColumnBank columnLauncherBank;
    /** A single launcher column that always is the cursor track, for the progress of its playing clip. */
    private final LauncherColumnBank cursorColumnBank;
    private final DetailEditor detailEditor;
    private final TimelineStepInputTool stepInputTool;
    private final ControllerHost host;
    /** True for a moment after the focused scene is launched, the ring of the scene scroller flashes. */
    private final ValueObject<Boolean> sceneLaunchFlash = new ValueObject<>(false);
    private int sceneLaunchFlashCount = 0;
    
    private static final int SCENE_LAUNCH_FLASH_MS = 500;
    
    public OxiViewControl(ControllerHost host, Transport transport, Application application) {
        this.host = host;
        this.application = application;
        application.canUndo().markInterested();
        application.canRedo().markInterested();
        rootTrack = host.getProject().getRootTrackGroup();
        trackBank = host.createTrackBank(4, 6, 4, true);
        final TrackBank maxTrackBank = host.createTrackBank(64, 2, 4, false);
        columnLauncherBank = host.createLauncherColumnBank(4, 6, 4);
        cursorColumnBank = host.createLauncherColumnBank(1, 0, 1);
        cursorColumnBank.getItemAt(0).launcherClipProgress().markInterested();
        maxTrackBank.sceneBank().scrollPosition().markInterested();
        maxTrackBank.scrollPosition().markInterested();
        overviewGrid = new OverviewGrid(maxTrackBank);
        
        application.panelLayout().addValueObserver(name -> panelLayout.set(LayoutType.toType(name)));
        focusTrackBank = host.createTrackBank(1, 1, 1);
        cursorTrack = host.createCursorTrack(6, 128);
        cursorTrack.color().addValueObserver((r, g, b) -> cursorTrackColor.set(OxiRgbColor.fromRgb(r, g, b)));
        trackBank.followCursorTrack(cursorTrack);
        cursorClip = host.createLauncherCursorClip(32, 128);
        cursorSlot = host.createLauncherCursorSlot();
        final SceneBank scenesBank = focusTrackBank.sceneBank();
        scenesBank.setIndication(true);
        scenesBank.scrollPosition().addValueObserver(this::handleSceneScrollPosition);
        final Scene focusScene = scenesBank.getScene(0);
        focusScene.name().addValueObserver(sceneState::set);
        
        arrangerCursorClip = host.createArrangerCursorClip(32, 128);
        detailEditor = host.createDetailEditor();
        stepInputTool = detailEditor.stepInputTool();
        stepInputTool.exists().markInterested();
        stepInputTool.isSelected().markInterested();
        stepInputTool.isActive().markInterested();
        stepInputTool.position().markInterested();
        detailEditor.pointerTool().exists().markInterested();
        trackNameList = new ObserveList<>(Collections.nCopies(4, ""));
        this.transport = transport;
        this.formatter = host.createBeatTimeFormatter(":", 2, 1, 1, 0);
        this.transport.timeSignature().numerator().markInterested();
        this.transport.timeSignature().denominator().markInterested();
        this.transport.timeSignature().ticks().markInterested();
        this.transport.isPlaying().markInterested();
        this.transport.isClipLauncherOverdubEnabled().markInterested();
        this.transport.isArrangerRecordEnabled().markInterested();
        this.transport.isMetronomeEnabled().markInterested();
        this.transport.isArrangerAutomationWriteEnabled().markInterested();
        this.transport.isAutomationOverrideActive().markInterested();
        cursorClip.setStepSize(0.125);
        for (int i = 0; i < trackBank.getSizeOfBank(); i++) {
            final int index = i;
            final Track track = trackBank.getItemAt(i);
            prepareTrack(track);
            prepareTrack(columnLauncherBank.getItemAt(i).track());
            specControls.add(new TrackSpecControl(i, track, host));
            track.color().addValueObserver((r, g, b) -> trackColors[index] = MpkColor.getColor(r, g, b));
            track.name().addValueObserver(name -> this.trackNameList.set(index, name));
            track.addIsSelectedInMixerObserver(select -> {
                if (select) {
                    this.selectedTrackIndex.set(index);
                    trackScroll.set(
                        trackScroll.get().setIndex(trackBank.scrollPosition().get() + selectedTrackIndex.get()));
                } else if (this.selectedTrackIndex.get() == index) {
                    this.selectedTrackIndex.set(-1);
                }
            });
        }
        
        columnLauncherBank.followCursorTrack(cursorTrack);
        cursorColumnBank.followCursorTrack(cursorTrack);
        cursorDevice = cursorTrack.createCursorDevice();
        cursorDevice.hasNext().markInterested();
        cursorDevice.hasPrevious().markInterested();
        primaryDevice =
            cursorTrack.createCursorDevice("DrumDetection", "Pad Device", 16, CursorDeviceFollowMode.FIRST_INSTRUMENT);
        padBank = primaryDevice.createDrumPadBank(16);
        for (int i = 0; i < padBank.getSizeOfBank(); i++) {
            final int index = i;
            final DrumPad pad = padBank.getItemAt(i);
            pad.addIsSelectedInMixerObserver(selectedInMixer -> handleSelectedInMixer(index, selectedInMixer));
        }
        padBank.scrollPosition().addValueObserver(scrollPosition -> this.padBankScrollPosition = scrollPosition);
        focusDrumPad = primaryDevice.createDrumPadBank(1);
        drumPadNames = new DrumPadNames(primaryDevice);
        
        deviceBank = cursorTrack.createDeviceBank(8);
        
        cursorDevice.hasNext().markInterested();
        cursorDevice.hasPrevious().markInterested();
        final CursorRemoteControlsPage deviceRemotes = cursorDevice.createCursorRemoteControlsPage(8);
        final CursorRemoteControlsPage trackRemotes = cursorTrack.createCursorRemoteControlsPage(8);
        final CursorRemoteControlsPage projectRemotes = rootTrack.createCursorRemoteControlsPage(8);
        final BasicStringValue trackRemotesName = new BasicStringValue("Track");
        final BasicStringValue projectRemotesName = new BasicStringValue("Project");
        this.devicePageControl = new RemotesPageControl(cursorDevice.name(), deviceRemotes);
        this.trackPageControl = new RemotesPageControl(trackRemotesName, trackRemotes);
        this.projectPageControl = new RemotesPageControl(projectRemotesName, projectRemotes);
        this.trackBank.itemCount().addValueObserver(trackItems -> {
            trackScroll.set(trackScroll.get().setSize(trackItems));
            trackBankScroll.set(trackBankScroll.get().setSize(trackItems));
            pos = this.trackBank.scrollPosition().get();
            chanelIndex.set("%02d-%02d".formatted(pos + 1, Math.min(pos + 5, trackItems)));
        });
        this.trackBank.scrollPosition().addValueObserver(pos -> {
            trackScroll.set(trackScroll.get().setIndex(pos + selectedTrackIndex.get()));
            trackBankScroll.set(trackBankScroll.get().setIndex(pos));
            chanelIndex.set("%02d-%02d".formatted(pos + 1, Math.min(pos + 5, this.trackBank.itemCount().get())));
        });
        trackBank.sceneBank().scrollPosition()
            .addValueObserver(pos -> sceneScroll.set(sceneScroll.get().setIndex(pos)));
        trackBank.sceneBank().itemCount().addValueObserver(items -> sceneScroll.set(sceneScroll.get().setSize(items)));
        overviewGrid.setUpFocusScene(trackBank);

        // Keep the column launcher bank aligned with the track bank that the navigation controls scroll.
        columnLauncherBank.scrollPosition().markInterested();
        columnLauncherBank.sceneBank().scrollPosition().markInterested();
        trackBank.scrollPosition().addValueObserver(this::syncColumnTrackScroll);
        columnLauncherBank.itemCount().addValueObserver(count -> syncColumnTrackScroll(trackBank.scrollPosition().get()));
        trackBank.sceneBank().scrollPosition().addValueObserver(this::syncColumnSceneScroll);
    }

    private void syncColumnTrackScroll(final int position) {
        if (columnLauncherBank.scrollPosition().get() != position) {
            columnLauncherBank.scrollPosition().set(position);
        }
    }

    private void syncColumnSceneScroll(final int position) {
        if (columnLauncherBank.sceneBank().scrollPosition().get() != position) {
            columnLauncherBank.sceneBank().scrollPosition().set(position);
        }
    }
    
    private void handleSceneScrollPosition(final int pos) {
        final int trackBankPosition = trackBank.sceneBank().scrollPosition().get();
        if (pos < trackBankPosition) {
            trackBank.sceneBank().scrollPosition().set(pos);
        } else if (pos >= (trackBankPosition + 4)) {
            trackBank.sceneBank().scrollPosition().set(pos - 3);
        }
        //focusClip.setSelectedSlotIndex(pos);
    }
    
    private void prepareTrack(final Track track) {
        track.arm().markInterested();
        track.exists().markInterested();
        track.solo().markInterested();
        track.mute().markInterested();
        track.isQueuedForStop().markInterested();
        track.isStopped().markInterested();
    }
    
    private void handleSelectedInMixer(final int index, final boolean selectedInMixer) {
        if (selectedInMixer) {
            focusDrumPad.scrollPosition().set(padBankScrollPosition + index);
        }
    }
    
    public ValueObject<LayoutType> getPanelLayout() {
        return panelLayout;
    }
    
    public ValueObject<PageState> getTrackScroll() {
        return trackScroll;
    }
    
    public ValueObject<PageState> getTrackBankScroll() {
        return trackBankScroll;
    }
    
    public ValueObject<PageState> getSceneScroll() {
        return sceneScroll;
    }
    
    public ValueObject<Boolean> getSceneLaunchFlash() {
        return sceneLaunchFlash;
    }
    
    /** Launches the focused scene and flashes the ring of the scene scroller. */
    public void launchFocusScene() {
        focusTrackBank.sceneBank().getScene(0).launch();
        final int flash = ++sceneLaunchFlashCount;
        sceneLaunchFlash.set(true);
        host.scheduleTask(() -> {
            if (flash == sceneLaunchFlashCount) {
                sceneLaunchFlash.set(false);
            }
        }, SCENE_LAUNCH_FLASH_MS);
    }
    
    public ValueObject<OxiRgbColor> getCursorTrackColor() {
        return cursorTrackColor;
    }
    
    public boolean hasQueuedClips(final int sceneIndex) {
        return overviewGrid.hasQueuedScenes(sceneIndex);
    }
    
    public RemotesPageControl getTrackPageControl() {
        return trackPageControl;
    }
    
    public RemotesPageControl getDevicePageControl() {
        return devicePageControl;
    }
    
    public RemotesPageControl getProjectPageControl() {
        return projectPageControl;
    }
    
    public BasicStringValue getChanelIndex() {
        return chanelIndex;
    }
    
    public BeatTimeFormatter getFormatter() {
        return formatter;
    }
    
    /**
     * Formats a beat time in the project's time signature.
     *
     * @param isAbsolute true for a position (starting at 1:1:1), false for a duration
     */
    public String formatBeatTime(final double beatTime, final boolean isAbsolute) {
        final TimeSignatureValue timeSignature = transport.timeSignature();
        final int numerator = timeSignature.numerator().get();
        final int denominator = timeSignature.denominator().get();
        final int ticks = timeSignature.ticks().get();
        // Before the first update from Bitwig the time signature is 0, fall back to 4/4
        if (numerator <= 0 || denominator <= 0 || ticks <= 0) {
            return formatter.formatBeatTime(beatTime, isAbsolute, 4, 4, 16).trim();
        }
        return formatter.formatBeatTime(beatTime, isAbsolute, numerator, denominator, ticks).trim();
    }
    
    public Application getApplication() {
        return application;
    }
    
    public Transport getTransport() {
        return transport;
    }
    
    public DetailEditor getDetailEditor() {
        return detailEditor;
    }
    
    public TimelineStepInputTool getStepInputTool() {
        return stepInputTool;
    }
    
    public DeviceBank getDeviceBank() {
        return deviceBank;
    }
    
    public List<TrackSpecControl> getSpecControls() {
        return specControls;
    }
    
    public BasicStringValue getSceneState() {
        return sceneState;
    }
    
    public ObserveList<String> getTrackNameList() {
        return trackNameList;
    }
    
    public DrumPadBank getPadBank() {
        return padBank;
    }
    
    public TrackBank getTrackBank() {
        return trackBank;
    }
    
    public CursorTrack getCursorTrack() {
        return cursorTrack;
    }
    
    public TrackBank getFocusTrackBank() {
        return focusTrackBank;
    }
    
    public PinnableCursorDevice getCursorDevice() {
        return cursorDevice;
    }
    
    public DrumPadNames getDrumPadNames() {
        return drumPadNames;
    }
    
    public PinnableCursorDevice getPrimaryDevice() {
        return primaryDevice;
    }
    
    public Track getRootTrack() {
        return rootTrack;
    }
    
    public BasicIntegerValue getSelectedTrackIndex() {
        return selectedTrackIndex;
    }
    
    public DrumPadBank getFocusDrumPad() {
        return focusDrumPad;
    }
    
    public LauncherColumnBank getColumnLauncherBank() {
        return columnLauncherBank;
    }

    /**
     * @return the progress (0-1) of the launcher clip playing on the cursor track
     */
    public double getCursorClipProgress() {
        return cursorColumnBank.getItemAt(0).launcherClipProgress().get();
    }
    
    /**
     * @return the slot focused in the clip launcher, empty or not. The cursor clip stays on the last clip when an
     * empty slot is focused.
     */
    public LauncherCursorSlot getCursorSlot() {
        return cursorSlot;
    }
    
    public Clip getCursorClip() {
        return cursorClip;
    }
    
}

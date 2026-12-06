package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bitwig.extension.controller.api.ControllerHost;
import com.bitwig.extension.controller.api.CursorTrack;
import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.PinnableCursorDevice;
import com.bitwig.extension.controller.api.SettableEnumValue;
import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;
import com.bitwig.extensions.controllers.oxi.e16.OxiHwElements;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.StringUtil;
import com.bitwig.extensions.controllers.oxi.e16.bindings.EncoderRingScrollBinding;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiButton;
import com.bitwig.extensions.controllers.oxi.e16.controls.OxiEncoder;
import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiFonts;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiStaticImages;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.values.DualCellList;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;
import com.bitwig.extensions.framework.values.BooleanValueObject;
import com.bitwig.extensions.framework.values.ValueObject;

public class RemoteControlLayer extends OxiLayer implements ScreenOverlay {
    
    /** Characters of a parameter name in the matrix, the small font leaves room for one more than the large one and a gap between the cells. */
    private static final int PARAM_NAME_LENGTH = 4;
    public static final String ONLY_DEVICES = "only Devices";
    public static final String WITH_TRACK_PROJECT = "with Track/Project";
    
    private final DualCellList paramNames;
    private final Map<RemoteFocus, Layer> controlMap = new HashMap<>();
    private Layer currentSubLayer;
    private RemoteFocus currentFocus = RemoteFocus.DEVICE;
    private final PinnableCursorDevice currentDevice;
    private final AggregatePageInfo pageControl;
    private final DeviceBankControl deviceControl;
    private final BooleanValueObject useRemotes = new BooleanValueObject();
    
    public enum RemoteFocus {
        DEVICE(2),
        TRACK(1),
        PROJECT(0);
        
        private final int offset;
        
        RemoteFocus(final int offset) {
            this.offset = offset;
        }
        
        public int getOffset() {
            return offset;
        }
    }
    
    public RemoteControlLayer(final Layers layers, OxiViewControl viewControl, final OxiHwElements hwElements,
        final OxiE16MidiProcessor midiProcessor, final LayerCollection layerCollection) {
        super(layers, "TRACK_REMOTES", layerCollection, midiProcessor.getScreen());
        shiftLayer.getScreenConfig().setTitle("Remotes");
        paramNames = new DualCellList(16);
        
        final OxiButton shiftButton = hwElements.getShiftButton();
        shiftButton.bindDelayedHold(this, this::initiateModeChange, this::handleShiftPressed, OxiButton.HOLD_TIME);
        for (RemoteFocus focus : RemoteFocus.values()) {
            controlMap.put(focus, new Layer(layers, "%s_FOCUS".formatted(focus)));
        }
        pageControl = new AggregatePageInfo(viewControl);
        
        currentDevice = viewControl.getCursorDevice();
        
        final CursorTrack cursorTrack = viewControl.getCursorTrack();
        cursorTrack.name().addValueObserver(this::updateTrackName);
        deviceControl = new DeviceBankControl(viewControl);
        
        currentSubLayer = controlMap.get(currentFocus);
        pageControl.setCurrentFocus(currentFocus);
        pageControl.getPageName().addValueObserver(name -> getScreenConfig().setRow(1, name));
        pageControl.getTitleName().addValueObserver(name -> getScreenConfig().setRow(0, name));
        pageControl.getParamList().addChangeListener(this::updateParamNames);
        
        bindNavigationSection(viewControl, hwElements, cursorTrack);
        
        final RemotesPageControl devicePageControl = viewControl.getDevicePageControl();
        final RemotesPageControl trackPageControl = viewControl.getTrackPageControl();
        final RemotesPageControl projectPageControl = viewControl.getProjectPageControl();
        
        for (int i = 0; i < 8; i++) {
            final OxiEncoder navEncoder = hwElements.getEncoders().get(i);
            navEncoder.bindIncrement(
                this, inc -> {
                });
            
            final OxiEncoder controlEncoder = hwElements.getEncoders().get(i + 8);
            controlEncoder.bindTrackParameter(
                controlMap.get(RemoteFocus.DEVICE), devicePageControl.getParameter(i),
                devicePageControl.getDeviceName(), OxiRgbColor.REMOTES_COLORS[i], this);
            controlEncoder.bindTrackParameter(
                controlMap.get(RemoteFocus.TRACK), trackPageControl.getParameter(i),
                trackPageControl.getDeviceName(), OxiRgbColor.REMOTES_COLORS[i], this);
            controlEncoder.bindTrackParameter(
                controlMap.get(RemoteFocus.PROJECT), projectPageControl.getParameter(i),
                projectPageControl.getDeviceName(), OxiRgbColor.REMOTES_COLORS[i], this);
            for (final RemoteFocus focus : RemoteFocus.values()) {
                final Parameter parameter = switch (focus) {
                    case DEVICE -> devicePageControl.getParameter(i);
                    case TRACK -> trackPageControl.getParameter(i);
                    case PROJECT -> projectPageControl.getParameter(i);
                };
                controlEncoder.getPushButton().bindPressed(controlMap.get(focus), parameter::reset);
            }
        }
        configureShiftScreen();
        initSetting(midiProcessor.getHost());
    }
    
    private void initSetting(final ControllerHost host) {
        final SettableEnumValue useTrackRemotes = host.getDocumentState().getEnumSetting(
            "Remotes", //
            "Visible", new String[] {ONLY_DEVICES, WITH_TRACK_PROJECT}, ONLY_DEVICES);
        useTrackRemotes.addValueObserver(value -> this.useRemotes.set(value.equals(WITH_TRACK_PROJECT)));
        this.useRemotes.set(useTrackRemotes.get().equals(WITH_TRACK_PROJECT));
        this.useRemotes.addValueObserver(withTrackProject -> {
            deviceControl.setWithTrackProject(withTrackProject);
            if (!withTrackProject) {
                changeFocus(RemoteFocus.DEVICE);
            }
        });
        deviceControl.setWithTrackProject(this.useRemotes.get());
        if (!this.useRemotes.get()) {
            changeFocus(RemoteFocus.DEVICE);
        }
    }
    
    private void configureShiftScreen() {
        final MatrixScreenConfiguration shiftScreen = shiftLayer.getScreenConfig();
        shiftScreen.setIcon(0, 0, OxiStaticImages.DEV_NAV_ICON);
        shiftScreen.setIcon(0, 1, OxiStaticImages.BANK_NAV_ICON);
        shiftScreen.setIcon(0, 3, OxiStaticImages.TRK_NAV_ICON);
    }
    
    private void handleShiftPressed(boolean shiftPressed) {
        shiftLayer.setIsActive(shiftPressed);
        shiftLayer.getScreenConfig().setActive(shiftPressed);
        screenConfig.setActive(!shiftPressed);
    }
    
    private void updateTrackName(String name) {
        this.screenConfig.setTitle("Remotes " + StringUtil.shorten(name, 8));
    }
    
    private void updateParamNames(List<String> strings) {
        for (int i = 0; i < strings.size(); i++) {
            int row = i / 4 + 2;
            int col = i % 4;
            screenConfig.setFont(row, col, OxiFonts.STD_FONT);
            screenConfig.setValue(row, col, StringUtil.shorten(strings.get(i), PARAM_NAME_LENGTH));
        }
    }
    
    private void bindNavigationSection(final OxiViewControl viewControl, final OxiHwElements hwElements,
        final CursorTrack cursorTrack) {
        final OxiEncoder enc1 = hwElements.getEncoders().get(0);
        enc1.bindIncrement(this, this::navigateDevices);
        this.addBinding(new EncoderRingScrollBinding(
            deviceControl.getDeviceState(), enc1.getRingLED(), deviceControl.getFocusColor(), OxiRgbColor.WHITE_DIM,
            EncoderRingScrollBinding.Mode.POINT, 1));
        
        final OxiEncoder enc2 = hwElements.getEncoders().get(1);
        enc2.bindIncrement(this, this::navigatePages);
        this.addBinding(
            new EncoderRingScrollBinding(
                pageControl.getPageState(), enc2.getRingLED(), new ValueObject<>(OxiRgbColor.ORANGE_DIM),
                OxiRgbColor.WHITE_DIM, EncoderRingScrollBinding.Mode.POINT, 1));
        
        setUpTrackNavigation(this, hwElements.getEncoders().get(3), viewControl, false);
        
        hwElements.getEncoders().get(2).bindEmpty(this);
        for (int i = 4; i < 8; i++) {
            hwElements.getEncoders().get(i).bindEmpty(this);
        }
    }
    
    private void navigateDevices(int inc) {
        if (currentFocus == RemoteFocus.DEVICE) {
            if (inc > 0) {
                if (currentDevice.hasNext().get()) {
                    currentDevice.selectNext();
                }
            } else {
                if (currentDevice.hasPrevious().get()) {
                    currentDevice.selectPrevious();
                } else if (useRemotes.get()) {
                    changeFocus(RemoteFocus.TRACK);
                }
            }
        } else if (currentFocus == RemoteFocus.TRACK) {
            if (inc > 0) {
                changeFocus(RemoteFocus.DEVICE);
            } else {
                changeFocus(RemoteFocus.PROJECT);
            }
        } else if (currentFocus == RemoteFocus.PROJECT) {
            if (inc > 0) {
                changeFocus(RemoteFocus.TRACK);
            }
        }
    }
    
    private void navigatePages(int inc) {
        pageControl.navigatePages(inc);
    }
    
    
    private void changeFocus(RemoteFocus focus) {
        if (focus == currentFocus) {
            return;
        }
        currentSubLayer.setIsActive(false);
        currentSubLayer = controlMap.get(focus);
        currentFocus = focus;
        deviceControl.setFocus(focus);
        pageControl.setCurrentFocus(focus);
        currentSubLayer.setIsActive(true);
    }
    
    private void updateDeviceName(final String name) {
        screenConfig.setTitle("Remotes: %s".formatted(name));
    }
    
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        shiftLayer.setIsActive(false);
        currentSubLayer.setIsActive(false);
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
        currentSubLayer.setIsActive(true);
    }
    
    
}

package com.bitwig.extensions.controllers.oxi.e16.layer;

import com.bitwig.extension.controller.api.BooleanValue;
import com.bitwig.extension.controller.api.Device;
import com.bitwig.extension.controller.api.DeviceBank;
import com.bitwig.extension.controller.api.PinnableCursorDevice;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.values.ValueObject;

public class DeviceBankControl {
    
    private int cursorIndexLcl = 0;
    private int scrollPos = 0;
    private int chainSize;
    private boolean withTrackProject = false;
    private final ValueObject<PageState> deviceState = new ValueObject<>(new PageState(0, 0));
    private RemoteControlLayer.RemoteFocus focus = RemoteControlLayer.RemoteFocus.DEVICE;
    private ValueObject<OxiRgbColor> focusColor = new ValueObject<>(OxiRgbColor.OFF);
    private OxiRgbColor currentDeviceColor = OxiRgbColor.OFF;
    private final ValueObject<OxiRgbColor> trackColor;
    
    public DeviceBankControl(OxiViewControl viewControl) {
        trackColor = viewControl.getCursorTrackColor();
        trackColor.addValueObserver(color -> {
            if (focus == RemoteControlLayer.RemoteFocus.TRACK) {
                this.focusColor.set(color);
            }
        });
        final DeviceBank deviceBank = viewControl.getDeviceBank();
        final PinnableCursorDevice cursorDevice = viewControl.getCursorDevice();
        cursorDevice.deviceType().addValueObserver(this::handleDeviceType);
        for (int i = 0; i < deviceBank.getSizeOfBank(); i++) {
            final int index = i;
            final Device device = deviceBank.getDevice(i);
            final BooleanValue matcher = device.createEqualsValue(cursorDevice);
            matcher.addValueObserver(matches -> {
                if (matches) {
                    cursorIndexLcl = index;
                    updatePageState();
                } else if (cursorIndexLcl == index) {
                    cursorIndexLcl = 0;
                    updatePageState();
                }
            });
        }
        
        deviceBank.itemCount().addValueObserver(count -> {
            chainSize = count;
            updatePageState();
        });
        deviceBank.scrollPosition().addValueObserver(index -> {
            scrollPos = index;
            updatePageState();
        });
    }
    
    private void handleDeviceType(String type) {
        switch (type) {
            case "audio-effect" -> currentDeviceColor = OxiRgbColor.ORANGE;
            case "instrument" -> currentDeviceColor = OxiRgbColor.YELLOW;
            case "note-effect" -> currentDeviceColor = OxiRgbColor.BLUE;
        }
        if (focus == RemoteControlLayer.RemoteFocus.DEVICE) {
            this.focusColor.set(currentDeviceColor);
        }
    }
    
    public void updatePageState() {
        if (!withTrackProject) {
            deviceState.set(new PageState(scrollPos + cursorIndexLcl, chainSize));
        } else if (focus == RemoteControlLayer.RemoteFocus.PROJECT) {
            deviceState.set(new PageState(0, chainSize + 2));
        } else if (focus == RemoteControlLayer.RemoteFocus.TRACK) {
            deviceState.set(new PageState(1, chainSize + 2));
        } else {
            // TODO Master Channel only has a Project Remote
            final PageState state = new PageState(2 + scrollPos + cursorIndexLcl, chainSize + 2);
            deviceState.set(state);
        }
    }
    
    /** Whether the Track and Project remotes are part of the navigation, which adds two positions to the ring. */
    public void setWithTrackProject(final boolean withTrackProject) {
        this.withTrackProject = withTrackProject;
        updatePageState();
    }
    
    public ValueObject<OxiRgbColor> getFocusColor() {
        return focusColor;
    }
    
    public void setFocus(final RemoteControlLayer.RemoteFocus focus) {
        this.focus = focus;
        if (this.focus == RemoteControlLayer.RemoteFocus.TRACK) {
            this.focusColor.set(trackColor.get());
        } else if (this.focus == RemoteControlLayer.RemoteFocus.PROJECT) {
            this.focusColor.set(OxiRgbColor.WHITE_MID);
        } else {
            this.focusColor.set(currentDeviceColor);
        }
        updatePageState();
    }
    
    public ValueObject<PageState> getDeviceState() {
        return deviceState;
    }
}

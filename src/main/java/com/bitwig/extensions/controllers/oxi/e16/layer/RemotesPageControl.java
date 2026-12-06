package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.ArrayList;
import java.util.List;

import com.bitwig.extension.controller.api.CursorRemoteControlsPage;
import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extension.controller.api.StringValue;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class RemotesPageControl {
    private StringValue deviceName;
    private final BasicStringValue pageName = new BasicStringValue();
    private int pageCount;
    private int pageIndex;
    private String[] pageNames = new String[0];
    private final CursorRemoteControlsPage remotes;
    private ValueObject<PageState> pageState = new ValueObject<>(new PageState(0, 0));
    public static final String BLANK_STRING = "--";
    
    public RemotesPageControl(final StringValue deviceNameValue, final CursorRemoteControlsPage deviceRemotes) {
        this.deviceName = deviceNameValue;
        this.remotes = deviceRemotes;
        deviceNameValue.addValueObserver(this::handleDeviceNameChanged);
        deviceRemotes.selectedPageIndex().addValueObserver(this::handlePageIndex);
        deviceRemotes.pageCount().addValueObserver(this::handlePageCount);
        deviceRemotes.pageNames().addValueObserver(this::handlePageNames);
    }
    
    private void handleDeviceNameChanged(final String name) {
    }
    
    private void handlePageIndex(final int pageIndex) {
        if (pageIndex == -1) {
            pageState.set(new PageState(0, 0));
            pageName.set(BLANK_STRING);
            return;
        }
        this.pageIndex = pageIndex;
        if (pageIndex < this.pageNames.length) {
            pageName.set(this.pageNames[pageIndex]);
        }
        pageState.set(new PageState(pageIndex, this.pageCount));
    }
    
    private void handlePageCount(final int pageCount) {
        if (pageCount == -1) {
            pageName.set(BLANK_STRING);
            pageState.set(new PageState(0, 0));
            return;
        }
        this.pageCount = pageCount;
        pageState.set(new PageState(pageIndex, this.pageCount));
    }
    
    private void handlePageNames(final String[] pageNames) {
        this.pageNames = pageNames;
        if (pageIndex < this.pageNames.length) {
            pageName.set(this.pageNames[pageIndex]);
        } else if (pageNames.length == 0) {
            pageName.set(BLANK_STRING);
        }
    }
    
    public void navigateLeft() {
        remotes.selectPreviousPage(false);
    }
    
    public void navigateRight() {
        remotes.selectNextPage(false);
    }
    
    public List<String> getParamNames() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            names.add(remotes.getParameter(i).name().get());
        }
        return names;
    }
    
    public ValueObject<PageState> getPageState() {
        return pageState;
    }
    
    public boolean canScrollRight() {
        return pageIndex < pageCount - 1;
    }
    
    public boolean canScrollLeft() {
        return pageIndex > 0;
    }
    
    public BasicStringValue getPageName() {
        return pageName;
    }
    
    public Parameter getParameter(final int i) {
        return remotes.getParameter(i);
    }
    
    public StringValue getDeviceName() {
        return deviceName;
    }
}

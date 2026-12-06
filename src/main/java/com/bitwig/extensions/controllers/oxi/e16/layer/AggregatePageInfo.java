package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.bitwig.extension.controller.api.Parameter;
import com.bitwig.extensions.controllers.oxi.e16.OxiViewControl;
import com.bitwig.extensions.controllers.oxi.e16.values.ObserveList;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.values.BasicStringValue;
import com.bitwig.extensions.framework.values.ValueObject;

public class AggregatePageInfo {
    private final Map<RemoteControlLayer.RemoteFocus, RemotesPageControl> pageControlMap = new HashMap<>();
    private RemoteControlLayer.RemoteFocus currentFocus;
    private BasicStringValue pageName = new BasicStringValue();
    private BasicStringValue titleName = new BasicStringValue();
    private ValueObject<PageState> pageState = new ValueObject<>(new PageState(0, 0));
    private final ObserveList<String> paramList = new ObserveList<>(Collections.nCopies(8, ""));
    
    public AggregatePageInfo(OxiViewControl viewControl) {
        bind(viewControl.getDevicePageControl(), RemoteControlLayer.RemoteFocus.DEVICE);
        bind(viewControl.getTrackPageControl(), RemoteControlLayer.RemoteFocus.TRACK);
        bind(viewControl.getProjectPageControl(), RemoteControlLayer.RemoteFocus.PROJECT);
    }
    
    private void bind(RemotesPageControl control, RemoteControlLayer.RemoteFocus focus) {
        pageControlMap.put(focus, control);
        for (int i = 0; i < 8; i++) {
            int index = i;
            final Parameter remote = control.getParameter(i);
            remote.name().addValueObserver(name -> {
                if (currentFocus == focus) {
                    paramList.set(index, name);
                }
            });
        }
        control.getDeviceName().addValueObserver(name -> {
            if (currentFocus == focus) {
                titleName.set(name);
            }
        });
        control.getPageName().addValueObserver(name -> {
            if (currentFocus == focus) {
                pageName.set(name);
            }
        });
        control.getPageState().addValueObserver(state -> {
            if (currentFocus == focus) {
                pageState.set(state);
            }
        });
    }
    
    public BasicStringValue getPageName() {
        return pageName;
    }
    
    public BasicStringValue getTitleName() {
        return titleName;
    }
    
    public ValueObject<PageState> getPageState() {
        return pageState;
    }
    
    public void setCurrentFocus(final RemoteControlLayer.RemoteFocus currentFocus) {
        if (this.currentFocus == currentFocus) {
            return;
        }
        this.currentFocus = currentFocus;
        titleName.set(pageControlMap.get(currentFocus).getDeviceName().get());
        pageName.set(pageControlMap.get(currentFocus).getPageName().get());
        pageState.set(pageControlMap.get(currentFocus).getPageState().get());
        paramList.setList(pageControlMap.get(currentFocus).getParamNames());
    }
    
    public void navigatePages(int inc) {
        if (inc < 0) {
            pageControlMap.get(currentFocus).navigateLeft();
        } else {
            pageControlMap.get(currentFocus).navigateRight();
        }
    }
    
    
    public ObserveList<String> getParamList() {
        return paramList;
    }
}

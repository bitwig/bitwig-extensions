package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.ArrayList;
import java.util.List;

public abstract class LedPattern {
    
    private List<Runnable> changeListeners = new ArrayList<>();
    
    public abstract byte[] getPatternData(int encoderIndex);
    
    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }
    
    protected void triggerChange() {
        changeListeners.stream().forEach(action -> action.run());
    }
}

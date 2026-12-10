package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.List;

public class NavStateUpDown extends LedPattern {
    
    private List<LedState> navOnlyUpState =
        List.of(new LedState(0, 15, OxiRgbColor.WHITE_DIM), new LedState(6, 9, OxiRgbColor.GREEN));
    private List<LedState> navOnlyDown = List.of(
        new LedState(2, 13, OxiRgbColor.WHITE_DIM), new LedState(0, 1, OxiRgbColor.GREEN),
        new LedState(14, 15, OxiRgbColor.GREEN));
    private List<LedState> navBothState = List.of(
        new LedState(2, 13, OxiRgbColor.WHITE_DIM), new LedState(6, 9, OxiRgbColor.GREEN),
        new LedState(0, 1, OxiRgbColor.GREEN), new LedState(14, 15, OxiRgbColor.GREEN));
    private List<LedState> navNoneState = List.of(new LedState(0, 15, OxiRgbColor.WHITE_DIM));
    
    private boolean canNavUp;
    private boolean canNavDown;
    
    public void setCanNavUp(final boolean canNavUp) {
        this.canNavUp = canNavUp;
        triggerChange();
    }
    
    public void setCanNavDown(final boolean canNavDown) {
        this.canNavDown = canNavDown;
        triggerChange();
    }
    
    @Override
    public byte[] getPatternData(int encoderIndex) {
        if (canNavUp && canNavDown) {
            return LedState.asData(encoderIndex, navBothState);
        }
        if (canNavUp) {
            return LedState.asData(encoderIndex, navOnlyUpState);
        }
        if (canNavDown) {
            return LedState.asData(encoderIndex, navOnlyDown);
        }
        return LedState.asData(encoderIndex, navNoneState);
    }
}

package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.List;

public class NavStateLeftRight extends LedPattern {
    
    private List<LedState> navOnlyLeftState =
        List.of(new LedState(0, 15, OxiRgbColor.WHITE_DIM), new LedState(2, 5, OxiRgbColor.GREEN));
    private List<LedState> navOnlyRightState =
        List.of(new LedState(0, 15, OxiRgbColor.WHITE_DIM), new LedState(10, 13, OxiRgbColor.GREEN));
    private List<LedState> navBothState = List.of(
        new LedState(0, 15, OxiRgbColor.WHITE_DIM), new LedState(2, 5, OxiRgbColor.GREEN),
        new LedState(10, 13, OxiRgbColor.GREEN));
    private List<LedState> navNoneState = List.of(new LedState(0, 15, OxiRgbColor.WHITE_DIM));
    
    private boolean canNavLeft;
    private boolean canNavRight;
    
    public void setCanNavLeft(final boolean canNavLeft) {
        this.canNavLeft = canNavLeft;
        triggerChange();
    }
    
    public void setCanNavRight(final boolean canNavRight) {
        this.canNavRight = canNavRight;
        triggerChange();
    }
    
    @Override
    public byte[] getPatternData(int encoderIndex) {
        if (canNavLeft && canNavRight) {
            return LedState.asData(encoderIndex, navBothState);
        }
        if (canNavLeft) {
            return LedState.asData(encoderIndex, navOnlyLeftState);
        }
        if (canNavRight) {
            return LedState.asData(encoderIndex, navOnlyRightState);
        }
        return LedState.asData(encoderIndex, navNoneState);
    }
}

package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.List;

public class FixedPattern extends LedPattern {
    
    public static final FixedPattern RED_LED = new FixedPattern(OxiRgbColor.RED_DIM);
    public static final FixedPattern WHITE_LED = new FixedPattern(OxiRgbColor.WHITE_DIM);
    public static final FixedPattern OFF = new FixedPattern(OxiRgbColor.OFF);
    
    private final List<LedState> states;
    
    public FixedPattern(OxiRgbColor color) {
        this.states = List.of(new LedState(0, 16, color));
    }
    
    @Override
    public byte[] getPatternData(final int encoderIndex) {
        return LedState.asData(encoderIndex, states);
    }
}

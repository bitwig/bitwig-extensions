package com.bitwig.extensions.controllers.oxi.e16.led;

import java.util.List;

public record LedState(int index, int endIndex, OxiRgbColor color) {
    
    public LedState(int index, OxiRgbColor color) {
        this(index, index, color);
    }
    
    public int size() {
        return endIndex - index + 1;
    }
    
    public boolean isValid() {
        if (index >= 0 && endIndex >= 0 && index < 16 && endIndex < 16) {
            return endIndex >= index;
        }
        return false;
    }
    
    public static byte[] asData(int encoderIndex, List<LedState> states) {
        int size = states.stream().mapToInt(LedState::size).sum();
        byte[] raw = new byte[size * 5];
        
        int pos = 0;
        for (int i = 0; i < states.size(); i++) {
            final LedState state = states.get(i);
            for (int ledIndex = state.index(); ledIndex <= state.endIndex(); ledIndex++) {
                int offset = pos * 5;
                raw[offset] = (byte) encoderIndex;
                raw[offset + 1] = (byte) ledIndex;
                raw[offset + 2] = (byte) state.color().getRed();
                raw[offset + 3] = (byte) state.color().getGreen();
                raw[offset + 4] = (byte) state.color().getBlue();
                pos++;
            }
        }
        return raw;
    }
    
}

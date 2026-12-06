package com.bitwig.extensions.controllers.oxi.e16.values;

import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;

public class ScrollLedState {
    private OxiRgbColor fillColor;
    private OxiRgbColor backgroundColor;
    private int size;
    private int position;
    
    public ScrollLedState(final OxiRgbColor fillColor, final OxiRgbColor backgroundColor) {
        this.fillColor = fillColor;
        this.backgroundColor = backgroundColor;
    }
}

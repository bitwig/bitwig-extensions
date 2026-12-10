package com.bitwig.extensions.controllers.oxi.e16.bindings;


import java.util.Arrays;

import com.bitwig.extensions.controllers.oxi.e16.controls.OxiRingLed;
import com.bitwig.extensions.controllers.oxi.e16.led.OxiRgbColor;
import com.bitwig.extensions.controllers.oxi.e16.values.PageState;
import com.bitwig.extensions.framework.Binding;
import com.bitwig.extensions.framework.values.ValueObject;

public class EncoderRingScrollBinding extends Binding<ValueObject<PageState>, OxiRingLed> {
    
    private byte[] raw = new byte[5 * 16];
    private OxiRgbColor[] colorDist = new OxiRgbColor[16];
    private PageState currentState;
    private OxiRgbColor fillColor;
    private final OxiRgbColor bgColor;
    private final Mode mode;
    private final int scrollPan;
    /** Color that lights the whole ring while set, for example to flash a launch. */
    private OxiRgbColor flashColor = null;
    
    public enum Mode {
        FILL,
        POINT,
        SCROLL
    }
    
    public EncoderRingScrollBinding(final ValueObject<PageState> source, final OxiRingLed target,
        ValueObject<OxiRgbColor> fillColor, OxiRgbColor bgColor, Mode mode, int scrollSpan) {
        super(target.getLight(), source, target);
        this.mode = mode;
        this.scrollPan = scrollSpan;
        source.addValueObserver(this::updatePageState);
        fillColor.addValueObserver(color -> {
            this.fillColor = color;
            update();
            handleUpdate();
        });
        this.fillColor = fillColor.get();
        this.bgColor = bgColor;
        currentState = source.get();
        update();
    }
    
    private void updatePageState(PageState pageState) {
        if (this.currentState.equals(pageState)) {
            return;
        }
        this.currentState = pageState;
        update();
        handleUpdate();
    }
    
    /**
     * Lights the whole ring in the given color while the flash value is true.
     */
    public EncoderRingScrollBinding withFlash(final ValueObject<Boolean> flash, final OxiRgbColor color) {
        flash.addValueObserver(on -> {
            this.flashColor = on ? color : null;
            update();
            handleUpdate();
        });
        return this;
    }
    
    public void update() {
        if (flashColor != null) {
            Arrays.fill(colorDist, flashColor);
        } else if (currentState.index() < 0) {
            return;
        } else if (currentState.size() == 0) {
            Arrays.fill(colorDist, bgColor);
        } else {
            if (mode == Mode.FILL) {
                int fill = Math.round(((float) (currentState.index() + 1) / (float) currentState.size()) * 16);
                for (int i = 0; i < 16; i++) {
                    colorDist[i] = i < fill ? fillColor : bgColor;
                }
            } else if (mode == Mode.SCROLL) {
                float unit = 16.0f / (float) currentState.size();
                int pos = Math.round(unit * currentState.index());
                int pointSize = pos + Math.round(unit * scrollPan);
                Arrays.fill(colorDist, bgColor);
                for (int i = pos; i <= pointSize && i < 16; i++) {
                    colorDist[i] = fillColor;
                }
            } else {
                float unit = (currentState.size() > 1 ? 15.0f : 16f) / (float) currentState.size();
                int pointSize = (int) Math.ceil(unit);
                int pos = Math.round(unit * currentState.index());
                int spread = pos + pointSize;
                Arrays.fill(colorDist, bgColor);
                for (int i = pos; i < spread && i < 16; i++) {
                    colorDist[i] = fillColor;
                }
            }
        }
        int pos = 0;
        for (int i = 0; i < colorDist.length; i++) {
            int offset = pos * 5;
            raw[offset] = (byte) getTarget().getIndex();
            raw[offset + 1] = (byte) i;
            raw[offset + 2] = (byte) colorDist[i].getRed();
            raw[offset + 3] = (byte) colorDist[i].getGreen();
            raw[offset + 4] = (byte) colorDist[i].getBlue();
            pos++;
        }
    }
    
    private void handleUpdate() {
        if (isActive()) {
            getTarget().updatePatternValue(raw);
        }
    }
    
    @Override
    protected void deactivate() {
        
    }
    
    @Override
    protected void activate() {
        getTarget().updatePatternValue(raw);
    }
}

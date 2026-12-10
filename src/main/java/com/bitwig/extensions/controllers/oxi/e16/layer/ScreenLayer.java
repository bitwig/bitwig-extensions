package com.bitwig.extensions.controllers.oxi.e16.layer;

import java.util.List;

import com.bitwig.extensions.controllers.oxi.e16.display.MatrixScreenConfiguration;
import com.bitwig.extensions.controllers.oxi.e16.display.OxiScreen;
import com.bitwig.extensions.controllers.oxi.e16.display.ScreenOverlay;
import com.bitwig.extensions.framework.Layer;
import com.bitwig.extensions.framework.Layers;

public class ScreenLayer extends Layer implements ScreenOverlay {
    protected final MatrixScreenConfiguration screenConfig;
    
    public ScreenLayer(final Layers layers, String name, OxiScreen screen) {
        super(layers, "%s_LAYER".formatted(name));
        this.screenConfig = new MatrixScreenConfiguration(screen);
    }
    
    public MatrixScreenConfiguration getScreenConfig() {
        return screenConfig;
    }
    
    
    public void notifyOverlay(final String paraName, final String value, boolean centered) {
        screenConfig.notifyOverlay(List.of(paraName, value), centered);
    }
    
    public void notifyOverlay(final String... elements) {
        screenConfig.notifyOverlay(List.of(elements), false);
    }
    
    
    @Override
    protected void onDeactivate() {
        super.onDeactivate();
        screenConfig.setActive(false);
    }
    
    @Override
    protected void onActivate() {
        super.onActivate();
        screenConfig.setActive(true);
    }
    
}

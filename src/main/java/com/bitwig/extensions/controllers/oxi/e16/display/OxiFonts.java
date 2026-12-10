package com.bitwig.extensions.controllers.oxi.e16.display;

public enum OxiFonts {
    
    STD_FONT(new Oxi57ScreenFont()),
    LARGE_FONT(new Oxi68ScreenFont()),
    TINY_FONT(new Oxi35ScreenFont());
    
    private final PixelFont font;
    
    OxiFonts(PixelFont font) {
        this.font = font;
    }
    
    public PixelFont getFont() {
        return font;
    }
}

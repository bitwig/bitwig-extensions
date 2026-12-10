package com.bitwig.extensions.controllers.oxi.e16.display;

public interface PixelFont {
    int width();
    
    int height();
    
    int spacing();
    
    byte[] getChar(int ascii);
}

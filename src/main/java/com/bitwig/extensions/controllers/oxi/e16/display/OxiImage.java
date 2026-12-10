package com.bitwig.extensions.controllers.oxi.e16.display;

public record OxiImage(byte[] data, int width, int heightPages, int heightPixel) {
    public int height() {return heightPages * 8;}
}

package com.bitwig.extensions.controllers.oxi.e16.display;

public class PanIndicator implements CellAddon {
    
    private static final int INDENT = 3;
    private double value = 0.5;
    
    public void setValue(final double value) {
        this.value = value;
    }
    
    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        int left = x + cell.getxOffset() + INDENT;
        int width = cell.getWidth() - INDENT * 2;
        int pos = y + cell.getHeight() - 3;
        int indic = (int) Math.round((width - 2) * value);
        screen.drawHLine(left, left + width, pos, true);
        screen.drawVLine(left, pos, pos + 2, true);
        screen.drawVLine(left + width, pos, pos + 2, true);
        screen.drawVLine(left + width / 2, pos - 1, pos + 2, true);
        screen.drawRect(left + indic - 1, pos - 1, 3, 3, true);
    }
}

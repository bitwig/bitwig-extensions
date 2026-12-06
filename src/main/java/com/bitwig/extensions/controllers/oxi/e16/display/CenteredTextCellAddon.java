package com.bitwig.extensions.controllers.oxi.e16.display;

/**
 * Draws a line of the small font centered in a cell, horizontally and vertically. The cell should have no text of
 * its own.
 */
public class CenteredTextCellAddon implements CellAddon {

    private String text = "";

    public void setText(final String text) {
        this.text = text;
    }

    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        final int textY = y + (cell.getHeight() - OxiFonts.STD_FONT.getFont().height()) / 2;
        screen.centerText(x + cell.getxOffset(), cell.getWidth(), textY, text, OxiFonts.STD_FONT, true);
    }
}

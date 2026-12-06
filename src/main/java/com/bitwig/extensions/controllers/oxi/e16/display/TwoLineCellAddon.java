package com.bitwig.extensions.controllers.oxi.e16.display;

/**
 * Draws a centered line of the small font into a cell with a second line of the small font or an icon below. The
 * lines use the free space above and below the text line of a cell, so the cell should have no text of its own.
 */
public class TwoLineCellAddon implements CellAddon {
    private static final int FIRST_LINE_Y = -2;
    private static final int SECOND_LINE_Y = 5;

    private String first = "";
    private String second = "";
    private OxiImage image;

    public void setLines(final String first, final String second) {
        this.first = first;
        this.second = second;
        this.image = null;
    }

    /**
     * Sets the text of the first line and an icon below, an icon is up to 8 pixels high.
     */
    public void setLineAndIcon(final String first, final OxiImage image) {
        this.first = first;
        this.second = "";
        this.image = image;
    }

    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        drawCentered(cell, x, y + FIRST_LINE_Y, first, screen);
        if (image != null) {
            screen.drawImage(x + cell.getxOffset() + (cell.getWidth() - image.width()) / 2, y + SECOND_LINE_Y, image, true);
        } else {
            drawCentered(cell, x, y + SECOND_LINE_Y, second, screen);
        }
    }

    private void drawCentered(final MatrixCell cell, final int x, final int y, final String text,
        final OxiScreen screen) {
        final PixelFont font = OxiFonts.STD_FONT.getFont();
        final int width = text.length() * (font.width() + font.spacing()) - font.spacing();
        screen.drawString(x + cell.getxOffset() + (cell.getWidth() - width) / 2, y, text, OxiFonts.STD_FONT, true);
    }
}

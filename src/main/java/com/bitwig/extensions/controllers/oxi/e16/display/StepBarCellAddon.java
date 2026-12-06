package com.bitwig.extensions.controllers.oxi.e16.display;

/**
 * Draws a small centered bar into a cell in place of its text, filled or as outline, e.g. to mark a step with
 * notes.
 */
public class StepBarCellAddon implements CellAddon {
    private static final int WIDTH = 10;
    private static final int HEIGHT = 6;
    private static final int Y = 2;
    // Tiny marker for "other notes present", centered where the full bar would be
    private static final int OUTLINE_WIDTH = 4;
    private static final int OUTLINE_HEIGHT = 2;

    public enum Bar {
        NONE,
        FILLED,
        OUTLINE
    }

    private Bar bar = Bar.NONE;

    public void setBar(final Bar bar) {
        this.bar = bar;
    }

    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        final int barX = x + cell.getxOffset() + (cell.getWidth() - WIDTH) / 2;
        switch (bar) {
            case FILLED -> screen.fillRect(barX, y + Y, WIDTH, HEIGHT, true);
            case OUTLINE -> screen.drawRect(
                x + cell.getxOffset() + (cell.getWidth() - OUTLINE_WIDTH) / 2,
                y + Y + (HEIGHT - OUTLINE_HEIGHT) / 2, OUTLINE_WIDTH, OUTLINE_HEIGHT, true);
            case NONE -> {
            }
        }
    }
}

package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.function.BooleanSupplier;

/**
 * The icon of the slot cell: the play or stop symbol of what pressing does, the label "SLT" and a left and a right
 * arrow for turning, all in one line in the small font.
 */
public class SlotLaunchCellAddon implements CellAddon {
    private static final String LABEL = "SLT";
    private static final int TOP = 2;
    private static final int HEIGHT = 7;
    private static final int LABEL_X = 8;
    private static final int ARROW_LEFT_X = 26;
    private static final int ARROW_RIGHT_X = 29;

    private final BooleanSupplier showStop;

    /**
     * @param showStop true to show the stop symbol, false to show the play symbol
     */
    public SlotLaunchCellAddon(final BooleanSupplier showStop) {
        this.showStop = showStop;
    }

    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        final int left = x + cell.getxOffset();
        final int top = y + TOP;
        if (showStop.getAsBoolean()) {
            screen.fillRect(left + 1, top + 1, 5, 5, true);
        } else {
            for (int column = 0; column < 4; column++) {
                final int height = HEIGHT - column * 2;
                screen.fillRect(left + 1 + column, top + (HEIGHT - height) / 2, 1, height, true);
            }
        }
        screen.drawString(left + LABEL_X, top, LABEL, OxiFonts.STD_FONT, true);
        // Arrow heads: tip of one pixel, base of three
        screen.fillRect(left + ARROW_LEFT_X, top + 3, 1, 1, true);
        screen.fillRect(left + ARROW_LEFT_X + 1, top + 2, 1, 3, true);
        screen.fillRect(left + ARROW_RIGHT_X, top + 2, 1, 3, true);
        screen.fillRect(left + ARROW_RIGHT_X + 1, top + 3, 1, 1, true);
    }
}

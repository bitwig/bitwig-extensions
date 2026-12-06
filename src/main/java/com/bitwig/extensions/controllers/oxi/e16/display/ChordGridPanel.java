package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.Arrays;

/**
 * The chord grid: 8 slots of two lines in the small font, in two rows of four, framed. While visible it takes the
 * place of the matrix of a {@link MatrixScreenConfiguration}, the slots get twice the height of a matrix row so both
 * lines fit.
 */
public class ChordGridPanel {

    public static final int SLOTS = 8;
    private static final int COLUMNS = 4;
    private static final int FIRST_LINE_Y = 3;
    private static final int SECOND_LINE_Y = 12;

    private final String[] firstLines = new String[SLOTS];
    private final String[] secondLines = new String[SLOTS];
    private boolean visible;
    private Runnable changeListener = () -> {
    };

    public ChordGridPanel() {
        Arrays.fill(firstLines, "");
        Arrays.fill(secondLines, "");
    }

    void setChangeListener(final Runnable changeListener) {
        this.changeListener = changeListener;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(final boolean visible) {
        if (this.visible != visible) {
            this.visible = visible;
            changeListener.run();
        }
    }

    /**
     * Sets the two lines of a slot, empty lines leave the slot blank.
     */
    public void setSlot(final int slot, final String first, final String second) {
        if (!first.equals(firstLines[slot]) || !second.equals(secondLines[slot])) {
            firstLines[slot] = first;
            secondLines[slot] = second;
            changeListener.run();
        }
    }

    void paint(final OxiScreen screen, final int y, final int width, final int height) {
        screen.fillRect(0, y, width, height, false);
        screen.drawRect(0, y, width, height, true);
        final int slotWidth = width / COLUMNS;
        final int slotHeight = height / 2;
        for (int slot = 0; slot < SLOTS; slot++) {
            final int slotX = (slot % COLUMNS) * slotWidth;
            final int slotY = y + (slot / COLUMNS) * slotHeight;
            screen.centerText(slotX, slotWidth, slotY + FIRST_LINE_Y, firstLines[slot], OxiFonts.STD_FONT, true);
            screen.centerText(slotX, slotWidth, slotY + SECOND_LINE_Y, secondLines[slot], OxiFonts.STD_FONT, true);
        }
    }
}

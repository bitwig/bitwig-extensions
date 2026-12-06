package com.bitwig.extensions.controllers.oxi.e16.display;

/**
 * A short message of one line in the small font that replaces the title bar for a moment, centered, so it does not
 * cover the matrix like the framed overlay. A held text stays until it is cleared, e.g. while a step is held.
 */
public class TitlePopup {
    /**
     * Height of the title bar in pixels, the line under it is kept.
     */
    private static final int TITLE_HEIGHT = 8;
    private static final long DURATION = 1000;

    private String text;
    private long start;
    private String heldText;

    /**
     * Shows a text for a moment, it takes the place of the held text meanwhile.
     */
    public void show(final String text) {
        this.text = text;
        this.start = System.currentTimeMillis();
    }

    /**
     * Shows a text until {@link #clearHeld()}.
     */
    public void hold(final String text) {
        this.heldText = text;
    }

    public void clearHeld() {
        this.heldText = null;
    }

    public boolean hasHeld() {
        return heldText != null;
    }

    private boolean isTimedShown() {
        return text != null && System.currentTimeMillis() - start < DURATION;
    }

    /**
     * @return true if the timed text was shown and has run out, it is cleared then
     */
    public boolean expire() {
        if (text != null && !isTimedShown()) {
            text = null;
            return true;
        }
        return false;
    }

    /**
     * Clears the title bar and draws the timed text, or else the held text, in it.
     */
    public void paint(final OxiScreen screen) {
        final String shown = isTimedShown() ? text : heldText;
        if (shown != null) {
            screen.fillRect(0, 0, 128, TITLE_HEIGHT, false);
            screen.centerText(0, shown, OxiFonts.STD_FONT, true);
        }
    }
}

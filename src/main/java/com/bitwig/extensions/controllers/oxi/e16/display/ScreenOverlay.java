package com.bitwig.extensions.controllers.oxi.e16.display;

public interface ScreenOverlay {

    void notifyOverlay(String... rows);

    /**
     * Shows a short one line message in place of the title bar, see {@link TitlePopup}. Without a screen of its own
     * it is shown as overlay.
     */
    default void notifyTitle(final String text) {
        notifyOverlay(text);
    }

    /**
     * Shows a message in place of the title bar until {@link #clearTitle()}, nothing without a screen of its own.
     */
    default void holdTitle(final String text) {
    }

    default void clearTitle() {
    }

}

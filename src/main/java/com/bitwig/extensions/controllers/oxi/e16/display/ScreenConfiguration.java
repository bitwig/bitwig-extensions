package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.List;

public abstract class ScreenConfiguration {
    private static final int OVERLAY_TIME = 1000;
    private boolean overlayCentered;
    private List<String> overlayLines;
    protected final OxiScreen screen;
    private final TitlePopup titlePopup = new TitlePopup();
    protected boolean active;
    protected long tempState = 0L;
    protected boolean needsUpdate = false;
    protected int overlayTime = OVERLAY_TIME;
    
    public ScreenConfiguration(final OxiScreen screen) {
        this.screen = screen;
    }
    
    public boolean isActive() {
        return active;
    }
    
    public void setActive(final boolean active) {
        this.active = active;
        if (this.active) {
            screen.setCurrentConfiguration(this);
        }
        this.needsUpdate = true;
    }
    
    public void notifyOverlay(List<String> lines, boolean centered) {
        if (!active) {
            return;
        }
        this.overlayLines = lines;
        this.overlayCentered = centered;
        needsUpdate = true;
        tempState = System.currentTimeMillis();
    }
    
    public void drawOverlay() {
        if (overlayLines != null && !overlayLines.isEmpty()
            && (System.currentTimeMillis() - tempState) < OVERLAY_TIME) {
            screen.drawInfoTextFramed(
                overlayLines.size() > 2 ? 3 : 1, overlayLines, OxiFonts.LARGE_FONT, 128, overlayCentered);
        }
    }
    
    /**
     * Shows a one line message in place of the title bar for a moment.
     */
    public void notifyTitlePopup(final String text) {
        if (!active) {
            return;
        }
        titlePopup.show(text);
        needsUpdate = true;
    }

    /**
     * Shows a one line message in place of the title bar until it is cleared, e.g. while a button is held.
     */
    public void holdTitlePopup(final String text) {
        if (!active) {
            return;
        }
        titlePopup.hold(text);
        needsUpdate = true;
    }

    public void clearTitlePopup() {
        if (titlePopup.hasHeld()) {
            titlePopup.clearHeld();
            needsUpdate = true;
        }
    }

    protected void drawTitlePopup() {
        titlePopup.paint(screen);
    }

    public void ping() {
        if (!active) {
            return;
        }
        if (titlePopup.expire()) {
            needsUpdate = true;
        }
        if (overlayLines != null && !overlayLines.isEmpty() && (System.currentTimeMillis() - tempState) > overlayTime) {
            overlayLines = null;
            paint();
        } else if (needsUpdate) {
            paint();
        }
    }
    
    public abstract void paint();
    
    public void markDirty() {
        needsUpdate = true;
    }
}

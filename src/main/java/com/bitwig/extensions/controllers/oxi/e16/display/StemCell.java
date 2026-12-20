package com.bitwig.extensions.controllers.oxi.e16.display;

import com.bitwig.extensions.controllers.oxi.e16.StringUtil;

/**
 * Shows a stem in a matrix cell: the name in the small font and, while the stem is muted or soloed, an inverted tag
 * with M, S or both at the right, joined by an underline. The tag takes the room of the last letters of the name.
 */
public class StemCell implements CellAddon {
    
    private static final OxiFonts FONT = OxiFonts.STD_FONT;
    private static final int MAX_NAME_LENGTH = 5;
    /** Leaves one empty column to the next cell. */
    private static final int TAG_RIGHT_MARGIN = 1;
    
    private final MatrixCell cell;
    private String name = "";
    private boolean exists;
    private boolean muted;
    private boolean soloed;
    
    public StemCell(final MatrixCell cell) {
        this.cell = cell;
        cell.setFont(FONT).setCentered(false).setXOffset(1).addAddon(this);
    }
    
    public void setName(final String name) {
        this.name = name;
        updateText();
    }
    
    public void setExists(final boolean exists) {
        this.exists = exists;
        updateText();
    }
    
    public void setMuted(final boolean muted) {
        this.muted = muted;
        updateText();
    }
    
    public void setSoloed(final boolean soloed) {
        this.soloed = soloed;
        updateText();
    }
    
    private void updateText() {
        // toAsciiDisplay because the fonts have no umlauts
        final String ascii = StringUtil.toAsciiDisplay(name, 64);
        cell.setText(exists ? StringUtil.shorten(ascii, MAX_NAME_LENGTH - tag().length()) : "");
    }
    
    private String tag() {
        if (!exists) {
            return "";
        }
        return (muted ? "M" : "") + (soloed ? "S" : "");
    }
    
    @Override
    public void paint(final MatrixCell cell, final int x, final int y, final OxiScreen screen) {
        final String tag = tag();
        if (tag.isEmpty()) {
            return;
        }
        final PixelFont font = FONT.getFont();
        final int width = tag.length() * (font.width() + font.spacing()) + 1;
        final int left = x + cell.getWidth() - TAG_RIGHT_MARGIN - width;
        screen.fillRect(left, y, width, font.height() + 2, true);
        // The underline joins the tag with its name, the name of the next cell is as close to the tag
        screen.drawHLine(x, left, y + font.height() + 1, true);
        screen.drawString(left + 1, y + 1, tag, FONT, false);
    }
}

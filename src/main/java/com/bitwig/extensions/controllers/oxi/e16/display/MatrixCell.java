package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.ArrayList;
import java.util.List;

public class MatrixCell {
    private String text;
    private OxiFonts font = OxiFonts.LARGE_FONT;
    private OxiImage image;
    private int xOffset;
    private int selectionXOffset;
    /** Height of the inverted area of a selected cell, -1 for the cell height minus 4. */
    private int selectionHeight = -1;
    private int width;
    private int height;
    private boolean centered = true;
    private boolean selected;
    private List<CellAddon> cellAddons = new ArrayList<>();
    
    public MatrixCell(int width, int height) {
        this.width = width;
        this.height = height;
        text = "";
    }
    
    public void addAddon(CellAddon addon) {
        cellAddons.add(addon);
    }
    
    public MatrixCell setText(final String text) {
        this.text = text;
        return this;
    }
    
    public int getWidth() {
        return width;
    }
    
    public int getHeight() {
        return height;
    }
    
    public MatrixCell setHeight(final int height) {
        this.height = height;
        return this;
    }
    
    public MatrixCell setXOffset(final int xOffset) {
        this.xOffset = xOffset;
        return this;
    }
    
    public MatrixCell setSelectionXOffset(final int selectionXOffset) {
        this.selectionXOffset = selectionXOffset;
        return this;
    }
    
    public MatrixCell setSelectionHeight(final int selectionHeight) {
        this.selectionHeight = selectionHeight;
        return this;
    }
    
    public MatrixCell setCentered(final boolean centered) {
        this.centered = centered;
        return this;
    }
    
    public int getxOffset() {
        return xOffset;
    }
    
    public String getText() {
        return text;
    }
    
    public MatrixCell setFont(final OxiFonts font) {
        this.font = font;
        return this;
    }
    
    public MatrixCell setImage(final OxiImage image) {
        this.image = image;
        return this;
    }
    
    public void setSelected(final boolean selected) {
        this.selected = selected;
    }
    
    public void draw(int x, int y, OxiScreen screen) {
        int yOff = 0;
        
        if (selected) {
            //screen.drawHLine(x + this.xOffset, x + this.xOffset + width, y + this.height, true);
            final int fillHeight = selectionHeight == -1 ? height - 4 : selectionHeight;
            screen.fillRect(x + this.xOffset + selectionXOffset, y, width, fillHeight, true);
        }
        if (image != null && text == null) {
            int xOff = (width - this.image.width()) / 2;
            screen.drawImage(x + xOff + this.xOffset, y, this.image, !selected);
            yOff += this.image.height();
        }
        if (text != null) {
            int txtX = x;
            if (image != null) {
                screen.drawImage(txtX + xOffset, y, image, !selected);
                txtX += image.width() + 1;
            }
            final int txtWidth = text.length() * font.getFont().width() + 1;
            txtX += centered ? (width - txtWidth) / 2 : 0;
            screen.drawString(txtX + xOffset - 1, y + yOff + 1, text, font, !selected);
        }
        for (CellAddon addon : cellAddons) {
            addon.paint(this, x, y, screen);
        }
    }
    
}

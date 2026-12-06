package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.Arrays;
import java.util.List;

import com.bitwig.extensions.controllers.oxi.e16.OxiE16MidiProcessor;

public class OxiScreen {
    
    private final OxiE16MidiProcessor midiProcessor;
    private final byte[] pixels = new byte[1024];
    private boolean changed = true;
    private ScreenConfiguration currentConfiguration;
    private LedRingDisplayState ringDisplayState;
    
    public OxiScreen(OxiE16MidiProcessor midiProcessor) {
        this.midiProcessor = midiProcessor;
    }
    
    public void clearScreen() {
        Arrays.fill(pixels, (byte) 0);
        changed = true;
    }
    
    public void ping() {
        if (currentConfiguration != null) {
            currentConfiguration.ping();
        }
        if (ringDisplayState != null && ringDisplayState.isActive()) {
            ringDisplayState.update();
        }
    }
    
    public void setCurrentConfiguration(final ScreenConfiguration currentConfiguration) {
        this.currentConfiguration = currentConfiguration;
    }
    
    public void setRingDisplayState(final LedRingDisplayState ringDisplayState) {
        this.ringDisplayState = ringDisplayState;
    }
    
    public void update() {
        if (changed) {
            midiProcessor.updateDisplay(pixels);
            changed = false;
        }
    }
    
    public void setImage(byte[] data) {
        final int max = Math.min(data.length, this.pixels.length);
        System.arraycopy(data, 0, this.pixels, 0, max);
        changed = true;
    }
    
    public void setImage(int[] data) {
        final int max = Math.min(data.length, this.pixels.length);
        for (int i = 0; i < max; i++) {
            pixels[i] = (byte) data[i];
        }
        changed = true;
    }
    
    /**
     * Draws a circle outline using Bresenham's midpoint algorithm.
     */
    public void drawCircle(int cx, int cy, int r, boolean on) {
        int x = 0, y = r;
        int d = 1 - r;
        
        while (x <= y) {
            // Draw all 8 octants
            setPixel(cx + x, cy + y, on);
            setPixel(cx - x, cy + y, on);
            setPixel(cx + x, cy - y, on);
            setPixel(cx - x, cy - y, on);
            setPixel(cx + y, cy + x, on);
            setPixel(cx - y, cy + x, on);
            setPixel(cx + y, cy - x, on);
            setPixel(cx - y, cy - x, on);
            
            if (d < 0) {
                d += 2 * x + 3;
            } else {
                d += 2 * (x - y) + 5;
                y--;
            }
            x++;
        }
        changed = true;
    }
    
    /**
     * Sets a single pixel in the SSD1306 page/column format buffer.
     * Page = y/8, column = x, bit = y%8
     */
    public void setPixel(int x, int y, boolean on) {
        if (x < 0 || x >= 128 || y < 0 || y >= 64) {
            return;
        }
        int page = y / 8;
        int bit = y % 8;
        int idx = page * 128 + x;
        if (on) {
            pixels[idx] |= (1 << bit);
        } else {
            pixels[idx] &= ~(1 << bit);
        }
    }
    
    public void fillRect(int x, int y, int width, int height, boolean on) {
        int x1 = Math.min(x + width, 128);
        int y1 = Math.min(y + height, 64);
        int x0 = Math.max(x, 0);
        int y0 = Math.max(y, 0);
        
        // Optimize using page alignment where possible
        for (int px = x0; px < x1; px++) {
            int pyStart = y0;
            int pyEnd = y1;
            
            // Fill full pages in one byte operation
            int pageStart = (pyStart + 7) / 8;
            int pageEnd = pyEnd / 8;
            
            // Partial top byte
            for (int py = pyStart; py < Math.min(pageStart * 8, pyEnd); py++) {
                setPixel(px, py, on);
            }
            // Full pages — write entire byte at once
            for (int page = pageStart; page < pageEnd; page++) {
                int idx = page * 128 + px;
                pixels[idx] = on ? (byte) 0xFF : 0x00;
            }
            // Partial bottom byte
            for (int py = Math.max(pageEnd * 8, pyStart); py < pyEnd; py++) {
                setPixel(px, py, on);
            }
        }
        changed = true;
    }
    
    /**
     * Draws a filled circle.
     */
    public void drawFilledCircle(int cx, int cy, int r, boolean on) {
        int x = 0, y = r;
        int d = 1 - r;
        
        while (x <= y) {
            drawHLine(cx - x, cx + x, cy + y, on);
            drawHLine(cx - x, cx + x, cy - y, on);
            drawHLine(cx - y, cx + y, cy + x, on);
            drawHLine(cx - y, cx + y, cy - x, on);
            
            if (d < 0) {
                d += 2 * x + 3;
            } else {
                d += 2 * (x - y) + 5;
                y--;
            }
            x++;
        }
        changed = true;
    }
    
    public void drawHLine(int x0, int x1, int y, boolean on) {
        for (int x = x0; x <= x1; x++) {
            setPixel(x, y, on);
        }
        changed = true;
    }
    
    public void drawVLine(int x, int y0, int y1, boolean on) {
        for (int y = y0; y <= y1; y++) {
            setPixel(x, y, on);
        }
        changed = true;
    }
    
    
    /**
     * Draws a string. Returns the x position after the last character.
     */
    private int drawString(int x, int y, String text, PixelFont font, boolean on) {
        for (char c : text.toCharArray()) {
            x = drawChar(x, y, c, font, on);
            if (x >= 128) {
                break;
            }
        }
        changed = true;
        return x;
    }
    
    /**
     * Draws a single character. Returns the x position after the character.
     */
    public int drawChar(int x, int y, char c, PixelFont font, boolean on) {
        int ascii = (int) c;
        if (ascii < 32 || ascii > 127) {
            ascii = 127; // fallback to block
        }
        
        byte[] glyph = font.getChar(ascii);
        
        for (int col = 0; col < font.width(); col++) {
            byte colData = glyph[col];
            for (int row = 0; row < font.height(); row++) {
                if ((colData & (1 << row)) != 0) {
                    setPixel(x + col, y + row, on);
                }
            }
        }
        changed = true;
        return x + font.width() + font.spacing();
    }
    
    public void drawInfoTextFramed(int yOffset, final List<String> values, final OxiFonts oxiFonts, int frameWidth,
        boolean centered) {
        final PixelFont fontActual = oxiFonts.getFont();
        // Border, 3 pixels inset, the rows, the same inset below the last row (whose bottom pixel row is blank), border
        int height = values.size() * (fontActual.height() + 1) + 6;
        int y = (64 - height) / 2 + yOffset;
        int x = 128 - frameWidth;
        fillRect(x, y, 128 - x * 2, height, false);
        drawRect(x, y, 128 - x * 2, height, true);
        for (int i = 0; i < values.size(); i++) {
            if (centered) {
                centerText(y + 4 + i * (fontActual.height() + 1), values.get(i), oxiFonts, true);
            } else {
                drawString(x + 3, y + 4 + i * (fontActual.height() + 1), values.get(i), oxiFonts, true);
            }
        }
    }
    
    public void centerText(int y, String text, OxiFonts font, boolean fill) {
        final PixelFont fontActual = font.getFont();
        int width = text.length() * (font.getFont().spacing() + fontActual.width()) - 1;
        int x = (128 - width) / 2;
        drawStringScaled(x, y, text, fontActual, 1, fill);
    }
    
    /**
     * Draws the text centered in the range of the given width that starts at x.
     */
    public void centerText(int x, int width, int y, String text, OxiFonts font, boolean fill) {
        final PixelFont fontActual = font.getFont();
        final int textWidth = text.length() * (fontActual.width() + fontActual.spacing()) - fontActual.spacing();
        drawStringScaled(x + (width - textWidth) / 2, y, text, fontActual, 1, fill);
    }
    
    public int drawString(int x, int y, String text, OxiFonts font, boolean fill) {
        return drawStringScaled(x, y, text, font.getFont(), 1, fill);
    }
    
    public void drawStringFramed(int x, int y, String text, OxiFonts font, boolean fill, int margin) {
        final PixelFont fontActual = font.getFont();
        int width = text.length() * (font.getFont().spacing() + fontActual.width()) - 1;
        drawRect(x - margin, y - margin, width + margin * 2, fontActual.height() + margin * 2, true);
        drawStringScaled(x, y, text, fontActual, 1, fill);
    }
    
    public void drawRect(int x, int y, int width, int height, boolean on) {
        int x1 = x + width - 1;
        int y1 = y + height - 1;
        // Top and bottom
        for (int i = x; i <= x1; i++) {
            setPixel(i, y, on);
            setPixel(i, y1, on);
        }
        // Left and right (excluding corners already drawn)
        for (int j = y + 1; j < y1; j++) {
            setPixel(x, j, on);
            setPixel(x1, j, on);
        }
        changed = true;
    }
    
    /**
     * Draws a string scaled up by an integer factor.
     */
    public int drawStringScaled(int x, int y, String text, PixelFont font, int scale, boolean on) {
        for (char c : text.toCharArray()) {
            int ascii = (int) c;
            if (ascii < 32 || ascii > 127) {
                ascii = 127;
            }
            byte[] glyph = font.getChar(ascii);
            
            for (int col = 0; col < font.width(); col++) {
                byte colData = glyph[col];
                for (int row = 0; row < font.height(); row++) {
                    if ((colData & (1 << row)) != 0) {
                        for (int sx = 0; sx < scale; sx++) {
                            for (int sy = 0; sy < scale; sy++) {
                                setPixel(x + col * scale + sx, y + row * scale + sy, on);
                            }
                        }
                    }
                }
            }
            x += (font.width() + font.spacing()) * scale;
            if (x >= 128) {
                break;
            }
        }
        changed = true;
        return x;
    }
    
    public void drawImage(int x, int y, OxiImage image, boolean on) {
        for (int col = 0; col < image.width(); col++) {
            for (int page = 0; page < image.heightPages(); page++) {
                byte colData = image.data()[page * image.width() + col];
                for (int bit = 0; bit < 8; bit++) {
                    if ((colData & (1 << bit)) != 0) {
                        setPixel(x + col, y + page * 8 + bit, on);
                    }
                }
            }
        }
    }
    
}

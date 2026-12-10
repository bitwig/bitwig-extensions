package com.bitwig.extensions.controllers.oxi.e16.display;

import java.util.Arrays;

public class LineScreenConfiguration extends ScreenConfiguration {
    
    private String lines[] = new String[8];
    private String title = "";
    
    public LineScreenConfiguration(final OxiScreen screen) {
        super(screen);
        Arrays.fill(lines, "");
    }
    
    public void setTitle(final String title) {
        this.title = title;
    }
    
    public void setLine(int line, String text) {
        if (line < lines.length) {
            lines[line] = text;
            needsUpdate = true;
        }
    }
    
    public void paint() {
        if (!active) {
            return;
        }
        screen.clearScreen();
        screen.centerText(0, title, OxiFonts.LARGE_FONT, true);
        screen.drawHLine(0, 128, 8, true);
        
        for (int i = 0; i < lines.length; i++) {
            screen.drawString(0, i * 8 + 10, lines[i], OxiFonts.STD_FONT, true);
        }
        
        screen.update();
        needsUpdate = false;
    }
}

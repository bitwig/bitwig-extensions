package com.bitwig.extensions.controllers.oxi.e16.display;

public class CellScreenConfiguration extends ScreenConfiguration {
    
    public record Cell(OxiImage image, String text) {
        
        public void draw(int x, int y, OxiScreen screen) {
            int xOff = (32 - this.image.width()) / 2;
            screen.drawImage(x + xOff, y + 2, this.image, true);
            final int txtWidth = text.length() * OxiFonts.LARGE_FONT.getFont().width() + 1;
            int txtX = (32 - txtWidth) / 2;
            screen.drawString(x + txtX, y + 20, text, OxiFonts.LARGE_FONT, true);
        }
    }
    
    private Cell cells[] = new Cell[8];
    
    public CellScreenConfiguration(final OxiScreen screen) {
        super(screen);
        cells[0] = new Cell(OxiStaticImages.MIXER_ICON, "MIX");
        cells[1] = new Cell(OxiStaticImages.REMOTES_ICON, "RMT");
        cells[2] = new Cell(OxiStaticImages.TRACK_REMOTE_ICON, "TR-R");
        cells[3] = new Cell(OxiStaticImages.LAUNCH_ICON, "LNCH");
        cells[4] = new Cell(OxiStaticImages.SEQ_ICON, "SEQ");
        cells[5] = new Cell(OxiStaticImages.PLAY_ICON, "PLAY");
        cells[6] = new Cell(OxiStaticImages.STEM_ICON, "STEM");
        cells[7] = new Cell(OxiStaticImages.OXI_EXIT, "Exit");
        needsUpdate = true;
    }
    
    public void paint() {
        if (!active) {
            return;
        }
        screen.clearScreen();
        
        for (int i = 0; i < 8; i++) {
            int x = (i % 4) * 32;
            int y = (i / 4) * 32;
            if (cells[i] != null) {
                cells[i].draw(x, y, screen);
            }
        }
        
        screen.update();
        needsUpdate = false;
    }
}

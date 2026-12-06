package com.bitwig.extensions.controllers.oxi.e16.display;

public class MatrixScreenConfiguration extends ScreenConfiguration {
    
    private final MatrixCell[][] cells = new MatrixCell[4][4];
    private final MatrixCell[] rows = new MatrixCell[4];
    private OxiImage titleIcon = null;
    private OxiImage titleIconLeft = null;
    private OxiImage titleIconSecond = null;
    /** Small icon drawn right after the second icon, e.g. a state of the mode it shows. */
    private OxiImage titleIconBadge = null;
    private String titleLeft = "";
    private String titleCenter = "";
    private String titleRight = "";
    private String title = "";
    private TitleAlignment titleAlignment = TitleAlignment.CENTER;
    private ChordGridPanel chordGridPanel;

    public enum TitleAlignment {
        /** Starts after the left title icon. */
        LEFT,
        CENTER,
        /** Ends before the right title icon. */
        RIGHT,
        /**
         * Up to two icons on the left, followed by a left aligned, a centered and a right aligned text in the small
         * font.
         */
        SEGMENTED,
        /**
         * Two header rows of a left, a centered and a right aligned text in the small font, set with
         * {@link #setHeaderRow}. The first row follows the left icon, the second the second icon. A line separates
         * the header from the matrix.
         */
        TWO_ROWS,
        /**
         * Two header rows like {@link #TWO_ROWS}, but the left icon is drawn at the left and the second icon at the
         * right of the first row, the second row has no icons.
         */
        TWO_ROWS_FRAMED
    }
    
    private static final int ROW_HEIGHT = 9;
    private static final int TWO_ROWS_LINE_Y = 18;
    private static final int TWO_ROWS_MATRIX_Y = 20;
    private static final int COMPACT_CELL_HEIGHT = 11;
    private static final int TINY_CELL_HEIGHT = 7;
    private static final int SCREEN_HEIGHT = 64;
    /** Y of the matrix of {@link TitleAlignment#TWO_ROWS}, the separating line is two pixels above it. */
    private int twoRowsMatrixY = TWO_ROWS_MATRIX_Y;
    private final String[][] headerRows = {{"", "", ""}, {"", "", ""}};
    
    public MatrixScreenConfiguration(final OxiScreen screen) {
        super(screen);
        for (int i = 0; i < cells.length; i++) {
            for (int j = 0; j < cells[i].length; j++) {
                cells[i][j] = new MatrixCell(32, 13);
            }
        }
    }
    
    public void setRow(int rowIndex, String text) {
        if (rows[rowIndex] == null) {
            rows[rowIndex] = new MatrixCell(128, 13);
        }
        rows[rowIndex].setText(text);
        needsUpdate = true;
    }
    
    public void removeRow(int rowIndex) {
        rows[rowIndex] = null;
        needsUpdate = true;
    }
    
    public void setTitle(final String title) {
        this.title = title;
        needsUpdate = true;
    }
    
    public void setTitleIcon(final OxiImage titleIcon) {
        this.titleIcon = titleIcon;
        needsUpdate = true;
    }
    
    public void setTitleAlignment(final TitleAlignment titleAlignment) {
        this.titleAlignment = titleAlignment;
        needsUpdate = true;
    }
    
    public void setTitleIconLeft(final OxiImage titleIconLeft) {
        this.titleIconLeft = titleIconLeft;
        needsUpdate = true;
    }
    
    /**
     * Small icon drawn right after the second title icon in the {@link TitleAlignment#SEGMENTED} and
     * {@link TitleAlignment#TWO_ROWS} titles, null for none.
     */
    public void setTitleIconBadge(final OxiImage titleIconBadge) {
        this.titleIconBadge = titleIconBadge;
        needsUpdate = true;
    }

    /**
     * Draws the second title icon and its badge.
     *
     * @return x after the icons, x itself without second icon
     */
    private int drawSecondIcons(final int x, final int y) {
        if (titleIconSecond == null) {
            return x;
        }
        screen.drawImage(x, y, titleIconSecond, true);
        int next = x + titleIconSecond.width() + 2;
        if (titleIconBadge != null) {
            screen.drawImage(next - 1, y, titleIconBadge, true);
            next += titleIconBadge.width() + 1;
        }
        return next;
    }

    private int drawLeftIcon(final int y) {
        if (titleIconLeft == null) {
            return 0;
        }
        screen.drawImage(0, y, titleIconLeft, true);
        return titleIconLeft.width() + 2;
    }

    /** Second icon of the segmented title, drawn after the left icon. */
    public void setTitleIconSecond(final OxiImage titleIconSecond) {
        this.titleIconSecond = titleIconSecond;
        needsUpdate = true;
    }
    
    /** Texts of a header row of {@link TitleAlignment#TWO_ROWS}. */
    public void setHeaderRow(final int row, final String left, final String center, final String right) {
        headerRows[row][0] = left;
        headerRows[row][1] = center;
        headerRows[row][2] = right;
        needsUpdate = true;
    }
    
    /**
     * Small font and low rows for the matrix, to leave room for the header of {@link TitleAlignment#TWO_ROWS}.
     */
    public void setCompactMatrix() {
        for (final MatrixCell[] column : cells) {
            for (final MatrixCell cell : column) {
                cell.setFont(OxiFonts.STD_FONT).setHeight(COMPACT_CELL_HEIGHT);
            }
        }
        needsUpdate = true;
    }
    
    /**
     * Tiny 3x5 font and rows of 7 pixels for the matrix, which sits at the bottom of the screen. This leaves the
     * space above it, down to the separating line just above the matrix, to the header of
     * {@link TitleAlignment#TWO_ROWS}.
     */
    public void setTinyMatrix() {
        for (final MatrixCell[] column : cells) {
            for (final MatrixCell cell : column) {
                cell.setFont(OxiFonts.TINY_FONT).setHeight(TINY_CELL_HEIGHT);
            }
        }
        twoRowsMatrixY = SCREEN_HEIGHT - 4 * TINY_CELL_HEIGHT;
        needsUpdate = true;
    }
    
    /** Texts of the segmented title. */
    public void setTitleSegments(final String left, final String center, final String right) {
        this.titleLeft = left;
        this.titleCenter = center;
        this.titleRight = right;
        needsUpdate = true;
    }
    
    public void setValue(int row, int col, String text) {
        if (row < 4 && col < 4) {
            cells[col][row].setText(text);
            cells[col][row].setImage(null);
            needsUpdate = true;
        }
    }
    
    public MatrixCell getCell(int row, int col) {
        if (row < 4 && col < 4) {
            return cells[col][row];
        }
        return null;
    }
    
    public void setFont(int row, int col, OxiFonts font) {
        if (row < 4 && col < 4) {
            cells[col][row].setFont(font);
            needsUpdate = true;
        }
    }
    
    public void setIcon(int row, int col, OxiImage image) {
        if (row < 4 && col < 4) {
            cells[col][row].setImage(image);
            cells[col][row].setText(null);
            needsUpdate = true;
        }
    }
    
    public void markDirty() {
        needsUpdate = true;
    }

    /**
     * Shows the chord grid in place of the matrix while it is visible.
     */
    public void setChordGridPanel(final ChordGridPanel panel) {
        this.chordGridPanel = panel;
        panel.setChangeListener(this::markDirty);
    }
    
    private void paintSegmentedTitle() {
        final PixelFont font = OxiFonts.STD_FONT.getFont();
        final int x = drawSecondIcons(drawLeftIcon(0), 0);
        screen.drawString(x + 1, 0, titleLeft, OxiFonts.STD_FONT, true);
        screen.centerText(0, titleCenter, OxiFonts.STD_FONT, true);
        final int width = titleRight.length() * (font.width() + font.spacing()) - 1;
        screen.drawString(128 - width, 0, titleRight, OxiFonts.STD_FONT, true);
    }
    
    private void paintHeaderRows() {
        final PixelFont font = OxiFonts.STD_FONT.getFont();
        final int charWidth = font.width() + font.spacing();
        for (int row = 0; row < headerRows.length; row++) {
            final int y = row * ROW_HEIGHT;
            final String[] texts = headerRows[row];
            final int x = row == 0 ? drawLeftIcon(y) : drawSecondIcons(0, y);
            screen.drawString(x, y, texts[0], OxiFonts.STD_FONT, true);
            screen.centerText(y, texts[1], OxiFonts.STD_FONT, true);
            screen.drawString(128 - (texts[2].length() * charWidth - font.spacing()), y, texts[2],
                OxiFonts.STD_FONT, true);
        }
    }
    
    private void paintFramedHeaderRows() {
        final PixelFont font = OxiFonts.STD_FONT.getFont();
        final int charWidth = font.width() + font.spacing();
        for (int row = 0; row < headerRows.length; row++) {
            final int y = row * ROW_HEIGHT;
            final String[] texts = headerRows[row];
            int left = 0;
            int right = 128;
            if (row == 0) {
                left = drawLeftIcon(y);
                if (titleIconSecond != null) {
                    right = 128 - titleIconSecond.width();
                    screen.drawImage(right, y, titleIconSecond, true);
                }
            }
            screen.drawString(left, y, texts[0], OxiFonts.STD_FONT, true);
            screen.centerText(y, texts[1], OxiFonts.STD_FONT, true);
            screen.drawString(right - (texts[2].length() * charWidth - font.spacing()), y, texts[2],
                OxiFonts.STD_FONT, true);
        }
    }

    public void paint() {
        if (!active) {
            return;
        }
        screen.clearScreen();
        switch (titleAlignment) {
            case LEFT -> screen.drawString(drawLeftIcon(0), 0, title, OxiFonts.LARGE_FONT, true);
            case CENTER -> screen.centerText(0, title, OxiFonts.LARGE_FONT, true);
            case SEGMENTED -> paintSegmentedTitle();
            case TWO_ROWS -> paintHeaderRows();
            case TWO_ROWS_FRAMED -> paintFramedHeaderRows();
            case RIGHT -> {
                final PixelFont font = OxiFonts.LARGE_FONT.getFont();
                final int width = title.length() * (font.width() + font.spacing()) - 1;
                final int end = titleIcon != null ? 128 - titleIcon.width() - 2 : 128;
                screen.drawString(end - width, 0, title, OxiFonts.LARGE_FONT, true);
            }
        }
        if (titleIcon != null) {
            screen.drawImage(128 - titleIcon.width(), 0, titleIcon, true);
        }
        final boolean twoRows =
            titleAlignment == TitleAlignment.TWO_ROWS || titleAlignment == TitleAlignment.TWO_ROWS_FRAMED;
        if (!twoRows && titleAlignment != TitleAlignment.LEFT && titleAlignment != TitleAlignment.SEGMENTED) {
            drawLeftIcon(0);
        }
        
        screen.drawHLine(0, 128, twoRows ? twoRowsMatrixY - (TWO_ROWS_MATRIX_Y - TWO_ROWS_LINE_Y) : 8, true);
        int y = twoRows ? twoRowsMatrixY : 13;
        if (chordGridPanel != null && chordGridPanel.isVisible()) {
            // The panel needs the rows of the compact matrix, over a lower matrix it covers part of the header
            final int panelHeight = Math.max(4 * cells[0][0].getHeight(), 4 * COMPACT_CELL_HEIGHT);
            chordGridPanel.paint(screen, Math.min(y, SCREEN_HEIGHT - panelHeight), 128, panelHeight);
            drawTitlePopup();
            drawOverlay();
            screen.update();
            needsUpdate = false;
            return;
        }
        for (int row = 0; row < 4; row++) {
            int x = 0;
            if (rows[row] != null) {
                final MatrixCell cell = rows[row];
                cell.draw(x, y + row * cell.getHeight(), screen);
            } else {
                for (int col = 0; col < 4; col++) {
                    final MatrixCell cell = cells[col][row];
                    cell.draw(x, y + row * cell.getHeight(), screen);
                    x += cell.getWidth();
                }
            }
        }
        drawTitlePopup();
        drawOverlay();
        screen.update();
        needsUpdate = false;
    }
}

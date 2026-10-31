package ru.privatenull.pnseller.seller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A menu schematic: a few text rows, nine characters each, where every character names what lives in that slot.
 * Roles are listed below; any other character is a decorative item defined in the seller file under {@code items}.
 */
public final class Layout {

    public static final char TAB = 'T';
    public static final char PRODUCT = 'P';
    public static final char PREV = '<';
    public static final char NEXT = '>';
    public static final char TAB_PREV = '[';
    public static final char TAB_NEXT = ']';
    public static final char SELL_CATEGORY = 'S';
    public static final char SELL_ALL = 'A';
    public static final char INFO = 'I';
    public static final char EDITOR = 'E';
    public static final char CLOSE = 'X';
    public static final char BACK = 'H';
    public static final char DEPOSIT = 'D';
    public static final char CONFIRM = 'C';
    public static final char AUTO = 'R';
    public static final char LINK = 'N';
    public static final char ORDERS = 'Q';
    /** Empty cell: nothing is drawn there. */
    public static final char EMPTY = ' ';

    private static final int WIDTH = 9;

    private final char[] cells;
    private final int rows;

    private Layout(char[] cells, int rows) {
        this.cells = cells;
        this.rows = rows;
    }

    /**
     * Builds a layout from pattern rows. Rows are cut or padded to nine cells; between one and six rows are kept.
     * Returns {@code null} when there is no usable row, so the caller can fall back to its default.
     */
    public static Layout parse(List<String> pattern) {
        if (pattern == null || pattern.isEmpty()) return null;
        int rows = Math.min(6, pattern.size());
        char[] cells = new char[rows * WIDTH];
        for (int row = 0; row < rows; row++) {
            String line = pattern.get(row) == null ? "" : pattern.get(row);
            for (int column = 0; column < WIDTH; column++) {
                cells[row * WIDTH + column] = column < line.length() ? line.charAt(column) : EMPTY;
            }
        }
        return new Layout(cells, rows);
    }

    public int rows() {
        return rows;
    }

    public int size() {
        return cells.length;
    }

    public char at(int slot) {
        return slot >= 0 && slot < cells.length ? cells[slot] : EMPTY;
    }

    /** Slots of a role in reading order (left to right, top to bottom). */
    public List<Integer> slots(char role) {
        List<Integer> result = new ArrayList<>();
        for (int slot = 0; slot < cells.length; slot++) if (cells[slot] == role) result.add(slot);
        return Collections.unmodifiableList(result);
    }

    /** The pattern as text rows, the form stored in the seller file. */
    public List<String> toRows() {
        List<String> result = new ArrayList<>();
        for (int row = 0; row < rows; row++) result.add(new String(cells, row * WIDTH, WIDTH));
        return result;
    }

    public boolean has(char role) {
        for (char cell : cells) if (cell == role) return true;
        return false;
    }
}

package com.kdjcp.floatingkeyboard.hud;

/**
 * Linux evdev key codes of a US ANSI keyboard, in row order.
 *
 * The number row is always used in physical order (1 2 3 4 5 6 7 8 9 0) and
 * punctuation keeps the US symbols, whatever the system keyboard layout is.
 */
public final class USBLayout {
    private USBLayout() {
    }

    /**
     * Number row, left to right: 1 2 3 4 5 6 7 8 9 0.
     * Keys are used by their physical position, so "1" is KEY_1 even when the
     * layout name suggests otherwise.
     */
    public static final int[] NUMBER_ROW_CODES = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11};

    /** Punctuation keys of the US layout: code, unshifted, shifted. */
    public static final int[][] PUNCTUATION = {
            {41, "`", "~"},
            {12, "-", "_"},
            {13, "=", "+"},
            {26, "[", "{"},
            {27, "]", "}"},
            {43, "\\", "|"},
            {39, ";", ":"},
            {40, "'", "\""},
            {51, ",", "<"},
            {52, ".", ">"},
            {53, "/", "?"},
    };

    public static String shiftedFor(int code) {
        for (int[] row : PUNCTUATION) {
            if (row[0] == code) return row[2];
        }
        if (code >= 2 && code <= 10) return String.valueOf(code - 1);
        if (code == 11) return ")";
        return null;
    }

    public static boolean isPunctuation(int code) {
        for (int[] row : PUNCTUATION) {
            if (row[0] == code) return true;
        }
        return false;
    }
}

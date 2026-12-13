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

    /** Punctuation keys of the US layout, aligned arrays: code / unshifted / shifted. */
    public static final int[] PUNCTUATION_CODES = {41, 12, 13, 26, 27, 43, 39, 40, 51, 52, 53};
    public static final String[] PUNCTUATION_BASE = {"`", "-", "=", "[", "]", "\\", ";", "'", ",", ".", "/"};
    public static final String[] PUNCTUATION_SHIFTED = {"~", "_", "+", "{", "}", "|", ":", "\"", "<", ">", "?"};

    private static int punctuationIndex(int code) {
        for (int i = 0; i < PUNCTUATION_CODES.length; i++) {
            if (PUNCTUATION_CODES[i] == code) return i;
        }
        return -1;
    }

    public static String shiftedFor(int code) {
        int index = punctuationIndex(code);
        if (index >= 0) return PUNCTUATION_SHIFTED[index];
        if (code >= 2 && code <= 10) return "!@#$%^&*(".substring(code - 2, code - 1);
        if (code == 11) return ")";
        return null;
    }

    public static boolean isPunctuation(int code) {
        return punctuationIndex(code) >= 0;
    }
}

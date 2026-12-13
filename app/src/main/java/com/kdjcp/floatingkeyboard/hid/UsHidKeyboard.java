package com.kdjcp.floatingkeyboard.hid;

import com.kdjcp.floatingkeyboard.hud.HudAction;

import java.util.HashMap;
import java.util.Map;

/**
 * US keyboard translation of the supplied "蓝牙键盘和鼠标" app.
 *
 * <p>The HID service of that app is fed Android {@code KeyEvent}s and turns each
 * one into a USB HID Keyboard/Keypad usage (HID Usage Tables, page 0x07) sent in
 * a boot-protocol report. HUD layouts therefore store Android key codes, and
 * this table performs the same conversion, keeping left/right modifiers
 * separate.</p>
 */
public final class UsHidKeyboard {
    /** HID keyboard error roll-over: sent when more than six keys are down. */
    public static final int HID_ERROR_ROLL_OVER = 0x01;

    public static final int MOD_LEFT_CTRL = 0x01;
    public static final int MOD_LEFT_SHIFT = 0x02;
    public static final int MOD_LEFT_ALT = 0x04;
    public static final int MOD_LEFT_GUI = 0x08;
    public static final int MOD_RIGHT_CTRL = 0x10;
    public static final int MOD_RIGHT_SHIFT = 0x20;
    public static final int MOD_RIGHT_ALT = 0x40;
    public static final int MOD_RIGHT_GUI = 0x80;

    private static final Map<Integer, Integer> USAGE = new HashMap<>();
    private static final Map<Integer, Integer> MODIFIER = new HashMap<>();
    private static final Map<Integer, String> LABEL = new HashMap<>();

    private static void key(int androidCode, int usage, String label) {
        USAGE.put(androidCode, usage);
        LABEL.put(androidCode, label);
    }

    private static void modifier(int androidCode, int mask, String label) {
        MODIFIER.put(androidCode, mask);
        LABEL.put(androidCode, label);
    }

    static {
        // Letters A-Z: KEYCODE_A = 29 ... KEYCODE_Z = 54, HID 0x04 ... 0x1D.
        for (int i = 0; i < 26; i++) {
            key(KeyAndroid.A + i, 0x04 + i, String.valueOf((char) ('A' + i)));
        }
        // Number row: KEYCODE_0 = 7 ... KEYCODE_9 = 16, HID 0x27, 0x1E ... 0x26.
        key(KeyAndroid.NUM_0, 0x27, "0");
        for (int d = 1; d <= 9; d++) {
            key(KeyAndroid.NUM_0 + d, 0x1E + (d - 1), String.valueOf(d));
        }

        // Editing / whitespace.
        key(KeyAndroid.SPACE, 0x2C, "SPACE");
        key(KeyAndroid.ENTER, 0x28, "ENTER");
        key(KeyAndroid.TAB, 0x2B, "TAB");
        key(KeyAndroid.DEL, 0x2A, "BKSP");       // KEYCODE_DEL is backspace
        key(KeyAndroid.ESCAPE, 0x29, "ESC");
        key(KeyAndroid.FORWARD_DEL, 0x4C, "DEL");
        key(KeyAndroid.INSERT, 0x49, "INS");
        key(KeyAndroid.CAPS_LOCK, 0x39, "CAPS");
        key(KeyAndroid.MENU, 0x65, "MENU");

        // US punctuation.
        key(KeyAndroid.GRAVE, 0x35, "`");
        key(KeyAndroid.MINUS, 0x2D, "-");
        key(KeyAndroid.EQUALS, 0x2E, "=");
        key(KeyAndroid.LEFT_BRACKET, 0x2F, "[");
        key(KeyAndroid.RIGHT_BRACKET, 0x30, "]");
        key(KeyAndroid.BACKSLASH, 0x31, "\\");
        key(KeyAndroid.SEMICOLON, 0x33, ";");
        key(KeyAndroid.APOSTROPHE, 0x34, "'");
        key(KeyAndroid.COMMA, 0x36, ",");
        key(KeyAndroid.PERIOD, 0x37, ".");
        key(KeyAndroid.SLASH, 0x38, "/");

        // Function keys.
        for (int i = 0; i < 12; i++) {
            key(KeyAndroid.F1 + i, 0x3A + i, "F" + (i + 1));
        }

        // Navigation.
        key(KeyAndroid.DPAD_UP, 0x52, "UP");
        key(KeyAndroid.DPAD_DOWN, 0x51, "DOWN");
        key(KeyAndroid.DPAD_LEFT, 0x4F, "LEFT");
        key(KeyAndroid.DPAD_RIGHT, 0x50, "RIGHT");
        key(KeyAndroid.MOVE_HOME, 0x4A, "HOME");
        key(KeyAndroid.MOVE_END, 0x4D, "END");
        key(KeyAndroid.PAGE_UP, 0x4B, "PGUP");
        key(KeyAndroid.PAGE_DOWN, 0x4E, "PGDN");
        key(KeyAndroid.SYSRQ, 0x46, "PRTSC");
        key(KeyAndroid.SCROLL_LOCK, 0x47, "SCROLL");
        key(KeyAndroid.BREAK, 0x48, "PAUSE");
        key(KeyAndroid.NUM_LOCK, 0x53, "NUMLOCK");

        // Keypad.
        for (int i = 1; i <= 9; i++) {
            key(KeyAndroid.NUMPAD_0 + i, 0x58 + i, "KP" + i);
        }
        key(KeyAndroid.NUMPAD_0, 0x62, "KP0");
        key(KeyAndroid.NUMPAD_DOT, 0x63, "KP.");
        key(KeyAndroid.NUMPAD_ENTER, 0x58, "KPENTER");
        key(KeyAndroid.NUMPAD_ADD, 0x57, "KP+");
        key(KeyAndroid.NUMPAD_SUBTRACT, 0x56, "KP-");
        key(KeyAndroid.NUMPAD_MULTIPLY, 0x55, "KP*");
        key(KeyAndroid.NUMPAD_DIVIDE, 0x54, "KP/");
        key(KeyAndroid.NUMPAD_EQUALS, 0x67, "KP=");

        // Media / volume.
        key(KeyAndroid.MEDIA_PLAY_PAUSE, 0xCD, "PLAY");
        key(KeyAndroid.MEDIA_STOP, 0xB7, "MEDIA STOP");
        key(KeyAndroid.MEDIA_NEXT, 0xB5, "NEXT");
        key(KeyAndroid.MEDIA_PREVIOUS, 0xB6, "PREV");
        key(KeyAndroid.VOLUME_MUTE, 0xE2, "MUTE");
        key(KeyAndroid.VOLUME_UP, 0xE9, "VOL+");
        key(KeyAndroid.VOLUME_DOWN, 0xEA, "VOL-");

        // Modifiers, one entry per side.
        modifier(KeyAndroid.SHIFT_LEFT, MOD_LEFT_SHIFT, "SHIFT (L)");
        modifier(KeyAndroid.SHIFT_RIGHT, MOD_RIGHT_SHIFT, "SHIFT (R)");
        modifier(KeyAndroid.CTRL_LEFT, MOD_LEFT_CTRL, "CTRL (L)");
        modifier(KeyAndroid.CTRL_RIGHT, MOD_RIGHT_CTRL, "CTRL (R)");
        modifier(KeyAndroid.ALT_LEFT, MOD_LEFT_ALT, "ALT (L)");
        modifier(KeyAndroid.ALT_RIGHT, MOD_RIGHT_ALT, "ALT (R)");
        modifier(KeyAndroid.META_LEFT, MOD_LEFT_GUI, "SUPER (L)");
        modifier(KeyAndroid.META_RIGHT, MOD_RIGHT_GUI, "SUPER (R)");
    }

    private UsHidKeyboard() {
    }

    public static int usage(int androidKeyCode) {
        Integer value = USAGE.get(androidKeyCode);
        return value == null ? 0 : value;
    }

    public static int modifier(int androidKeyCode) {
        Integer value = MODIFIER.get(androidKeyCode);
        return value == null ? 0 : value;
    }

    public static boolean isModifier(int androidKeyCode) {
        return MODIFIER.containsKey(androidKeyCode);
    }

    /**
     * US keyboard name of a key code. Modifiers and punctuation carry their
     * labels in the table; navigation, function, keypad and media keys are
     * named from their Android key code.
     */
    public static String label(int androidKeyCode) {
        String label = LABEL.get(androidKeyCode);
        if (label != null) return label;
        switch (androidKeyCode) {
            case KeyAndroid.ESCAPE: return "ESC";
            case KeyAndroid.DEL: return "BKSP";
            case KeyAndroid.TAB: return "TAB";
            case KeyAndroid.ENTER: return "ENTER";
            case KeyAndroid.SPACE: return "SPACE";
            case KeyAndroid.FORWARD_DEL: return "DEL";
            case KeyAndroid.MOVE_HOME: return "HOME";
            case KeyAndroid.MOVE_END: return "END";
            case KeyAndroid.PAGE_UP: return "PGUP";
            case KeyAndroid.PAGE_DOWN: return "PGDN";
            case KeyAndroid.DPAD_UP: return "UP";
            case KeyAndroid.DPAD_DOWN: return "DOWN";
            case KeyAndroid.DPAD_LEFT: return "LEFT";
            case KeyAndroid.DPAD_RIGHT: return "RIGHT";
            case KeyAndroid.INSERT: return "INS";
            case KeyAndroid.CAPS_LOCK: return "CAPS";
            case KeyAndroid.MENU: return "MENU";
            case KeyAndroid.SYSRQ: return "PRTSC";
            case KeyAndroid.SCROLL_LOCK: return "SCROLL";
            case KeyAndroid.BREAK: return "PAUSE";
            case KeyAndroid.NUM_LOCK: return "NUMLOCK";
            case KeyAndroid.NUMPAD_ENTER: return "KPENTER";
            case KeyAndroid.NUMPAD_ADD: return "KP+";
            case KeyAndroid.NUMPAD_SUBTRACT: return "KP-";
            case KeyAndroid.NUMPAD_MULTIPLY: return "KP*";
            case KeyAndroid.NUMPAD_DIVIDE: return "KP/";
            case KeyAndroid.NUMPAD_EQUALS: return "KP=";
            case KeyAndroid.NUMPAD_DOT: return "KP.";
            case KeyAndroid.VOLUME_UP: return "VOL+";
            case KeyAndroid.VOLUME_DOWN: return "VOL-";
            case KeyAndroid.VOLUME_MUTE: return "MUTE";
            case KeyAndroid.MEDIA_PLAY_PAUSE: return "PLAY";
            case KeyAndroid.MEDIA_NEXT: return "NEXT";
            case KeyAndroid.MEDIA_PREVIOUS: return "PREV";
            case KeyAndroid.MEDIA_STOP: return "STOP";
            default: break;
        }
        if (androidKeyCode >= KeyAndroid.NUMPAD_0 && androidKeyCode <= KeyAndroid.NUMPAD_9) {
            return "KP" + (androidKeyCode - KeyAndroid.NUMPAD_0);
        }
        String event = android.view.KeyEvent.keyCodeToString(androidKeyCode);
        if (event != null && event.startsWith("KEYCODE_")) event = event.substring(8);
        return event == null ? ("KEY_" + androidKeyCode) : event;
    }

    /**
     * HudAction for a key: a latch for modifiers (like a physical modifier key)
     * and a plain key press for everything else.
     */
    public static HudAction actionLabel(int androidKeyCode) {
        return isModifier(androidKeyCode)
                ? HudAction.modifier(androidKeyCode)
                : HudAction.key(androidKeyCode);
    }

    /**
     * The {@code KeyEvent} a US keyboard produces for a character, e.g. '@'
     * becomes SHIFT + 2: {keyCode, modifierMask}.
     *
     * <p>The supplied app's HID keyboard carries no LED state, so a capital
     * letter is typed with SHIFT by the caller when it needs one.</p>
     */
    public static int[] character(char c) {
        switch (c) {
            case '\n': return new int[]{KeyAndroid.ENTER, 0};
            case '\t': return new int[]{KeyAndroid.TAB, 0};
            case ' ': return new int[]{KeyAndroid.SPACE, 0};
            case ';': case ':': return new int[]{KeyAndroid.SEMICOLON, c == ':' ? MOD_LEFT_SHIFT : 0};
            case '\'': case '"': return new int[]{KeyAndroid.APOSTROPHE, c == '"' ? MOD_LEFT_SHIFT : 0};
            case ',': case '<': return new int[]{KeyAndroid.COMMA, c == '<' ? MOD_LEFT_SHIFT : 0};
            case '.': case '>': return new int[]{KeyAndroid.PERIOD, c == '>' ? MOD_LEFT_SHIFT : 0};
            case '/': case '?': return new int[]{KeyAndroid.SLASH, c == '?' ? MOD_LEFT_SHIFT : 0};
            case '`': case '~': return new int[]{KeyAndroid.GRAVE, c == '~' ? MOD_LEFT_SHIFT : 0};
            case '-': case '_': return new int[]{KeyAndroid.MINUS, c == '_' ? MOD_LEFT_SHIFT : 0};
            case '=': case '+': return new int[]{KeyAndroid.EQUALS, c == '+' ? MOD_LEFT_SHIFT : 0};
            case '[': case '{': return new int[]{KeyAndroid.LEFT_BRACKET, c == '{' ? MOD_LEFT_SHIFT : 0};
            case ']': case '}': return new int[]{KeyAndroid.RIGHT_BRACKET, c == '}' ? MOD_LEFT_SHIFT : 0};
            case '\\': case '|': return new int[]{KeyAndroid.BACKSLASH, c == '|' ? MOD_LEFT_SHIFT : 0};
            default: break;
        }
        if (c >= 'A' && c <= 'Z') {
            return new int[]{KeyAndroid.A + (c - 'A'), 0};
        }
        if (c >= 'a' && c <= 'z') {
            return new int[]{KeyAndroid.A + (c - 'a'), 0};
        }
        if (c >= '0' && c <= '9') {
            return new int[]{KeyAndroid.NUM_0 + (c - '0'), 0};
        }
        int idx = "!@#$%^&*()".indexOf(c);
        if (idx >= 0) {
            int keyCode = idx < 9 ? KeyAndroid.NUM_0 + 1 + idx : KeyAndroid.NUM_0;
            return new int[]{keyCode, MOD_LEFT_SHIFT};
        }
        return null;
    }
}

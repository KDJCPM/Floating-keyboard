package com.kdjcp.floatingkeyboard.hid;

/**
 * Converts the key codes stored in HUD layouts (Android {@code KeyEvent} codes,
 * as used by the supplied app's HID service) into Linux evdev codes, which is
 * what the virtual HID keyboard accepts.
 *
 * <p>Without this translation Android code 113 (CTRL_LEFT) would be written as
 * evdev 113, which is KEY_MUTE; 57 (ALT_LEFT) is evdev 4 (KEY_3) and 58
 * (ALT_RIGHT) is evdev 5 (KEY_4) — the cause of modifier keys turning into
 * letters/symbols.</p>
 */
public final class HidKeyCodes {
    private HidKeyCodes() {
    }

    /** evdev code for a stored key code, or the value itself when unknown. */
    public static int toEvdev(int code) {
        switch (code) {
            case KeyAndroid.SHIFT_LEFT: return 42;
            case KeyAndroid.SHIFT_RIGHT: return 54;
            case KeyAndroid.CTRL_LEFT: return 29;
            case KeyAndroid.CTRL_RIGHT: return 97;
            case KeyAndroid.ALT_LEFT: return 56;
            case KeyAndroid.ALT_RIGHT: return 100;
            case KeyAndroid.META_LEFT: return 125;
            case KeyAndroid.META_RIGHT: return 126;

            case KeyAndroid.ESCAPE: return 1;
            case KeyAndroid.DEL: return 14;
            case KeyAndroid.TAB: return 15;
            case KeyAndroid.ENTER: return 28;
            case KeyAndroid.SPACE: return 57;
            case KeyAndroid.CAPS_LOCK: return 58;
            case KeyAndroid.SYSRQ: return 99;
            case KeyAndroid.SCROLL_LOCK: return 70;
            case KeyAndroid.BREAK: return 119;
            case KeyAndroid.MOVE_HOME: return 102;
            case KeyAndroid.MOVE_END: return 107;
            case KeyAndroid.PAGE_UP: return 104;
            case KeyAndroid.PAGE_DOWN: return 109;
            case KeyAndroid.INSERT: return 110;
            case KeyAndroid.FORWARD_DEL: return 111;
            case KeyAndroid.DPAD_UP: return 103;
            case KeyAndroid.DPAD_DOWN: return 108;
            case KeyAndroid.DPAD_LEFT: return 105;
            case KeyAndroid.DPAD_RIGHT: return 106;
            case KeyAndroid.MENU: return 139;

            case KeyAndroid.GRAVE: return 41;
            case KeyAndroid.MINUS: return 12;
            case KeyAndroid.EQUALS: return 13;
            case KeyAndroid.LEFT_BRACKET: return 26;
            case KeyAndroid.RIGHT_BRACKET: return 27;
            case KeyAndroid.BACKSLASH: return 43;
            case KeyAndroid.SEMICOLON: return 39;
            case KeyAndroid.APOSTROPHE: return 40;
            case KeyAndroid.COMMA: return 51;
            case KeyAndroid.PERIOD: return 52;
            case KeyAndroid.SLASH: return 53;

            case KeyAndroid.VOLUME_MUTE: return 113;
            case KeyAndroid.VOLUME_DOWN: return 114;
            case KeyAndroid.VOLUME_UP: return 115;
            case KeyAndroid.MEDIA_PLAY_PAUSE: return 164;
            case KeyAndroid.MEDIA_PREVIOUS: return 165;
            case KeyAndroid.MEDIA_NEXT: return 163;
            case KeyAndroid.MEDIA_STOP: return 166;

            case KeyAndroid.NUMPAD_0: return 82;
            case KeyAndroid.NUMPAD_1: return 79;
            case KeyAndroid.NUMPAD_2: return 80;
            case KeyAndroid.NUMPAD_3: return 81;
            case KeyAndroid.NUMPAD_4: return 75;
            case KeyAndroid.NUMPAD_5: return 76;
            case KeyAndroid.NUMPAD_6: return 77;
            case KeyAndroid.NUMPAD_7: return 71;
            case KeyAndroid.NUMPAD_8: return 72;
            case KeyAndroid.NUMPAD_9: return 73;
            case KeyAndroid.NUMPAD_DOT: return 83;
            case KeyAndroid.NUMPAD_MULTIPLY: return 55;
            case KeyAndroid.NUMPAD_SUBTRACT: return 74;
            case KeyAndroid.NUMPAD_ADD: return 78;
            case KeyAndroid.NUMPAD_ENTER: return 96;
            case KeyAndroid.NUMPAD_DIVIDE: return 98;
            case KeyAndroid.NUMPAD_EQUALS: return 117;

            default: break;
        }
        if (code >= KeyAndroid.A && code <= KeyAndroid.Z) {
            // HID usage 0x04 (A) ... 0x1D (Z) matches evdev 30 (A) ... 44 (Z) row order.
            int[] letters = {30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50,
                    49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44};
            return letters[code - KeyAndroid.A];
        }
        if (code >= KeyAndroid.NUM_0 && code <= KeyAndroid.NUM_9) {
            return code == KeyAndroid.NUM_0 ? 11 : code - KeyAndroid.NUM_0 + 1;
        }
        if (code >= KeyAndroid.F1 && code <= KeyAndroid.F1 + 11) {
            int[] fkeys = {59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 87, 88};
            return fkeys[code - KeyAndroid.F1];
        }
        return code;
    }
}

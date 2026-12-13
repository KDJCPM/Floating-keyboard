package com.kdjcp.floatingkeyboard.hid;

/** Converts Linux evdev key codes (Anland profiles) to Android key codes. */
public final class UsKeyBridge {
    private UsKeyBridge() {
    }

    public static int evdevToAndroid(int evdev) {
        switch (evdev) {
            // Letters.
            case 30: return KeyAndroid.A;
            case 48: return KeyAndroid.B;
            case 46: return KeyAndroid.C;
            case 32: return KeyAndroid.D;
            case 18: return KeyAndroid.E;
            case 33: return KeyAndroid.F;
            case 34: return KeyAndroid.G;
            case 35: return KeyAndroid.H;
            case 23: return KeyAndroid.I;
            case 36: return KeyAndroid.J;
            case 37: return KeyAndroid.K;
            case 38: return KeyAndroid.L;
            case 50: return KeyAndroid.M;
            case 49: return KeyAndroid.N;
            case 24: return KeyAndroid.O;
            case 25: return KeyAndroid.P;
            case 16: return KeyAndroid.Q;
            case 19: return KeyAndroid.R;
            case 31: return KeyAndroid.S;
            case 20: return KeyAndroid.T;
            case 22: return KeyAndroid.U;
            case 47: return KeyAndroid.V;
            case 17: return KeyAndroid.W;
            case 45: return KeyAndroid.X;
            case 21: return KeyAndroid.Y;
            case 44: return KeyAndroid.Z;
            // US number row: 1 2 3 4 5 6 7 8 9 0.
            case 2: return KeyAndroid.NUM_1;
            case 3: return KeyAndroid.NUM_2;
            case 4: return KeyAndroid.NUM_3;
            case 5: return KeyAndroid.NUM_4;
            case 6: return KeyAndroid.NUM_5;
            case 7: return KeyAndroid.NUM_6;
            case 8: return KeyAndroid.NUM_7;
            case 9: return KeyAndroid.NUM_8;
            case 10: return KeyAndroid.NUM_9;
            case 11: return KeyAndroid.NUM_0;
            // Modifiers, left and right.
            case 42: return KeyAndroid.SHIFT_LEFT;
            case 54: return KeyAndroid.SHIFT_RIGHT;
            case 29: return KeyAndroid.CTRL_LEFT;
            case 97: return KeyAndroid.CTRL_RIGHT;
            case 56: return KeyAndroid.ALT_LEFT;
            case 100: return KeyAndroid.ALT_RIGHT;
            case 125: return KeyAndroid.META_LEFT;
            case 126: return KeyAndroid.META_RIGHT;
            // Editing / navigation.
            case 1: return KeyAndroid.ESCAPE;
            case 14: return KeyAndroid.DEL;
            case 15: return KeyAndroid.TAB;
            case 28: return KeyAndroid.ENTER;
            case 57: return KeyAndroid.SPACE;
            case 58: return KeyAndroid.CAPS_LOCK;
            case 99: return KeyAndroid.SYSRQ;
            case 70: return KeyAndroid.SCROLL_LOCK;
            case 119: return KeyAndroid.BREAK;
            case 102: return KeyAndroid.MOVE_HOME;
            case 107: return KeyAndroid.MOVE_END;
            case 104: return KeyAndroid.PAGE_UP;
            case 109: return KeyAndroid.PAGE_DOWN;
            case 110: return KeyAndroid.INSERT;
            case 111: return KeyAndroid.FORWARD_DEL;
            case 103: return KeyAndroid.DPAD_UP;
            case 108: return KeyAndroid.DPAD_DOWN;
            case 105: return KeyAndroid.DPAD_LEFT;
            case 106: return KeyAndroid.DPAD_RIGHT;
            case 139: return KeyAndroid.MENU;
            // US punctuation.
            case 41: return KeyAndroid.GRAVE;
            case 12: return KeyAndroid.MINUS;
            case 13: return KeyAndroid.EQUALS;
            case 26: return KeyAndroid.LEFT_BRACKET;
            case 27: return KeyAndroid.RIGHT_BRACKET;
            case 43: return KeyAndroid.BACKSLASH;
            case 39: return KeyAndroid.SEMICOLON;
            case 40: return KeyAndroid.APOSTROPHE;
            case 51: return KeyAndroid.COMMA;
            case 52: return KeyAndroid.PERIOD;
            case 53: return KeyAndroid.SLASH;
            // Function keys.
            case 59: case 60: case 61: case 62: case 63: case 64:
            case 65: case 66: case 67: case 68:
                return KeyAndroid.F1 + (evdev - 59);
            case 87: return KeyAndroid.F1 + 10;
            case 88: return KeyAndroid.F1 + 11;
            // Media / volume.
            case 113: return KeyAndroid.VOLUME_MUTE;
            case 114: return KeyAndroid.VOLUME_DOWN;
            case 115: return KeyAndroid.VOLUME_UP;
            case 164: return KeyAndroid.MEDIA_PLAY_PAUSE;
            case 165: return KeyAndroid.MEDIA_PREVIOUS;
            case 163: return KeyAndroid.MEDIA_NEXT;
            case 166: return KeyAndroid.MEDIA_STOP;
            default: return evdev;
        }
    }
}

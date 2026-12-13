package com.kdjcp.floatingkeyboard.hid;

/** Android KeyEvent codes used by the US keyboard table (values kept in sync with android.view.KeyEvent). */
public final class KeyAndroid {
    private KeyAndroid() {
    }

    public static final int SHIFT_LEFT = 59;
    public static final int SHIFT_RIGHT = 60;
    public static final int ALT_LEFT = 57;
    public static final int ALT_RIGHT = 58;
    public static final int CAPS_LOCK = 115;
    public static final int CTRL_LEFT = 113;
    public static final int CTRL_RIGHT = 114;
    public static final int META_LEFT = 117;
    public static final int META_RIGHT = 118;
    public static final int ESCAPE = 111;
    public static final int DEL = 67;
    public static final int TAB = 61;
    public static final int ENTER = 66;
    public static final int SPACE = 62;
    public static final int GRAVE = 68;
    public static final int MINUS = 69;
    public static final int EQUALS = 70;
    public static final int LEFT_BRACKET = 71;
    public static final int RIGHT_BRACKET = 72;
    public static final int BACKSLASH = 73;
    public static final int SEMICOLON = 74;
    public static final int APOSTROPHE = 75;
    public static final int SLASH = 76;
    public static final int AT = 77;
    public static final int PLUS = 81;
    public static final int COMMA = 55;
    public static final int PERIOD = 56;
    public static final int SYSRQ = 120;
    public static final int BREAK = 121;
    public static final int MOVE_HOME = 122;
    public static final int MOVE_END = 123;
    public static final int INSERT = 124;
    public static final int FORWARD_DEL = 112;
    public static final int PAGE_UP = 92;
    public static final int PAGE_DOWN = 93;
    public static final int DPAD_UP = 19;
    public static final int DPAD_DOWN = 20;
    public static final int DPAD_LEFT = 21;
    public static final int DPAD_RIGHT = 22;
    public static final int NUM_LOCK = 143;
    public static final int SCROLL_LOCK = 116;
    public static final int MENU = 82;
    public static final int BACK = 4;
    public static final int FORWARD = 125;

    public static final int NUM_0 = 7;
    public static final int NUM_1 = 8;
    public static final int NUM_2 = 9;
    public static final int NUM_3 = 10;
    public static final int NUM_4 = 11;
    public static final int NUM_5 = 12;
    public static final int NUM_6 = 13;
    public static final int NUM_7 = 14;
    public static final int NUM_8 = 15;
    public static final int NUM_9 = 16;

    /** Number row in US order 1..0. */
    public static final int[] NUM_ROW = {NUM_1, NUM_2, NUM_3, NUM_4, NUM_5,
            NUM_6, NUM_7, NUM_8, NUM_9, NUM_0};

    public static final int A = 29;
    public static final int B = 30;
    public static final int C = 31;
    public static final int D = 32;
    public static final int E = 33;
    public static final int F = 34;
    public static final int G = 35;
    public static final int H = 36;
    public static final int I = 37;
    public static final int J = 38;
    public static final int K = 39;
    public static final int L = 40;
    public static final int M = 41;
    public static final int N = 42;
    public static final int O = 43;
    public static final int P = 44;
    public static final int Q = 45;
    public static final int R = 46;
    public static final int S = 47;
    public static final int T = 48;
    public static final int U = 49;
    public static final int V = 50;
    public static final int W = 51;
    public static final int X = 52;
    public static final int Y = 53;
    public static final int Z = 54;

    public static final int F1 = 131;

    public static final int NUMPAD_0 = 144;
    public static final int NUMPAD_1 = 145;
    public static final int NUMPAD_2 = 146;
    public static final int NUMPAD_3 = 147;
    public static final int NUMPAD_4 = 148;
    public static final int NUMPAD_5 = 149;
    public static final int NUMPAD_6 = 150;
    public static final int NUMPAD_7 = 151;
    public static final int NUMPAD_8 = 152;
    public static final int NUMPAD_9 = 153;
    public static final int NUMPAD_DIVIDE = 154;
    public static final int NUMPAD_MULTIPLY = 155;
    public static final int NUMPAD_SUBTRACT = 156;
    public static final int NUMPAD_ADD = 157;
    public static final int NUMPAD_DOT = 158;
    public static final int NUMPAD_ENTER = 160;
    public static final int NUMPAD_EQUALS = 161;

    public static final int VOLUME_DOWN = 25;
    public static final int VOLUME_UP = 24;
    public static final int VOLUME_MUTE = 164;
    public static final int MEDIA_STOP = 86;
    public static final int MEDIA_NEXT = 87;
    public static final int MEDIA_PREVIOUS = 88;
    public static final int MEDIA_PLAY_PAUSE = 85;
}

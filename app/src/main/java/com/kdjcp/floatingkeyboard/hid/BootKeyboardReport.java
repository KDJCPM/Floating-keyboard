package com.kdjcp.floatingkeyboard.hid;

/**
 * 8-byte boot-protocol keyboard report used by the supplied app's HID service:
 * <pre>
 * byte 0  modifiers bitmask (left/right Ctrl, Shift, Alt, GUI)
 * byte 1  reserved (0x00)
 * bytes 2-7  six pressed HID usages
 * </pre>
 */
public final class BootKeyboardReport {
    public static final int REPORT_LENGTH = 8;
    public static final int MAX_KEYS = 6;

    public final int modifiers;
    public final int[] keys;

    public BootKeyboardReport(int modifiers, int[] keys) {
        this.modifiers = modifiers & 0xFF;
        int[] slots = new int[MAX_KEYS];
        int count = 0;
        if (keys != null) {
            outer:
            for (int code : keys) {
                if (code <= 0 || code == UsHidKeyboard.HID_ERROR_ROLL_OVER) continue;
                for (int i = 0; i < count; i++) {
                    if (slots[i] == code) continue outer;
                }
                if (count == MAX_KEYS) {
                    slots[0] = UsHidKeyboard.HID_ERROR_ROLL_OVER;
                    for (int i = 1; i < MAX_KEYS; i++) slots[i] = 0;
                    count = 6;
                    break;
                }
                slots[count++] = code;
            }
        }
        this.keys = slots;
    }

    /** 8-byte report, Android-independent. */
    public byte[] raw() {
        byte[] out = new byte[REPORT_LENGTH];
        out[0] = (byte) modifiers;
        out[1] = 0;
        for (int i = 0; i < MAX_KEYS; i++) out[2 + i] = (byte) keys[i];
        return out;
    }

    public boolean isEmpty() {
        if (modifiers != 0) return false;
        for (int key : keys) if (key != 0) return false;
        return true;
    }

    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("mod=0x%02X", modifiers));
        for (int key : keys) if (key != 0) sb.append(String.format(" 0x%02X", key));
        return sb.toString();
    }
}

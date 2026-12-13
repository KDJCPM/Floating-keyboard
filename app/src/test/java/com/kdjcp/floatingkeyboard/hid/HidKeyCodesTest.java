package com.kdjcp.floatingkeyboard.hid;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Modifiers stored as Android key codes must reach the right evdev keys. */
public class HidKeyCodesTest {

    @Test
    public void modifiersAreNotMisread() {
        assertEquals(56, HidKeyCodes.toEvdev(KeyAndroid.ALT_LEFT));
        assertEquals(100, HidKeyCodes.toEvdev(KeyAndroid.ALT_RIGHT));
        assertEquals(29, HidKeyCodes.toEvdev(KeyAndroid.CTRL_LEFT));
        assertEquals(97, HidKeyCodes.toEvdev(KeyAndroid.CTRL_RIGHT));
        assertEquals(42, HidKeyCodes.toEvdev(KeyAndroid.SHIFT_LEFT));
        assertEquals(54, HidKeyCodes.toEvdev(KeyAndroid.SHIFT_RIGHT));
        assertEquals(125, HidKeyCodes.toEvdev(KeyAndroid.META_LEFT));
        assertEquals(126, HidKeyCodes.toEvdev(KeyAndroid.META_RIGHT));
    }

    @Test
    public void legacyAltCodesNoLongerBecomeDigits() {
        // Android ALT_LEFT 57 used to be sent as evdev 57 = KEY_SPACE,
        // ALT_RIGHT 58 as evdev 58 = KEY_CAPSLOCK.
        assertEquals(56, HidKeyCodes.toEvdev(57));
        assertEquals(100, HidKeyCodes.toEvdev(58));
    }

    @Test
    public void lettersDigitsAndEvdevPassThrough() {
        assertEquals(30, HidKeyCodes.toEvdev(KeyAndroid.A));
        assertEquals(44, HidKeyCodes.toEvdev(KeyAndroid.Z));
        assertEquals(2, HidKeyCodes.toEvdev(KeyAndroid.NUM_1));
        assertEquals(11, HidKeyCodes.toEvdev(KeyAndroid.NUM_0));
        assertEquals(59, HidKeyCodes.toEvdev(KeyAndroid.F1));
        assertEquals(88, HidKeyCodes.toEvdev(KeyAndroid.F1 + 11));
        // Raw evdev codes from imported Anland layouts stay untouched. 46 is
        // KEY_C in evdev but also KeyAndroid.T (48), so 46 is ambiguous and is
        // left alone; small codes such as 1 (ESC) pass through unchanged.
        assertEquals(1, HidKeyCodes.toEvdev(1));
        assertEquals(3, HidKeyCodes.toEvdev(3));
        assertEquals(111, HidKeyCodes.toEvdev(111));
    }
}

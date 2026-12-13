package com.kdjcp.floatingkeyboard.hid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** US keyboard -> USB HID usage conversions used by the HID service. */
public class UsHidKeyboardTest {

    @Test
    public void lettersUseUsHidOrder() {
        assertEquals(0x04, UsHidKeyboard.usage(KeyAndroid.A));
        assertEquals(0x0D, UsHidKeyboard.usage(KeyAndroid.J));
        assertEquals(0x14, UsHidKeyboard.usage(KeyAndroid.Q));
        assertEquals(0x1D, UsHidKeyboard.usage(KeyAndroid.Z));
    }

    @Test
    public void numberRowFollowsUsOrder() {
        assertEquals(0x1E, UsHidKeyboard.usage(KeyAndroid.NUM_1));
        assertEquals(0x1F, UsHidKeyboard.usage(KeyAndroid.NUM_2));
        assertEquals(0x26, UsHidKeyboard.usage(KeyAndroid.NUM_9));
        assertEquals(0x27, UsHidKeyboard.usage(KeyAndroid.NUM_0));
    }

    @Test
    public void modifiersKeepTheirSide() {
        assertEquals(UsHidKeyboard.MOD_LEFT_ALT, UsHidKeyboard.modifier(KeyAndroid.ALT_LEFT));
        assertEquals(UsHidKeyboard.MOD_RIGHT_ALT, UsHidKeyboard.modifier(KeyAndroid.ALT_RIGHT));
        assertEquals(UsHidKeyboard.MOD_LEFT_CTRL, UsHidKeyboard.modifier(KeyAndroid.CTRL_LEFT));
        assertEquals(UsHidKeyboard.MOD_RIGHT_CTRL, UsHidKeyboard.modifier(KeyAndroid.CTRL_RIGHT));
        assertTrue(UsHidKeyboard.isModifier(KeyAndroid.SHIFT_RIGHT));
        assertFalse(UsHidKeyboard.isModifier(KeyAndroid.A));
    }

    @Test
    public void punctuationIsUsLayout() {
        assertEquals(0x33, UsHidKeyboard.usage(KeyAndroid.SEMICOLON));
        assertEquals(0x34, UsHidKeyboard.usage(KeyAndroid.APOSTROPHE));
        assertEquals(0x35, UsHidKeyboard.usage(KeyAndroid.GRAVE));
        int[] at = UsHidKeyboard.character('@');
        assertEquals(KeyAndroid.NUM_2, at[0]);
        assertEquals(UsHidKeyboard.MOD_LEFT_SHIFT, at[1]);
        int[] plus = UsHidKeyboard.character('+');
        assertEquals(KeyAndroid.EQUALS, plus[0]);
        assertEquals(UsHidKeyboard.MOD_LEFT_SHIFT, plus[1]);
        assertNull(UsHidKeyboard.character('\u00FC'));
    }

    @Test
    public void bootReportHasEightBytesAndSixSlots() {
        byte[] bytes = new BootKeyboardReport(UsHidKeyboard.MOD_LEFT_CTRL,
                new int[]{0x06, 0x06, 0}).raw();
        assertEquals(8, bytes.length);
        assertEquals(1, bytes[0]);
        assertEquals(0x06, bytes[2]);
        assertEquals(0, bytes[3]);
        byte[] overflow = new BootKeyboardReport(0,
                new int[]{0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A}).raw();
        assertEquals(UsHidKeyboard.HID_ERROR_ROLL_OVER, overflow[2]);
    }
}

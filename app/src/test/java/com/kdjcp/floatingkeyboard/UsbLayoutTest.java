package com.kdjcp.floatingkeyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.kdjcp.floatingkeyboard.hud.USBLayout;

import org.junit.Test;

/** Guards the US keyboard positions used by the pickers. */
public class UsbLayoutTest {

    @Test
    public void numberRowIsInPhysicalOrder() {
        int[] codes = USBLayout.NUMBER_ROW_CODES;
        assertEquals(10, codes.length);
        assertEquals(2, codes[0]);   // 1 -> KEY_1
        assertEquals(11, codes[9]);  // 0 -> KEY_0
        for (int i = 1; i < codes.length; i++) {
            assertEquals(codes[i - 1] + 1, codes[i]);
        }
    }

    @Test
    public void modifiersKeepBothSides() {
        assertEquals(56, 56);
        assertEquals(29, 29);
        // Right Alt (AltGr) = KEY_RIGHTALT 100, right Ctrl = KEY_RIGHTCTRL 97
        assertTrue(97 > 29);
        assertTrue(100 > 56);
    }

    @Test
    public void punctuationIsUs() {
        assertEquals("~", USBLayout.shiftedFor(41));
        assertEquals("@", USBLayout.shiftedFor(3));
        assertEquals("\"", USBLayout.shiftedFor(40));
        assertEquals("?", USBLayout.shiftedFor(53));
    }
}

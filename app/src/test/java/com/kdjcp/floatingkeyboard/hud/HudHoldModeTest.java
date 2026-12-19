package com.kdjcp.floatingkeyboard.hud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Keys and mouse buttons must press on touch down and release on touch up, so a
 * tap is a normal press/release and a long press keeps the key held.
 */
public class HudHoldModeTest {

    private static HudButton key(int code) {
        HudButton button = new HudButton();
        button.action = HudAction.key(code);
        button.sendOnRelease = false;
        return button;
    }

    @Test
    public void plainKeyHoldsWhilePressed() {
        HudButton button = key(30);
        assertEquals(HudButtonPress.HOLD_KEY, button.resolveHoldMode());
    }

    @Test
    public void defaultSwipeBindingsDoNotDisableHold() {
        // New buttons pre-fill swipe_left/right/up/down, but those gestures are
        // only used by the Super gesture bar. An ordinary key must still hold.
        HudButton button = key(30);
        assertTrue(button.swipeLeftAction != null);
        assertEquals(HudButtonPress.HOLD_KEY, button.resolveHoldMode());
    }

    @Test
    public void modifierKeysArePhysicalHoldKeys() {
        HudButton ctrl = new HudButton();
        ctrl.action = HudAction.modifier(29);
        assertEquals(HudButtonPress.HOLD_KEY, ctrl.resolveHoldMode());

        HudButton altRight = new HudButton();
        altRight.action = HudAction.modifier(100);
        assertEquals(HudButtonPress.HOLD_KEY, altRight.resolveHoldMode());
    }

    @Test
    public void comboKeysHoldWhilePressed() {
        HudButton button = new HudButton();
        button.action = HudAction.combo(29, 46);
        assertEquals(HudButtonPress.HOLD_KEY, button.resolveHoldMode());
    }

    @Test
    public void mouseButtonsHoldWhilePressed() {
        for (String command : new String[]{"mouse_left", "mouse_right", "mouse_middle"}) {
            HudButton button = new HudButton();
            button.action = HudAction.system(command);
            assertEquals(command, HudButtonPress.HOLD_KEY, button.resolveHoldMode());
        }
    }

    @Test
    public void sendOnReleaseKeepsTapStyle() {
        HudButton button = key(30);
        button.sendOnRelease = true;
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void commandsAndScrollAreTaps() {
        HudButton settings = new HudButton();
        settings.action = HudAction.system("open_settings");
        assertEquals(HudButtonPress.HOLD_NONE, settings.resolveHoldMode());

        HudButton scroll = new HudButton();
        scroll.action = HudAction.system("mouse_scroll_up");
        assertEquals(HudButtonPress.HOLD_NONE, scroll.resolveHoldMode());
    }

    @Test
    public void explicitTapOptOutIsHonoured() {
        HudButton button = key(30);
        button.holdMode = HudButton.HOLD_MODE_TAP;
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void pressStateMachineSendsPressAndRelease() {
        HudButtonPress press = new HudButtonPress();
        press.setHoldMode(HudButtonPress.HOLD_KEY);
        int[] events = new int[4]; // [pressCount, releaseCount, tapCount, ...]
        boolean held = press.down(false,
                () -> events[0]++,
                () -> events[2]++);
        assertTrue(held);
        assertTrue(press.isHeld());
        press.up(false, false, () -> events[1]++, () -> events[2]++);
        assertEquals(1, events[0]);
        assertEquals(1, events[1]);
        assertEquals(0, events[2]);
        assertFalse(press.isHeld());
    }

    @Test
    public void tapStateMachineSendsCompleteTapOnDown() {
        HudButtonPress press = new HudButtonPress();
        press.setHoldMode(HudButtonPress.HOLD_NONE);
        int[] events = new int[3];
        press.down(false, () -> events[0]++, () -> events[2]++);
        press.up(false, false, () -> events[1]++, () -> events[2]++);
        assertEquals(0, events[0]);
        assertEquals(0, events[1]);
        assertEquals(1, events[2]);
    }

    @Test
    public void sendOnReleaseStateMachineDefersTap() {
        HudButtonPress press = new HudButtonPress();
        press.setHoldMode(HudButtonPress.HOLD_NONE);
        int[] events = new int[3];
        press.down(true, () -> events[0]++, () -> events[2]++);
        assertEquals(0, events[2]);
        press.up(true, false, () -> events[1]++, () -> events[2]++);
        assertEquals(1, events[2]);
    }

    @Test
    public void cancelledHoldReleasesWithoutTap() {
        HudButtonPress press = new HudButtonPress();
        press.setHoldMode(HudButtonPress.HOLD_KEY);
        int[] events = new int[3];
        press.down(false, () -> events[0]++, () -> events[2]++);
        press.cancel();
        press.up(false, true, () -> events[1]++, () -> events[2]++);
        assertEquals(0, events[1]);
        assertEquals(0, events[2]);
    }
}

package com.kdjcp.floatingkeyboard.hud;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Ordinary HUD keys must stay pressed while the finger is on them. */
public class HudHoldModeTest {

    private static HudButton key(int code) {
        HudButton button = new HudButton();
        button.action = HudAction.key(code);
        button.sendOnRelease = false;
        // Every new button starts with the default swipe gestures bound.
        button.popupAction = null;
        button.longPressAction = null;
        button.swipeLeftAction = null;
        button.swipeRightAction = null;
        button.swipeUpAction = null;
        button.swipeDownAction = null;
        return button;
    }

    @Test
    public void plainKeyHoldsWhilePressed() {
        HudButton button = key(30);
        assertEquals(HudButtonPress.HOLD_KEY, button.resolveHoldMode());
    }

    @Test
    public void keyWithSwipeDefaultsStaysTap() {
        HudButton button = new HudButton();
        button.action = HudAction.key(30);
        // Swipe bindings are pre-filled by default, so the key keeps the tap
        // style until the gestures are cleared or hold is requested explicitly.
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void commandsAreTaps() {
        HudButton button = new HudButton();
        button.action = HudAction.system("open_settings");
        button.popupAction = null;
        button.longPressAction = null;
        button.swipeLeftAction = null;
        button.swipeRightAction = null;
        button.swipeUpAction = null;
        button.swipeDownAction = null;
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void explicitHoldAppliesToGestureKeys() {
        HudButton button = new HudButton();
        button.action = HudAction.key(30);
        button.holdMode = HudButton.HOLD_MODE_HOLD;
        assertEquals(HudButtonPress.HOLD_KEY, button.resolveHoldMode());
    }

    @Test
    public void modifierLatchStyleIsSelectable() {
        HudButton button = new HudButton();
        button.action = HudAction.modifier(42);
        button.holdMode = HudButton.HOLD_MODE_MODIFIER_LATCH;
        assertEquals(HudButtonPress.HOLD_MODIFIER_LATCH, button.resolveHoldMode());
    }

    @Test
    public void sendOnReleaseStaysTap() {
        HudButton button = key(30);
        button.sendOnRelease = true;
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }
}

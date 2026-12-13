package com.kdjcp.floatingkeyboard.hud;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Ordinary HUD keys must stay pressed while the finger is on them. */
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
    public void gestureButtonsStayTaps() {
        HudButton button = key(30);
        button.popupAction = HudAction.key(29);
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void commandsAreTaps() {
        HudButton button = new HudButton();
        button.action = HudAction.system("open_settings");
        assertEquals(HudButtonPress.HOLD_NONE, button.resolveHoldMode());
    }

    @Test
    public void explicitHoldOverrideAppliesToGestureButtons() {
        HudButton button = key(30);
        button.popupAction = HudAction.key(29);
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
}

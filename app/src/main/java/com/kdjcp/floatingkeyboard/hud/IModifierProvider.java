package com.kdjcp.floatingkeyboard.hud;

/**
 * Hardware modifier keys (Ctrl, Alt, Shift, Super) owned by the HUD.
 *
 * <p>Modifiers now behave like normal keys: touch down presses, touch up
 * releases, with no sticky latch. SystemIME still injects its combos through
 * this interface; any modifier the user is physically holding is already down
 * on the virtual keyboard.</p>
 */
public interface IModifierProvider {

    /**
     * @return always false: modifiers are no longer latched.
     */
    boolean hasActiveModifier();

    /**
     * Emits the target character down/up. A modifier held by the user is already
     * down on the virtual keyboard, so it naturally applies to this key.
     *
     * @param evdevScancode The target character scan code.
     */
    void sendKeyComboFromExternal(int evdevScancode);

    /**
     * Called when the HUD resets; nothing to clear because modifiers are not
     * latched.
     */
    void reset();
}

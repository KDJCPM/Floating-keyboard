package com.kdjcp.floatingkeyboard.hud;

/**
 * Tracks one button gesture.
 *
 * <p>Physical keyboards hold a key down until it is released, and games rely on
 * that (a held "run" key keeps moving). A HUD key now does the same: down sends
 * a key press, up sends the release, and the repeat tick only re-taps keys that
 * opt into typematic repeat. Command widgets and keys that opted into
 * "send on release" keep the single-tap behaviour.</p>
 */
public final class HudButtonPress {

    public static final int HOLD_NONE = 0;
    /** Press on touch down, release on touch up: continuous input / game hold. */
    public static final int HOLD_KEY = 1;
    /** Tap style latched modifier: press on down, own latch released on up. */
    public static final int HOLD_MODIFIER_LATCH = 2;

    private boolean active;
    private int holdMode = HOLD_NONE;
    /** True while a key is physically held down on the virtual keyboard. */
    private boolean held;

    public void setHoldMode(int mode) {
        if (holdMode == mode) return;
        if (held) {
            // Never leave a key stuck down when the style changes mid-press.
            active = false;
        }
        holdMode = mode;
    }

    public boolean holdsDown() {
        return holdMode == HOLD_KEY;
    }

    /** Primary action on touch down. */
    public void down(boolean releaseMode, Runnable tap) {
        active = true;
        held = holdMode == HOLD_KEY && !releaseMode;
        if (releaseMode || holdMode == HOLD_NONE) tap.run();
    }

    /** Typematic retap while held ("Repeat while held"). */
    public void repeat(Runnable tap) {
        if (active && holdMode == HOLD_KEY) tap.run();
    }

    /** Touch up: keys that press on release fire their deferred tap. */
    public void up(boolean canceled) {
        boolean wasActive = active;
        active = false;
        held = false;
        if (!wasActive || canceled) return;
        if (holdMode == HOLD_KEY) return;
    }

    public void cancel() {
        active = false;
        held = false;
    }

    /** Whether a press currently owns the virtual key (needs a release). */
    public boolean isHeld() {
        return held;
    }
}

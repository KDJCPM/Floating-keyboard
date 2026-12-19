package com.kdjcp.floatingkeyboard.hud;

/**
 * Tracks one button gesture.
 *
 * <p>Keys behave like physical keyboard keys: touch down presses the key and
 * touch up releases it. A short tap is therefore a complete press/release pair,
 * while a long press keeps the key held down until the finger lifts (games and
 * repeat-style input rely on this). Command widgets and buttons that opt into
 * "send on release" keep the single-tap behaviour.</p>
 */
public final class HudButtonPress {

    public static final int HOLD_NONE = 0;
    /** Press on touch down, release on touch up: physical key / game hold. */
    public static final int HOLD_KEY = 1;

    private boolean active;
    private boolean held;
    private int holdMode = HOLD_NONE;

    public void setHoldMode(int mode) {
        holdMode = mode == HOLD_KEY ? HOLD_KEY : HOLD_NONE;
    }

    public boolean holdsDown() {
        return holdMode == HOLD_KEY;
    }

    public boolean isHeld() {
        return held;
    }

    public boolean isActive() {
        return active;
    }

    /**
     * Touch down. Runs {@code press} for hold-style keys, or {@code tap} for
     * click-style actions. Returns true when the press is being held.
     */
    public boolean down(boolean releaseMode, Runnable press, Runnable tap) {
        active = true;
        held = false;
        if (releaseMode) {
            // "Send on release": wait for touch up so a gesture can replace it.
            return false;
        }
        if (holdMode == HOLD_KEY) {
            press.run();
            held = true;
            return true;
        }
        tap.run();
        return false;
    }

    /**
     * Touch up. Sends the release for a held key, or runs the deferred tap for
     * "send on release" actions. Cancelled gestures only release a held key.
     */
    public void up(boolean releaseMode, boolean canceled, Runnable release, Runnable tap) {
        boolean wasActive = active;
        boolean wasHeld = held;
        active = false;
        held = false;
        if (!wasActive) {
            return;
        }
        if (wasHeld) {
            release.run();
            return;
        }
        if (releaseMode && !canceled) {
            tap.run();
        }
    }

    public void cancel() {
        active = false;
        held = false;
    }
}

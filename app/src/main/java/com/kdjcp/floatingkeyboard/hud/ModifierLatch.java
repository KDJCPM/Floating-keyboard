package com.kdjcp.floatingkeyboard.hud;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Physical + sticky state machine for Ctrl / Alt / Shift / Super.
 *
 * <p>Pressing a modifier button sends the real modifier key down immediately,
 * so it behaves like a physical keyboard key and never looks "dead". Holding it
 * keeps the key down until the finger lifts. A quick tap latches it instead:
 * the key stays down for the next key and is released automatically when that
 * key completes (one-finger Ctrl+C). Tapping a latched modifier again releases
 * it. Each side is tracked by its own evdev code.</p>
 */
public final class ModifierLatch {
    public interface Sender {
        /** action: 0 = key down, 1 = key up. */
        void sendKey(int action, int evdev);
    }

    /** A press shorter than this (and unused) becomes a sticky tap. */
    public static final long TAP_MAX_MS = 350L;

    private static final class State {
        boolean down;
        boolean latched;
        boolean touched;
        boolean used;
        long downTime;
    }

    private final Map<Integer, State> states = new LinkedHashMap<>();

    private State state(int evdev) {
        State state = states.get(evdev);
        if (state == null) {
            state = new State();
            states.put(evdev, state);
        }
        return state;
    }

    /** Whether the virtual modifier key is currently down (touched or latched). */
    public boolean isActive(int evdev) {
        State state = states.get(evdev);
        return state != null && state.down;
    }

    /** Touch down on a modifier button. */
    public void down(int evdev, long now, Sender sender) {
        State state = state(evdev);
        if (state.down) {
            if (state.latched && !state.touched) {
                // Second tap on a latched modifier releases it.
                state.down = false;
                state.latched = false;
                state.touched = false;
                state.used = false;
                sender.sendKey(1, evdev);
            }
            // Otherwise another finger is already holding this side: ignore.
            return;
        }
        state.down = true;
        state.touched = true;
        state.latched = false;
        state.used = false;
        state.downTime = now;
        sender.sendKey(0, evdev);
    }

    /** Touch up on a modifier button. */
    public void up(int evdev, long now, Sender sender) {
        State state = states.get(evdev);
        if (state == null || !state.touched) return;
        state.touched = false;
        if (!state.down) return;
        long heldFor = now - state.downTime;
        if (!state.used && heldFor < TAP_MAX_MS) {
            // Quick tap: stay down until the next key uses it.
            state.latched = true;
        } else {
            // Held (or used while held): release like a physical modifier key.
            state.down = false;
            state.latched = false;
            state.used = false;
            sender.sendKey(1, evdev);
        }
    }

    /** Release immediately, without latching (cancelled gesture / detach). */
    public void cancel(int evdev, Sender sender) {
        State state = states.get(evdev);
        if (state == null) return;
        state.touched = false;
        if (state.down) {
            state.down = false;
            sender.sendKey(1, evdev);
        }
        state.latched = false;
        state.used = false;
    }

    /** Toggle a sticky modifier (popup / swipe / Super-gesture modifier action). */
    public void toggle(int evdev, Sender sender) {
        State state = state(evdev);
        if (state.down) {
            state.down = false;
            state.latched = false;
            state.touched = false;
            state.used = false;
            sender.sendKey(1, evdev);
        } else {
            state.down = true;
            state.latched = true;
            state.touched = false;
            state.used = false;
            sender.sendKey(0, evdev);
        }
    }

    /** A key is about to be sent: touched modifiers count as held, not tapped. */
    public void markUsed() {
        for (State state : states.values()) {
            if (state.down) state.used = true;
        }
    }

    /** Release sticky modifiers once the key / combo / mouse action completed. */
    public void releaseLatched(Sender sender) {
        for (Map.Entry<Integer, State> entry : states.entrySet()) {
            State state = entry.getValue();
            if (state.down && state.latched && !state.touched) {
                state.down = false;
                state.latched = false;
                state.used = false;
                sender.sendKey(1, entry.getKey());
            }
        }
    }

    /** Release everything (layout switch, hide, reload). */
    public void reset(Sender sender) {
        for (Map.Entry<Integer, State> entry : states.entrySet()) {
            State state = entry.getValue();
            if (state.down) {
                state.down = false;
                sender.sendKey(1, entry.getKey());
            }
            state.latched = false;
            state.touched = false;
            state.used = false;
        }
    }
}

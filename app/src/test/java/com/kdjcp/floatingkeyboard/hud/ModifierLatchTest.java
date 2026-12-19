package com.kdjcp.floatingkeyboard.hud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Ctrl/Alt/Shift/Super must send real key events and support hold + sticky tap. */
public class ModifierLatchTest {

    private static final int CTRL_L = 29;
    private static final int ALT_L = 56;
    private static final int SHIFT_R = 54;

    private final List<String> events = new ArrayList<>();
    private final ModifierLatch.Sender sender = (action, evdev) ->
            events.add((action == 0 ? "down:" : "up:") + evdev);

    @Test
    public void pressSendsRealKeyDownImmediately() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(CTRL_L, 1000L, sender);
        assertEquals(List.of("down:29"), events);
        assertTrue(latch.isActive(CTRL_L));
    }

    @Test
    public void quickTapLatchesUntilNextKey() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(CTRL_L, 1000L, sender);
        latch.up(CTRL_L, 1050L, sender);
        // Still down: a one-finger Ctrl+C must see Ctrl held.
        assertEquals(List.of("down:29"), events);
        assertTrue(latch.isActive(CTRL_L));

        latch.markUsed();
        latch.releaseLatched(sender);
        assertEquals(List.of("down:29", "up:29"), events);
        assertFalse(latch.isActive(CTRL_L));
    }

    @Test
    public void longPressHoldsAndReleasesOnLift() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(ALT_L, 1000L, sender);
        latch.up(ALT_L, 2000L, sender);
        assertEquals(List.of("down:56", "up:56"), events);
        assertFalse(latch.isActive(ALT_L));
    }

    @Test
    public void usedWhileHeldReleasesOnLift() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(SHIFT_R, 1000L, sender);
        latch.markUsed();
        latch.up(SHIFT_R, 1050L, sender);
        assertEquals(List.of("down:54", "up:54"), events);
    }

    @Test
    public void secondTapOnLatchedModifierReleasesIt() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(CTRL_L, 1000L, sender);
        latch.up(CTRL_L, 1050L, sender);
        latch.down(CTRL_L, 2000L, sender);
        latch.up(CTRL_L, 2050L, sender);
        assertEquals(List.of("down:29", "up:29"), events);
        assertFalse(latch.isActive(CTRL_L));
    }

    @Test
    public void twoLatchedModifiersBothReleaseAfterKey() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(CTRL_L, 1000L, sender);
        latch.up(CTRL_L, 1050L, sender);
        latch.down(ALT_L, 1100L, sender);
        latch.up(ALT_L, 1150L, sender);
        latch.markUsed();
        latch.releaseLatched(sender);
        assertEquals(List.of("down:29", "down:56", "up:29", "up:56"), events);
        assertFalse(latch.isActive(CTRL_L));
        assertFalse(latch.isActive(ALT_L));
    }

    @Test
    public void cancelReleasesWithoutLatching() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(ALT_L, 1000L, sender);
        latch.cancel(ALT_L, sender);
        latch.up(ALT_L, 1050L, sender);
        assertEquals(List.of("down:56", "up:56"), events);
        assertFalse(latch.isActive(ALT_L));
    }

    @Test
    public void toggleLatchesAndUnlatches() {
        ModifierLatch latch = new ModifierLatch();
        latch.toggle(CTRL_L, sender);
        assertTrue(latch.isActive(CTRL_L));
        latch.toggle(CTRL_L, sender);
        assertFalse(latch.isActive(CTRL_L));
        assertEquals(List.of("down:29", "up:29"), events);
    }

    @Test
    public void resetReleasesEverything() {
        ModifierLatch latch = new ModifierLatch();
        latch.down(CTRL_L, 1000L, sender);
        latch.up(CTRL_L, 1050L, sender); // latched
        latch.reset(sender);
        assertEquals(List.of("down:29", "up:29"), events);
        assertFalse(latch.isActive(CTRL_L));
    }
}

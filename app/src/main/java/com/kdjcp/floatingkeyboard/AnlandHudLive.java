package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import com.kdjcp.floatingkeyboard.hud.HudAction;
import com.kdjcp.floatingkeyboard.hud.HudButton;
import com.kdjcp.floatingkeyboard.hud.HudDpadInput;
import com.kdjcp.floatingkeyboard.hud.HudDpadView;
import com.kdjcp.floatingkeyboard.hud.HudFreeformButtonView;
import com.kdjcp.floatingkeyboard.hud.HudGroupView;
import com.kdjcp.floatingkeyboard.hud.HudLayout;
import com.kdjcp.floatingkeyboard.hud.HudProfileStore;
import com.kdjcp.floatingkeyboard.hud.HudScrollBarView;
import com.kdjcp.floatingkeyboard.hud.HudTouchpadView;
import com.kdjcp.floatingkeyboard.hud.ModifierLatch;
import com.kdjcp.floatingkeyboard.hud.ProjectionAction;
import com.kdjcp.floatingkeyboard.hud.SuperGestureButtonView;
import com.kdjcp.floatingkeyboard.hud.TrackpointNubView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs Anland's real HUD widget views in live mode. Each top-level widget gets
 * its own small overlay window, so Anland's widget behaviour/UI is preserved
 * while empty screen areas remain touch-through.
 */
public final class AnlandHudLive {
    public interface Listener {
        void onOpenSettings();
    }

    private final Context context;
    private final WindowManager windowManager;
    private final AnlandHudHost host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<View> windows = new ArrayList<>();
    /** Freeform key views by model id, so hold settings can be refreshed live. */
    private final Map<String, HudFreeformButtonView> keyViews = new LinkedHashMap<>();
    /** Modifier button views by evdev code, so the latched state can be shown. */
    private final Map<Integer, List<HudFreeformButtonView>> modifierViews = new LinkedHashMap<>();
    private final ModifierLatch modifierLatch = new ModifierLatch();
    private final ModifierLatch.Sender modifierSender;
    private boolean attached;
    private boolean hidden;

    public AnlandHudLive(Context context, WindowManager windowManager, Listener listener) {
        this.context = context.getApplicationContext();
        this.windowManager = windowManager;
        this.host = new AnlandHudHost(this.context, new AnlandHudHost.Callback() {
            @Override
            public void onEditModeExited() {
                // Live mode never enters edit mode.
            }

            @Override
            public void onOpenSettings() {
                if (listener != null) listener.onOpenSettings();
            }
        });
        // The sender needs the host, which is created above.
        this.modifierSender = (action, evdev) -> host.sendKey(action, evdev);
    }

    public void show() {
        hideInternal();
        attached = true;
        hidden = HudProfileStore.isHudHidden(context);
        HudLayout layout = HudProfileStore.getActiveLayout(context);
        for (HudButton button : layout.floatingButtons) {
            if (button.isProjectionOnlyAction()) {
                continue;
            }
            if (hidden && !button.canToggleHudVisibility()) {
                continue;
            }
            addWindow(button);
        }
    }

    public void hide() {
        attached = false;
        hideInternal();
    }

    private void hideInternal() {
        attached = false;
        modifierLatch.reset(modifierSender);
        refreshModifierHighlights();
        for (int i = windows.size() - 1; i >= 0; i--) {
            try {
                windowManager.removeViewImmediate(windows.get(i));
            } catch (Exception ignored) {
                // Already detached.
            }
        }
        windows.clear();
        keyViews.clear();
        modifierViews.clear();
    }

    /**
     * Re-applies per-button hold settings after the editor changed them, without
     * recreating the overlay windows.
     */
    public void refreshHoldSettings() {
        HudLayout layout = HudProfileStore.getActiveLayout(context);
        for (HudButton button : layout.floatingButtons) {
            applyHoldSettings(button);
        }
    }

    private void applyHoldSettings(HudButton button) {
        if (button == null) return;
        HudFreeformButtonView view = button.id == null ? null : keyViews.get(button.id);
        if (view != null) view.setHoldMode(button.resolveHoldMode());
        for (HudButton child : button.children) {
            applyHoldSettings(child);
        }
    }

    public void reload() {
        if (attached) show();
    }

    public void onConfigurationChanged() {
        reload();
    }

    private void addWindow(HudButton model) {
        View view = createWidgetView(model);
        if (view == null) return;
        int width = Math.max(1, Ui.dp(context, model.widthDp));
        int height = Math.max(1, Ui.dp(context, model.heightDp));
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                width, height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        // Controls may sit on the very edge of the screen,
                        // including under the status bar / navigation bar.
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.windowAnimations = 0;
        params.setTitle("FloatingHud:" + model.label);
        params.x = Math.round(model.posXPercent * Ui.screenWidth(context) - width / 2f);
        params.y = Math.round(model.posYPercent * Ui.screenHeight(context) - height / 2f);
        clamp(params, width, height);
        if (hidden) {
            view.setAlpha(0.6f);
        }
        try {
            windowManager.addView(view, params);
            windows.add(view);
        } catch (Exception ignored) {
            // A bad window must not take down the rest of the HUD.
        }
    }

    private void clamp(WindowManager.LayoutParams params, int width, int height) {
        // Spans the full physical screen: 0 .. screen - control size.
        params.x = Math.max(0, Math.min(params.x,
                Math.max(0, Ui.screenWidth(context) - width)));
        params.y = Math.max(0, Math.min(params.y,
                Math.max(0, Ui.screenHeight(context) - height)));
    }

    private View createWidgetView(HudButton button) {
        if (HudButton.WIDGET_TRACKPOINT.equals(button.widgetType)) {
            return new TrackpointNubView(context, button, new TrackpointNubView.MotionDispatcher() {
                @Override
                public void onPointerMove(float dx, float dy) {
                    host.sendMouseMotion(dx, dy);
                }

                @Override
                public void onPointerClick(int buttonCode) {
                    int code = (buttonCode == 2) ? 0x111 : (buttonCode == 3 ? 0x112 : 0x110);
                    clickMouse(code);
                }

                @Override
                public void onPointerScroll(float dx, float dy) {
                    if (Math.abs(dy) > 0.01f) host.sendMouseScroll(0, -dy);
                    if (Math.abs(dx) > 0.01f) host.sendMouseScroll(1, dx);
                }
            });
        }
        if (HudButton.WIDGET_SUPER_GESTURE.equals(button.widgetType)) {
            SuperGestureButtonView view = new SuperGestureButtonView(
                    context, button, new SuperGestureButtonView.GestureListener() {
                @Override
                public void onSingleTap(HudButton model) {
                    dispatch(model.action);
                }

                @Override
                public void onLongPress(HudButton model) {
                    dispatch(model.action);
                }

                @Override
                public void onSwipe(HudButton model, int direction) {
                    if (direction == SuperGestureButtonView.DIR_LEFT) dispatch(model.swipeLeftAction);
                    else if (direction == SuperGestureButtonView.DIR_RIGHT) dispatch(model.swipeRightAction);
                    else if (direction == SuperGestureButtonView.DIR_UP) dispatch(model.swipeUpAction);
                    else if (direction == SuperGestureButtonView.DIR_DOWN) dispatch(model.swipeDownAction);
                }
            });
            view.setInEditMode(false);
            return view;
        }
        if (HudButton.WIDGET_TOUCHPAD.equals(button.widgetType)) {
            return new HudTouchpadView(context, button, new HudTouchpadView.TouchpadDispatcher() {
                @Override
                public void onPointerMove(float dx, float dy) {
                    host.sendMouseMotion(dx, dy);
                }

                @Override
                public void onPointerClick(int buttonCode) {
                    int code = (buttonCode == 2) ? 0x111 : (buttonCode == 3 ? 0x112 : 0x110);
                    clickMouse(code);
                }

                @Override
                public void onPointerButton(int buttonCode, boolean pressed) {
                    int code = (buttonCode == 2) ? 0x111 : (buttonCode == 3 ? 0x112 : 0x110);
                    if (pressed) {
                        modifierLatch.markUsed();
                        host.sendMouseButton(code, true);
                    } else {
                        host.sendMouseButton(code, false);
                        modifierLatch.releaseLatched(modifierSender);
                        refreshModifierHighlights();
                    }
                }

                @Override
                public void onPointerScroll(float dx, float dy) {
                    if (Math.abs(dy) > 0.01f) host.sendMouseScroll(0, -dy);
                    if (Math.abs(dx) > 0.01f) host.sendMouseScroll(1, dx);
                }
            });
        }
        if (HudButton.WIDGET_SCROLLBAR.equals(button.widgetType)) {
            return new HudScrollBarView(context, button, (dx, dy) -> {
                if (Math.abs(dy) > 0.01f) host.sendMouseScroll(0, dy);
                if (Math.abs(dx) > 0.01f) host.sendMouseScroll(1, dx);
            });
        }
        if (HudButton.WIDGET_DPAD.equals(button.widgetType)) {
            HudDpadInput input = new HudDpadInput((action, code) -> {
                if (action == 0) {
                    modifierLatch.markUsed();
                    host.sendKey(0, code);
                } else {
                    host.sendKey(1, code);
                    modifierLatch.releaseLatched(modifierSender);
                    refreshModifierHighlights();
                }
            });
            HudDpadView view = new HudDpadView(context, button, (direction, pressed) -> {
                int slot;
                switch (direction) {
                    case HudDpadView.DIR_UP: slot = 4; break;
                    case HudDpadView.DIR_DOWN: slot = 5; break;
                    case HudDpadView.DIR_LEFT: slot = 2; break;
                    case HudDpadView.DIR_RIGHT: slot = 3; break;
                    default: return;
                }
                HudAction action = button.directionalAction(slot);
                input.update(direction, action, pressed);
                if (pressed && action != null && !HudDpadInput.isHeldAction(action)) {
                    dispatch(action);
                }
            });
            view.setInEditMode(false);
            return view;
        }
        if (HudButton.WIDGET_GROUP.equals(button.widgetType)) {
            return new HudGroupView(context, button, this::createWidgetView, false);
        }
        HudFreeformButtonView view = new HudFreeformButtonView(
                context, button, keyButtonListener);
        view.setInEditMode(false);
        registerKeyView(button, view);
        return view;
    }

    /** Maps a freeform key view for live hold updates and modifier highlights. */
    private void registerKeyView(HudButton button, HudFreeformButtonView view) {
        if (button == null || view == null) return;
        if (button.id != null) keyViews.put(button.id, view);
        if (button.action != null && HudAction.TYPE_MODIFIER.equals(button.action.type)) {
            List<HudFreeformButtonView> views = modifierViews.get(button.action.code);
            if (views == null) {
                views = new ArrayList<>();
                modifierViews.put(button.action.code, views);
            }
            views.add(view);
        }
    }

    private final HudFreeformButtonView.ButtonActionListener keyButtonListener =
            new HudFreeformButtonView.ButtonActionListener() {
                @Override
                public void onButtonPress(HudButton button, boolean down) {
                    if (button == null || button.action == null) return;
                    HudAction action = button.action;
                    if (HudAction.TYPE_MODIFIER.equals(action.type)) {
                        // Each side is its own evdev key: CTRL (L) and CTRL (R)
                        // are independent. Down really presses the modifier key;
                        // up either releases a held modifier or latches a quick
                        // tap so one-finger Ctrl+C still works.
                        if (down) {
                            modifierLatch.down(action.code, SystemClock.uptimeMillis(), modifierSender);
                            refreshModifierHighlights();
                        } else {
                            modifierLatch.up(action.code, SystemClock.uptimeMillis(), modifierSender);
                            refreshModifierHighlights();
                        }
                    } else if (HudAction.TYPE_KEY.equals(action.type)) {
                        if (down) {
                            modifierLatch.markUsed();
                            if (action.code > 0) host.sendKey(0, action.code);
                        } else {
                            if (action.code > 0) host.sendKey(1, action.code);
                            modifierLatch.releaseLatched(modifierSender);
                            refreshModifierHighlights();
                        }
                    } else if (HudAction.TYPE_COMBO.equals(action.type)) {
                        if (down) {
                            modifierLatch.markUsed();
                            for (int code : action.comboKeys) host.sendKey(0, code);
                        } else {
                            for (int i = action.comboKeys.size() - 1; i >= 0; i--) {
                                host.sendKey(1, action.comboKeys.get(i));
                            }
                            modifierLatch.releaseLatched(modifierSender);
                            refreshModifierHighlights();
                        }
                    } else if (HudAction.TYPE_SYSTEM.equals(action.type)
                            && HudAction.isMouseButtonCommand(action.systemCommand)) {
                        int code = HudAction.mouseButtonCode(action.systemCommand);
                        if (down) {
                            modifierLatch.markUsed();
                            host.sendMouseButton(code, true);
                        } else {
                            host.sendMouseButton(code, false);
                            modifierLatch.releaseLatched(modifierSender);
                            refreshModifierHighlights();
                        }
                    } else if (down) {
                        dispatch(action);
                    }
                }

                @Override
                public void onButtonRepeat(HudButton button) {
                    if (button == null || button.action == null) return;
                    HudAction action = button.action;
                    if (HudAction.TYPE_KEY.equals(action.type) && action.code > 0) {
                        // Re-press while staying held: key up then key down.
                        host.sendKey(1, action.code);
                        host.sendKey(0, action.code);
                    } else if (HudAction.TYPE_COMBO.equals(action.type)) {
                        for (int i = action.comboKeys.size() - 1; i >= 0; i--) {
                            host.sendKey(1, action.comboKeys.get(i));
                        }
                        for (int code : action.comboKeys) host.sendKey(0, code);
                    }
                }

                @Override
                public void onButtonCancel(HudButton button) {
                    if (button == null || button.action == null) return;
                    if (HudAction.TYPE_MODIFIER.equals(button.action.type)) {
                        // A cancelled gesture/detach must never leave a modifier
                        // latched behind.
                        modifierLatch.cancel(button.action.code, modifierSender);
                        refreshModifierHighlights();
                    } else {
                        onButtonPress(button, false);
                    }
                }

                @Override
                public void onPopupTrigger(HudButton button) {
                    if (button != null) dispatch(button.popupAction);
                }

                @Override
                public void onButtonLongPress(HudButton button) {
                    if (button != null) dispatch(button.longPressAction);
                }
            };

    private void dispatch(HudAction action) {
        if (action == null) return;
        if (HudAction.TYPE_KEY.equals(action.type)) {
            if (action.code <= 0) {
                modifierLatch.releaseLatched(modifierSender);
                refreshModifierHighlights();
                return;
            }
            modifierLatch.markUsed();
            host.sendKey(0, action.code);
            host.sendKey(1, action.code);
            modifierLatch.releaseLatched(modifierSender);
            refreshModifierHighlights();
        } else if (HudAction.TYPE_MODIFIER.equals(action.type)) {
            // Modifier reached through a popup/swipe/long-press/Super gesture:
            // toggle a sticky latch so the next key sees it.
            modifierLatch.toggle(action.code, modifierSender);
            refreshModifierHighlights();
        } else if (HudAction.TYPE_COMBO.equals(action.type)) {
            if (action.comboKeys.isEmpty()) {
                modifierLatch.releaseLatched(modifierSender);
                refreshModifierHighlights();
                return;
            }
            modifierLatch.markUsed();
            for (int code : action.comboKeys) host.sendKey(0, code);
            main.postDelayed(() -> {
                for (int i = action.comboKeys.size() - 1; i >= 0; i--) {
                    host.sendKey(1, action.comboKeys.get(i));
                }
                modifierLatch.releaseLatched(modifierSender);
                refreshModifierHighlights();
            }, 50);
        } else if (HudAction.TYPE_TEXT.equals(action.type)) {
            modifierLatch.markUsed();
            host.sendTextInput(action.text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            modifierLatch.releaseLatched(modifierSender);
            refreshModifierHighlights();
        } else if (HudAction.TYPE_SYSTEM.equals(action.type)) {
            modifierLatch.markUsed();
            ProjectionAction projection = ProjectionAction.fromCommand(action.systemCommand);
            if (projection != null) {
                if (projection == ProjectionAction.SETTINGS) host.openSettings();
                modifierLatch.releaseLatched(modifierSender);
                refreshModifierHighlights();
                return;
            }
            String command = action.systemCommand;
            if ("switch_layout_1".equals(command)) switchSlot(0);
            else if ("switch_layout_2".equals(command)) switchSlot(1);
            else if ("switch_layout_3".equals(command)) switchSlot(2);
            else if ("toggle_ime".equals(command)) host.toggleSystemKeyboard();
            else if ("toggle_vk".equals(command)) host.toggleVirtualKeyboard();
            else if ("toggle_hud_hidden".equals(command)) toggleHudHidden();
            else if ("open_settings".equals(command)) host.openSettings();
            else if ("mouse_left".equals(command)) clickMouse(0x110);
            else if ("mouse_right".equals(command)) clickMouse(0x111);
            else if ("mouse_middle".equals(command)) clickMouse(0x112);
            else if ("mouse_scroll_up".equals(command)) host.sendMouseScroll(0, 1);
            else if ("mouse_scroll_down".equals(command)) host.sendMouseScroll(0, -1);
            // Mouse clicks release latched modifiers after the button-up event.
            if (!HudAction.isMouseButtonCommand(command)) modifierLatch.releaseLatched(modifierSender);
            refreshModifierHighlights();
        }
    }

    /** One mouse click; a sticky modifier is consumed by it and released after. */
    private void clickMouse(int code) {
        modifierLatch.markUsed();
        host.sendMouseButton(code, true);
        main.postDelayed(() -> {
            host.sendMouseButton(code, false);
            modifierLatch.releaseLatched(modifierSender);
            refreshModifierHighlights();
        }, 50);
    }

    private void switchSlot(int slot) {
        modifierLatch.reset(modifierSender);
        refreshModifierHighlights();
        HudProfileStore.setSlot(context, slot);
        reload();
    }

    private void toggleHudHidden() {
        hidden = !hidden;
        HudProfileStore.setHudHidden(context, hidden);
        reload();
    }

    private void refreshModifierHighlights() {
        for (Map.Entry<Integer, List<HudFreeformButtonView>> entry : modifierViews.entrySet()) {
            boolean active = modifierLatch.isActive(entry.getKey());
            for (HudFreeformButtonView view : entry.getValue()) {
                view.setActiveHighlight(active);
            }
        }
    }
}

package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.content.Intent;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import com.kdjcp.floatingkeyboard.hud.HudOverlayView;
import com.kdjcp.floatingkeyboard.hud.ProjectionAction;

/** Bridges Anland's HUD callbacks to root evdev injection and this app's service. */
public final class AnlandHudHost implements HudOverlayView.HudHost {
    public interface Callback {
        void onEditModeExited();

        void onOpenSettings();
    }

    private final Context context;
    private final Callback callback;

    public AnlandHudHost(Context context, Callback callback) {
        this.context = context.getApplicationContext();
        this.callback = callback;
    }

    @Override
    public void sendKey(int action, int evdevCode) {
        RootInput.get(context).injectKey(evdevCode, action == 0);
    }

    @Override
    public void sendTextInput(byte[] utf8) {
        if (utf8 == null || utf8.length == 0) return;
        RootInput.get(context).sendText(new String(utf8, java.nio.charset.StandardCharsets.UTF_8));
    }

    @Override
    public void sendMouseMotion(float dx, float dy) {
        RootInput.get(context).injectMouseMotion(dx, dy);
    }

    @Override
    public void sendMouseButton(int button, boolean pressed) {
        RootInput.get(context).injectMouseButton(button, pressed);
    }

    @Override
    public void sendMouseScroll(int axis, float value) {
        RootInput.get(context).injectScroll(axis, value);
    }

    @Override
    public void toggleSystemKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) context.getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0);
            }
        } catch (Exception exception) {
            Toast.makeText(context, "无法切换系统输入法", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void toggleVirtualKeyboard() {
        // The Anland desktop's custom virtual keyboard is not bundled here; the
        // HUD action falls back to the Android system input method.
        toggleSystemKeyboard();
    }

    @Override
    public void openSettings() {
        if (callback != null) callback.onOpenSettings();
    }

    @Override
    public void onLayoutSaved() {
        // Saved inside the overlay editor: re-apply per-key hold settings to the
        // live widgets right away instead of waiting for the editor to close.
        OverlayService service = OverlayService.current();
        if (service != null) {
            service.onLayoutEdited();
        }
    }

    @Override
    public boolean isNativeReady() {
        return true;
    }

    @Override
    public void onEditModeExited() {
        if (callback != null) callback.onEditModeExited();
    }

    @Override
    public void onProjectionAction(ProjectionAction action) {
        // No external display transport in Floating-keyboard. Settings still
        // opens the app so projection-preset buttons remain useful.
        if (action == ProjectionAction.SETTINGS && callback != null) {
            callback.onOpenSettings();
        }
    }
}

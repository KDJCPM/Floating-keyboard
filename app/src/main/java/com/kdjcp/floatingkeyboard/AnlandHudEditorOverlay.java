package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.kdjcp.floatingkeyboard.hud.HudOverlayView;
import com.kdjcp.floatingkeyboard.hud.HudProfileStore;

/**
 * Hosts Anland's own HudOverlayView in editor mode as a single full-screen
 * overlay window. The Anland editor UI, toolbar, inspector, snapping, presets,
 * add-widget chooser and dialogs are used unchanged.
 */
public final class AnlandHudEditorOverlay {
    public interface Listener {
        void onClosed();
    }

    private final Context context;
    private final WindowManager windowManager;
    private final Listener listener;
    private final EditorRoot root;
    private final HudOverlayView hud;
    private WindowManager.LayoutParams params;
    private boolean showing;

    public AnlandHudEditorOverlay(Context context, WindowManager windowManager,
                                  Listener listener) {
        this.context = context;
        this.windowManager = windowManager;
        this.listener = listener;
        this.root = new EditorRoot(context);
        this.root.setBackgroundColor(0x00000000);
        this.root.setFocusableInTouchMode(true);
        this.hud = new HudOverlayView(context, HudProfileStore.prefs(context),
                new AnlandHudHost(context, new AnlandHudHost.Callback() {
                    @Override
                    public void onEditModeExited() {
                        root.post(() -> closeFromHud());
                    }

                    @Override
                    public void onOpenSettings() {
                        IntentLauncher.openSettings(context);
                    }
                }));
        this.root.addView(hud, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    public void show() {
        if (showing) return;
        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        params.setTitle("FloatingKeyboardAnlandEditor");
        windowManager.addView(root, params);
        showing = true;
        hud.setEditMode(true);
        hud.refreshSystemInsets();
        root.requestFocus();
        root.postDelayed(hud::refreshSystemInsets, 300);
    }

    public boolean isShowing() {
        return showing;
    }

    public void dismiss(boolean notifyListener) {
        if (!showing) return;
        showing = false;
        try {
            windowManager.removeViewImmediate(root);
        } catch (Exception ignored) {
            // Already detached.
        }
        if (notifyListener) {
            listener.onClosed();
        }
    }

    public void onConfigurationChanged(Configuration configuration) {
        if (showing) {
            hud.onConfigurationChanged(configuration);
        }
    }

    private void closeFromHud() {
        if (!showing) return;
        showing = false;
        try {
            windowManager.removeViewImmediate(root);
        } catch (Exception ignored) {
            // Already detached.
        }
        listener.onClosed();
    }

    private final class EditorRoot extends FrameLayout {
        EditorRoot(Context context) {
            super(context);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP && showing) {
                    hud.requestExit();
                }
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
    }

    /** Small indirection keeps the host class free of Activity imports. */
    private static final class IntentLauncher {
        static void openSettings(Context context) {
            android.content.Intent intent = new android.content.Intent(context, MainActivity.class);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }
}

package com.kdjcp.floatingkeyboard.hud;

import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;
import android.view.WindowManager;

/**
 * Anland's HUD dialogs were written for a full Activity window. Floating-keyboard
 * hosts the identical HUD in a WindowManager overlay, so every dialog has to be
 * promoted to TYPE_APPLICATION_OVERLAY before it is shown. Keeping this in one
 * place makes the ported dialogs behave exactly as they do inside Anland.
 */
public final class HudOverlayDialog {
    private HudOverlayDialog() {
    }

    public static void prepare(AlertDialog dialog) {
        prepare((Dialog) dialog);
    }

    public static void prepare(Dialog dialog) {
        if (dialog == null) return;
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.55f);
    }
}

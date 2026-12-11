package com.kdjcp.floatingkeyboard;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** Persistence and change notifications for the HUD. */
public final class HudRepository {
    public static final String PREFS = "floating_keyboard_prefs";
    public static final String KEY_LAYOUT = "hud_layout_json";
    public static final String KEY_SU = "su_command";
    public static final String KEY_BALL_X = "ball_x_pct";
    public static final String KEY_BALL_Y = "ball_y_pct";
    public static final String KEY_BALL_SCALE = "ball_scale";
    public static final String KEY_OVERLAY_ENABLED = "overlay_enabled";

    public static final String ACTION_LAYOUT_CHANGED =
            "com.kdjcp.floatingkeyboard.ACTION_LAYOUT_CHANGED";
    public static final String ACTION_UI_VISIBILITY =
            "com.kdjcp.floatingkeyboard.ACTION_UI_VISIBILITY";
    public static final String ACTION_BALL_SIZE_CHANGED =
            "com.kdjcp.floatingkeyboard.ACTION_BALL_SIZE_CHANGED";
    public static final String EXTRA_VISIBLE = "visible";
    public static final float BALL_SCALE_MIN = 0.20f;
    public static final float BALL_SCALE_MAX = 1.50f;
    public static final float BALL_SCALE_DEFAULT = 1.00f;

    private HudRepository() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static HudLayout loadLayout(Context context) {
        String stored = prefs(context).getString(KEY_LAYOUT, null);
        if (stored != null) {
            try {
                HudLayout layout = HudLayout.fromJson(new JSONObject(stored));
                if (!layout.buttons.isEmpty()) {
                    return layout;
                }
                // An intentionally empty layout is valid. Distinguish it from an
                // unreadable/legacy preference by the presence of the marker.
                if (new JSONObject(stored).has("buttons")) {
                    return layout;
                }
            } catch (Exception ignored) {
                // Fall through to the default layout.
            }
        }
        return HudLayout.defaultLayout();
    }

    public static void saveLayout(Context context, HudLayout layout) {
        prefs(context).edit().putString(KEY_LAYOUT, layout.toJson().toString()).apply();
        notifyLayoutChanged(context);
    }

    public static String getSuCommand(Context context) {
        String value = prefs(context).getString(KEY_SU, "su");
        return value == null || value.trim().isEmpty() ? "su" : value.trim();
    }

    public static void setSuCommand(Context context, String command) {
        prefs(context).edit().putString(KEY_SU, command.trim()).apply();
    }

    public static float getBallX(Context context) {
        return prefs(context).getFloat(KEY_BALL_X, 0.90f);
    }

    public static float getBallY(Context context) {
        return prefs(context).getFloat(KEY_BALL_Y, 0.145f);
    }

    public static void saveBallPosition(Context context, float x, float y) {
        prefs(context).edit()
                .putFloat(KEY_BALL_X, HudButton.clamp(x, 0.03f, 0.97f))
                .putFloat(KEY_BALL_Y, HudButton.clamp(y, 0.03f, 0.97f))
                .apply();
    }

    public static float getBallScale(Context context) {
        float value = prefs(context).getFloat(KEY_BALL_SCALE, BALL_SCALE_DEFAULT);
        return Math.max(BALL_SCALE_MIN, Math.min(BALL_SCALE_MAX, value));
    }

    public static void setBallScale(Context context, float scale) {
        float clamped = Math.max(BALL_SCALE_MIN, Math.min(BALL_SCALE_MAX, scale));
        prefs(context).edit().putFloat(KEY_BALL_SCALE, clamped).apply();
    }

    public static void notifyBallSizeChanged(Context context) {
        Intent intent = new Intent(ACTION_BALL_SIZE_CHANGED);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
    }

    public static boolean isOverlayEnabled(Context context) {
        return prefs(context).getBoolean(KEY_OVERLAY_ENABLED, true);
    }

    public static void setOverlayEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply();
    }

    public static void notifyLayoutChanged(Context context) {
        Intent intent = new Intent(ACTION_LAYOUT_CHANGED);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
    }

    public static void notifyUiVisibility(Context context, boolean visible) {
        Intent intent = new Intent(ACTION_UI_VISIBILITY);
        intent.setPackage(context.getPackageName());
        intent.putExtra(EXTRA_VISIBLE, visible);
        context.sendBroadcast(intent);
    }
}

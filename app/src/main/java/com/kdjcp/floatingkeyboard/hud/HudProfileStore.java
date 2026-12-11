package com.kdjcp.floatingkeyboard.hud;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import com.kdjcp.floatingkeyboard.HudRepository;

/** Shared Anland-profile storage used by the editor overlay and live HUD. */
public final class HudProfileStore {
    public static final String PROFILE_KEY = "hud_layout_profile_v2";
    public static final String HIDDEN_KEY = "hud_hidden_mode";
    public static final String SLOT_KEY = "hud_layout_slot";
    public static final String USE_HUD_KEY = "use_hud_overlay";

    private HudProfileStore() {
    }

    public static SharedPreferences prefs(Context context) {
        return HudRepository.prefs(context);
    }

    public static HudLayoutProfile getProfile(Context context) {
        String json = prefs(context).getString(PROFILE_KEY, null);
        return HudLayoutProfile.fromJSON(json);
    }

    public static void saveProfileJson(Context context, String json) {
        prefs(context).edit().putString(PROFILE_KEY, json).apply();
    }

    public static int getSlot(Context context) {
        return Math.max(0, Math.min(2, prefs(context).getInt(SLOT_KEY, 0)));
    }

    public static void setSlot(Context context, int slot) {
        prefs(context).edit().putInt(SLOT_KEY, Math.max(0, Math.min(2, slot))).apply();
    }

    public static boolean isHudHidden(Context context) {
        return prefs(context).getBoolean(HIDDEN_KEY, false);
    }

    public static void setHudHidden(Context context, boolean hidden) {
        prefs(context).edit().putBoolean(HIDDEN_KEY, hidden).apply();
    }

    public static HudLayout getActiveLayout(Context context) {
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        return getProfile(context).getLayout(getSlot(context), landscape,
                HudOverlayView.LAYER_HUD);
    }
}

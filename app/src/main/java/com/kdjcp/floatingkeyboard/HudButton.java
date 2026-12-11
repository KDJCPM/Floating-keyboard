package com.kdjcp.floatingkeyboard;

import org.json.JSONObject;

import java.util.Locale;
import java.util.UUID;

/** A single movable control in the floating HUD. */
public final class HudButton {
    public String id = UUID.randomUUID().toString();
    public String label = "KEY";
    /** Centre position normalised against the full display. */
    public float posXPercent = 0.5f;
    public float posYPercent = 0.5f;
    public int widthDp = 64;
    public int heightDp = 48;
    public int cornerRadiusDp = 14;
    public int bgColor = 0xE61B1B24;
    public int textColor = 0xFFFFFFFF;
    public int activeColor = 0xFFC7BFFF;
    public HudAction action = HudAction.none();
    public boolean hapticEnabled = true;

    public HudButton() {
    }

    public HudButton(String label, HudAction action, float x, float y) {
        this.label = label;
        this.action = action;
        this.posXPercent = x;
        this.posYPercent = y;
    }

    public String actionDescription() {
        return action == null ? "无动作" : action.describe();
    }

    public JSONObject toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("id", id);
            object.put("widget_type", "button");
            object.put("label", label);
            object.put("pos_x_pct", posXPercent);
            object.put("pos_y_pct", posYPercent);
            object.put("width_dp", widthDp);
            object.put("height_dp", heightDp);
            object.put("corner_radius_dp", cornerRadiusDp);
            object.put("bg_color", bgColor);
            object.put("text_color", textColor);
            object.put("active_color", activeColor);
            object.put("haptic_enabled", hapticEnabled);
            object.put("action", action == null ? HudAction.none().toJson() : action.toJson());
        } catch (Exception ignored) {
            // All values above are supported JSON types.
        }
        return object;
    }

    public static HudButton fromJson(JSONObject object) {
        if (object == null) {
            return null;
        }
        HudButton button = new HudButton();
        button.id = object.optString("id", UUID.randomUUID().toString());
        button.label = object.optString("label", object.optString("text", "KEY"));
        button.posXPercent = clamp(object.optDouble("pos_x_pct", 0.5), 0.02f, 0.98f);
        button.posYPercent = clamp(object.optDouble("pos_y_pct", 0.5), 0.02f, 0.98f);
        button.widthDp = clamp(object.optInt("width_dp", 64), 40, 220);
        button.heightDp = clamp(object.optInt("height_dp", 48), 30, 140);
        button.cornerRadiusDp = clamp(object.optInt("corner_radius_dp", 14), 0, 60);
        button.bgColor = object.optInt("bg_color", 0xE61B1B24);
        button.textColor = object.optInt("text_color", 0xFFFFFFFF);
        button.activeColor = object.optInt("active_color", 0xFFC7BFFF);
        button.hapticEnabled = object.optBoolean("haptic_enabled", true);
        button.action = HudAction.fromJson(object.optJSONObject("action"));
        if (button.label.length() > 24) {
            button.label = button.label.substring(0, 24);
        }
        if (button.label.trim().isEmpty()) {
            button.label = "KEY";
        }
        return button;
    }

    /** Import an Anland legacy floating_buttons entry. */
    public static HudButton fromAnland(JSONObject object) {
        if (object == null) {
            return null;
        }
        HudButton button = fromJson(object);
        if (button == null) {
            return null;
        }
        // Anland stores actions in the same "action" structure and old widget
        // types other than a plain button are still represented as usable keys.
        if (button.action.isNone()) {
            String type = object.optString("widget_type", "button");
            if ("dpad".equals(type)) {
                button.action = HudAction.key(103);
                button.label = "↑";
            }
        }
        if (button.label.equals("KEY") && !object.has("label")) {
            button.label = button.action.describe();
        }
        if (button.widthDp < 40) {
            button.widthDp = 40;
        }
        button.label = button.label.toUpperCase(Locale.ROOT);
        return button;
    }

    public HudButton copy() {
        HudButton copy = new HudButton();
        copy.id = UUID.randomUUID().toString();
        copy.label = label;
        copy.posXPercent = posXPercent;
        copy.posYPercent = posYPercent;
        copy.widthDp = widthDp;
        copy.heightDp = heightDp;
        copy.cornerRadiusDp = cornerRadiusDp;
        copy.bgColor = bgColor;
        copy.textColor = textColor;
        copy.activeColor = activeColor;
        copy.hapticEnabled = hapticEnabled;
        copy.action = action == null ? HudAction.none() : action.copy();
        return copy;
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(double value, float min, float max) {
        return (float) Math.max(min, Math.min(max, value));
    }
}

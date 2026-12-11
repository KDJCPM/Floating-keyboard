package com.kdjcp.floatingkeyboard;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The complete HUD layout. */
public final class HudLayout {
    public static final String FORMAT = "floating-keyboard-hud";
    public static final int VERSION = 1;
    public static final int MAX_BUTTONS = 80;

    public final List<HudButton> buttons = new ArrayList<>();

    public HudLayout() {
    }

    public JSONObject toJson() {
        JSONObject root = new JSONObject();
        try {
            root.put("format", FORMAT);
            root.put("version", VERSION);
            root.put("app", "浮动键盘");
            root.put("saved_at", System.currentTimeMillis());
            JSONArray array = new JSONArray();
            for (HudButton button : buttons) {
                array.put(button.toJson());
            }
            root.put("buttons", array);
        } catch (Exception ignored) {
            // Supported JSON types only.
        }
        return root;
    }

    public String toPrettyJson() {
        try {
            return toJson().toString(2);
        } catch (Exception ignored) {
            return toJson().toString();
        }
    }

    public static HudLayout fromJson(JSONObject root) {
        HudLayout layout = new HudLayout();
        if (root == null) {
            return layout;
        }
        JSONArray array = root.optJSONArray("buttons");
        if (array != null) {
            parseButtons(array, layout);
        }
        return layout;
    }

    /**
     * Imports either the native floating-keyboard JSON or an Anland legacy HUD
     * layout. Anland layouts contain separate portrait/landscape trees; the
     * preferred orientation is selected when present.
     */
    public static HudLayout fromImported(String text, boolean preferLandscape) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(text);
            if (root.has("buttons")) {
                return fromJson(root);
            }
            JSONObject layoutNode = root.optJSONObject("layout");
            if (layoutNode == null) {
                layoutNode = root;
            }
            JSONObject orientation = layoutNode.optJSONObject(preferLandscape ? "landscape" : "portrait");
            if (orientation == null) {
                orientation = layoutNode.optJSONObject("portrait");
            }
            if (orientation == null) {
                orientation = layoutNode.optJSONObject("landscape");
            }
            if (orientation == null && layoutNode.has("floating_buttons")) {
                orientation = layoutNode;
            }
            if (orientation == null) {
                return null;
            }
            HudLayout result = new HudLayout();
            parseButtons(orientation.optJSONArray("floating_buttons"), result);
            return result;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void parseButtons(JSONArray array, HudLayout layout) {
        if (array == null) {
            return;
        }
        for (int i = 0; i < array.length() && layout.buttons.size() < MAX_BUTTONS; i++) {
            HudButton button = HudButton.fromAnland(array.optJSONObject(i));
            if (button != null) {
                layout.buttons.add(button);
            }
        }
    }

    public HudLayout copy() {
        HudLayout copy = new HudLayout();
        for (HudButton button : buttons) {
            copy.buttons.add(button.copy());
        }
        return copy;
    }

    public static HudLayout defaultLayout() {
        HudLayout layout = new HudLayout();
        layout.buttons.add(button("返回", HudAction.key(158), 0.075f, 0.885f));
        layout.buttons.add(button("主页", HudAction.key(102), 0.185f, 0.885f));
        layout.buttons.add(button("最近", HudAction.key(187), 0.295f, 0.885f));
        layout.buttons.add(button("音量−", HudAction.key(114), 0.405f, 0.885f));
        layout.buttons.add(button("音量+", HudAction.key(115), 0.515f, 0.885f));
        layout.buttons.add(button("回车", HudAction.key(28), 0.625f, 0.885f));
        layout.buttons.add(button("←", HudAction.key(105), 0.735f, 0.885f));
        layout.buttons.add(button("↑", HudAction.key(103), 0.825f, 0.805f));
        layout.buttons.add(button("↓", HudAction.key(108), 0.825f, 0.955f));
        layout.buttons.add(button("→", HudAction.key(106), 0.925f, 0.885f));
        return layout;
    }

    private static HudButton button(String label, HudAction action, float x, float y) {
        HudButton button = new HudButton(label, action, x, y);
        button.widthDp = 58;
        button.heightDp = 46;
        return button;
    }
}

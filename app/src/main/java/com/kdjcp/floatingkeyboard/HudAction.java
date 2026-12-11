package com.kdjcp.floatingkeyboard;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * One action performed by a floating control.
 *
 * <p>The model intentionally mirrors the useful subset of Anland's legacy HUD
 * action JSON: a single evdev key, an ordered key chord, or a root shell
 * command. Keeping the serialized names compatible makes it possible to import
 * exported Anland HUD layouts.</p>
 */
public final class HudAction {
    public static final String TYPE_NONE = "none";
    public static final String TYPE_KEY = "key";
    public static final String TYPE_COMBO = "combo";
    public static final String TYPE_COMMAND = "command";

    public String type = TYPE_NONE;
    public int keyCode = -1;
    public final List<Integer> comboKeys = new ArrayList<>();
    public String command = "";

    public HudAction() {
    }

    public static HudAction none() {
        return new HudAction();
    }

    public static HudAction key(int evdevCode) {
        HudAction action = new HudAction();
        action.type = TYPE_KEY;
        action.keyCode = evdevCode;
        return action;
    }

    public static HudAction combo(List<Integer> codes) {
        HudAction action = new HudAction();
        action.type = TYPE_COMBO;
        if (codes != null) {
            action.comboKeys.addAll(codes);
        }
        return action;
    }

    public static HudAction command(String shellCommand) {
        HudAction action = new HudAction();
        action.type = TYPE_COMMAND;
        action.command = shellCommand == null ? "" : shellCommand.trim();
        return action;
    }

    public boolean isNone() {
        return type == null || TYPE_NONE.equals(type);
    }

    public List<Integer> pressCodes() {
        if (TYPE_KEY.equals(type) && keyCode >= 0) {
            List<Integer> one = new ArrayList<>();
            one.add(keyCode);
            return one;
        }
        if (TYPE_COMBO.equals(type)) {
            return new ArrayList<>(comboKeys);
        }
        return new ArrayList<>();
    }

    public String describe() {
        if (TYPE_KEY.equals(type)) {
            return KeyCatalog.labelFor(keyCode);
        }
        if (TYPE_COMBO.equals(type)) {
            if (comboKeys.isEmpty()) {
                return "无动作";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < comboKeys.size(); i++) {
                if (i > 0) {
                    sb.append(" + ");
                }
                sb.append(KeyCatalog.shortLabelFor(comboKeys.get(i)));
            }
            return sb.toString();
        }
        if (TYPE_COMMAND.equals(type)) {
            if (command.isEmpty()) {
                return "空命令";
            }
            return "su: " + command;
        }
        return "无动作";
    }

    public JSONObject toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("type", type);
            if (TYPE_KEY.equals(type)) {
                object.put("code", keyCode);
            } else if (TYPE_COMBO.equals(type)) {
                JSONArray array = new JSONArray();
                for (int code : comboKeys) {
                    array.put(code);
                }
                object.put("combo_keys", array);
            } else if (TYPE_COMMAND.equals(type)) {
                object.put("command", command);
            }
        } catch (JSONException ignored) {
            // JSONObject.put(String, Object) does not throw for these values in
            // practice; keep the method usable without checked exceptions.
        }
        return object;
    }

    public static HudAction fromJson(JSONObject object) {
        if (object == null) {
            return none();
        }
        String parsedType = object.optString("type", TYPE_NONE);
        if ("system".equals(parsedType)) {
            return fromAnlandSystem(object);
        }
        if ("text".equals(parsedType)) {
            String text = object.optString("text", "");
            return text.isEmpty() ? none() : command("input text " + shellQuote(text));
        }
        if (TYPE_KEY.equals(parsedType) || "modifier".equals(parsedType)) {
            int code = object.optInt("code", -1);
            return code >= 0 ? key(code) : none();
        }
        if (TYPE_COMBO.equals(parsedType)) {
            JSONArray array = object.optJSONArray("combo_keys");
            List<Integer> codes = new ArrayList<>();
            if (array != null) {
                for (int i = 0; i < array.length() && codes.size() < 4; i++) {
                    int code = array.optInt(i, -1);
                    if (code >= 0) {
                        codes.add(code);
                    }
                }
            }
            return codes.isEmpty() ? none() : combo(codes);
        }
        if (TYPE_COMMAND.equals(parsedType) || "shell".equals(parsedType)) {
            return command(object.optString("command", ""));
        }
        return none();
    }

    private static HudAction fromAnlandSystem(JSONObject object) {
        String command = object.optString("command", "");
        if ("open_settings".equals(command)) {
            return command("am start -a android.settings.SETTINGS");
        }
        if ("toggle_ime".equals(command)) {
            return command("ime list -s | head -n 1 | xargs -r ime set");
        }
        if ("back".equals(command)) {
            return key(158);
        }
        if ("home".equals(command)) {
            return key(102);
        }
        if ("recents".equals(command) || "app_switch".equals(command)) {
            return key(187);
        }
        return command(command.isEmpty() ? "" : command);
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    public HudAction copy() {
        HudAction copy = new HudAction();
        copy.type = type;
        copy.keyCode = keyCode;
        copy.command = command;
        copy.comboKeys.addAll(comboKeys);
        return copy;
    }
}

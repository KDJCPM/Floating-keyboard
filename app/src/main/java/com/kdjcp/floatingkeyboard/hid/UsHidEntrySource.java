package com.kdjcp.floatingkeyboard.hid;

import android.content.Context;

import com.kdjcp.floatingkeyboard.R;
import com.kdjcp.floatingkeyboard.hud.HudAction;
import com.kdjcp.floatingkeyboard.hud.HudKeyPickerDialog;
import com.kdjcp.floatingkeyboard.hud.ProjectionAction;

import java.util.ArrayList;
import java.util.List;

/**
 * KEYS / MODS &amp; SYS entries for the supplied app's HID service: US keyboard
 * layout, Android key codes, USB HID conversions shown in the search keywords.
 */
public final class UsHidEntrySource implements HudKeyPickerDialog.EntrySource {

    private static HudKeyPickerDialog.KeyEntry entry(int androidCode) {
        String label = UsHidKeyboard.label(androidCode);
        String actionLabel = UsHidKeyboard.actionLabel(androidCode);
        String keywords = actionLabel + String.format(java.util.Locale.ROOT, " hid 0x%02X",
                UsHidKeyboard.usage(androidCode));
        return new HudKeyPickerDialog.KeyEntry(label, actionLabel, keywords);
    }

    @Override
    public List<HudKeyPickerDialog.KeyEntry> keys() {
        List<HudKeyPickerDialog.KeyEntry> list = new ArrayList<>();
        // Number row in US order 1..0.
        for (int d = 1; d <= 9; d++) list.add(entry(KeyAndroid.NUM_0 + d));
        list.add(entry(KeyAndroid.NUM_0));
        for (char c = 'A'; c <= 'Z'; c++) list.add(entry(KeyAndroid.A + (c - 'A')));
        for (int i = 0; i < 12; i++) list.add(entry(KeyAndroid.F1 + i));
        list.add(entry(KeyAndroid.GRAVE));
        list.add(entry(KeyAndroid.MINUS));
        list.add(entry(KeyAndroid.EQUALS));
        list.add(entry(KeyAndroid.LEFT_BRACKET));
        list.add(entry(KeyAndroid.RIGHT_BRACKET));
        list.add(entry(KeyAndroid.BACKSLASH));
        list.add(entry(KeyAndroid.SEMICOLON));
        list.add(entry(KeyAndroid.APOSTROPHE));
        list.add(entry(KeyAndroid.COMMA));
        list.add(entry(KeyAndroid.PERIOD));
        list.add(entry(KeyAndroid.SLASH));
        return list;
    }

    @Override
    public List<HudKeyPickerDialog.KeyEntry> modsAndSystem(Context context) {
        List<HudKeyPickerDialog.KeyEntry> list = new ArrayList<>();
        // Modifiers, left and right, as separate HID keys.
        int[] modifiers = {KeyAndroid.SHIFT_LEFT, KeyAndroid.SHIFT_RIGHT,
                KeyAndroid.CTRL_LEFT, KeyAndroid.CTRL_RIGHT, KeyAndroid.ALT_LEFT,
                KeyAndroid.ALT_RIGHT, KeyAndroid.META_LEFT, KeyAndroid.META_RIGHT};
        for (int code : modifiers) list.add(entry(code));
        int[] keys = {KeyAndroid.ESCAPE, KeyAndroid.TAB, KeyAndroid.ENTER, KeyAndroid.DEL,
                KeyAndroid.SPACE, KeyAndroid.FORWARD_DEL, KeyAndroid.MOVE_HOME,
                KeyAndroid.MOVE_END, KeyAndroid.PAGE_UP, KeyAndroid.PAGE_DOWN,
                KeyAndroid.DPAD_UP, KeyAndroid.DPAD_DOWN, KeyAndroid.DPAD_LEFT,
                KeyAndroid.DPAD_RIGHT, KeyAndroid.INSERT, KeyAndroid.MENU,
                KeyAndroid.CAPS_LOCK, KeyAndroid.SYSRQ, KeyAndroid.SCROLL_LOCK,
                KeyAndroid.BREAK, KeyAndroid.NUM_LOCK};
        for (int code : keys) list.add(entry(code));
        for (int i = 0; i < 10; i++) list.add(entry(KeyAndroid.NUMPAD_0 + i));
        int[] keypad = {KeyAndroid.NUMPAD_DOT, KeyAndroid.NUMPAD_MULTIPLY,
                KeyAndroid.NUMPAD_SUBTRACT, KeyAndroid.NUMPAD_ADD, KeyAndroid.NUMPAD_ENTER,
                KeyAndroid.NUMPAD_DIVIDE};
        for (int code : keypad) list.add(entry(code));
        int[] media = {KeyAndroid.MEDIA_PLAY_PAUSE, KeyAndroid.MEDIA_NEXT,
                KeyAndroid.MEDIA_PREVIOUS, KeyAndroid.MEDIA_STOP, KeyAndroid.VOLUME_MUTE,
                KeyAndroid.VOLUME_DOWN, KeyAndroid.VOLUME_UP};
        for (int code : media) list.add(entry(code));

        // Layouts.
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_layout_1),
                HudAction.system("switch_layout_1")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_layout_2),
                HudAction.system("switch_layout_2")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_layout_3),
                HudAction.system("switch_layout_3")));
        // System actions.
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_soft_keyboard),
                HudAction.system("toggle_ime")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_virtual_keyboard),
                HudAction.system("toggle_vk")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_toggle_hud_hidden),
                HudAction.system("toggle_hud_hidden")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_settings),
                HudAction.system("open_settings")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_mouse_left),
                HudAction.system("mouse_left")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_mouse_right),
                HudAction.system("mouse_right")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_mouse_middle),
                HudAction.system("mouse_middle")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_scroll_up),
                HudAction.system("mouse_scroll_up")));
        list.add(new HudKeyPickerDialog.KeyEntry(context.getString(R.string.hud_system_scroll_down),
                HudAction.system("mouse_scroll_down")));
        for (ProjectionAction action : ProjectionAction.values()) {
            list.add(new HudKeyPickerDialog.KeyEntry(context.getString(action.label), action.binding()));
        }
        return list;
    }
}

package com.kdjcp.floatingkeyboard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Linux evdev key catalogue used by the editor and by imported layouts. */
public final class KeyCatalog {

    public static final class Entry {
        public final String label;
        public final String shortLabel;
        public final int code;

        Entry(String label, String shortLabel, int code) {
            this.label = label;
            this.shortLabel = shortLabel;
            this.code = code;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final Map<Integer, Entry> BY_CODE = new LinkedHashMap<>();
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private KeyCatalog() {
    }

    private static void add(String label, String shortLabel, int code) {
        Entry entry = new Entry(label, shortLabel, code);
        BY_CODE.put(code, entry);
        ENTRIES.add(entry);
    }

    static {
        add("返回 (BACK)", "返回", 158);
        add("主页 (HOME)", "主页", 102);
        add("最近任务 (APP_SWITCH)", "最近", 580);
        add("菜单 (MENU)", "菜单", 139);
        add("回车 (ENTER)", "回车", 28);
        add("退格 (BACKSPACE)", "退格", 14);
        add("删除 (DELETE)", "删除", 111);
        add("空格 (SPACE)", "空格", 57);
        add("制表 (TAB)", "TAB", 15);
        add("退出 (ESC)", "ESC", 1);
        add("音量加", "音量+", 115);
        add("音量减", "音量−", 114);
        add("电源", "电源", 116);
        add("静音", "静音", 113);
        add("上一曲", "上一曲", 165);
        add("播放/暂停", "播放", 164);
        add("下一曲", "下一曲", 163);

        add("方向上", "↑", 103);
        add("方向下", "↓", 108);
        add("方向左", "←", 105);
        add("方向右", "→", 106);
        add("上一页 (PAGEUP)", "PGUP", 104);
        add("下一页 (PAGEDOWN)", "PGDN", 109);
        add("行首 (HOME)", "行首", 102);
        add("行尾 (END)", "行尾", 107);
        add("插入 (INSERT)", "INS", 110);

        add("左 Shift", "SHIFT", 42);
        add("右 Shift", "R-SHIFT", 54);
        add("左 Ctrl", "CTRL", 29);
        add("右 Ctrl", "R-CTRL", 97);
        add("左 Alt", "ALT", 56);
        add("右 Alt", "R-ALT", 100);
        add("Super / Meta", "SUPER", 125);
        add("大写锁定", "CAPS", 58);

        add("A", "A", 30);
        add("B", "B", 48);
        add("C", "C", 46);
        add("D", "D", 32);
        add("E", "E", 18);
        add("F", "F", 33);
        add("G", "G", 34);
        add("H", "H", 35);
        add("I", "I", 23);
        add("J", "J", 36);
        add("K", "K", 37);
        add("L", "L", 38);
        add("M", "M", 50);
        add("N", "N", 49);
        add("O", "O", 24);
        add("P", "P", 25);
        add("Q", "Q", 16);
        add("R", "R", 19);
        add("S", "S", 31);
        add("T", "T", 20);
        add("U", "U", 22);
        add("V", "V", 47);
        add("W", "W", 17);
        add("X", "X", 45);
        add("Y", "Y", 21);
        add("Z", "Z", 44);

        add("数字 1", "1", 2);
        add("数字 2", "2", 3);
        add("数字 3", "3", 4);
        add("数字 4", "4", 5);
        add("数字 5", "5", 6);
        add("数字 6", "6", 7);
        add("数字 7", "7", 8);
        add("数字 8", "8", 9);
        add("数字 9", "9", 10);
        add("数字 0", "0", 11);
        add("减号", "-", 12);
        add("等号", "=", 13);
        add("左方括号", "[", 26);
        add("右方括号", "]", 27);
        add("分号", ";", 39);
        add("单引号", "'", 40);
        add("反斜杠", "\\", 43);
        add("逗号", ",", 51);
        add("句点", ".", 52);
        add("斜杠", "/", 53);
        add("反引号", "`", 41);

        add("F1", "F1", 59);
        add("F2", "F2", 60);
        add("F3", "F3", 61);
        add("F4", "F4", 62);
        add("F5", "F5", 63);
        add("F6", "F6", 64);
        add("F7", "F7", 65);
        add("F8", "F8", 66);
        add("F9", "F9", 67);
        add("F10", "F10", 68);
        add("F11", "F11", 87);
        add("F12", "F12", 88);
    }

    public static List<Entry> entries() {
        return new ArrayList<>(ENTRIES);
    }

    public static Entry find(int code) {
        return BY_CODE.get(code);
    }

    public static String shortLabelFor(int code) {
        Entry entry = BY_CODE.get(code);
        return entry == null ? ("KEY " + code) : entry.shortLabel;
    }

    public static String labelFor(int code) {
        Entry entry = BY_CODE.get(code);
        return entry == null ? ("evdev " + code) : entry.label;
    }

    public static String labelForAction(HudAction action) {
        return action == null ? "无动作" : action.describe();
    }
}

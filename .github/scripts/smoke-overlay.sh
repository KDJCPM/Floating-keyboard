#!/usr/bin/env bash
set -euo pipefail

PKG=com.kdjcp.floatingkeyboard
APK=app/build/outputs/apk/debug/app-debug.apk

dump() {
  local out="$1"
  adb shell uiautomator dump /sdcard/window.xml >/dev/null
  adb pull /sdcard/window.xml "$out" >/dev/null
}

tap_text() {
  local xml="$1"
  local text="$2"
  local coords
  coords=$(python3 .github/scripts/ui_bounds.py "$xml" "$text")
  # shellcheck disable=SC2086
  adb shell input tap $coords
  sleep 1
}

adb install -r "$APK"
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell am force-stop "$PKG"
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep 5
dump /tmp/main.xml
grep -q '悬浮球大小' /tmp/main.xml

SIZE=$(adb shell wm size | sed -n 's/.*: \([0-9]*\)x\([0-9]*\).*/\1 \2/p' | head -n1)
W=$(echo "$SIZE" | awk '{print $1}')
H=$(echo "$SIZE" | awk '{print $2}')
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
dump /tmp/ball-menu.xml
tap_text /tmp/ball-menu.xml '编辑浮动控件布局'
sleep 3
dump /tmp/inline-editor.xml
grep -q '保存' /tmp/inline-editor.xml
grep -q '退出' /tmp/inline-editor.xml

# Add a control through the inline editor's own modal sheet.
tap_text /tmp/inline-editor.xml '添加'
dump /tmp/add-sheet.xml
tap_text /tmp/add-sheet.xml '返回 (BACK)'
sleep 1
dump /tmp/after-add.xml
grep -q '控件属性' /tmp/after-add.xml
tap_text /tmp/after-add.xml '完成'

# A plain tap-release must open the property panel.
adb shell input tap $((W / 2)) $((H * 45 / 100))
sleep 1
dump /tmp/tap-property.xml
grep -q '控件属性' /tmp/tap-property.xml
tap_text /tmp/tap-property.xml '完成'

# Dragging must move the control without opening the property panel.
adb shell input swipe $((W / 2)) $((H * 45 / 100)) $((W / 2 + 180)) $((H * 45 / 100)) 300
sleep 1
dump /tmp/after-drag.xml
if grep -q '控件属性' /tmp/after-drag.xml; then
  echo "PROPERTY PANEL OPENED AFTER DRAG"
  exit 1
fi

if ! adb shell pidof "$PKG" >/dev/null; then
  echo "APP PROCESS DIED"
  exit 1
fi
adb logcat -d > logcat.txt
if grep -qE 'FATAL EXCEPTION|AndroidRuntime: Process: com.kdjcp' logcat.txt; then
  echo 'CRASH FOUND'
  grep -A 60 -E 'FATAL EXCEPTION|AndroidRuntime' logcat.txt
  exit 1
fi
echo 'INLINE EDITOR SMOKE OK'

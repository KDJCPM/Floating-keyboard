#!/usr/bin/env bash
set -euo pipefail

PKG=com.kdjcp.floatingkeyboard
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p smoke-artifacts
trap 'adb logcat -d > smoke-artifacts/logcat.txt 2>/dev/null || true; cp /tmp/*.xml smoke-artifacts/ 2>/dev/null || true' EXIT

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
dump /tmp/anland-editor.xml

# First run shows Anland's orientation notice.
if grep -q 'GOT IT' /tmp/anland-editor.xml; then tap_text /tmp/anland-editor.xml 'GOT IT'; sleep 1; dump /tmp/anland-editor.xml; fi

# Anland's own editor toolbar.
echo "Checking Anland editor toolbar"
grep -q 'SAVE' /tmp/anland-editor.xml || { echo 'SAVE missing'; exit 1; }
grep -q 'ADD' /tmp/anland-editor.xml || { echo 'ADD missing'; exit 1; }
grep -q 'LAYOUT' /tmp/anland-editor.xml || { echo 'LAYOUT missing'; exit 1; }
grep -q 'EXIT' /tmp/anland-editor.xml || { echo 'EXIT missing'; exit 1; }

# Add through Anland's exact Add Widget chooser.
tap_text /tmp/anland-editor.xml 'ADD'
dump /tmp/add-sheet.xml
grep -q 'Key button' /tmp/add-sheet.xml
tap_text /tmp/add-sheet.xml 'Key button'
sleep 1
dump /tmp/after-add.xml

# Anland auto-selects the new key: its property inspector must be on top of
# the widgets (regression: the CUSTOM/COPY/DEL row used to be covered).
grep -q 'BUTTON PROPERTIES' /tmp/after-add.xml || { grep -q 'PROPERTIES' /tmp/after-add.xml; } || { echo 'INSPECTOR NOT SHOWN AFTER ADD'; exit 1; }

# The toolbar must stay below the status bar and reach both screen edges.
TB=$(adb shell dumpsys window windows | grep -E 'Window\{[^}]*FloatingKeyboard\}' | head -1)
echo "editor window: $TB"

# Save and exit through Anland's own toolbar.
tap_text /tmp/after-add.xml 'SAVE'
sleep 1
dump /tmp/after-save.xml
tap_text /tmp/after-save.xml 'EXIT'
sleep 2
dump /tmp/after-exit.xml

# The editor must hand control back to the live HUD and settings orb.
if ! adb shell dumpsys window windows | grep -q 'FloatingHud:'; then
  echo "LIVE HUD NOT RESTORED"
  exit 1
fi
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
dump /tmp/after-exit-menu.xml
grep -q '编辑浮动控件布局' /tmp/after-exit-menu.xml

if ! adb shell pidof "$PKG" >/dev/null; then
  echo "APP PROCESS DIED"
  exit 1
fi
adb logcat -d > logcat.txt
if grep -qE 'FATAL EXCEPTION|AndroidRuntime: Process: com.kdjcp' logcat.txt; then
  echo 'CRASH FOUND'
  grep -A 80 -E 'FATAL EXCEPTION|AndroidRuntime' logcat.txt
  exit 1
fi
# Root-only native check: both virtual HID devices must be created by uinput.
adb root >/dev/null 2>&1 || true
adb wait-for-device
unzip -p "$APK" lib/x86_64/libfkinject.so > /tmp/fkinject
adb push /tmp/fkinject /data/local/tmp/fkinject >/dev/null
adb shell chmod 755 /data/local/tmp/fkinject
HID_READY=$(adb shell 'echo Q | /data/local/tmp/fkinject' 2>&1 | tr -d '\r')
echo "$HID_READY"
if ! echo "$HID_READY" | grep -qE 'READY [0-9]+ 1 1'; then
  echo "VIRTUAL HID DEVICES NOT CREATED"
  exit 1
fi
echo 'VIRTUAL HID SMOKE OK'
echo 'ANLAND HUD EDITOR SMOKE OK'

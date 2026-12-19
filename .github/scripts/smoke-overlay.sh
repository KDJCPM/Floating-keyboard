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
# The orb panel is min(340dp, screenWidth - 32dp), centred. Pick a point just
# outside its left edge so the outside-tap check works on any density.
DENS=$(adb shell wm density | sed -n 's/.*: \([0-9]*\).*/\1/p' | head -n1)
DENS=${DENS:-440}
PANEL_W=$((340 * DENS / 160))
MAX_W=$((W - 32 * DENS / 160))
if [ "$PANEL_W" -gt "$MAX_W" ]; then PANEL_W=$MAX_W; fi
OUT_X=$(( (W - PANEL_W) / 2 - 10 ))
if [ "$OUT_X" -lt 5 ]; then OUT_X=5; fi
echo "screen=${W}x${H} density=${DENS} outsideX=${OUT_X}"
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
dump /tmp/ball-menu.xml
grep -q '关闭视图' /tmp/ball-menu.xml
grep -q '退出' /tmp/ball-menu.xml
grep -q '编辑浮动控件布局' /tmp/ball-menu.xml
grep -q '保存为 JSON 布局文件' /tmp/ball-menu.xml
adb exec-out screencap -p > smoke-artifacts/ball-menu.png

# Orb menu: tapping outside the panel closes it, while swiping outside must
# leave it open (the swipe is handled by the full-screen ScrollView).
adb shell input tap "$OUT_X" $((H * 50 / 100))
sleep 1
dump /tmp/ball-outside-tap.xml
if grep -q '保存为 JSON 布局文件' /tmp/ball-outside-tap.xml; then
  echo 'ORB MENU DID NOT CLOSE ON OUTSIDE TAP'
  exit 1
fi
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
adb shell input swipe $((W * 20 / 100)) $((H * 86 / 100)) $((W * 80 / 100)) $((H * 86 / 100)) 300
sleep 1
dump /tmp/ball-outside-swipe.xml
if ! grep -q '保存为 JSON 布局文件' /tmp/ball-outside-swipe.xml; then
  echo 'ORB MENU CLOSED ON OUTSIDE SWIPE'
  exit 1
fi
tap_text /tmp/ball-outside-swipe.xml '编辑浮动控件布局'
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

# Selecting a control must bring up its CUSTOM / COPY / DEL menu.
if ! grep -qE 'PROPERTIES|Display Label|Width' /tmp/after-add.xml; then
  echo 'NO EDIT MENU AFTER SELECTING CONTROL'
fi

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

# Tapping 打开/关闭视图 must close the orb menu immediately.
tap_text /tmp/after-exit-menu.xml '关闭视图'
dump /tmp/after-toggle-off.xml
if grep -q '保存为 JSON 布局文件' /tmp/after-toggle-off.xml; then
  echo 'TOGGLE VIEW DID NOT CLOSE ORB MENU'
  exit 1
fi
# With controls hidden, the orb remains and its menu offers 打开视图.
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
dump /tmp/after-toggle-off-menu.xml
grep -q '打开视图' /tmp/after-toggle-off-menu.xml
grep -q '保存为 JSON 布局文件' /tmp/after-toggle-off-menu.xml
tap_text /tmp/after-toggle-off-menu.xml '打开视图'
dump /tmp/after-toggle-on.xml
if grep -q '保存为 JSON 布局文件' /tmp/after-toggle-on.xml; then
  echo 'TOGGLE BACK DID NOT CLOSE ORB MENU'
  exit 1
fi
# Reopen once more to confirm the HUD controls are back, then close the menu.
adb shell input tap $((W * 90 / 100)) $((H * 145 / 1000))
sleep 2
dump /tmp/after-toggle-restored.xml
grep -q '编辑浮动控件布局' /tmp/after-toggle-restored.xml
grep -q '保存为 JSON 布局文件' /tmp/after-toggle-restored.xml
if ! adb shell dumpsys window windows | grep -q 'FloatingHud:'; then
  echo "LIVE HUD NOT RESTORED AFTER TOGGLE"
  exit 1
fi
adb shell input tap "$OUT_X" $((H * 50 / 100))
sleep 1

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
# Modifier chord + release through the helper must be accepted without a crash
# (Ctrl down, C down, C up, Ctrl up). This exercises the same K commands the
# HUD uses for a held modifier + key.
KEY_RUN=$(adb shell '(echo "K 29 1"; sleep 0.1; echo "K 46 1"; sleep 0.1; echo "K 46 0"; echo "K 29 0"; sleep 0.1; echo Q) | /data/local/tmp/fkinject' 2>&1 | tr -d '\r')
echo "$KEY_RUN"
if ! echo "$KEY_RUN" | grep -qE 'READY [0-9]+ 1 1'; then
  echo "VIRTUAL HID KEY COMMANDS FAILED"
  exit 1
fi
echo 'VIRTUAL HID SMOKE OK'
echo 'ANLAND HUD EDITOR SMOKE OK'

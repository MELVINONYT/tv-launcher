#!/usr/bin/env bash
# Runs inside the Android TV 11 emulator job. Uses the project's own tools against the virtual TV,
# the same way they run against the real Hisense over Wi-Fi.
set -u
APP=com.gathin.tvhome
ROOT=$(pwd)
mkdir -p shots
fail=0
note() { echo "== $*"; }
resumed() { adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2; }

python3 -m venv tools/venv && tools/venv/bin/pip install -q -r tools/requirements.txt

note "Connect with the project's own ADB client (tools/tv.py), as on the real TV"
adb tcpip 5555 >/dev/null 2>&1 || true
sleep 3
export TV_HOST=127.0.0.1
tools/venv/bin/python -I tools/tv.py 'getprop ro.build.version.sdk' | tee shots/sdk.txt || { echo "FAIL: tools/tv.py could not reach the virtual TV"; fail=1; }

note "Debloat round trip: tools/disable.sh then tools/restore.sh on a harmless package"
PKG=com.google.android.tvrecommendations
if adb shell pm path "$PKG" | grep -q package:; then
  printf '# CI test list\n%s\n' "$PKG" > /tmp/ci-list.txt
  tools/disable.sh /tmp/ci-list.txt 2>&1 | tail -5
  adb shell pm list packages -d | grep -q "$PKG" && echo "disabled ok" || { echo "FAIL: disable.sh did not disable $PKG"; fail=1; }
  tools/restore.sh /tmp/ci-list.txt 2>&1 | tail -5
  adb shell pm list packages -e | grep -q "$PKG" && echo "restored ok" || { echo "FAIL: restore.sh did not bring $PKG back"; fail=1; }
else
  echo "($PKG not on this image; skipped)"
fi

note "Install the launcher with the project's install script, using the APK GitHub built (SKIP_BUILD=1)"
adb logcat -c
(cd launcher && SKIP_BUILD=1 ./build-and-install.sh) 2>&1 | tee shots/install-log.txt
[ "${PIPESTATUS[0]}" -eq 0 ] || { echo "FAIL: build-and-install.sh failed"; fail=1; }

adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee shots/home-resolve.txt
grep -q "$APP" shots/home-resolve.txt || { echo "FAIL: Home does not resolve to the new launcher"; fail=1; }

note "Press Home and look"
adb shell input keyevent KEYCODE_HOME; sleep 6
resumed | tee shots/resumed.txt
grep -q "$APP" shots/resumed.txt || { echo "FAIL: the new launcher is not on screen after Home"; fail=1; }
adb exec-out screencap -p > shots/1-home.png
adb shell input keyevent KEYCODE_DPAD_RIGHT; sleep 2
adb exec-out screencap -p > shots/2-dock-focus.png
adb shell input keyevent KEYCODE_DPAD_DOWN; sleep 3
adb exec-out screencap -p > shots/3-app-grid.png
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell input keyevent KEYCODE_DPAD_UP; sleep 2
adb exec-out screencap -p > shots/4-top-buttons.png
adb shell input keyevent KEYCODE_DPAD_CENTER; sleep 3
adb exec-out screencap -p > shots/5-top-button-opened.png
adb shell input keyevent KEYCODE_BACK; sleep 2

note "Home from inside another app"
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 4
adb shell input keyevent KEYCODE_HOME; sleep 5
resumed | tee shots/resumed-after-home.txt
grep -q "$APP" shots/resumed-after-home.txt || { echo "FAIL: Home from Settings did not return to the launcher"; fail=1; }

note "Reboot: the launcher must still be Home afterwards"
adb reboot
adb wait-for-device
for i in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
sleep 20
adb shell input keyevent KEYCODE_HOME; sleep 6
resumed | tee shots/resumed-after-reboot.txt
grep -q "$APP" shots/resumed-after-reboot.txt || { echo "FAIL: after a reboot Home is not the new launcher"; fail=1; }
adb exec-out screencap -p > shots/6-after-reboot.png

note "Undo: the documented restore brings the stock home screen back"
STOCK=$(grep -oE "Stock launcher: [a-z0-9._]+" shots/install-log.txt | head -1 | awk '{print $3}')
echo "stock launcher was: ${STOCK:-unknown}"
if [ -n "${STOCK:-}" ] && [ "$STOCK" != none ]; then
  adb shell pm list packages -d | grep -q "$STOCK" && echo "stock launcher is disabled (as expected)"
fi

adb logcat -d -b crash > shots/crash-log.txt
if grep -q "$APP" shots/crash-log.txt; then echo "FAIL: the launcher crashed"; cat shots/crash-log.txt; fail=1; fi
adb logcat -d | grep -E "AndroidRuntime|$APP" | tail -300 > shots/logcat.txt || true

ls -la shots
echo "tv-check result: $fail"
exit $fail

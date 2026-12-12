#!/usr/bin/env bash
# Runs on a virtual Android TV in GitHub Actions:
# installs the launcher, makes it the Home app, takes screenshots, checks for crashes.
set -u
PKG=com.melvin.tvlauncher
mkdir -p shots
fail=0

adb logcat -c
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Same steps as on the real TV: turn off the stock home screen (Android TV and Google TV names).
for p in com.google.android.tvlauncher com.google.android.apps.tv.launcherx com.google.android.tungsten.setupwraith; do
  adb shell pm disable-user --user 0 "$p" >/dev/null 2>&1 || true
done

echo "Home app now resolves to:"
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee shots/home-resolve.txt
if ! grep -q "$PKG" shots/home-resolve.txt; then
  # If Android still asks, pick ours.
  adb shell cmd package set-home-activity "$PKG/.MainActivity" || true
fi

adb shell input keyevent KEYCODE_HOME
sleep 8
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | tee shots/resumed.txt
grep -q "$PKG" shots/resumed.txt || { echo "FAIL: launcher is not the Home screen"; fail=1; }
adb exec-out screencap -p > shots/1-home.png

adb shell am start -n "$PKG/.MainActivity" --es screen apps
sleep 5
adb exec-out screencap -p > shots/2-all-apps.png
adb shell input keyevent KEYCODE_MENU
sleep 2
adb exec-out screencap -p > shots/3-app-menu.png
adb shell input keyevent KEYCODE_BACK
sleep 1

adb shell am start -n "$PKG/.MainActivity" --es screen settings
sleep 4
adb exec-out screencap -p > shots/4-settings.png

# Remote-control walk: Back from settings should land on Home, Back on Home should stay there.
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | tee shots/resumed-after-back.txt
grep -q "$PKG" shots/resumed-after-back.txt || { echo "FAIL: Back left the Home screen"; fail=1; }
adb exec-out screencap -p > shots/5-home-after-back.png

# Press Home from inside another app (Settings) and make sure we come back.
adb shell am start -a android.settings.SETTINGS
sleep 4
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | tee shots/resumed-after-home.txt
grep -q "$PKG" shots/resumed-after-home.txt || { echo "FAIL: Home button didn't return to the launcher"; fail=1; }

adb logcat -d -b crash > shots/crash-log.txt
if grep -q "$PKG" shots/crash-log.txt; then
  echo "FAIL: the launcher crashed:"; cat shots/crash-log.txt; fail=1
fi
adb logcat -d | grep -E "AndroidRuntime|$PKG" | tail -200 > shots/logcat.txt || true

ls -la shots
exit $fail

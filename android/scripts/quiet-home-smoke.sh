#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
image="system-images;android-35;default;x86_64"
sdkmanager "emulator" "$image"
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd -n track_ci -k "$image" --device pixel_5 --force \
  -p "$ANDROID_AVD_HOME/track_ci.avd" <<<no
test -f "$ANDROID_AVD_HOME/track_ci.avd/config.ini"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-35\n' "$ANDROID_AVD_HOME/track_ci.avd" > "$ANDROID_AVD_HOME/track_ci.ini"
"$ANDROID_HOME/emulator/emulator" -list-avds | grep -Fx track_ci
sudo chmod a+rw /dev/kvm
"$ANDROID_HOME/emulator/emulator" -avd track_ci -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -memory 2048 -cores 2 >evidence/emulator.log 2>&1 &
emulator_pid=$!
trap 'adb logcat -d -t 500 > evidence/logcat.txt || true; adb pull /sdcard/Android/data/art.querencia.track/files/smoke evidence/ || true; adb pull /sdcard/rail.mp4 evidence/ || true; kill "$emulator_pid" || true' EXIT
sleep 6
kill -0 "$emulator_pid" || { cat evidence/emulator.log; exit 1; }
timeout 150 adb wait-for-device
timeout 240 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 2; done'
adb shell input keyevent 82
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 600000
adb shell wm size 1080x1920
adb shell wm density 440
adb install app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_test() {
  adb shell am instrument -w -e trackDisposable true -e evidenceLabel "$1" -e compact "$2" \
    -e class art.querencia.track.LauncherSmokeTest#quietHomeAndTravelingIndex \
    art.querencia.track.test/androidx.test.runner.AndroidJUnitRunner | tee "evidence/$1.txt"
  grep -q 'OK (1 test)' "evidence/$1.txt"
}
run_test normal false
adb shell wm density 480
adb shell settings put system font_scale 1.3
adb shell settings put global animator_duration_scale 0
run_test compact true

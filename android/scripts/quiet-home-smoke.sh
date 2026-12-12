#!/usr/bin/env bash
set -euo pipefail
mkdir -p evidence
image="system-images;android-35;default;x86_64"
sdkmanager "emulator" "$image"
echo no | avdmanager create avd -n track-ci -k "$image" --force
sudo chmod a+rw /dev/kvm
"$ANDROID_HOME/emulator/emulator" -avd track-ci -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect >evidence/emulator.log 2>&1 &
emulator_pid=$!
trap 'adb pull /sdcard/Android/data/art.querencia.track/files/smoke evidence/ || true; adb pull /sdcard/rail.mp4 evidence/ || true; kill "$emulator_pid" || true' EXIT
timeout 180 adb wait-for-device
timeout 240 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 2; done'
adb shell input keyevent 82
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

#!/usr/bin/env bash
# Run only on a disposable emulator. This deliberately kills the app between phases.
set -euo pipefail
package=io.github.souhelin.snav
runner="$package.test/androidx.test.runner.AndroidJUnitRunner"
phase() {
  local method=$1
  local log="$RUNNER_TEMP/tab-process-$method.log"
  adb shell am instrument -w -r -e class "$package.TabProcessDeathTest#$method" "$runner" | tee "$log"
  if ! grep -Eq 'OK \(1 test\)' "$log" || grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$log"; then
    echo "::error::Native tab process-restoration phase $method failed"
    exit 1
  fi
}
# connectedDebugAndroidTest may uninstall its test packages on completion.
# Reinstall the same built APKs; never change signing/build configuration.
mapfile -t app_apks < <(find app/build/outputs/apk/debug -maxdepth 1 -name '*.apk' -type f)
mapfile -t test_apks < <(find app/build/outputs/apk/androidTest/debug -maxdepth 1 -name '*.apk' -type f)
[[ ${#app_apks[@]} -eq 1 && ${#test_apks[@]} -eq 1 ]] || { echo '::error::Expected the emulator APK and its test APK'; exit 1; }
adb install -r -t "${app_apks[0]}"
adb install -r -t "${test_apks[0]}"
phase seed
# Relaunch outside the test runner, then SIGKILL the actual main process. This
# does not call Activity.onSaveInstanceState/onDestroy as a substitute for death.
adb shell am start -W -n "$package/.MainActivity"
pid=$(adb shell pidof "$package" | tr -d '\r')
[[ "$pid" =~ ^[0-9]+$ ]] || { echo '::error::Expected one live browser process before SIGKILL'; exit 1; }
echo "Killing browser PID $pid after the durable checkpoint"
adb shell run-as "$package" kill -9 "$pid"
phase restore

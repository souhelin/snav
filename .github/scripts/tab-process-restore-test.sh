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
phase seed
# Relaunch outside the test runner, then SIGKILL the actual main process. This
# does not call Activity.onSaveInstanceState/onDestroy as a substitute for death.
adb shell am start -W -n "$package/.MainActivity"
pid=$(adb shell pidof "$package" | tr -d '\r')
[[ "$pid" =~ ^[0-9]+$ ]] || { echo '::error::Expected one live browser process before SIGKILL'; exit 1; }
echo "Killing browser PID $pid after the durable checkpoint"
adb shell run-as "$package" kill -9 "$pid"
phase restore

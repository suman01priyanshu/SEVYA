#!/usr/bin/env bash
set -Eeuo pipefail
trap 'echo "--- Emulator diagnostics ---"; adb devices -l || true; adb logcat -d -t 250 -s AndroidRuntime:E || true' EXIT
adb wait-for-device
booted=0
for attempt in $(seq 1 36); do
  state="$(adb get-state 2>/dev/null || true)"
  boot="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  if [[ "$state" == "device" && "$boot" == "1" ]]; then
    booted=1
    break
  fi
  echo "Waiting for emulator boot ($attempt/36): state=$state boot=$boot"
  sleep 5
done
[[ "$booted" == "1" ]]

# Wait until Android's package manager is responsive, not merely until boot_completed.
package_manager_ready=0
for attempt in $(seq 1 24); do
  if timeout 10s adb shell cmd package list packages >/dev/null 2>&1; then
    package_manager_ready=1
    break
  fi
  echo "Waiting for package manager ($attempt/24)"
  sleep 5
done
[[ "$package_manager_ready" == "1" ]]

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am force-stop com.priyanshu.sevya
adb shell monkey -p com.priyanshu.sevya 1
launched=0
for attempt in $(seq 1 12); do
  if adb shell pidof com.priyanshu.sevya 2>/dev/null | grep -q '[0-9]'; then
    launched=1
    break
  fi
  sleep 5
done
[[ "$launched" == "1" ]]
sleep 5
if adb logcat -d -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
  adb logcat -d -s AndroidRuntime:E
  exit 1
fi
echo "SEVYA installed, launched, and remained running without a fatal Android runtime exception."

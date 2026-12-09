#!/usr/bin/env bash
set -Eeuo pipefail

ADB=(adb -s emulator-5554)
run_adb() {
  local limit="$1"
  shift
  timeout --signal=TERM --kill-after=5s "${limit}s" "${ADB[@]}" "$@"
}

mkdir -p screenshots
# Keep a copy of everything this script prints so a failed run can be read without log access.
exec > >(tee screenshots/run.log) 2>&1
diagnostics() {
  {
    echo "--- Emulator diagnostics (bounded) ---"
    date
    timeout 15s adb devices -l || true
    timeout 20s "${ADB[@]}" shell getprop sys.boot_completed || true
    timeout 20s "${ADB[@]}" shell service check package || true
    timeout 20s "${ADB[@]}" logcat -d -t 250 -s AndroidRuntime:E || true
    echo "--- App log (last 150 lines mentioning sevya) ---"
    timeout 30s "${ADB[@]}" logcat -d -t 2000 | grep -i -E "sevya|AndroidRuntime|FATAL" | tail -150 || true
  } > screenshots/diagnostics.txt 2>&1
  cat screenshots/diagnostics.txt || true
}
trap diagnostics EXIT

echo "Waiting for ADB device..."
timeout 60s adb -s emulator-5554 wait-for-device

booted=0
for attempt in $(seq 1 36); do
  state="$(run_adb 15 get-state 2>/dev/null || true)"
  boot="$(run_adb 15 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  if [[ "$state" == "device" && "$boot" == "1" ]]; then
    booted=1
    echo "Emulator boot completed."
    break
  fi
  echo "Waiting for emulator boot ($attempt/36): state=$state boot=$boot"
  sleep 5
done
[[ "$booted" == "1" ]] || { echo "Emulator did not finish booting."; exit 1; }

echo "Checking Android package manager..."
package_manager_ready=0
for attempt in $(seq 1 12); do
  if run_adb 20 shell pm list packages >/dev/null 2>&1; then
    package_manager_ready=1
    echo "Package manager responded."
    break
  fi
  echo "Package manager not ready ($attempt/12)."
  sleep 5
done
[[ "$package_manager_ready" == "1" ]] || { echo "Package manager did not respond."; exit 1; }

echo "Relaxing dexopt so the large APK installs quickly on the software-emulated device..."
timeout 30s adb -s emulator-5554 root || true
sleep 3
timeout 60s adb -s emulator-5554 wait-for-device || true
run_adb 20 shell setprop pm.dexopt.install assume-verified || true
run_adb 20 shell setprop pm.dexopt.bg-dexopt assume-verified || true

echo "Installing SEVYA APK..."
date
install_log=screenshots/install.log
(
  timeout --signal=TERM --kill-after=5s 900s "${ADB[@]}" install -r app/build/outputs/apk/debug/app-debug.apk > "$install_log" 2>&1
  echo "exit=$?" >> "$install_log"
) &
install_pid=$!
while kill -0 "$install_pid" 2>/dev/null; do
  sleep 30
  date
  run_adb 20 shell "ps -A | grep -E 'dex2oat|installd'" || true
  tail -n 2 "$install_log" || true
done
wait "$install_pid" || true
cat "$install_log"
grep -q "Success" "$install_log" || { echo "APK install did not succeed."; exit 1; }
date
echo "Launching SEVYA..."
run_adb 30 shell am force-stop com.priyanshu.sevya
run_adb 30 shell monkey -p com.priyanshu.sevya 1

launched=0
for attempt in $(seq 1 12); do
  if run_adb 15 shell pidof com.priyanshu.sevya 2>/dev/null | grep -q '[0-9]'; then
    launched=1
    echo "SEVYA process detected."
    break
  fi
  echo "Waiting for SEVYA process ($attempt/12)."
  sleep 5
done
[[ "$launched" == "1" ]] || { echo "SEVYA process did not remain running."; exit 1; }

sleep 5
if run_adb 20 logcat -d -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
  run_adb 20 logcat -d -s AndroidRuntime:E
  exit 1
fi

# Screenshots of the Home and Chat screens (demo conversation) so the layout can be reviewed from CI.
echo "Capturing UI screenshots on a 360x780dp screen..."
launch_demo() {
  run_adb 30 shell am start -n com.priyanshu.sevya/.MainActivity --es sevya_demo 1 --es sevya_screen "$1" >/dev/null || true
}
run_adb 20 shell wm size 720x1560 || true
run_adb 20 shell wm density 320 || true
run_adb 30 shell am force-stop com.priyanshu.sevya || true
launch_demo home
sleep 30
run_adb 30 exec-out screencap -p > screenshots/home.png || true
# A very tall screen shows the whole Home page without scrolling.
run_adb 20 shell wm size 720x2900 || true
sleep 5
launch_demo home
sleep 12
run_adb 30 exec-out screencap -p > screenshots/home_full.png || true
run_adb 20 shell wm size 720x1560 || true
sleep 5
launch_demo chat
sleep 15
run_adb 30 exec-out screencap -p > screenshots/chat.png || true
run_adb 20 shell wm size reset || true
run_adb 20 shell wm density reset || true
if run_adb 20 logcat -d -s AndroidRuntime:E | grep -q "FATAL EXCEPTION"; then
  run_adb 20 logcat -d -s AndroidRuntime:E
  exit 1
fi

echo "PASS: SEVYA installed, launched, and remained running without a fatal Android runtime exception."

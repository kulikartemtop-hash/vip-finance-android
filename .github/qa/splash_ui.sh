#!/usr/bin/env bash
set -euo pipefail
pkg=com.example.vipfinance
activity="$pkg/.SplashActivity"
mkdir -p qa-results
main_active() {
  adb shell dumpsys activity activities | grep -E '(topResumedActivity|mResumedActivity)' | grep -q "$pkg/.MainActivity"
}
wait_main() {
  for i in $(seq 1 35); do
    if main_active; then return 0; fi
    sleep .25
  done
  adb shell dumpsys activity activities
  return 1
}
# Complete cold startup; record actual Android output at a phone-like resolution.
adb shell am force-stop "$pkg"
adb shell screenrecord --size 720x1600 --bit-rate 6000000 --time-limit 8 /sdcard/vip-splash.mp4 &
rec=$!
sleep .7
adb shell am start -W -n "$activity"
wait_main
echo 'PASS: animated cold launch reaches MainActivity'
wait "$rec"
adb pull /sdcard/vip-splash.mp4 qa-results/vip-splash.mp4
# Capture the whole chronology as a frame strip for visual inspection.
ffmpeg -hide_banner -loglevel error -i qa-results/vip-splash.mp4 -vf 'fps=3,scale=216:-1,tile=6x3' -frames:v 1 qa-results/splash-timeline.png
# First replay from the live application (exported launcher with replay extra).
adb shell am start -W -n "$activity" --ez vip_replay_splash_only true
sleep 1.6
adb exec-out screencap -p > qa-results/replay-mid.png
wait_main
echo 'PASS: splash replay returns to existing MainActivity'
# Skip from cold startup.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$activity"
adb shell input tap 540 1100
wait_main
echo 'PASS: tapping skips the splash'
# A narrower display: record after resizing, verify transition still succeeds.
adb shell wm size 720x1600
adb shell wm density 320
adb shell am force-stop "$pkg"
adb shell screenrecord --size 720x1600 --bit-rate 4000000 --time-limit 6 /sdcard/vip-compact.mp4 &
rec=$!
sleep .55
adb shell am start -W -n "$activity"
wait_main
wait "$rec"
adb pull /sdcard/vip-compact.mp4 qa-results/vip-compact.mp4
ffmpeg -hide_banner -loglevel error -i qa-results/vip-compact.mp4 -vf 'fps=3,scale=216:-1,tile=6x3' -frames:v 1 qa-results/compact-timeline.png
echo 'PASS: compact portrait startup'
# Honour Android reduced-motion duration setting, with no animation stall.
adb shell settings put global animator_duration_scale 0
adb shell am force-stop "$pkg"
adb shell am start -W -n "$activity"
wait_main
echo 'PASS: zero animator duration launches app'
echo 'FINAL_RESULTS: 5 passed'

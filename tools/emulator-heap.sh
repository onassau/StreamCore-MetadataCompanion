#!/usr/bin/env bash
set -euo pipefail
# Disposable test emulator only. The API 29 image sets the app heap while it starts; when the app runtime is
# faster, every app gets the emergency value of 16 MB and large tests fail by chance. Set the limit, restart
# only the runtime and check that it holds. 96 MB is still tight compared with a phone.
limit=96m
# The connection can drop just after a start or restart ("unable to connect for root: closed"), so ask again a few times.
again() {
  for try in 1 2 3 4 5; do
    if "$@"; then return 0; fi
    sleep 2
    adb wait-for-device
  done
  return 1
}
echo "App heap before: limit=$(adb shell getprop dalvik.vm.heapgrowthlimit) size=$(adb shell getprop dalvik.vm.heapsize)"
again adb root
adb wait-for-device
adb shell setprop dalvik.vm.heapgrowthlimit "$limit"
adb shell setprop dalvik.vm.heapsize 192m
adb shell stop
adb shell setprop sys.boot_completed 0
adb shell start
timeout 180 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ] && adb shell pm path android >/dev/null 2>&1; do sleep 2; done'
again adb unroot
adb wait-for-device
adb shell input keyevent 82
test "$(adb shell getprop dalvik.vm.heapgrowthlimit | tr -d '\r')" = "$limit"
echo "App heap: $limit"

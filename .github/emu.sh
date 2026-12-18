#!/bin/bash
# runs inside the emulator: installs the release APK, opens the landing and a few screens, saves screenshots + the error log
set -x
mkdir -p /tmp/emu
timeout 180 adb install -g -r wano-native.apk
adb logcat -c
S=https://wano-preview.wanoapp.workers.dev
shot() { sleep "$2"; timeout 30 adb exec-out screencap -p > /tmp/emu/$1.png; timeout 30 adb logcat -d -t 1500 > /tmp/emu/log-$1.txt; }
timeout 40 adb shell am start -n africa.wano.app/africa.wano.nativeapp.MainActivity
shot landing 45
timeout 20 adb shell top -b -n 1 -m 8 > /tmp/emu/top.txt
timeout 20 adb shell dumpsys meminfo africa.wano.app > /tmp/emu/mem.txt
for pair in "cat|$S/hub-food-groceries/#/H3-C01" "hub|$S/hub-food-groceries/#/H3-001" "gosheet|$S/go/Go/go-sheet.html"; do
  n=${pair%%|*}; u=${pair#*|}
  timeout 20 adb shell am force-stop africa.wano.app
  timeout 40 adb shell am start -n africa.wano.app/africa.wano.nativeapp.MainActivity --es wano_open "$u"
  shot $n 40
done
timeout 40 adb logcat -d -t 4000 > /tmp/emu/logcat.txt
grep -E "AndroidRuntime|FATAL|Exception|Pages" /tmp/emu/logcat.txt | head -60 > /tmp/emu/errors.txt

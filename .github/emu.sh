#!/bin/bash
# crash hunt: opens the pages the user reports as freezing, and after each dumps crash buffer + main-thread stacks
set -x
mkdir -p /tmp/emu
timeout 20 adb logcat -G 16M; timeout 20 adb logcat -c; timeout 180 adb install -g -r wano-native.apk
P=africa.wano.app/africa.wano.nativeapp.MainActivity
S=https://wano-preview.wanoapp.workers.dev
shot() { timeout 30 adb exec-out screencap -p > /tmp/emu/$1.png; }
tap() { timeout 20 adb shell input tap $1 $2; }
open() { timeout 20 adb shell am force-stop africa.wano.app; timeout 20 adb logcat -c; timeout 40 adb shell am start -n $P --ez wano_dbg true ${1:+--es wano_open "$1"}; }
probe() { # name
  sleep 35; shot $1-a
  PID=$(adb shell pidof africa.wano.app | tr -d '\r'); echo "$1 pid=$PID" >> /tmp/emu/summary.txt
  if [ -z "$PID" ]; then echo "$1 DEAD" >> /tmp/emu/summary.txt; else adb shell kill -3 $PID; sleep 3; fi
  timeout 40 adb logcat -d > /tmp/emu/$1-log.txt 2>&1
  grep -n "FATAL EXCEPTION" -A25 /tmp/emu/$1-log.txt | head -60 > /tmp/emu/$1-crash.txt
  grep -n "\"main\" prio" -A30 /tmp/emu/$1-log.txt | head -50 > /tmp/emu/$1-main.txt
  grep -i "ANR in\|Application Not Responding" /tmp/emu/$1-log.txt | head -3 > /tmp/emu/$1-anr.txt
}
open "$S/go/GoEmergency/GE-003-goemergency-home.html"; probe ge003
open "$S/go/Go/go-sheet.html"; probe gosheet
open "$S/go/GoRelay/GC-001-landing.html"; probe relay
open "$S/go/Go/134-ferry-browse.html"; probe ferry
open "$S/hub-food-groceries/#/H3-C01"; probe cat
tap 400 1250; probe biz
open ""; probe landing
tap 540 2230; sleep 6; shot fab; probe fab
timeout 40 adb logcat -d | grep -i "AndroidRuntime\|wano" | tail -150 > /tmp/emu/wano-all.txt

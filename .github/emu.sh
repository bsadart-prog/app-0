#!/bin/bash
# taps the theme button on landing, a category screen and the Go sheet, with before/after screenshots
set -x
mkdir -p /tmp/emu
timeout 20 adb logcat -G 16M; timeout 20 adb logcat -c; timeout 180 adb install -g -r wano-native.apk
P=africa.wano.app/africa.wano.nativeapp.MainActivity
S=https://wano-preview.wanoapp.workers.dev
shot() { timeout 30 adb exec-out screencap -p > /tmp/emu/$1.png; }
tap() { timeout 20 adb shell input tap $1 $2; }
open() { timeout 20 adb shell am force-stop africa.wano.app; timeout 40 adb shell am start -n $P --ez wano_dbg true ${1:+--es wano_open "$1"}; }
open ""; sleep 45; shot t1-landing-before; timeout 30 adb shell dumpsys gfxinfo africa.wano.app | head -30 > /tmp/emu/gfx-landing.txt; tap 1004 232; sleep 4; shot t1-landing-after
open ""; sleep 40; tap 640 232; sleep 5; shot t4-search-open; tap 540 1250; sleep 3; timeout 20 adb shell input text "kira"; sleep 6; shot t4-search-typed
open "$S/hub-food-groceries/#/H3-C01"; sleep 40; shot t2-cat-before; tap 972 208; sleep 4; shot t2-cat-after
open "$S/go/Go/go-sheet.html"; sleep 40; shot t3-go-before; tap 972 208; sleep 4; shot t3-go-after
open "$S/hub-food-groceries/#/H3-C01"; sleep 40; shot t5-roulette-before; timeout 20 adb shell input swipe 800 820 250 820 1500; sleep 3; shot t5-roulette-after
timeout 20 adb shell input swipe 540 1900 540 700 400; sleep 3; shot t6-scrolled; tap 270 1150; sleep 5; shot t6-card; timeout 20 adb shell input swipe 800 800 250 800 1200; sleep 3; shot t6-photo-swiped; tap 540 800; sleep 3; shot t6-photo-full
open "$S/hub-food-groceries/#/H3-C01"; sleep 40; timeout 20 adb shell input swipe 540 1900 540 900 1200; sleep 4; tap 400 1250; sleep 6; shot t9-biz-tap1; tap 400 1100; sleep 6; shot t9-biz-tap2; tap 150 2120; sleep 10; shot t9-home-tap
open ""; sleep 45; timeout 20 adb shell input swipe 540 1900 540 1000 1200; sleep 5; shot t10-scrolled; tap 200 1617; sleep 15; shot t10-cat; timeout 20 adb shell input swipe 540 1900 540 900 1200; sleep 5; shot t10-cat-scrolled; tap 400 1250; sleep 6; shot t10-biz; tap 150 2120; sleep 10; shot t10-home
open "$S/hub-faith/#/H13-001"; sleep 40; shot t7-faith-hub; timeout 20 adb shell input swipe 540 1700 540 600 1200; sleep 3; shot t7-faith-scrolled
open "$S/hub-barter/#/H17-001"; sleep 40; shot t8-barter-hub; timeout 20 adb shell input swipe 540 1700 540 600 1200; sleep 3; shot t8-barter-scrolled
timeout 120 python3 .github/audit-acts.py > /tmp/emu/audit.txt 2>&1 || true
timeout 40 adb logcat -d -s WANOTAP:I WANO:D > /tmp/emu/taps.txt
timeout 40 adb logcat -d | grep -i "wano" | tail -80 > /tmp/emu/wano-all.txt
timeout 20 adb shell dumpsys package africa.wano.app | grep -i "versionCode\|versionName\|lastUpdate" > /tmp/emu/version.txt
timeout 20 adb shell wm size > /tmp/emu/wm.txt; timeout 20 adb shell wm density >> /tmp/emu/wm.txt

#!/bin/bash
# Real-device screenshots of the installed APK on an emulator: dark + light, scrolled, Go sheet. Output in shots/
set -x
# let the system settle (a cold software emulator answers late and throws 'System UI isn't responding')
adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
sleep 20
dismiss() { for k in 1 2 3; do adb shell input keyevent KEYCODE_ENTER; sleep 1; done; adb shell input keyevent KEYCODE_HOME; }
dismiss; sleep 10
mkdir -p shots
P=africa.wano.app
adb install -r wano-native-full.apk
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION
adb emu geo fix 32.5825 0.3476
shot() { adb exec-out screencap -p > "shots/$1.png"; }
swipe() { adb shell input swipe 540 1700 540 $((1700-$1)) 350; sleep 1.2; }
# warm-up launch: the first start on a cold software emulator takes over a minute
adb shell am start -W -n $P/africa.wano.nativeapp.MainActivity; sleep 50; adb shell am force-stop $P
for mode in yes no; do   # dark first: it is the one that matters most if the clock runs out
  n=light; [ $mode = yes ] && n=dark
  adb shell cmd uimode night $mode
  adb shell am force-stop $P
  adb shell am start -W -n $P/africa.wano.nativeapp.MainActivity
  sleep 1; shot ${n}_0_splash
  sleep 25; shot ${n}_1_top
  adb shell input tap 540 1215; sleep 1.2; shot ${n}_2_reach_open
  adb shell input swipe 540 1900 540 1500 250; sleep 1; shot ${n}_3_reach_recoil
  for k in 4 5 6 7 8 9 10 11 12 13; do adb shell input swipe 540 1900 540 900 300; sleep 1.3; shot ${n}_${k}_s; done
  adb shell am force-stop $P; adb shell am start -W -n $P/africa.wano.nativeapp.MainActivity; sleep 25
  adb logcat -c
  adb shell input tap 540 2150; sleep 0.35; shot ${n}_90_go_mid
  sleep 1.5; shot ${n}_91_go_open
  adb shell input tap 540 1440; sleep 2; shot ${n}_93_go_cab
  adb shell input tap 800 1823; sleep 1.5; shot ${n}_94_go_km
  adb shell input tap 540 1165; sleep 2; adb shell input text kam; sleep 12; shot ${n}_95_go_typed
  adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1; shot ${n}_92_go_closed
done
adb logcat -d -s AndroidRuntime:E WANO:D > shots/crash.txt

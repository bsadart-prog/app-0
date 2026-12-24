#!/bin/bash
# The gate. The exact build is installed on an emulator and used; hard failures stop the release, soft findings are printed in the summary.
set -x
mkdir -p smoke
ADB_BIN=$(command -v adb); adb() { timeout 90 "$ADB_BIN" "$@"; }
timeout 300 adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
sleep 20
for k in 1 2 3; do adb shell input keyevent KEYCODE_ENTER; sleep 1; done; adb shell input keyevent KEYCODE_HOME; sleep 8
mkdir -p smoke; P=africa.wano.app; HARD=0; SOFT=""
shot() { timeout 40 adb exec-out screencap -p > "smoke/$1.png"; }
timeout 240 adb install -g -r wano-native-full.apk || { echo "INSTALL FAILED" > smoke/result.txt; exit 1; }
adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION
adb shell cmd uimode night yes
adb shell cmd location set-location-enabled true; adb shell settings put secure location_mode 3; adb emu geo fix 32.5825 0.3476
adb logcat -c
adb shell am start -n $P/africa.wano.nativeapp.MainActivity
sleep 60; shot 01_landing
for k in 1 2 3 4; do adb emu geo fix 32.5825 0.3476; sleep 8; done; shot 02_landing_located
# scroll the landing, open a hub card, a category, then a business
for k in 1 2 3; do adb shell input swipe 540 1900 540 1000 300; sleep 2; done; shot 03_scrolled
adb shell input tap 540 1500; sleep 8; shot 04_after_tap
adb shell input tap 540 1200; sleep 8; shot 05_after_tap2
adb shell am force-stop $P; sleep 1; adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_open https://wano-preview.wanoapp.workers.dev/hub-food-groceries/; sleep 22; shot 05b_category; adb shell input swipe 540 1700 540 700 400; sleep 2; shot 05c_category_scrolled; adb shell input keyevent KEYCODE_BACK; sleep 2
for spec in "0 est 10_tk_price" "0 hire 11_tk_hire" "1 quote 12_tk_quote" "1 wvault 13_tk_vault" "1 cut 14_tk_cut" "2 wsteel 15_tk_weight" "2 heat 16_tk_heat" "1 jobs 17_tk_jobs"; do
  set -- $spec; adb shell am force-stop $P; sleep 1
  adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit fabrication --ei wano_tkrole $1 -e wano_tool $2; sleep 9; shot $3
done
adb shell am force-stop $P; sleep 1; adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit fabrication --ei wano_tkrole 1; sleep 9; shot 18_tk_workshop_home
for spec in "0 concmix 20_c_mix" "0 permits 21_c_permits" "2 vdrop 22_c_vdrop" "3 invoice 23_c_invoice"; do
  set -- $spec; adb shell am force-stop $P; sleep 1
  adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit construction --ei wano_tkrole $1 -e wano_tool $2; sleep 9; shot $3
done
adb shell am force-stop $P; sleep 1; adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit construction --ei wano_tkrole 0; sleep 9; shot 24_c_owner_home
for spec in "0 upfront 30_re_upfront" "0 rights 31_re_rights" "1 raise 32_re_raise"; do
  set -- $spec; adb shell am force-stop $P; sleep 1
  adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit realestate --ei wano_tkrole $1 -e wano_tool $2; sleep 9; shot $3
done
for spec in "0 paint 40_hw_paint" "3 margin 41_hw_margin"; do
  set -- $spec; adb shell am force-stop $P; sleep 1
  adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_toolkit hardware --ei wano_tkrole $1 -e wano_tool $2; sleep 9; shot $3
done
# category page, light then dark: header, hero, roulette (the user's Fabrication complaints)
KEY='hub-home-construction__~H1-C04'
curl -sS -m 60 "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/pages/$KEY.light.json" -o /tmp/spec_light.json || true
python3 - <<'PY' > smoke/spec_head.txt 2>&1 || true
import json
try: sp=json.load(open('/tmp/spec_light.json'))
except Exception as e: print('no spec', e); raise SystemExit
print({k:(v if not isinstance(v,(dict,list)) else type(v).__name__) for k,v in sp.items()})
def walk(n,d=0):
    if isinstance(n,dict):
        y=n.get('y'); h=n.get('h')
        if y is not None and y<470 and h and h>6 and d<9:
            tx=n.get('tx'); t=(tx.get('t','') if isinstance(tx,dict) else '')[:24]
            print('  '*d+'id=%s eid=%s x=%.0f y=%.0f w=%.0f h=%.0f fixed=%s tx=%s img=%s bgImg=%s svg=%s act=%s'%(n.get('id'),n.get('eid'),n.get('x') or 0,y,n.get('w') or 0,h,n.get('fixed'),t,bool(n.get('img')),bool(n.get('bgImg')),bool(n.get('svg')),bool(n.get('act'))))
        for c in n.get('ch',[]): walk(c,d+1)
walk(sp.get('root'))
def find(n,i):
    if isinstance(n,dict):
        if n.get('id')==i: return n
        for c in n.get('ch',[]):
            r=find(c,i)
            if r: return r
def dump(n,d=0):
    if d>3: return
    print('NODE',d,json.dumps({k:v for k,v in n.items() if k!='ch'})[:700])
    for c in n.get('ch',[]): dump(c,d+1)
h=find(sp.get('root'),22)
if h: dump(h)
root=sp.get('root')
print('ROOTCH',[ (c.get('id'),c.get('eid'),c.get('h')) for c in root.get('ch',[])][:8])
PY

# Go landing spec: which rows and pictures the compiled page really holds (GoBoda dial, pill pictures)
curl -sS -m 60 "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/pages/go__Go__go-sheet.html@m=boda.light.json" -o /tmp/spec_go.json || true
python3 - <<'PY' > smoke/spec_go.txt 2>&1 || true
import json
try: sp=json.load(open('/tmp/spec_go.json'))
except Exception as e: print('no go spec', e); raise SystemExit
def walk(n,d=0):
    if isinstance(n,dict):
        if n.get('eid') or n.get('img') or (n.get('y') is not None and 380<n.get('y')<700 and (n.get('h') or 0)>6 and d<14):
            tx=n.get('tx'); t=(tx.get('t','') if isinstance(tx,dict) else '')[:20]
            print('  '*min(d,10)+'id=%s eid=%s x=%.0f y=%.0f w=%.0f h=%.0f tx=%s img=%s'%(n.get('id'),n.get('eid'),n.get('x') or 0,n.get('y') or 0,n.get('w') or 0,n.get('h') or 0,t,n.get('img')))
        for c in n.get('ch',[]): walk(c,d+1)
walk(sp.get('root'))
PY
adb shell cmd uimode night no; sleep 2
for th in light dark; do
  adb shell am force-stop $P; sleep 1
  adb shell am start -n $P/africa.wano.nativeapp.MainActivity -e wano_open "https://wano-preview.wanoapp.workers.dev/hub-home-construction/#/H1-C04"; sleep 24; shot 50_fab_$th
  adb shell input tap 540 1330; sleep 3; shot 52_sheet_$th; adb shell input keyevent 4; sleep 2
  adb shell input swipe 850 1330 250 1330 500; sleep 2; shot 54_swiped_$th; adb shell input tap 540 1330; sleep 3; shot 53_sheet2_$th; adb shell input keyevent 4; sleep 2
  adb shell input swipe 540 1700 540 1000 400; sleep 2; shot 51_fab_${th}_scrolled
  adb shell cmd uimode night yes; sleep 2
done
adb shell am start -n $P/africa.wano.nativeapp.MainActivity; sleep 4
# Go: open, type a place
adb shell input tap 540 2150; sleep 14; shot 06_go
adb shell input tap 540 330; sleep 3; shot 06b_go_after; adb shell input text kam; sleep 12; shot 07_go_search
adb logcat -d -t 4000 > smoke/logcat.txt
adb logcat -d -s WANO:I WANOCRASH:E AndroidRuntime:E > smoke/app.txt
# ---- verdicts
alive=$(adb shell pidof $P | tr -d '\r')
[ -z "$alive" ] && { echo "HARD: app process is not running (crashed or killed)"; HARD=1; }
grep -q "FATAL EXCEPTION" smoke/logcat.txt && { echo "HARD: FATAL EXCEPTION"; grep -A12 "FATAL EXCEPTION" smoke/logcat.txt | head -30; HARD=1; }
grep -q "ANR in $P" smoke/logcat.txt && { echo "HARD: ANR"; HARD=1; }
grep -q "WANOCRASH" smoke/logcat.txt && { echo "HARD: main thread hang reported"; HARD=1; }
V=$(grep -o "village=[^ ]*.*" smoke/app.txt | tail -1); echo "location: ${V:-NO village line}"; case "$V" in ""|village=null*) SOFT="$SOFT\nlocation did not resolve a village";; esac
G=$(grep -o "geo names=[0-9]* fallback=[a-z]*" smoke/app.txt | tail -1); echo "search data: ${G:-NOT LOADED}"; case "$G" in ""|*fallback=true*) SOFT="$SOFT\nplace-search data not loaded";; esac
{ echo "hard=$HARD"; echo "location: ${V:-none}"; echo "search: ${G:-none}"; printf "soft:$SOFT\n"; } > smoke/result.txt
cat smoke/result.txt
exit $HARD

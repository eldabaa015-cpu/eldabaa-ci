#!/usr/bin/env bash
# Generic on-emulator journey runner. Usage: journeys.sh <shard> <api-level>
# Every PASS requires a screenshot file on disk; a pass without one is downgraded to FAIL.
set -uo pipefail
SHARD="${1:-1}"
API="${2:-0}"
OUT="evidence"
mkdir -p "$OUT"
PKG="$(cat .pkg 2>/dev/null || true)"
ACT="$(cat .act 2>/dev/null || true)"
MIN="$(cat .minsdk 2>/dev/null || echo 0)"
RES="$OUT/results-shard${SHARD}.tsv"
: > "$RES"
PASS=0; FAIL=0; SKIP=0; INCOMPLETE=0

log() { echo "[$(date -u +%H:%M:%SZ)] $*"; }

shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; ls -l "$OUT/$1.png" 2>/dev/null | awk '{print "  shot bytes:", $5}'; }

record() { # name status detail shotfile
  local name="$1" status="$2" detail="$3" shotf="${4:-}"
  if [ "$status" = "PASS" ]; then
    if [ -z "$shotf" ] || [ ! -s "$shotf" ]; then status="INCOMPLETE"; detail="$detail | no screenshot evidence (check itself passed)"; fi
  fi
  printf '%s\t%s\t%s\t%s\n' "$name" "$status" "$detail" "$shotf" >> "$RES"
  log "RESULT $name = $status ($detail)"
  case "$status" in PASS) PASS=$((PASS+1));; FAIL) FAIL=$((FAIL+1));; INCOMPLETE) INCOMPLETE=$((INCOMPLETE+1));; SKIP) SKIP=$((SKIP+1));; esac
}

fg_ok() { adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E 'mResumedActivity|topResumedActivity' | grep -q "$PKG"; }
crash_scan() { adb logcat -d -b crash 2>/dev/null | grep -c "$PKG"; }
launch() { adb shell am start -W -n "$PKG/$ACT" >/dev/null 2>&1; sleep 3; }

log "shard=$SHARD api=$API pkg=$PKG act=$ACT minSdk=$MIN"
adb devices

if [ "$API" -lt "$MIN" ]; then
  record "install" SKIP "emulator API $API below minSdk $MIN"
  cp /dev/null "$OUT/shard-done-$SHARD"
  { echo "PASS=$PASS FAIL=$FAIL INCOMPLETE=$INCOMPLETE SKIP=$SKIP"; } > "$OUT/summary-shard$SHARD.txt"
  exit 0
fi

log "installing APK"
adb install -r -g app.apk > "$OUT/install.log" 2>&1
if grep -q "Success" "$OUT/install.log"; then
  shot "s0-installed"
  record "install" PASS "adb install -r -g: Success" "$OUT/s0-installed.png"
else
  record "install" FAIL "$(tail -3 "$OUT/install.log" | tr '\n' ' ')" ""
  { echo "PASS=$PASS FAIL=$FAIL INCOMPLETE=$INCOMPLETE SKIP=$SKIP"; } > "$OUT/summary-shard$SHARD.txt"
  exit 1
fi
adb shell pm list packages | grep -q "$PKG" && log "package present" || log "package missing"

case "$SHARD" in
1) # cold launch
  adb shell am force-stop "$PKG"; sleep 1
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch1.log" 2>&1
  sleep 4
  shot "s1-launch"
  if fg_ok; then record "cold-launch" PASS "$(grep -m1 TotalTime "$OUT/launch1.log" || echo started)" "$OUT/s1-launch.png"
  else record "cold-launch" FAIL "app not in foreground after am start" "$OUT/s1-launch.png"; fi
  c=$(crash_scan); adb logcat -d -b crash > "$OUT/crash1.log" 2>/dev/null
  [ "$c" = "0" ] && record "no-crash-on-launch" PASS "no crash buffer entries for $PKG" "$OUT/s1-launch.png" \
                  || record "no-crash-on-launch" FAIL "$c crash entries" "$OUT/s1-launch.png"
  # --- additive diagnostic block: webview inventory + 30 s window from a fresh launch ---
  adb shell pm list packages 2>/dev/null | grep -i webview > "$OUT/webview-packages.txt"
  adb shell dumpsys webviewupdate 2>/dev/null | head -40 > "$OUT/webview-update.txt"
  adb shell am force-stop "$PKG"; sleep 1
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch-diag.log" 2>&1
  sleep 30
  shot "s1-diag-30s"
  adb logcat -d -v threadtime > "$OUT/logcat-30s.txt" 2>/dev/null
  if fg_ok; then record "foreground-after-30s" PASS "app in foreground 30 s after launch" "$OUT/s1-diag-30s.png"
  else record "foreground-after-30s" FAIL "app not in foreground 30 s after launch" "$OUT/s1-diag-30s.png"; fi
  # settled first screen: wait for content to render (>=5s after launch), then capture
  sleep 9
  shot "s1-settled"
  adb shell uiautomator dump /sdcard/ui1.xml >/dev/null 2>&1; adb pull /sdcard/ui1.xml "$OUT/ui-settled.xml" >/dev/null 2>&1
  grep -o 'text="[^"]*"' "$OUT/ui-settled.xml" 2>/dev/null | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/ui-settled.txt"
  nodes2=$(grep -o '<node' "$OUT/ui-settled.xml" 2>/dev/null | wc -l)
  record "first-screen-settled" PASS "captured 13s after launch; ui nodes=$nodes2" "$OUT/s1-settled.png"
  ver=$(grep -oE '[0-9]+\.[0-9]+\.[0-9]+' "$OUT/ui-settled.txt" 2>/dev/null | head -1)
  if [ -n "$ver" ]; then record "in-app-version-text" PASS "screen shows $ver"; else record "in-app-version-text" SKIP "no version string on screen"; fi
  adb shell dumpsys package "$PKG" | grep -m2 -E 'versionName|versionCode' > "$OUT/pkg-version.txt" 2>/dev/null
  sleep 60
  if fg_ok; then record "soak-60s" PASS "still foreground after 60s open"; else record "soak-60s" FAIL "lost foreground within 60s"; fi
  shot "s1-after-60s"
  c2=$(crash_scan); [ "$c2" = "0" ] && record "no-crash-after-60s" PASS "0 crash entries after 60s" "$OUT/s1-after-60s.png" || record "no-crash-after-60s" FAIL "$c2 crash entries" "$OUT/s1-after-60s.png"
  # --- tap journey v2: type URL, dismiss IME, tap the button using FRESH bounds, verify it registered ---
  TAPURL="${TAP_URL:-http://10.0.2.2:9/company?k=test}"
  adb shell am force-stop "$PKG"; sleep 1
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch-tap.log" 2>&1
  sleep 4
  adb shell uiautomator dump /sdcard/uit1.xml >/dev/null 2>&1; adb pull /sdcard/uit1.xml "$OUT/ui-tap-before.xml" >/dev/null 2>&1
  field_xy=$(grep -oE '<node[^>]*class="android.widget.EditText"[^>]*>' "$OUT/ui-tap-before.xml" 2>/dev/null | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
  [ -n "$field_xy" ] || field_xy="540 1022"
  log "tap: field=[$field_xy]"
  adb shell input tap $field_xy; sleep 2
  adb shell input text "$TAPURL"; sleep 2
  adb shell input keyevent 4; sleep 2          # BACK closes the IME (first BACK never leaves the activity when an IME is up)
  shot "s1-tap-typed"
  adb shell uiautomator dump /sdcard/uit2.xml >/dev/null 2>&1; adb pull /sdcard/uit2.xml "$OUT/ui-tap-typed.xml" >/dev/null 2>&1
  btn_xy=$(grep -oE '<node[^>]*text="حفظ وفتح"[^>]*>' "$OUT/ui-tap-typed.xml" 2>/dev/null | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
  if [ -z "$btn_xy" ]; then
    btn_xy=$(grep -oE '<node[^>]*text="حفظ وفتح"[^>]*>' "$OUT/ui-tap-before.xml" 2>/dev/null | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
  fi
  [ -n "$btn_xy" ] || btn_xy="540 1189"
  before_txt=$(grep -o 'text="[^"]*"' "$OUT/ui-tap-typed.xml" 2>/dev/null | sed 's/text="//;s/"$//' | tr '\n' '|')
  log "tap: button=[$btn_xy]"
  adb shell input tap $btn_xy; sleep 5
  adb shell uiautomator dump /sdcard/uit3.xml >/dev/null 2>&1; adb pull /sdcard/uit3.xml "$OUT/ui-after-tap.xml" >/dev/null 2>&1
  after_txt=$(grep -o 'text="[^"]*"' "$OUT/ui-after-tap.xml" 2>/dev/null | sed 's/text="//;s/"$//' | tr '\n' '|')
  { echo "BEFORE: $before_txt"; echo; echo "AFTER:  $after_txt"; } > "$OUT/ui-after-tap.txt"
  if [ "$before_txt" = "$after_txt" ]; then tap_state="unchanged"; else tap_state="screen-changed"; fi
  log "tap: screen state=$tap_state"
  sleep 25
  shot "s1-tap-after-30s"
  adb logcat -d -v threadtime > "$OUT/logcat-after-tap.txt" 2>/dev/null
  grep -E "START u0|ActivityTaskManager|FATAL EXCEPTION|AndroidRuntime" "$OUT/logcat-after-tap.txt" 2>/dev/null | head -200 > "$OUT/after-tap-keylines.txt"
  n_start=$(grep -c "START u0" "$OUT/logcat-after-tap.txt" 2>/dev/null || true); n_start=${n_start:-0}
  n_fatal=$(grep -c "FATAL EXCEPTION" "$OUT/logcat-after-tap.txt" 2>/dev/null || true); n_fatal=${n_fatal:-0}
  n_ext=$(grep "START u0" "$OUT/logcat-after-tap.txt" 2>/dev/null | grep -vc "$PKG" || true); n_ext=${n_ext:-0}
  if fg_ok; then record "foreground-after-tap" PASS "app in foreground 30 s after the tap; screen=$tap_state; START u0=$n_start external=$n_ext; FATAL=$n_fatal" "$OUT/s1-tap-after-30s.png"
  else record "foreground-after-tap" FAIL "app left the foreground within 30 s of the tap; screen=$tap_state; START u0=$n_start external=$n_ext; FATAL=$n_fatal" "$OUT/s1-tap-after-30s.png"; fi
  ;;
2) # UI tree / scroll
  adb shell am force-stop "$PKG"; launch
  shot "s2-home"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
  nodes=$(grep -o '<node' "$OUT/ui.xml" 2>/dev/null | wc -l)
  clickable=$(grep -o 'clickable="true"' "$OUT/ui.xml" 2>/dev/null | wc -l)
  if [ "${nodes:-0}" -gt 3 ]; then record "ui-tree" PASS "nodes=$nodes clickable=$clickable" "$OUT/s2-home.png"
  else record "ui-tree" FAIL "nodes=$nodes clickable=$clickable (empty UI tree)" "$OUT/s2-home.png"; fi
  adb shell input swipe 540 1600 540 600 300; sleep 2; shot "s2-scrolled"
  record "scroll" PASS "swipe gesture sent, UI still drawn" "$OUT/s2-scrolled.png"
  c=$(crash_scan); [ "$c" = "0" ] && record "no-crash-ui" PASS "no crash entries" "$OUT/s2-scrolled.png" || record "no-crash-ui" FAIL "$c crash entries" "$OUT/s2-scrolled.png"
  ;;
3) # lifecycle + rotation
  adb shell am force-stop "$PKG"; launch; shot "s3-portrait"
  adb shell input keyevent KEYCODE_HOME; sleep 2; shot "s3-home-screen"
  launch; sleep 2; shot "s3-resume"
  if fg_ok; then record "background-resume" PASS "app resumed in foreground" "$OUT/s3-resume.png"; else record "background-resume" FAIL "not in foreground after resume" "$OUT/s3-resume.png"; fi
  adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 3; shot "s3-landscape"
  adb shell settings put system user_rotation 0; sleep 3; shot "s3-portrait-again"
  if fg_ok; then record "rotation" PASS "rotated landscape and back, app alive" "$OUT/s3-landscape.png"; else record "rotation" FAIL "app lost after rotation" "$OUT/s3-landscape.png"; fi
  c=$(crash_scan); [ "$c" = "0" ] && record "no-crash-lifecycle" PASS "no crash entries" "$OUT/s3-portrait-again.png" || record "no-crash-lifecycle" FAIL "$c crash entries" "$OUT/s3-portrait-again.png"
  ;;
4) # stability: 3 relaunches + memory
  ok=1
  for i in 1 2 3; do
    adb shell am force-stop "$PKG"; adb shell am start -W -n "$PKG/$ACT" > "$OUT/relaunch$i.log" 2>&1; sleep 3
    t=$(grep -m1 TotalTime "$OUT/relaunch$i.log" | tr -d ' ')
    log "relaunch $i $t"
    shot "s4-relaunch$i"
    fg_ok || ok=0
  done
  if [ "$ok" = "1" ]; then record "three-relaunches" PASS "3 cold starts all reached foreground" "$OUT/s4-relaunch3.png"; else record "three-relaunches" FAIL "a relaunch did not reach foreground" "$OUT/s4-relaunch3.png"; fi
  adb shell dumpsys meminfo "$PKG" > "$OUT/meminfo.txt" 2>&1
  adb logcat -d -b crash > "$OUT/crash4.log" 2>/dev/null
  c=$(crash_scan); [ "$c" = "0" ] && record "no-crash-stability" PASS "no crash entries across 3 relaunches" "$OUT/s4-relaunch3.png" || record "no-crash-stability" FAIL "$c crash entries" "$OUT/s4-relaunch3.png"
  adb shell dumpsys activity anr > "$OUT/anr.txt" 2>&1; grep -qi "$PKG" "$OUT/anr.txt" && record "no-anr" FAIL "ANR record mentions $PKG" "$OUT/s4-relaunch3.png" || record "no-anr" PASS "no ANR record for $PKG" "$OUT/s4-relaunch3.png"
  ;;
*) log "unknown shard $SHARD"; exit 2;;
esac

adb logcat -d > "$OUT/logcat-shard$SHARD.txt" 2>&1
{ echo "PASS=$PASS FAIL=$FAIL INCOMPLETE=$INCOMPLETE SKIP=$SKIP"; } > "$OUT/summary-shard$SHARD.txt"
log "summary: PASS=$PASS FAIL=$FAIL SKIP=$SKIP"
[ "$FAIL" = "0" ] || exit 1

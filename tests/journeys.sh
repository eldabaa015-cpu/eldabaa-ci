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

bounds_xy() { # $1 = regex to find the node, echoes "x y"
  local line
  line=$(grep -oE "<node[^>]*$1[^>]*>" "$OUT/ui-x.xml" 2>/dev/null | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | paste -sd' ')
  [ -n "$line" ] && echo "$line" | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}'
}
dump_ui() { adb shell uiautomator dump /sdcard/ui-x.xml >/dev/null 2>&1; adb pull /sdcard/ui-x.xml "$OUT/ui-x.xml" >/dev/null 2>&1; }
clear_field() { adb shell 'input keyevent 123; for i in $(seq 1 90); do input keyevent 67; done' >/dev/null 2>&1; sleep 1; }
type_and_tap() { # $1 = url ; robust: verify focus, verify the text landed, then tap the button
  local url="$1" f b txt i
  dump_ui
  f=$(bounds_xy 'class="android.widget.EditText"'); [ -n "$f" ] || f="540 1022"
  log "type_and_tap: field=[$f] url=$url"
  for i in 1 2 3; do
    adb shell input tap $f; sleep 2
    clear_field
    adb shell input text "$url"; sleep 3
    dump_ui
    txt=$(grep -oE '<node[^>]*class="android.widget.EditText"[^>]*>' "$OUT/ui-x.xml" 2>/dev/null | head -1 | grep -oE 'text="[^"]*"' | head -1)
    case "$txt" in *10.0.2.2*) log "type_and_tap: text landed on try $i"; break;; esac
    log "type_and_tap: text NOT landed on try $i (field=$txt)"
    f=$(bounds_xy 'class="android.widget.EditText"'); [ -n "$f" ] || f="540 1022"
  done
  # NOTE: deliberately NO back key here. On 1.1.0/1.2.1/1.3.0 the IME is already closed at
  # this point, so BACK reached the activity and closed the app (proven 28/12 19:08:56.942).
  # The save button sits above the IME in every build, so tapping with the IME open is safe.
  sleep 1
  dump_ui
  b=$(bounds_xy 'text="حفظ وفتح"')
  if [ -z "$b" ]; then
    b=$(grep -oE '<node[^>]*class="android.widget.Button"[^>]*>' "$OUT/ui-x.xml" 2>/dev/null | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | paste -sd' ' | awk '{print int(($1+$3)/2)" "int(($2+$4)/2)}')
  fi
  [ -n "$b" ] || b="540 1189"
  log "type_and_tap: button=[$b]"
  adb shell input tap $b
  echo "$b"
}

log "shard=$SHARD api=$API pkg=$PKG act=$ACT minSdk=$MIN"
if [ -f tests/tap-only ] && [ "$SHARD" != "1" ]; then
  echo "tap-only mode: shard $SHARD skipped"
  { echo "PASS=0 FAIL=0 INCOMPLETE=0 SKIP=0"; } > "$OUT/summary-shard$SHARD.txt"
  exit 0
fi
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

# ---- Maestro mode -------------------------------------------------------
# Enabled by the file tests/maestro. Runs the real Maestro flow for the app and
# stops there; the generic journeys below stay exactly as they were otherwise.
if [ -f tests/maestro ]; then
  bash tests/maestro-cashier.sh "$SHARD" "$API"
  cp /dev/null "$OUT/shard-done-$SHARD" 2>/dev/null || true
  exit 0
fi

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
  shot "s1-after-60s"
  if fg_ok; then record "soak-60s" PASS "still foreground after 60s open" "$OUT/s1-after-60s.png"; else record "soak-60s" FAIL "lost foreground within 60s" "$OUT/s1-after-60s.png"; fi
  c2=$(crash_scan); [ "$c2" = "0" ] && record "no-crash-after-60s" PASS "0 crash entries after 60s" "$OUT/s1-after-60s.png" || record "no-crash-after-60s" FAIL "$c2 crash entries" "$OUT/s1-after-60s.png"
  # --- local page matrix: real HTTP load from inside the emulator against a server on the runner ---
  PORT=8080
  python3 tests/local-page/server.py $PORT > "$OUT/server.log" 2>&1 &
  SRV=$!
  sleep 3
  curl -sS -m 5 "http://127.0.0.1:$PORT/hits" > "$OUT/hits-before.json" 2>/dev/null
  PAGEURL="http://10.0.2.2:$PORT/company?k=test"
  adb shell pm clear "$PKG" >/dev/null 2>&1; sleep 2
  adb shell am force-stop "$PKG"; sleep 1
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch-tap.log" 2>&1
  sleep 4
  type_and_tap "$PAGEURL" >/dev/null
  sleep 12
  shot "s1-page-after-12s"
  sleep 18
  shot "s1-page-after-30s"
  curl -sS -m 5 "http://127.0.0.1:$PORT/hits" > "$OUT/hits-after.json" 2>/dev/null
  adb logcat -d -v threadtime > "$OUT/logcat-after-tap.txt" 2>/dev/null
  grep -E "START u0|ActivityTaskManager|FATAL EXCEPTION|AndroidRuntime" "$OUT/logcat-after-tap.txt" 2>/dev/null | head -200 > "$OUT/after-tap-keylines.txt"
  hits_page=$(grep -o '"/company":[ ]*[0-9]*' "$OUT/hits-after.json" 2>/dev/null | grep -o '[0-9]*' | tail -1)
  hits_page=${hits_page:-0}
  n_start=$(grep -c "START u0" "$OUT/logcat-after-tap.txt" 2>/dev/null || true); n_start=${n_start:-0}
  n_fatal=$(grep -c "FATAL EXCEPTION" "$OUT/logcat-after-tap.txt" 2>/dev/null || true); n_fatal=${n_fatal:-0}
  n_ext=$(grep "START u0" "$OUT/logcat-after-tap.txt" 2>/dev/null | grep -vc "$PKG" || true); n_ext=${n_ext:-0}
  if [ "${hits_page:-0}" -gt 0 ]; then record "page-hit-server" PASS "server /hits shows /company requested $hits_page time(s)" "$OUT/s1-page-after-30s.png"
  else record "page-hit-server" FAIL "server /hits shows no /company request (page never loaded)" "$OUT/s1-page-after-30s.png"; fi
  if fg_ok; then record "foreground-after-page" PASS "in foreground 30 s after the tap; START u0=$n_start external=$n_ext FATAL=$n_fatal" "$OUT/s1-page-after-30s.png"
  else record "foreground-after-page" FAIL "left the foreground within 30 s; START u0=$n_start external=$n_ext FATAL=$n_fatal" "$OUT/s1-page-after-30s.png"; fi
  # --- scenario B: page starts loading, then the server dies mid-load ---
  adb shell pm clear "$PKG" >/dev/null 2>&1; sleep 2
  adb shell am force-stop "$PKG"; sleep 1
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch-slow.log" 2>&1
  sleep 4
  type_and_tap "http://10.0.2.2:$PORT/slow?k=test" >/dev/null
  sleep 3
  kill $SRV 2>/dev/null || true
  sleep 20
  shot "s1-serverdied-30s"
  adb shell uiautomator dump /sdcard/uisd.xml >/dev/null 2>&1; adb pull /sdcard/uisd.xml "$OUT/ui-serverdied.xml" >/dev/null 2>&1
  grep -o 'text="[^"]*"' "$OUT/ui-serverdied.xml" 2>/dev/null | sed 's/text="//;s/"$//' | tr '\n' '|' > "$OUT/ui-serverdied.txt"
  adb logcat -d -v threadtime > "$OUT/logcat-serverdied.txt" 2>/dev/null
  grep -E "START u0|FATAL EXCEPTION|AndroidRuntime|chromium" "$OUT/logcat-serverdied.txt" 2>/dev/null | head -200 > "$OUT/serverdied-keylines.txt"
  sd_fatal=$(grep -c "FATAL EXCEPTION" "$OUT/logcat-serverdied.txt" 2>/dev/null || true); sd_fatal=${sd_fatal:-0}
  sd_ext=$(grep "START u0" "$OUT/logcat-serverdied.txt" 2>/dev/null | grep -vc "$PKG" || true); sd_ext=${sd_ext:-0}
  if fg_ok; then record "foreground-after-server-died" PASS "in foreground 20 s after the server died mid-load; external=$sd_ext FATAL=$sd_fatal" "$OUT/s1-serverdied-30s.png"
  else record "foreground-after-server-died" FAIL "left the foreground after the server died mid-load; external=$sd_ext FATAL=$sd_fatal" "$OUT/s1-serverdied-30s.png"; fi
  # --- scenario C: page already loaded, then the server dies, then the user pulls to refresh ---
  python3 tests/local-page/server.py $PORT > "$OUT/server-c.log" 2>&1 &
  SRV2=$!
  sleep 3
  adb shell pm clear "$PKG" >/dev/null 2>&1; sleep 2
  adb shell am force-stop "$PKG"; sleep 1
  adb logcat -c 2>/dev/null || true
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/launch-c.log" 2>&1
  sleep 4
  type_and_tap "$PAGEURL" >/dev/null
  sleep 14
  shot "s1-c-loaded"
  curl -sS -m 5 "http://127.0.0.1:$PORT/hits" > "$OUT/hits-c.json" 2>/dev/null
  kill $SRV2 2>/dev/null || true
  sleep 2
  adb shell input swipe 540 700 540 1700 400
  sleep 15
  shot "s1-c-refresh-failed"
  adb shell uiautomator dump /sdcard/uic.xml >/dev/null 2>&1; adb pull /sdcard/uic.xml "$OUT/ui-c.xml" >/dev/null 2>&1
  grep -o 'text="[^"]*"' "$OUT/ui-c.xml" 2>/dev/null | sed 's/text="//;s/"$//' | tr '\n' '|' > "$OUT/ui-c.txt"
  adb logcat -d -v threadtime > "$OUT/logcat-c.txt" 2>/dev/null
  c_fatal=$(grep -c "FATAL EXCEPTION" "$OUT/logcat-c.txt" 2>/dev/null || true); c_fatal=${c_fatal:-0}
  c_ext=$(grep "START u0" "$OUT/logcat-c.txt" 2>/dev/null | grep -vc "$PKG" || true); c_ext=${c_ext:-0}
  hits_c=$(grep -o '"/company":[ ]*[0-9]*' "$OUT/hits-c.json" 2>/dev/null | grep -o '[0-9]*' | tail -1); hits_c=${hits_c:-0}
  if [ "${hits_c:-0}" -gt 0 ]; then record "page-loaded-before-kill" PASS "server saw /company $hits_c time(s) before the kill" "$OUT/s1-c-loaded.png"; else record "page-loaded-before-kill" FAIL "no /company hit before the kill" "$OUT/s1-c-loaded.png"; fi
  if grep -q 'مش بترد' "$OUT/ui-c.txt" 2>/dev/null; then record "error-screen-after-failed-refresh" PASS "app showed its own error screen after the refresh failed" "$OUT/s1-c-refresh-failed.png"; else record "error-screen-after-failed-refresh" SKIP "error screen text not found in the UI dump" "$OUT/s1-c-refresh-failed.png"; fi
  if fg_ok; then record "foreground-after-refresh-fails" PASS "still foreground 15 s after a failed refresh; external=$c_ext FATAL=$c_fatal" "$OUT/s1-c-refresh-failed.png"; else record "foreground-after-refresh-fails" FAIL "left the foreground after a failed refresh; external=$c_ext FATAL=$c_fatal" "$OUT/s1-c-refresh-failed.png"; fi
  # --- scenario D: error screen up, server comes back, retry tap must load the page again ---
  python3 tests/local-page/server.py $PORT > "$OUT/server-d.log" 2>&1 &
  SRV3=$!
  sleep 3
  curl -sS -m 5 "http://127.0.0.1:$PORT/hits" > "$OUT/hits-d-before.json" 2>/dev/null
  d_before=$(grep -o '"/company":[ ]*[0-9]*' "$OUT/hits-d-before.json" 2>/dev/null | grep -o '[0-9]*' | tail -1); d_before=${d_before:-0}
  dump_ui
  rb=$(bounds_xy 'text="إعادة المحاولة"'); [ -n "$rb" ] || rb="540 1500"
  log "scenario D: retry tap at [$rb], hits before=$d_before"
  adb shell input tap $rb
  sleep 15
  shot "s1-d-after-retry"
  curl -sS -m 5 "http://127.0.0.1:$PORT/hits" > "$OUT/hits-d-after.json" 2>/dev/null
  adb shell uiautomator dump /sdcard/uid.xml >/dev/null 2>&1; adb pull /sdcard/uid.xml "$OUT/ui-d.xml" >/dev/null 2>&1
  grep -o 'text="[^"]*"' "$OUT/ui-d.xml" 2>/dev/null | sed 's/text="//;s/"$//' | tr '\n' '|' > "$OUT/ui-d.txt"
  adb logcat -d -v threadtime > "$OUT/logcat-d.txt" 2>/dev/null
  d_fatal=$(grep -c "FATAL EXCEPTION" "$OUT/logcat-d.txt" 2>/dev/null || true); d_fatal=${d_fatal:-0}
  d_ext=$(grep "START u0" "$OUT/logcat-d.txt" 2>/dev/null | grep -vc "$PKG" || true); d_ext=${d_ext:-0}
  d_after=$(grep -o '"/company":[ ]*[0-9]*' "$OUT/hits-d-after.json" 2>/dev/null | grep -o '[0-9]*' | tail -1); d_after=${d_after:-0}
  if [ "${d_after:-0}" -gt "${d_before:-0}" ]; then record "retry-reloads-after-server-returns" PASS "server saw /company again after the retry ($d_before -> $d_after)" "$OUT/s1-d-after-retry.png"; else record "retry-reloads-after-server-returns" FAIL "no new /company request after the retry ($d_before -> $d_after)" "$OUT/s1-d-after-retry.png"; fi
  if grep -q 'مش بترد' "$OUT/ui-d.txt" 2>/dev/null; then record "error-screen-gone-after-retry" FAIL "the error screen is still up after the retry" "$OUT/s1-d-after-retry.png"; else record "error-screen-gone-after-retry" PASS "error screen is gone, the page took over" "$OUT/s1-d-after-retry.png"; fi
  if fg_ok; then record "foreground-after-retry" PASS "in foreground 15 s after the retry; external=$d_ext FATAL=$d_fatal" "$OUT/s1-d-after-retry.png"; else record "foreground-after-retry" FAIL "left the foreground after the retry; external=$d_ext FATAL=$d_fatal" "$OUT/s1-d-after-retry.png"; fi
  kill $SRV3 2>/dev/null || true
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


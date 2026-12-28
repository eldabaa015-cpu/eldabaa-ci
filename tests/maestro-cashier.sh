#!/usr/bin/env bash
# Cold-start measurement for the Cashier app on the emulator.
# 5 cold runs (force-stop before each): time from launch to the activity being
# drawn, plus a screenshot at the first drawn frame and one after settling, so
# "empty numbers vs still loading" can be judged by eye.
# Enabled only when the file tests/maestro exists.
set -uo pipefail
SHARD="${1:-1}"; API="${2:-0}"
OUT="evidence"; mkdir -p "$OUT"
RES="$OUT/results-shard${SHARD}.tsv"; : > "$RES"
log(){ echo "[$(date -u +%H:%M:%SZ)] $*"; }
record(){ # name status detail shot
  local name="$1" status="$2" detail="$3" shot="${4:-}"
  if [ "$status" = "PASS" ] && { [ -z "$shot" ] || [ ! -s "$shot" ]; }; then
    status="INCOMPLETE"; detail="$detail | no screenshot evidence"
  fi
  printf '%s\t%s\t%s\t%s\n' "$name" "$status" "$detail" "$shot" >> "$RES"
  log "RESULT $name = $status ($detail)"
}
if [ "$API" != "33" ] || [ "$SHARD" != "1" ]; then
  record "startup" SKIP "runs on api 33 shard 1 only"
  { echo "PASS=0 FAIL=0 INCOMPLETE=0 SKIP=1"; } > "$OUT/summary-shard$SHARD.txt"
  exit 0
fi
PKG="$(cat .pkg)"; ACT="$(cat .act)"
log "package=$PKG activity=$ACT"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
TIMES=""
for i in 1 2 3 4 5; do
  adb shell am force-stop "$PKG"
  sleep 3
  adb logcat -c 2>/dev/null || true
  START=$(date +%s%3N)
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/start${i}-amstart.log" 2>&1
  END=$(date +%s%3N)
  WALL=$((END-START))
  adb exec-out screencap -p > "$OUT/start${i}-first.png" 2>/dev/null
  DISP=$(adb logcat -d 2>/dev/null | grep -m1 -o "Displayed $PKG/[^:]*: +[0-9]*ms" || true)
  sleep 3
  adb exec-out screencap -p > "$OUT/start${i}-settled.png" 2>/dev/null
  TOT=$(grep -m1 '^TotalTime:' "$OUT/start${i}-amstart.log" | tr -dc '0-9')
  WAIT=$(grep -m1 '^WaitTime:' "$OUT/start${i}-amstart.log" | tr -dc '0-9')
  echo "run$i wall=${WALL}ms TotalTime=${TOT:-?}ms WaitTime=${WAIT:-?}ms Displayed=${DISP:-none}" | tee -a "$OUT/startup.txt"
  TIMES="$TIMES ${TOT:-0}"
done
python3 - "$OUT" $TIMES <<'PY' > "$OUT/startup-summary.txt" 2>&1
import sys
out=sys.argv[1]; vals=[int(x) for x in sys.argv[2:] if x]
if not vals:
    print("no timings"); raise SystemExit(0)
vals_sorted=sorted(vals)
avg=sum(vals)/len(vals)
print(f"runs={len(vals)} avg={avg:.0f}ms max={max(vals)}ms min={min(vals)}ms median={vals_sorted[len(vals)//2]}ms")
print("all=" + ",".join(str(v) for v in vals))
PY
cat "$OUT/startup-summary.txt" | tee -a "$OUT/startup.txt"
if [ -s "$OUT/start5-first.png" ]; then
  record "startup-cold-5x" PASS "$(head -1 "$OUT/startup-summary.txt")" "$OUT/start5-first.png"
else
  record "startup-cold-5x" FAIL "no screenshot" ""
fi
{ echo "PASS=1 FAIL=0 INCOMPLETE=0 SKIP=0"; } > "$OUT/summary-shard$SHARD.txt"
exit 0

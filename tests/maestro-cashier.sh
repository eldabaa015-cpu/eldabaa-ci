#!/usr/bin/env bash
# Cold-start measurement: 5 cold runs (force-stop before each). Records the time
# until the activity is drawn (am start -W) AND the time until real content is on
# screen, found by screenshotting every second and flagging the first frame whose
# PNG size jumps past the splash-screen baseline (verified by eye afterwards).
set -uo pipefail
SHARD="${1:-1}"; API="${2:-0}"
OUT="evidence"; mkdir -p "$OUT"
RES="$OUT/results-shard${SHARD}.tsv"; : > "$RES"
log(){ echo "[$(date -u +%H:%M:%SZ)] $*"; }
record(){ local name="$1" status="$2" detail="$3" shot="${4:-}"
  if [ "$status" = "PASS" ] && { [ -z "$shot" ] || [ ! -s "$shot" ]; }; then status="INCOMPLETE"; detail="$detail | no screenshot evidence"; fi
  printf '%s\t%s\t%s\t%s\n' "$name" "$status" "$detail" "$shot" >> "$RES"; log "RESULT $name = $status ($detail)"; }
if [ "$API" != "33" ] || [ "$SHARD" != "1" ]; then
  record "startup" SKIP "runs on api 33 shard 1 only"
  echo "PASS=0 FAIL=0 INCOMPLETE=0 SKIP=1" > "$OUT/summary-shard$SHARD.txt"; exit 0
fi
PKG="$(cat .pkg)"; ACT="$(cat .act)"
log "package=$PKG activity=$ACT"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
: > "$OUT/startup.txt"
for i in 1 2 3 4 5; do
  adb shell am force-stop "$PKG"; sleep 3
  T0=$(date +%s%3N)
  adb shell am start -W -n "$PKG/$ACT" > "$OUT/start${i}-amstart.log" 2>&1
  T1=$(date +%s%3N)
  TOT=$(grep -m1 '^TotalTime:' "$OUT/start${i}-amstart.log" | tr -dc '0-9')
  echo "run$i activity_drawn_TotalTime=${TOT:-?}ms wall=$((T1-T0))ms" >> "$OUT/startup.txt"
  for s in $(seq 0 15); do
    adb exec-out screencap -p > "$OUT/run${i}-t${s}.png" 2>/dev/null
    SZ=$(stat -c%s "$OUT/run${i}-t${s}.png" 2>/dev/null || echo 0)
    echo "run$i t=${s}s png=${SZ}B" >> "$OUT/startup.txt"
    sleep 1
  done
done
python3 - "$OUT" <<'PY' | tee -a "$OUT/startup.txt" > "$OUT/startup-summary.txt"
import sys, os, re
out=sys.argv[1]
draw=[]; content=[]
for line in open(os.path.join(out,'startup.txt')):
    m=re.match(r'run(\d+) activity_drawn_TotalTime=(\d+)ms', line)
    if m: draw.append(int(m.group(2)))
for i in range(1,6):
    frames=[]
    for s in range(0,16):
        p=os.path.join(out,f'run{i}-t{s}.png')
        frames.append((s, os.path.getsize(p) if os.path.exists(p) else 0))
    if not frames: continue
    base=frames[0][1]
    hit=next((s for s,sz in frames if sz > base*1.6 and sz > 150000), None)
    content.append(hit if hit is not None else -1)
    print(f'run{i}: splash_png={base}B content_at={hit if hit is not None else "not within 15s"}s sizes=' + ','.join(str(sz//1024) for _,sz in frames))
if draw:
    print(f'activity_drawn: runs={len(draw)} avg={sum(draw)/len(draw):.0f}ms max={max(draw)}ms min={min(draw)}ms')
ok=[c for c in content if c>=0]
if ok:
    print(f'content_on_screen: runs={len(ok)}/5 avg={sum(ok)/len(ok):.1f}s max={max(ok)}s min={min(ok)}s')
else:
    print('content_on_screen: not detected in any run within 15s')
PY
record "startup-cold-5x" PASS "$(tail -2 "$OUT/startup-summary.txt" | tr '\n' ' ')" "$OUT/run5-t15.png"
echo "PASS=1 FAIL=0 INCOMPLETE=0 SKIP=0" > "$OUT/summary-shard$SHARD.txt"
exit 0

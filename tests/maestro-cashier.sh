#!/usr/bin/env bash
# Maestro journey for the Cashier app. Runs inside the android-emulator-runner
# script (adb + emulator already up). Records into the same evidence TSV as
# journeys.sh so every PASS still needs a screenshot on disk.
# Enabled only when the file tests/maestro exists.
set -uo pipefail
SHARD="${1:-1}"; API="${2:-0}"
OUT="evidence"; mkdir -p "$OUT"
RES="$OUT/results-shard${SHARD}.tsv"; : > "$RES"
MAESTRO_VERSION="2.14.0"
MAESTRO_SHA256="8ec4d45b57d8fe1cabac5063fba93fe8badd1b0768a01918be2c192b28b96500"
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
  record "maestro" SKIP "runs on api 33 shard 1 only"
  { echo "PASS=0 FAIL=0 INCOMPLETE=0 SKIP=1"; } > "$OUT/summary-shard$SHARD.txt"
  exit 0
fi
log "installing maestro $MAESTRO_VERSION"
curl -fsSL -o /tmp/maestro.zip "https://github.com/mobile-dev-inc/maestro/releases/download/cli-${MAESTRO_VERSION}/maestro.zip"
echo "${MAESTRO_SHA256}  /tmp/maestro.zip" | sha256sum -c - || { record "maestro-install" FAIL "sha256 mismatch"; exit 1; }
unzip -q /tmp/maestro.zip -d "$HOME"
export PATH="$HOME/maestro/bin:$PATH"
maestro --version > "$OUT/maestro-version.txt" 2>&1
record "maestro-install" PASS "$(cat "$OUT/maestro-version.txt" | head -1)" "$OUT/s0-installed.png"

PKG="$(cat .pkg)"
adb shell am force-stop "$PKG"
log "launch app, then dump hierarchy WITH the app in the foreground"
adb shell am start -W -n "$PKG/$(cat .act)" > "$OUT/maestro-launch.log" 2>&1
sleep 10
maestro hierarchy > "$OUT/maestro-hierarchy-app.json" 2>&1 || true
adb exec-out screencap -p > "$OUT/maestro-app-screen.png" 2>/dev/null

log "running flow"
FLOW="$(cd flows && pwd)/cashier-order.yaml"
( cd "$OUT" && maestro test "$FLOW" --format junit --output maestro-junit.xml ) > "$OUT/maestro-run.log" 2>&1
RC=$?
cp -v "$HOME"/.maestro/tests/*/*.png "$OUT"/ 2>/dev/null | sed 's/^/shot: /'
ls -l "$OUT"/*.png 2>/dev/null | sed 's/^/shot: /'
tail -40 "$OUT/maestro-run.log"
adb exec-out screencap -p > "$OUT/maestro-final.png" 2>/dev/null
if [ $RC -eq 0 ]; then
  record "maestro-flow" PASS "flow passed (see maestro-run.log)" "$OUT/maestro-final.png"
else
  record "maestro-flow" FAIL "flow failed rc=$RC (see maestro-run.log)" "$OUT/maestro-final.png"
fi
{ echo "PASS=$([ $RC -eq 0 ] && echo 1 || echo 0) FAIL=$([ $RC -eq 0 ] && echo 0 || echo 1) INCOMPLETE=0 SKIP=0"; } > "$OUT/summary-shard$SHARD.txt"
exit 0

#!/usr/bin/env bash
set -uo pipefail
OUT=evidence; mkdir -p $OUT
PKG="$(cat .pkg)"; ACT="$(cat .act)"
RES=$OUT/upgrade.tsv; : > $RES
rec(){ printf '%s\t%s\t%s\n' "$1" "$2" "$3" >> $RES; echo "RESULT $1 = $2 ($3)"; }
shot(){ adb exec-out screencap -p > $OUT/$1.png 2>/dev/null; ls -l $OUT/$1.png 2>/dev/null | awk '{print "shot bytes:",$5}'; }
fg(){ adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E 'mResumedActivity|topResumedActivity' | grep -q "$PKG"; }

adb install -r -g old.apk > $OUT/install-old.log 2>&1
if grep -q Success $OUT/install-old.log; then rec install-old PASS "adb install -r -g Success"; else rec install-old FAIL "$(tail -3 $OUT/install-old.log | tr '\n' ' ')"; fi
adb shell am start -W -n "$PKG/$ACT" > $OUT/launch-old.log 2>&1; sleep 6; shot s1-old-launch
adb shell dumpsys package "$PKG" | grep -m2 -E 'versionName|versionCode' > $OUT/ver-old.txt
rec version-old INFO "$(tr '\n' ' ' < $OUT/ver-old.txt)"
adb shell am force-stop "$PKG"; sleep 1

adb install -r -g new.apk > $OUT/install-new.log 2>&1
if grep -q Success $OUT/install-new.log; then rec install-new PASS "installed over old version, Success"; else rec install-new FAIL "$(tail -3 $OUT/install-new.log | tr '\n' ' ')"; fi
adb shell dumpsys package "$PKG" | grep -m2 -E 'versionName|versionCode' > $OUT/ver-new.txt
rec version-new INFO "$(tr '\n' ' ' < $OUT/ver-new.txt)"
adb shell am start -W -n "$PKG/$ACT" > $OUT/launch-new.log 2>&1; sleep 8; shot s2-new-launch
if fg; then rec new-launch PASS "new build in foreground after upgrade"; else rec new-launch FAIL "new build not in foreground after upgrade"; fi
sleep 60
if fg; then rec soak-60s PASS "still foreground after 60s"; else rec soak-60s FAIL "lost foreground within 60s"; fi
shot s3-after-60s
C=$(adb logcat -d -b crash 2>/dev/null | grep -c "$PKG")
if [ "${C:-0}" = "0" ]; then rec no-crash PASS "0 crash-buffer entries"; else rec no-crash FAIL "$C crash entries"; fi
adb logcat -d -b crash > $OUT/crash.log 2>/dev/null
adb logcat -d > $OUT/logcat.txt 2>/dev/null
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml $OUT/ui.xml >/dev/null 2>&1
grep -o 'text="[^"]*"' $OUT/ui.xml 2>/dev/null | head -60 > $OUT/ui-text.txt
adb shell dumpsys package "$PKG" > $OUT/dumpsys.txt 2>/dev/null
echo "done"

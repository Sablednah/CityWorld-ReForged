#!/usr/bin/env bash
# Runs the screenshot client on run/shots.txt in the save run/saves/probe (or SAVE_NAME), waits for "CWSHOTS: complete" (or MAX_MINUTES, default 120), and
# stops the client it started. JAVA_HOME must be a JDK 21. Output: client.log, pictures in run/screenshots/.
set -uo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
cd "$here"
: > client.log
DISPLAY="${DISPLAY:-:0}" ../../gradlew runClient -PquickPlay="${SAVE_NAME:-probe}" >> client.log 2>&1 &
for i in $(seq 1 $(( ${MAX_MINUTES:-120} * 12 ))); do
    sleep 5
    grep -q "CWSHOTS: complete" client.log && break
    if ! jobs %1 > /dev/null 2>&1 || ! kill -0 %1 2> /dev/null; then echo "the client ended early"; break; fi
done
sleep 3
# the game itself: the java whose working directory is this run/ (the gradle client above only launched it)
for p in $(pgrep java); do
    [ "$(readlink /proc/$p/cwd 2> /dev/null)" = "$here/run" ] && kill "$p"
done
echo "$(grep -c 'CWSHOTS: shot' client.log) shots asked for, $(ls run/screenshots/*.png 2> /dev/null | wc -l) pictures in run/screenshots; complete: $(grep -c 'CWSHOTS: complete' client.log)"

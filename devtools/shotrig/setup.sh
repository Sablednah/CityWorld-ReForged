#!/usr/bin/env bash
# Prepares run/ for the screenshot client: mods, options.txt and a world. Safe to re-run.
#   ./setup.sh <world folder> [mod jar ...]
# <world folder>: a 1.21.11 world to copy in as the save "probe" (a dev server's run/world does), or as
# SAVE_NAME. It is copied once: delete run/saves/<name> for a fresh copy. The mod jars (an add-on, a pack) go in beside CityWorld.
# CITYWORLD_JAR: the CityWorld jar to use (default: the newest cityworld-*+mc1.21.11.jar in this checkout's
# build/libs, by time: the file name's version is not bumped between releases). Nothing is built here.
# RENDER_DISTANCE: chunks (default 14).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
run="$here/run"
repo="$(cd "$here/../.." && pwd)"
save="${1:?give a world folder to copy in}"
shift

mkdir -p "$run/mods" "$run/saves" "$run/screenshots"
rm -f "$run"/mods/*.jar
cw="${CITYWORLD_JAR:-$(ls -t "$repo"/build/libs/cityworld-*+mc1.21.11.jar | head -1)}"
cp "$cw" "$run/mods/"
echo "CityWorld: $(basename "$cw") ($(date -r "$cw" '+%F %T'))"
for jar in "$@"; do
    cp "$jar" "$run/mods/"
    echo "with $(basename "$jar")"
done

# Options: no first-launch accessibility screen, no pause when the window loses focus (no tick would run), every
# sound off (the window plays through the speakers of whoever is at the machine).
opts="$run/options.txt"
set_opt() { # key value: replace the line or add it
    if [ -f "$opts" ] && grep -q "^$1:" "$opts"; then
        sed -i "s|^$1:.*|$1:$2|" "$opts"
    else
        echo "$1:$2" >> "$opts"
    fi
}
set_opt onboardAccessibility false
set_opt pauseOnLostFocus false
set_opt skipMultiplayerWarning true
set_opt joinedFirstServer true
set_opt tutorialStep none
set_opt narrator 0
set_opt realmsNotifications false
set_opt renderDistance "${RENDER_DISTANCE:-14}"
set_opt simulationDistance 5
set_opt fov 0.0
set_opt bobView false
set_opt fovEffectScale 0.0
for c in master music record weather block hostile neutral player ambient voice ui; do
    set_opt "soundCategory_$c" 0.0
done
echo "options.txt written (render distance ${RENDER_DISTANCE:-14})"

name="${SAVE_NAME:-probe}"
if [ ! -d "$run/saves/$name" ]; then
    cp -r "$save" "$run/saves/$name"
    rm -f "$run/saves/$name/session.lock"
    echo "world copied from $save"
else
    echo "world: run/saves/$name already there"
fi

#!/bin/bash
# A chunk probe on a REAL NeoForge dedicated server (an installed one, not the dev runtime), for "does the jar we
# ship run for real on this line": the built jar from build/libs, the loader version a player's instance has, and
# whatever mods are given. The NeoForge twin of scripts/forge120-probe.sh.
#
#   scripts/neoforge-probe.sh <server dir> <neoforge version> <jdk21|jdk25> <cityworld jar> "<probe -D options>" [mod jar...]
#   e.g. scripts/neoforge-probe.sh /tmp/neo263 26.3.0.58-beta jdk25 ../CityWorld-ReForged-worktrees/mc26.3/build/libs/cityworld-7.5.1+mc26.3.jar \
#          "-Dcityworld.probe=0,0 -Dcityworld.probe.radius=6 -Dcityworld.diagnostics=true" /abs/path/valhelsia_core.jar ...
#
# The first run installs that NeoForge into <server dir> (Mojang's server jar and the libraries are downloaded by
# the installer). Each run replaces <server dir>/mods with the jars given (ABSOLUTE paths: the script changes
# directory), deletes the world, starts the server with the options in JAVA_TOOL_OPTIONS on seed 8675309, waits
# for "PROBE complete", and kills the server's process group. The world is left in <server dir>/world for
# scripts/region_tally.py (26.x keeps the overworld's regions under world/dimensions/minecraft/overworld/region).
# Set CITYWORLD_PROBE_LEVEL_TYPE (default cityworld\:city) and CITYWORLD_PROBE_PORT (default 25611) to change those.
# Set CITYWORLD_PROBE_WORLD to a folder with a save's level.dat (26.x: and data/minecraft/world_gen_settings.dat)
# to generate THAT world (its seed and its Customize settings) and not a fresh one.
set -u
dir=$1; neo=$2; jdk=$3; jar=$4; opts=$5; shift 5
here=$(cd "$(dirname "$0")/.." && pwd)
java=$here/tools/$jdk/bin/java
mkdir -p "$dir"
cd "$dir" || exit 1
if [ ! -f "libraries/net/neoforged/neoforge/$neo/unix_args.txt" ]; then
  curl -sf -o installer.jar "https://maven.neoforged.net/releases/net/neoforged/neoforge/$neo/neoforge-$neo-installer.jar" \
    || { echo "no installer for NeoForge $neo"; exit 1; }
  "$java" -jar installer.jar --install-server . > install.log 2>&1 \
    || "$java" -jar installer.jar --installServer > install.log 2>&1 || { tail install.log; exit 1; }
  echo "eula=true" > eula.txt
  echo "-Xmx4G" >> user_jvm_args.txt
fi
printf 'level-type=%s\nlevel-seed=8675309\nserver-port=%s\nonline-mode=false\nmax-tick-time=-1\nspawn-protection=0\n' \
  "${CITYWORLD_PROBE_LEVEL_TYPE:-cityworld\\:city}" "${CITYWORLD_PROBE_PORT:-25611}" > server.properties
rm -rf mods world logs/latest.log
mkdir mods
# a player's world, to probe where they stood: a folder holding their save's level.dat (and on 26.x its
# data/minecraft/world_gen_settings.dat, where the world's settings live), copied in as the new world
[ -n "${CITYWORLD_PROBE_WORLD:-}" ] && { mkdir world; cp -r "$CITYWORLD_PROBE_WORLD"/. world/; }
cp "$jar" mods/
for m in "$@"; do cp "$m" mods/; done
export JAVA_TOOL_OPTIONS="$opts"
setsid "$java" @user_jvm_args.txt @libraries/net/neoforged/neoforge/$neo/unix_args.txt nogui > console.txt 2>&1 < /dev/null &
pid=$!
for i in $(seq 1 360); do
  sleep 5
  grep -q "PROBE complete" logs/latest.log 2>/dev/null && break
  kill -0 $pid 2>/dev/null || break
done
kill -- -$pid 2>/dev/null; sleep 10; kill -9 -- -$pid 2>/dev/null
grep -q "PROBE complete" logs/latest.log 2>/dev/null && echo "probe complete: $dir/world" || { echo "no PROBE complete line: read $dir/logs/latest.log and $dir/console.txt"; exit 1; }
echo "FAILED lines: $(grep -c FAILED logs/latest.log)"

#!/bin/bash
# A chunk probe on a REAL Forge 1.20.1 dedicated server, for mods whose jars carry SRG-named mixins (Architectury,
# and so Yuushya Townscape; Cataclysm; most code mods), which cannot apply in the named dev runtime of the
# mc1.20.1 worktree ("@Shadow field f_31946_ was not located").
#
#   scripts/forge120-probe.sh <server dir> <cityworld 1.20.1 jar from build/libs> "<probe -D options>" [mod jar...]
#   e.g. scripts/forge120-probe.sh /tmp/forge120 ../CityWorld-ReForged-worktrees/mc1.20.1/build/libs/cityworld-7.4.0+mc1.20.1.jar \
#          "-Dcityworld.probe=0,0 -Dcityworld.probe.radius=8" yuushya-1.20.1-forge-2.3.0.jar architectury-9.2.14-forge.jar
#
# The first run installs Forge 47.4.10 into <server dir> (Mojang's server jar and the libraries are downloaded by
# the installer). Each run replaces <server dir>/mods with the jars given, deletes the world, starts the server
# with the options in JAVA_TOOL_OPTIONS on seed 8675309, waits for "PROBE complete", and kills the server's
# process group. The world is left in <server dir>/world/region for scripts/region_tally.py. Ship-jar rule: give
# it build/libs (reobfuscated), never build/devlibs.
set -u
dir=$1; jar=$2; opts=$3; shift 3
here=$(cd "$(dirname "$0")/.." && pwd)
java=$here/tools/jdk17/bin/java
forge=1.20.1-47.4.10
mkdir -p "$dir"
cd "$dir" || exit 1
if [ ! -f "libraries/net/minecraftforge/forge/$forge/unix_args.txt" ]; then
  curl -s -o installer.jar "https://maven.minecraftforge.net/net/minecraftforge/forge/$forge/forge-$forge-installer.jar"
  "$java" -jar installer.jar --installServer > install.log 2>&1 || { tail install.log; exit 1; }
  echo "eula=true" > eula.txt
  printf 'level-type=cityworld\\:city\nlevel-seed=8675309\nserver-port=25610\nonline-mode=false\nmax-tick-time=-1\nspawn-protection=0\n' > server.properties
  echo "-Xmx4G" >> user_jvm_args.txt
fi
rm -rf mods world logs/latest.log
mkdir mods
cp "$jar" mods/
for m in "$@"; do cp "$m" mods/; done
export JAVA_TOOL_OPTIONS="$opts"
setsid "$java" @user_jvm_args.txt @libraries/net/minecraftforge/forge/$forge/unix_args.txt nogui > console.txt 2>&1 < /dev/null &
pid=$!
for i in $(seq 1 360); do
  sleep 5
  grep -q "PROBE complete" logs/latest.log 2>/dev/null && break
  kill -0 $pid 2>/dev/null || break
done
kill -- -$pid 2>/dev/null; sleep 10; kill -9 -- -$pid 2>/dev/null
grep -q "PROBE complete" logs/latest.log && echo "probe complete: $dir/world/region" || { echo "no PROBE complete line: read $dir/logs/latest.log"; exit 1; }
echo "FAILED lines: $(grep -c FAILED logs/latest.log)"

#!/usr/bin/env bash
# Build the all vanilla structures add-on jar: packs/all-vanilla-structures/build/cityworld-all-vanilla-structures-<version>.jar
set -euo pipefail
cd "$(dirname "$0")"
version=$(grep -m1 '^version=' src/META-INF/neoforge.mods.toml | cut -d'"' -f2)
# The same jar is a Fabric mod (src/fabric.mod.json): its version must say the same, or Fabric shows another number.
fabric_version=$(python3 -I -c 'import json,sys; print(json.load(open(sys.argv[1]))["version"])' src/fabric.mod.json)
for toml in src/META-INF/mods.toml; do
    v=$(grep -m1 '^version=' "$toml" | cut -d'"' -f2)
    [ "$v" = "$version" ] || { echo "!! $toml says $v, neoforge.mods.toml $version" >&2; exit 1; }
done
[ "$fabric_version" = "$version" ] || { echo "!! fabric.mod.json says $fabric_version, neoforge.mods.toml $version" >&2; exit 1; }
mkdir -p build
out="build/cityworld-all-vanilla-structures-$version.jar"
rm -f "$out"
(cd src && zip -qrX "../$out" . -x '*.DS_Store')
cp README.md build/ 2>/dev/null || true
echo "$out"

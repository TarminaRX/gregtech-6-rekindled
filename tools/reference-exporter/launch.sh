#!/usr/bin/env bash
# Runs the compiled exporter once in a fresh folder. Used by run.sh and find-order-dependent.sh, which prepare what it needs.
# Usage: launch.sh <run folder> [hash mode]
set -euo pipefail

tool="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
run="$1"
# How Java numbers objects. The original leaves some recipe conflicts to this. Mode 3 is a plain counter, so unlike
# the default it does not vary with the machine or memory settings.
hash_mode="${2:-3}"
downloads="$tool/.cache/downloads"
java="${JAVA8_HOME:-$tool/.cache/jdk/Contents/Home}/bin/java"

# A fresh folder means default configs.
rm -rf "$run"
mkdir -p "$run/mods" "$run/config"
cp "$tool/../../old_ver/gregtech_1.7.10-6.17.07.jar" "$run/mods/"
# Forge would otherwise ask its server for the latest version.
printf 'general {\n    B:disableVersionCheck=true\n}\n' > "$run/config/forge.cfg"

# Forge has to come before the server jar, which holds older copies of some libraries.
classpath="$tool/build/exporter:$downloads/forge-universal.jar"
for library in launchwrapper asm-all lzma jopt-simple guava commons-lang3 scala-library minecraft-server; do
	classpath="$classpath:$downloads/$library.jar"
done

cd "$run"
# Fixed locale and time zone keep the output the same everywhere.
if ! "$java" -Xmx3G -XX:hashCode="$hash_mode" -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Duser.language=en -Duser.country=US -Duser.timezone=UTC \
	-Dgregexport.output="$run/output" -cp "$classpath" \
	net.minecraft.launchwrapper.Launch --tweakClass gregexport.launch.ExportTweaker > "$run/export.log" 2>&1 \
	|| [ ! -f "$run/output/SUMMARY.md" ]; then
	tail -60 "$run/export.log" >&2
	echo "The export did not finish. See $run/export.log" >&2
	exit 1
fi

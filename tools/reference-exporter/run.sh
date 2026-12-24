#!/usr/bin/env bash
# Loads the original GregTech 6.17.07 without a server and writes its data to reference/.
# Usage: tools/reference-exporter/run.sh [output folder]
set -euo pipefail

tool="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$tool/../.." && pwd)"
output="${1:-$repo/reference}"
mod="$repo/old_ver/gregtech_1.7.10-6.17.07.jar"
downloads="$tool/.cache/downloads"
build="$tool/build"
run="$tool/run"

[ -f "$mod" ] || { echo "Missing $mod" >&2; exit 1; }

echo "Checking downloads"
mkdir -p "$downloads"
libraries=""
while read -r name checksum url; do
	case "$name" in ''|'#'*) continue;; esac
	file="$downloads/$name"
	if [ ! -f "$file" ]; then
		curl --fail --silent --show-error --location --output "$file.part" "$url"
		mv "$file.part" "$file"
	fi
	[ "$(shasum -a 256 "$file" | cut -d' ' -f1)" = "$checksum" ] || { echo "Wrong checksum: $file" >&2; exit 1; }
	case "$name" in *.jar) libraries="$libraries:$file";; esac
done < "$tool/dependencies.txt"
libraries="${libraries#:}"

# The pinned JDK is for Apple Silicon. Set JAVA8_HOME to use another Java 8.
java_home="${JAVA8_HOME:-$tool/.cache/jdk/Contents/Home}"
if [ ! -x "$java_home/bin/javac" ]; then
	mkdir -p "$tool/.cache/jdk"
	tar -xzf "$downloads/zulu8.tar.gz" -C "$tool/.cache/jdk" --strip-components 1
	java_home="$(dirname "$(dirname "$(find "$tool/.cache/jdk" -type f -name javac | head -1)")")"
fi

echo "Compiling"
rm -rf "$build"
mkdir -p "$build/setup" "$build/exporter"
"$java_home/bin/javac" -nowarn -encoding UTF-8 -cp "$libraries" -d "$build/setup" "$tool"/src/setup/*.java
"$java_home/bin/java" -cp "$build/setup:$libraries" SrgJarBuilder "$build/game-srg.jar" "$downloads/forge-universal.jar" "$downloads/minecraft-server.jar"
find "$tool/src/exporter" -name '*.java' -print0 | xargs -0 \
	"$java_home/bin/javac" -nowarn -encoding UTF-8 -cp "$build/game-srg.jar:$mod:$libraries" -d "$build/exporter"

echo "Loading GregTech (log: $run/export.log)"
"$tool/launch.sh" "$run"

mkdir -p "$output"
rm -rf "$output/recipes" "$output/recipes-on-demand"
cp -R "$run/output/." "$output/"
echo "Wrote $output"

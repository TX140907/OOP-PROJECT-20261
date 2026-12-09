#!/usr/bin/env bash
set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_ROOT"

if [[ "$(uname -s)" != "Darwin" ]]; then
  echo "Run this script on macOS; jpackage cannot create a .app bundle from Windows." >&2
  exit 2
fi

if [[ -z "${JAVA_HOME:-}" ]]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 22+)"
fi
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

for tool in javac jar jpackage ditto; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "Required tool not found: $tool (install JDK 22 or newer)." >&2
    exit 2
  fi
done

BUILD_ROOT="$PROJECT_ROOT/build/macos"
CLASSES="$BUILD_ROOT/classes"
INPUT="$BUILD_ROOT/input"
OUTPUT="$BUILD_ROOT/release"
mkdir -p "$CLASSES" "$INPUT" "$OUTPUT"

find src/main/java -type f -name '*.java' -print > "$BUILD_ROOT/sources.txt"
if [[ ! -s "$BUILD_ROOT/sources.txt" ]]; then
  echo "No Java sources found in src/main/java." >&2
  exit 1
fi

rm -rf "$CLASSES" "$INPUT" "$OUTPUT/Sanbaka.app"
mkdir -p "$CLASSES" "$INPUT" "$OUTPUT"
javac -encoding UTF-8 -d "$CLASSES" @"$BUILD_ROOT/sources.txt"
jar --create --file "$INPUT/Sanbaka.jar" -C "$CLASSES" .

cp -R assets "$INPUT/assets"
for data_file in boss_config.properties floating_texts.json; do
  if [[ -f "$data_file" ]]; then
    cp "$data_file" "$INPUT/$data_file"
  fi
done

# The C++ converter uses Windows Media Foundation. macOS uses the Java fallback.
jpackage \
  --type app-image \
  --name Sanbaka \
  --app-version 1.0.0 \
  --input "$INPUT" \
  --main-jar Sanbaka.jar \
  --main-class sanbaka.SanbakaGame \
  --dest "$OUTPUT" \
  --java-options '--enable-native-access=ALL-UNNAMED' \
  --java-options '-Dsun.awt.noerasebackground=true' \
  --java-options '-Dsun.java2d.d3d=false' \
  --java-options '-Dsanbaka.perfLog=false'

ARCH="$(uname -m)"
ZIP="$PROJECT_ROOT/build/Sanbaka-macOS-$ARCH.zip"
ditto -c -k --sequesterRsrc --keepParent "$OUTPUT/Sanbaka.app" "$ZIP"
echo "Created: $ZIP"

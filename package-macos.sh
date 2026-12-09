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

for tool in javac jar jpackage ditto sips iconutil codesign; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "Required tool not found: $tool (install JDK 22 or newer)." >&2
    exit 2
  fi
done

BUILD_ROOT="$PROJECT_ROOT/build/macos"
CLASSES="$BUILD_ROOT/classes"
INPUT="$BUILD_ROOT/input"
OUTPUT="$BUILD_ROOT/release"
ICON_SOURCE="$PROJECT_ROOT/assets/avatars/sbk.png"
ICONSET="$BUILD_ROOT/Sanbaka.iconset"
ICON="$BUILD_ROOT/Sanbaka.icns"
mkdir -p "$CLASSES" "$INPUT" "$OUTPUT"

if [[ ! -f "$ICON_SOURCE" ]]; then
  echo "macOS app icon not found: $ICON_SOURCE" >&2
  exit 1
fi

find src/main/java -type f -name '*.java' -print > "$BUILD_ROOT/sources.txt"
if [[ ! -s "$BUILD_ROOT/sources.txt" ]]; then
  echo "No Java sources found in src/main/java." >&2
  exit 1
fi

rm -rf "$CLASSES" "$INPUT" "$OUTPUT/Sanbaka.app" "$ICONSET" "$ICON"
mkdir -p "$CLASSES" "$INPUT" "$OUTPUT"

# Build the multi-resolution ICNS bundle from the project's SBK avatar.
mkdir -p "$ICONSET"
sips -z 16 16 "$ICON_SOURCE" --out "$ICONSET/icon_16x16.png" >/dev/null
sips -z 32 32 "$ICON_SOURCE" --out "$ICONSET/icon_16x16@2x.png" >/dev/null
sips -z 32 32 "$ICON_SOURCE" --out "$ICONSET/icon_32x32.png" >/dev/null
sips -z 64 64 "$ICON_SOURCE" --out "$ICONSET/icon_32x32@2x.png" >/dev/null
sips -z 128 128 "$ICON_SOURCE" --out "$ICONSET/icon_128x128.png" >/dev/null
sips -z 256 256 "$ICON_SOURCE" --out "$ICONSET/icon_128x128@2x.png" >/dev/null
sips -z 256 256 "$ICON_SOURCE" --out "$ICONSET/icon_256x256.png" >/dev/null
sips -z 512 512 "$ICON_SOURCE" --out "$ICONSET/icon_256x256@2x.png" >/dev/null
sips -z 512 512 "$ICON_SOURCE" --out "$ICONSET/icon_512x512.png" >/dev/null
sips -z 1024 1024 "$ICON_SOURCE" --out "$ICONSET/icon_512x512@2x.png" >/dev/null
iconutil -c icns "$ICONSET" -o "$ICON"
javac -encoding UTF-8 -d "$CLASSES" @"$BUILD_ROOT/sources.txt"
jar --create --file "$INPUT/Sanbaka.jar" -C "$CLASSES" .

cp -R assets "$INPUT/assets"
for data_file in boss_config.properties floating_texts.json; do
  if [[ -f "$data_file" ]]; then
    cp "$data_file" "$INPUT/$data_file"
  fi
done

# Video playback uses Windows Media Foundation; macOS uses the still-image fallback.
jpackage \
  --type app-image \
  --name Sanbaka \
  --app-version 1.0.0 \
  --input "$INPUT" \
  --main-jar Sanbaka.jar \
  --main-class sanbaka.SanbakaGame \
  --icon "$ICON" \
  --dest "$OUTPUT" \
  --java-options '--enable-native-access=ALL-UNNAMED' \
  --java-options '-Dsun.awt.noerasebackground=true' \
  --java-options '-Dsun.java2d.d3d=false' \
  --java-options '-Dsanbaka.perfLog=false'

# Ad-hoc signing seals the app bundle so macOS can verify it was not altered.
# It does not identify the developer or notarize the app; users still approve it once.
codesign --force --deep --sign - "$OUTPUT/Sanbaka.app"
codesign --verify --deep --strict --verbose=2 "$OUTPUT/Sanbaka.app"

ARCH="$(uname -m)"
ZIP="$PROJECT_ROOT/build/Sanbaka-macOS-$ARCH.zip"
ditto -c -k --sequesterRsrc --keepParent "$OUTPUT/Sanbaka.app" "$ZIP"
echo "Created: $ZIP"

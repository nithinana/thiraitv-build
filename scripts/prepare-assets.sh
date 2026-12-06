#!/usr/bin/env bash
# Downloads the Thirai artwork (if not already in branding/) and generates the
# launcher icons, TV banner and loading-screen logo into app/src/main/res.
# Needs: curl + ImageMagick.  If a repo is private, just drop the PNGs into
# branding/ as icon.png, banner-icon.png and logo-white.png and re-run.
set -euo pipefail
cd "$(dirname "$0")/.."

B=branding
RES=app/src/main/res
mkdir -p "$B"

if command -v magick >/dev/null 2>&1; then IM="magick"; else IM="convert"; fi

fetch() {
  local url="$1" out="$2"
  if [ -s "$out" ]; then echo "Using existing $out"; return; fi
  echo "Downloading $out"
  curl -fsSL "$url" -o "$out" || { echo "ERROR: could not download $url - put the file at $out manually"; exit 1; }
}

fetch "https://github.com/nithinana/frontendthirai/blob/main/mobile/favicon.png?raw=true"      "$B/icon.png"
fetch "https://github.com/nithinana/frontendthirai/blob/main/static/favicon.png?raw=true"      "$B/banner-icon.png"
fetch "https://github.com/nithinana/frontendthirai/blob/main/static/thiraiwhite.png?raw=true"  "$B/logo-white.png"

# Launcher icons
for pair in mdpi:48 hdpi:72 xhdpi:96 xxhdpi:144 xxxhdpi:192; do
  d="${pair%%:*}"; s="${pair##*:}"
  mkdir -p "$RES/mipmap-$d"
  $IM "$B/icon.png" -background none -resize "${s}x${s}" -gravity center -extent "${s}x${s}" "$RES/mipmap-$d/ic_launcher.png"
done

# TV home-screen banner. If you drop your own artwork at branding/banner.png (16:9, e.g. 640x360)
# it is used as-is; otherwise a 320x180 banner is built from the icon centred on black.
mkdir -p "$RES/drawable-nodpi"
if [ -s "$B/banner.png" ]; then
  echo "Using custom banner art: $B/banner.png"
  $IM "$B/banner.png" -resize 640x360! "$RES/drawable-nodpi/banner.png"
else
  $IM -size 320x180 xc:black \( "$B/banner-icon.png" -background none -resize 120x120 \) -gravity center -composite "$RES/drawable-nodpi/banner.png"
fi

# Loading-screen logo (white wordmark on the black backdrop)
$IM "$B/logo-white.png" -resize '1200x1200>' "$RES/drawable-nodpi/thirai_logo.png"

echo "Assets ready."

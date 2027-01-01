#!/usr/bin/env bash
# Rebuilds app/src/main/res/font from the Google Fonts sources (both fonts are SIL OFL 1.1).
# Needs fonttools:  python3 -m pip install --user fonttools
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
curl -sL -o "$tmp/russo.ttf" "https://raw.githubusercontent.com/google/fonts/main/ofl/russoone/RussoOne-Regular.ttf"
curl -sL -o "$tmp/rubik.ttf" "https://raw.githubusercontent.com/google/fonts/main/ofl/rubik/Rubik%5Bwght%5D.ttf"
out=app/src/main/res/font
U="U+0000-00FF,U+0131,U+0152-0153,U+02C6,U+02DA,U+02DC,U+2000-206F,U+2074,U+20AC,U+2122,U+2190-2199,U+2212,U+2215,U+2248,U+2260,U+2264-2265,U+25A0-25FF,U+2605-2606,U+2713"
for w in 400 500 600 700; do
  python3 -m fontTools.varLib.instancer "$tmp/rubik.ttf" wght=$w -o "$tmp/rubik_$w.ttf" -q
  python3 -m fontTools.subset "$tmp/rubik_$w.ttf" --unicodes="$U" --layout-features='*' --output-file="$out/rubik_$w.ttf"
done
python3 -m fontTools.subset "$tmp/russo.ttf" --unicodes="$U" --layout-features='*' --output-file="$out/russo_one.ttf"
rm -rf "$tmp"
echo "fonts written to $out"

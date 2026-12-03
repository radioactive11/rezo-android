#!/usr/bin/env bash
# Adds Material Symbols icons (Google's Android icon set, Apache 2.0) to the app, as Android vector
# drawables, from Google's official repo at a fixed commit so everyone gets identical files.
#
#   scripts/add-icon.sh play_arrow skip_next      adds ic_play_arrow.xml and ic_skip_next.xml
#   scripts/add-icon.sh --filled favorite         adds ic_favorite_filled.xml (the solid version)
#
# Names are the ones on https://fonts.google.com/icons (lowercase with underscores). The Rounded
# style is used throughout. In Compose: Icon(painterResource(R.drawable.ic_play_arrow), "Play")
set -euo pipefail
cd "$(dirname "$0")/.."

commit=10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7
base="https://raw.githubusercontent.com/google/material-design-icons/$commit/symbols/android"
out=app/src/main/res/drawable
mkdir -p "$out"

filled=""
for name in "$@"; do
  if [[ "$name" == "--filled" ]]; then filled=1; continue; fi
  if [[ ! "$name" =~ ^[a-z0-9_]+$ ]]; then echo "Not an icon name: $name" >&2; exit 1; fi
  if [[ -n "$filled" ]]; then
    src="$base/$name/materialsymbolsrounded/${name}_fill1_24px.xml"; dest="$out/ic_${name}_filled.xml"
  else
    src="$base/$name/materialsymbolsrounded/${name}_24px.xml"; dest="$out/ic_${name}.xml"
  fi
  if curl -sSfL "$src" -o "$dest.tmp"; then
    # Drop the file's own tint (an old-style theme colour). Compose's Icon() sets the colour.
    # Only the attribute goes: it's often on the line that closes the <vector …> tag.
    sed 's/ *android:tint="[^"]*"//' "$dest.tmp" > "$dest"
    rm "$dest.tmp"
    echo "Added $dest"
  else
    rm -f "$dest.tmp"
    echo "No such icon: $name (check the name on fonts.google.com/icons)" >&2
    exit 1
  fi
done

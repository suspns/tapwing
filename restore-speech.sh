#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
dest=app/src/main/assets/speech.zip
sha=$(awk '$2=="app/src/main/assets/speech.zip" {print $1}' SHA256SUMS)
tmp=$(mktemp "$dest.XXXXXX")
trap 'rm -f "$tmp"' EXIT
cat models/speech.zip.part00 models/speech.zip.part01 > "$tmp"
printf '%s  %s\n' "$sha" "$tmp" | sha256sum -c -
mv "$tmp" "$dest"

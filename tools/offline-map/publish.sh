#!/bin/sh
# Tayyor xaritani GitHub Releases'ga qo'yadi; launcher uni map.json orqali topadi.
# Ishlatish: ./publish.sh NOMI [--dry-run]    (--dry-run faqat .work/release ni tayyorlaydi)
set -eu
cd "$(dirname "$0")"
NAME=${1:?nomi kerak}; DRY=${2:-}; TAG=offline-map; OUT=.work/release
rm -rf "$OUT"; mkdir -p "$OUT"
VERSION=$(node --no-warnings manifest.mjs "$NAME" "$OUT")
echo "Versiya $VERSION:"; cat "$OUT/map.json"
[ "$DRY" = --dry-run ] && exit 0

gh release view "$TAG" >/dev/null 2>&1 || gh release create "$TAG" --latest=false --title "Offline xarita" \
  --notes "BYD Launcher uchun xarita fayllari. © OpenStreetMap contributors, ODbL 1.0 (openstreetmap.org/copyright)."
# Avval fayllar, oxirida manifest: launcher chala relizni ko'rmaydi.
gh release upload "$TAG" "$OUT"/*.mbtiles --clobber
gh release upload "$TAG" "$OUT/map.json" --clobber
# Oxirgi ikki versiya qoladi: kimdir eskisini yuklab turgan bo'lishi mumkin.
FILES=$(gh release view "$TAG" --json assets --jq '.assets[].name' | grep -E '^offline-(light|dark)-[0-9]{4}-[0-9]{2}-[0-9]{2}\.mbtiles$')
KEEP=$(echo "$FILES" | sed -E 's/^offline-(light|dark)-(.*)\.mbtiles$/\2/' | sort -ru | head -2)
echo "$FILES" | while read -r FILE; do
  V=${FILE%.mbtiles}; V=${V#offline-*-}
  echo "$KEEP" | grep -qx "$V" || gh release delete-asset "$TAG" "$FILE" --yes
done

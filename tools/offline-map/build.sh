#!/bin/sh
# Offline xarita: OSM fayli -> vektor .mbtiles -> raster .mbtiles
# Ishlatish: ./build.sh NOMI G'ARB,JANUB,SHARQ,SHIMOL MINZOOM-MAXZOOM [light|dark|both]
# Mamlakat:  ./build.sh uzbekistan country 11-14 both   (zich joylar o'zi 17 gacha chuqurlashadi)
# Kichik hudud: ./build.sh toshkent 69.10,41.16,69.45,41.42 11-17 both
set -eu
cd "$(dirname "$0")"
NAME=${1:?nomi kerak}; BBOX=${2:?bbox kerak}; ZOOM=${3:?zoom kerak}; THEMES=${4:-light}
[ "$THEMES" = both ] && THEMES="light dark"
case "$NAME" in *[!a-z0-9-]*) echo "Nomda faqat a-z, 0-9 va - bo'lsin" >&2; exit 2;; esac
W=.work; PORT=8089; SERVER=byd-offline-map-tiles
TILEMAKER=ghcr.io/systemed/tilemaker@sha256:71f65be841445a69bae9bbb1fd30cd2809686d705d3f47682508f8a33851d51c
TILESERVER=${TILESERVER:-maptiler/tileserver-gl@sha256:927d17fd850e406a837dfb7ea9028c92ab25acc84a6a9d300a6d2c0fddd32102}
PBF=$W/uzbekistan.osm.pbf; URL=https://download.geofabrik.de/asia/uzbekistan-latest.osm.pbf
mkdir -p "$W/styles"
POLY=
if [ "$BBOX" = country ]; then
  POLY=uzbekistan.poly # Geofabrik chegarasi
  BBOX=$(node -e 'import("./area.mjs").then((a) => console.log(a.polyBounds(a.readPoly(process.argv[1])).join(",")))' "$POLY")
fi

# Har safar eng yangi OSM fayli olinadi; tarmoq bo'lmasa, oldin yuklangani ishlatiladi.
# Ulanish xatosida ham qayta urinadi: GitHub serveridan manba ba'zan birinchi urinishda ochilmaydi.
RETRY="--retry 5 --retry-delay 20 --retry-all-errors --connect-timeout 30"
md5of() { openssl dgst -md5 -r "$1" | cut -d' ' -f1; }
LATEST=$(curl -fsSL $RETRY "$URL.md5" | cut -d' ' -f1) || LATEST=
if [ -z "$LATEST" ]; then
  [ -f "$PBF" ] || { echo "OSM faylini yuklab bo'lmadi" >&2; exit 1; }
  echo "Ogohlantirish: yangi OSM tekshirilmadi, eski fayl ishlatiladi" >&2
elif [ ! -f "$PBF" ] || [ "$(md5of "$PBF")" != "$LATEST" ]; then
  curl -fL $RETRY -o "$PBF.part" "$URL"
  [ "$(md5of "$PBF.part")" = "$LATEST" ] || { echo "MD5 mos emas" >&2; exit 1; }
  mv "$PBF.part" "$PBF"
fi
VERSION=${VERSION:-$(date -u +%Y-%m-%d)}

# O'zbekcha lotin nomlar; dengiz va muzlik qatlamlari dengizsiz hududga kerak emas.
R=/usr/src/app/resources
docker run --rm --entrypoint cat "$TILEMAKER" $R/process-openmaptiles.lua | cat - uz-names.lua > "$W/process.lua"
docker run --rm --entrypoint cat "$TILEMAKER" $R/config-openmaptiles.json | node -e '
  const c = JSON.parse(require("fs").readFileSync(0, "utf8"));
  for (const k of Object.keys(c.layers)) if (c.layers[k].source) delete c.layers[k];
  process.stdout.write(JSON.stringify(c));' > "$W/config.json"

rm -f "$W/$NAME-vector.mbtiles"
docker run --rm -v "$PWD/$W:/data" --entrypoint /usr/src/app/tilemaker "$TILEMAKER" \
  --input /data/uzbekistan.osm.pbf --output "/data/$NAME-vector.mbtiles" --bbox "$BBOX" \
  --config /data/config.json --process /data/process.lua

cp style-light.json style-dark.json "$W/styles/"
cat > "$W/server.json" <<J
{"options":{"paths":{"root":"/data","styles":"styles","mbtiles":"","fonts":"/usr/src/app/node_modules/tileserver-gl-styles/fonts"},"tileMargin":128,"formatOptions":{"webp":{"quality":80}}},
 "styles":{"light":{"style":"style-light.json"},"dark":{"style":"style-dark.json"}},
 "data":{"omt":{"mbtiles":"$NAME-vector.mbtiles"}}}
J

docker rm -f "$SERVER" >/dev/null 2>&1 || true
trap 'docker rm -f "$SERVER" >/dev/null 2>&1 || true' EXIT INT TERM
docker run -d --name "$SERVER" -p "127.0.0.1:$PORT:8080" -v "$PWD/$W:/data" "$TILESERVER" --config /data/server.json >/dev/null
for i in $(seq 1 60); do curl -fs "http://127.0.0.1:$PORT/health" >/dev/null 2>&1 && break; sleep 1; done
curl -fs "http://127.0.0.1:$PORT/health" >/dev/null || { docker logs "$SERVER" | tail -20 >&2; exit 1; }

for T in $THEMES; do
  node --no-warnings render.mjs --out "$W/$NAME-$T.mbtiles" --bbox "$BBOX" --zoom "$ZOOM" \
    --style "$T" --name "$NAME-$T" ${POLY:+--poly "$POLY" --vector "$W/$NAME-vector.mbtiles"} --version "$VERSION" --base "http://127.0.0.1:$PORT"
done

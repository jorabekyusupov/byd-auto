// Qaysi plitalar kerakligini hisoblaydi: mamlakat chegarasi ichi va zich joylar uchun chuqurroq zoom.
import { readFileSync } from "node:fs";

export const column = (lon, z) => Math.floor((lon + 180) / 360 * 2 ** z);
export const row = (lat, z) => Math.floor(
  (1 - Math.asinh(Math.tan(lat * Math.PI / 180)) / Math.PI) / 2 * 2 ** z);
const lonAt = (x, z) => x / 2 ** z * 360 - 180;
const latAt = (y, z) => Math.atan(Math.sinh(Math.PI * (1 - 2 * y / 2 ** z))) * 180 / Math.PI;

export function readPoly(path) {
  const rings = [];
  let ring = null;
  for (const line of readFileSync(path, "utf8").split("\n").slice(1)) {
    const point = line.trim().split(/\s+/).map(Number);
    if (point.length === 2 && point.every(Number.isFinite)) ring.push(point);
    else if (line.trim() === "END") { if (ring) rings.push(ring); ring = null; }
    else if (line.trim()) ring = [];
  }
  if (!rings.length) throw new Error(path + ": chegara topilmadi");
  return rings;
}

export function polyBounds(rings) {
  const lon = rings.flat().map((p) => p[0]);
  const lat = rings.flat().map((p) => p[1]);
  return [Math.min(...lon), Math.min(...lat), Math.max(...lon), Math.max(...lat)];
}

// Qator bo'ylab chegara kesishmalari: har bir plitani alohida tekshirishdan ancha tez.
function spans(rings, lat) {
  const cuts = [];
  for (const ring of rings) {
    for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
      const [x1, y1] = ring[i];
      const [x2, y2] = ring[j];
      if ((y1 > lat) !== (y2 > lat)) cuts.push(x1 + (lat - y1) / (y2 - y1) * (x2 - x1));
    }
  }
  return cuts.sort((a, b) => a - b);
}

export function* countryTiles(rings, minZoom, maxZoom) {
  const [, south, , north] = polyBounds(rings);
  for (let z = minZoom; z <= maxZoom; z++) {
    for (let y = row(north, z); y <= row(south, z); y++) {
      const top = latAt(y, z);
      const bottom = latAt(y + 1, z);
      const columns = new Set();
      for (let step = 0; step <= 8; step++) {
        const cuts = spans(rings, top + (bottom - top) * step / 8);
        for (let i = 0; i + 1 < cuts.length; i += 2) {
          for (let x = column(cuts[i], z); x <= column(cuts[i + 1], z); x++) columns.add(x);
        }
      }
      for (const [lon, lat] of rings.flat()) if (row(lat, z) === y) columns.add(column(lon, z));
      for (const x of [...columns].sort((a, b) => a - b)) yield [z, x, y];
    }
  }
}

export function* boxTiles([west, south, east, north], minZoom, maxZoom) {
  for (let z = minZoom; z <= maxZoom; z++) {
    for (let x = column(west, z); x <= column(east, z); x++) {
      for (let y = row(north, z); y <= row(south, z); y++) yield [z, x, y];
    }
  }
}

// z14 vektor plitasi qancha katta bo'lsa, joy shuncha zich: har zoom uchun eng kichik hajm, bayt.
// Bundan siyrak joylarda launcher oxirgi plitani kattalashtiradi.
const DETAIL = { 15: 2000, 16: 8000, 17: 20000 };

export function* detailTiles(rings, vectorDb) {
  const size = vectorDb.prepare(
    "SELECT length(tile_data) AS n FROM tiles WHERE zoom_level = 14 AND tile_column = ? AND tile_row = ?");
  for (const [, x, y] of countryTiles(rings, 14, 14)) {
    const bytes = size.get(x, 2 ** 14 - 1 - y)?.n ?? 0;
    for (const [zoom, minimum] of Object.entries(DETAIL)) {
      if (bytes < minimum) continue;
      const z = Number(zoom);
      const side = 2 ** (z - 14);
      for (let i = 0; i < side * side; i++) yield [z, x * side + i % side, y * side + Math.floor(i / side)];
    }
  }
}

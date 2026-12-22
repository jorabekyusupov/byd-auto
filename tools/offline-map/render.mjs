// Lokal TileServer GL chizgan plitalarni raster .mbtiles fayliga yig'adi.
// Ishlatish: node render.mjs --out F --bbox W,S,E,N --zoom 11-17 --style launcher [--name N] [--base URL]
import { DatabaseSync } from "node:sqlite";
import { createHash } from "node:crypto";
import { existsSync, renameSync, rmSync, statSync } from "node:fs";
import { parseArgs } from "node:util";
import { boxTiles, countryTiles, detailTiles, readPoly } from "./area.mjs";

const { values: args } = parseArgs({
  options: {
    out: { type: "string" },
    bbox: { type: "string" },
    poly: { type: "string" }, // mamlakat chegarasi; --vector bilan birga
    vector: { type: "string" },
    zoom: { type: "string" },
    style: { type: "string", default: "launcher" },
    name: { type: "string", default: "offline" },
    base: { type: "string", default: "http://127.0.0.1:8089" },
    jobs: { type: "string", default: "8" },
    version: { type: "string", default: new Date().toISOString().slice(0, 10) },
  },
});
const bbox = (args.bbox ?? "").split(",").map(Number);
const [minZoom, maxZoom] = (args.zoom ?? "").split("-").map(Number);
if (!args.out || bbox.length !== 4 || !bbox.every(Number.isFinite)
  || !Number.isInteger(minZoom) || !Number.isInteger(maxZoom) || minZoom > maxZoom) {
  console.error("Kerak: --out F --bbox W,S,E,N --zoom MIN-MAX");
  process.exit(2);
}
if (!["127.0.0.1", "localhost"].includes(new URL(args.base).hostname)) {
  // Umumiy OSM serverlaridan ommaviy yuklash taqiqlangan.
  console.error("Plitalar faqat lokal serverdan olinadi");
  process.exit(2);
}

let tiles;
let deepest = maxZoom;
if (args.poly) {
  if (maxZoom !== 14) throw new Error("Mamlakat uchun zoom 14 da tugashi kerak");
  const rings = readPoly(args.poly);
  const vector = new DatabaseSync(args.vector, { readOnly: true });
  tiles = [...countryTiles(rings, minZoom, maxZoom), ...detailTiles(rings, vector)];
  vector.close();
  deepest = tiles.reduce((most, [z]) => Math.max(most, z), 0);
} else {
  tiles = [...boxTiles(bbox, minZoom, maxZoom)];
}
console.log(`${tiles.length} plita chiziladi`);

const part = args.out + ".part";
rmSync(part, { force: true });
const db = new DatabaseSync(part);
// Bir xil plitalar (bo'sh dala, suv) bir marta saqlanadi.
db.exec(`
  PRAGMA page_size = 32768; -- kichik plitalar zich joylashadi
  PRAGMA journal_mode = OFF;
  PRAGMA synchronous = OFF;
  CREATE TABLE metadata (name TEXT PRIMARY KEY, value TEXT);
  CREATE TABLE images (tile_id INTEGER PRIMARY KEY, tile_data BLOB NOT NULL);
  CREATE TABLE map (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_id INTEGER,
    PRIMARY KEY (zoom_level, tile_column, tile_row)) WITHOUT ROWID;
  CREATE VIEW tiles AS SELECT zoom_level, tile_column, tile_row, tile_data
    FROM map JOIN images USING (tile_id);
`);
const putImage = db.prepare("INSERT INTO images VALUES (?, ?)");
const putTile = db.prepare("INSERT INTO map VALUES (?, ?, ?, ?)");
const putMeta = db.prepare("INSERT INTO metadata VALUES (?, ?)");
for (const [name, value] of Object.entries({
  name: args.name,
  format: "webp",
  type: "baselayer",
  version: args.version,
  bounds: bbox.join(","),
  minzoom: String(minZoom),
  maxzoom: String(deepest),
  attribution: "© OpenStreetMap",
})) putMeta.run(name, value);

async function fetchTile(z, x, y) {
  const url = `${args.base}/styles/${args.style}/${z}/${x}/${y}.webp`;
  for (let attempt = 1; ; attempt++) {
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(30_000) });
      if (!response.ok) throw new Error("HTTP " + response.status);
      return Buffer.from(await response.arrayBuffer());
    } catch (error) {
      if (attempt === 3) throw new Error(`${url}: ${error.message}`);
    }
  }
}

const started = Date.now();
const perZoom = {};
const ids = new Map();
const queue = tiles[Symbol.iterator]();
let done = 0;
db.exec("BEGIN");
async function worker() {
  for (const [z, x, y] of queue) {
    const data = await fetchTile(z, x, y);
    const hash = createHash("md5").update(data).digest("hex");
    let id = ids.get(hash);
    if (!id) {
      id = ids.size + 1;
      ids.set(hash, id);
      putImage.run(id, data);
    }
    putTile.run(z, x, 2 ** z - 1 - y, id); // MBTiles'da y teskari (TMS)
    const stat = perZoom[z] ??= { plita: 0, KB: 0 };
    stat.plita++;
    stat.KB += data.length / 1024;
    if (++done % 20000 === 0) console.log(`${done} plita, ${Math.round((Date.now() - started) / 1000)} s`);
  }
}
await Promise.all(Array.from({ length: Number(args.jobs) }, worker));
db.exec("COMMIT");
const unique = db.prepare("SELECT count(*) AS n FROM images").get().n;
const check = db.prepare("PRAGMA integrity_check").get().integrity_check;
db.close();
if (check !== "ok") throw new Error("SQLite tekshiruvi: " + check);
if (existsSync(args.out)) rmSync(args.out);
renameSync(part, args.out);

for (const stat of Object.values(perZoom)) stat.KB = Math.round(stat.KB);
console.table(perZoom);
console.log(`Jami ${done} plita (${unique} noyob), ${(statSync(args.out).size / 1048576).toFixed(1)} MB, `
  + `${Math.round((Date.now() - started) / 1000)} s -> ${args.out}`);

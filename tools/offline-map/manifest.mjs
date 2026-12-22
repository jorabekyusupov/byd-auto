// .mbtiles fayllarini tekshiradi, reliz nomi bilan ulaydi va map.json yozadi. Versiyani chiqaradi.
import { DatabaseSync } from "node:sqlite";
import { createHash } from "node:crypto";
import { createReadStream, linkSync, statSync, writeFileSync } from "node:fs";

const [name, out] = process.argv.slice(2);
const files = [];
for (const theme of ["light", "dark"]) {
  const path = `.work/${name}-${theme}.mbtiles`;
  const db = new DatabaseSync(path, { readOnly: true });
  const meta = Object.fromEntries(db.prepare("SELECT name, value FROM metadata").all().map((r) => [r.name, r.value]));
  const check = db.prepare("PRAGMA integrity_check").get().integrity_check;
  const { n } = db.prepare("SELECT count(*) AS n FROM map").get();
  db.close();
  if (check !== "ok" || !n || !/^\d{4}-\d{2}-\d{2}$/.test(meta.version ?? "")) throw new Error(path + " yaroqsiz");
  const hash = createHash("sha256");
  for await (const chunk of createReadStream(path)) hash.update(chunk);
  const file = `offline-${theme}-${meta.version}.mbtiles`;
  linkSync(path, `${out}/${file}`);
  files.push({ theme, version: meta.version, file, size: statSync(path).size, sha256: hash.digest("hex") });
}
if (files[0].version !== files[1].version) throw new Error("light va dark versiyasi har xil");
writeFileSync(`${out}/map.json`, JSON.stringify({ version: files[0].version, files }, null, 1) + "\n");
console.log(files[0].version);

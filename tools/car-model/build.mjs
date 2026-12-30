// Builds the launcher's car model from the Sketchfab source: splits doors, bonnet and tailgate into
// their own hinged nodes, simplifies everything but the painted body, and packs one quantised GLB.
// Run: npm install, then
//   blender --background --factory-startup --python powertrain.py -- powertrain.glb
//   node build.mjs <folder with the Sketchfab download>/scene.gltf song-plus.glb powertrain.glb
import { NodeIO } from '@gltf-transform/core';
import { ALL_EXTENSIONS } from '@gltf-transform/extensions';
import { mergeDocuments, dedup, prune, weld, flatten, join, clearNodeTransform, compactPrimitive, transformPrimitive, simplifyPrimitive, textureCompress, quantize, unpartition } from '@gltf-transform/functions';
import { MeshoptSimplifier } from 'meshoptimizer';
import sharp from 'sharp';

const [src, out, powertrain] = process.argv.slice(2);
await MeshoptSimplifier.ready;
// No meshopt or Draco compression: the head unit's WebView is Chrome 74, and plain quantised
// buffers load there without a WebAssembly decoder.
const io = new NodeIO().registerExtensions(ALL_EXTENSIONS);
const doc = await io.read(src);
const scene = doc.getRoot().listScenes()[0];

await doc.transform(dedup(), flatten());
for (const node of doc.getRoot().listNodes()) if (node.getMesh()) clearNodeTransform(node);

// Model axes: +z is the front, +y is up, +x is the car's left side. Metres.
// A hinged part takes every island of geometry whose bounding box lies inside its box.
// A door takes what starts beyond X_DOOR and reaches the door plane, or lies wholly near that plane.
const X_DOOR = 0.60, X_REACH = 0.74, X_NEAR = 0.665, B_PILLAR_Z = -0.16;
const PARTS = [
  { name: 'door_fl', x: [X_DOOR, 1.2], y: [0.30, 1.62], z: [-0.22, 1.02], hinge: [0.90, 0, 0.93] },
  { name: 'door_fr', x: [-1.2, -X_DOOR], y: [0.30, 1.62], z: [-0.22, 1.02], hinge: [-0.90, 0, 0.93] },
  { name: 'door_rl', x: [X_DOOR, 1.2], y: [0.30, 1.62], z: [-1.36, -0.10], hinge: [0.92, 0, -0.15] },
  { name: 'door_rr', x: [-1.2, -X_DOOR], y: [0.30, 1.62], z: [-1.36, -0.10], hinge: [-0.92, 0, -0.15] },
  { name: 'bonnet', x: [-0.95, 0.95], y: [0.86, 1.20], z: [0.88, 2.30], hinge: [0, 1.13, 0.95], paintOnly: true, wide: true },
  { name: 'tailgate', x: [-0.75, 0.75], y: [0.60, 1.62], z: [-2.40, -1.47], hinge: [0, 1.57, -1.52], wide: true, skin: 0.16, not: /Leather/ },
];
const inside = (b, p) => {
  if (![0, 1, 2].every(k => b.min[k] >= [p.x, p.y, p.z][k][0] && b.max[k] <= [p.x, p.y, p.z][k][1])) return false;
  if (!p.name.startsWith('door')) return true;
  const inner = Math.min(Math.abs(b.min[0]), Math.abs(b.max[0])), outer = Math.max(Math.abs(b.min[0]), Math.abs(b.max[0]));
  if (b.max[1] < 0.60 && b.min[2] < -1.05) return false; // rear wheel, brake and arch trim, which sit inside the rear door's box
  return inner > X_NEAR || outer > X_REACH;
};

// Islands: triangles joined through vertices that share a position and a normal. The source keeps
// hard creases along the panel gaps, so each panel comes out as its own island.
function islands(prim) {
  const pos = prim.getAttribute('POSITION'), nrm = prim.getAttribute('NORMAL'), idx = prim.getIndices().getArray();
  const key = new Map(), id = new Int32Array(pos.getCount()), P = [];
  for (let i = 0; i < pos.getCount(); i++) { const p = pos.getElement(i, []); P.push(p); const n = nrm ? nrm.getElement(i, []) : [0, 0, 0];
    const k = p.map(v => Math.round(v * 2000)).join(',') + '|' + n.map(v => Math.round(v * 20)).join(','); if (!key.has(k)) key.set(k, key.size); id[i] = key.get(k); }
  const par = Int32Array.from({ length: key.size }, (_, i) => i); const find = x => { while (par[x] !== x) x = par[x] = par[par[x]]; return x; };
  for (let t = 0; t < idx.length; t += 3) { const a = find(id[idx[t]]); par[find(id[idx[t + 1]])] = a; par[find(id[idx[t + 2]])] = a; }
  const comp = new Map();
  for (let t = 0; t < idx.length; t += 3) { const r = find(id[idx[t]]); let c = comp.get(r); if (!c) comp.set(r, c = { tris: [], min: [9, 9, 9], max: [-9, -9, -9] }); c.tris.push(t);
    for (let j = 0; j < 3; j++) { const p = P[idx[t + j]]; for (let k = 0; k < 3; k++) { c.min[k] = Math.min(c.min[k], p[k]); c.max[k] = Math.max(c.max[k], p[k]); } } }
  return { list: [...comp.values()], P, idx };
}

// Pass 1: the painted skin of each part, used to keep the tailgate from swallowing the boot interior.
const skin = Object.fromEntries(PARTS.map(p => [p.name, []]));
const work = [];
for (const node of doc.getRoot().listNodes()) { const mesh = node.getMesh(); if (!mesh) continue;
  for (const prim of mesh.listPrimitives()) { const isl = islands(prim), paint = prim.getMaterial()?.getName() === 'CarPaint'; work.push({ node, prim, isl, paint });
    if (paint) for (const c of isl.list) { const p = PARTS.find(p => inside(c, p) && (!p.wide || c.max[0] - c.min[0] > 0.9 || p.name === 'tailgate')); if (p) for (const t of c.tris) skin[p.name].push(isl.P[isl.idx[t]]); } } }
const near = (c, pts, r) => { const m = [0, 1, 2].map(k => (c.min[k] + c.max[k]) / 2); return pts.some(q => Math.hypot(q[0] - m[0], q[1] - m[1], q[2] - m[2]) < r); };

// Pass 2: move islands into their part.
const partNodes = Object.fromEntries(PARTS.map(p => [p.name, doc.createNode(p.name).setTranslation(p.hinge)]));
for (const n of Object.values(partNodes)) scene.addChild(n);
const moved = Object.fromEntries(PARTS.map(p => [p.name, 0]));
for (const { node, prim, isl, paint } of work) {
  const take = new Map(); const rest = [];
  const fixed = /Tires|Breaks|Atlas-02/.test(node.getName()); // wheels never belong to a door
  for (const c of isl.list) {
    const p = fixed ? null : PARTS.find(p => inside(c, p) && !p.not?.test(node.getName()) && (!p.paintOnly || paint) && (!p.wide || !paint || p.name === 'tailgate' || c.max[0] - c.min[0] > 0.9) && (!p.skin || paint || near(c, skin[p.name], p.skin)));
    if (p) { if (!take.has(p)) take.set(p, []); take.get(p).push(...c.tris); continue; }
    // Window trim and glass run along both doors of a side as one piece: cut it at the B-pillar.
    const sideSign = Math.sign(c.min[0] + c.max[0]), inner = Math.min(Math.abs(c.min[0]), Math.abs(c.max[0])), outer = Math.max(Math.abs(c.min[0]), Math.abs(c.max[0]));
    const spansDoors = !fixed && !paint && inner > X_DOOR && (inner > X_NEAR || outer > X_REACH) && c.min[1] > 1.0 && c.max[1] < 1.62 && c.min[2] > -1.36 && c.max[2] < 1.02 && c.min[2] < B_PILLAR_Z && c.max[2] > B_PILLAR_Z;
    if (!spansDoors) { rest.push(...c.tris); continue; }
    for (const t of c.tris) { const z = (isl.P[isl.idx[t]][2] + isl.P[isl.idx[t + 1]][2] + isl.P[isl.idx[t + 2]][2]) / 3;
      const door = PARTS.find(d => d.name === `door_${z > B_PILLAR_Z ? 'f' : 'r'}${sideSign > 0 ? 'l' : 'r'}`); if (!take.has(door)) take.set(door, []); take.get(door).push(t); }
  }
  if (!take.size) continue;
  const sub = (tris, name) => { const q = prim.clone(); const a = new Uint32Array(tris.length * 3); tris.forEach((t, i) => { a[3 * i] = isl.idx[t]; a[3 * i + 1] = isl.idx[t + 1]; a[3 * i + 2] = isl.idx[t + 2]; });
    q.setIndices(doc.createAccessor().setType('SCALAR').setArray(a)); compactPrimitive(q); return q; };
  for (const [p, tris] of take) { const q = sub(tris); transformPrimitive(q, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, -p.hinge[0], -p.hinge[1], -p.hinge[2], 1]);
    partNodes[p.name].addChild(doc.createNode(`${p.name}_${node.getName()}`).setMesh(doc.createMesh().addPrimitive(q))); moved[p.name] += tris.length; }
  const mesh = node.getMesh(); mesh.removePrimitive(prim); if (rest.length) mesh.addPrimitive(sub(rest));
}
console.log('triangles moved', moved);

// The parts the source lacks (battery, drive unit, inverter, 12 V battery), built by powertrain.py.
if (powertrain) {
  mergeDocuments(doc, await io.read(powertrain));
  const [, extra] = doc.getRoot().listScenes();
  for (const child of extra.listChildren()) scene.addChild(child);
  extra.dispose();
}

// How much of each material to keep. The paint stays whole: simplifying it dents the panels.
const keep = [[/^(CarPaint|PT_.*)$/, 1], [/^(glass|red_glass|Light_ON|Whilte_Emiss|mk_Led|NCF_Light|Red_Diam_N|Rim)$/, 0.7], [/^(Black_Ext|Black_S|Black_R|alum|B_Plas)$/, 0.45], [/^(chrome_1|Metal)$/, 0.3], [/^tire$/, 0.3]];
const ratioFor = name => (keep.find(([re]) => re.test(name)) ?? [0, 0.12])[1];
await doc.transform(prune(), weld());
for (const mesh of doc.getRoot().listMeshes()) for (const prim of mesh.listPrimitives()) {
  const ratio = ratioFor(prim.getMaterial()?.getName() ?? '');
  if (ratio < 1 && prim.getIndices().getCount() > 600) simplifyPrimitive(prim, { simplifier: MeshoptSimplifier, ratio, error: 0.002 });
}
// Transmission makes the renderer draw the whole scene twice; plain blended glass looks the same here.
for (const m of doc.getRoot().listMaterials()) if (m.getExtension('KHR_materials_transmission')) { m.setExtension('KHR_materials_transmission', null); m.setAlphaMode('BLEND'); const c = m.getBaseColorFactor(); m.setBaseColorFactor([c[0], c[1], c[2], Math.max(c[3], 0.35)]); }
await doc.transform(join(), prune(), textureCompress({ encoder: sharp, targetFormat: 'webp', resize: [1024, 1024], quality: 80 }), unpartition(), quantize({ quantizePosition: 14, quantizeNormal: 10, quantizeTexcoord: 12 }));
await io.write(out, doc);
let t = 0; for (const m of doc.getRoot().listMeshes()) for (const p of m.listPrimitives()) t += p.getIndices().getCount() / 3;
console.log('triangles', Math.round(t), 'nodes', doc.getRoot().listNodes().map(n => n.getName()).filter(n => PARTS.some(p => p.name === n)).join(' '));

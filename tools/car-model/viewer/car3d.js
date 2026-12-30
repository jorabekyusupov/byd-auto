// The launcher's 3D car. Bundled by `npm run viewer` into prototypes/launcher/car3d.js for the
// head unit's WebView (Chrome 74), where it shows up as window.Car3D.
import {
  ACESFilmicToneMapping, CanvasTexture, CircleGeometry, Color, DirectionalLight, Group, HemisphereLight, Mesh,
  MeshBasicMaterial, PerspectiveCamera, Plane, PlaneGeometry, PMREMGenerator, Scene, SRGBColorSpace, Vector3, WebGLRenderer,
} from "three";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import { GLTFLoader } from "three/examples/jsm/loaders/GLTFLoader.js";

// Model axes: +z is the front, +y is up, +x is the car's left side. Metres.
const HINGES = {
  door_fl: { axis: "y", open: -62 }, door_fr: { axis: "y", open: 62 },
  door_rl: { axis: "y", open: -62 }, door_rr: { axis: "y", open: 62 },
  bonnet: { axis: "x", open: -50 }, tailgate: { axis: "x", open: 72 },
};

// Side glass by door. Each pane slides down along its own slope and is cut off at the door's
// top edge, as the real one disappears into the door.
const WINDOWS = { fl: "door_fl", fr: "door_fr", rl: "door_rl", rr: "door_rr" };

// Front wheels: tyre, rim, brake and badge triangles inside this cylinder turn with the steering.
const WHEEL = { x: 0.80, y: 0.345, front: 1.405, rear: -1.335, radius: 0.40, inner: 0.62, outer: 1.05, roll: 0.345, meshes: /Tires|Breaks|Atlas-02_Rim|Black_Metal/ };
// Lane marks that run back under the car while it drives: two rows of dashes, in metres.
const ROAD = { x: 1.85, width: 0.13, dash: 1.7, gap: 3.4, reach: 5.6, count: 4, opacity: 0.5 };
// No more than this many frames a second while driving: the head unit has other work to do.
const DRIVE_FRAME_MS = 31;
// Steering wheel degrees per degree of road wheel, and how far the road wheels go.
const STEER_RATIO = 15;
const STEER_LIMIT = 36;
// Lamps: how bright each glowing material is with the lights on and off, against the model's own.
const LAMPS = { Whilte_Emiss: [2.2, 0.03], Light_ON: [1.6, 0.03] };
// Lenses that do not glow in the model: lit in this colour with the lights on.
const LENSES = { red_glass: [0xff1a10, 0.7], mk_Led: [0xffffff, 1.4] };

// The parts the diagnostic view adds, and which health section tints each.
const INNER_PARTS = {
  hv_battery: "battery", hv_battery_cover: "battery", hv_battery_cells: "battery", hv_junction: "battery",
  hv_cables: "battery", drive_unit: "motor", half_shafts: "motor", inverter: "motor", coolant_hoses: "motor",
  aux_battery: "aux",
};

// Where the page pins its labels, and the view that shows each spot best.
const ANCHORS = {
  battery: { at: [0, 0.36, -0.20], view: [70, 34, 7.0] },
  motor: { at: [-0.16, 0.50, 1.56], view: [24, 28, 6.6] },
  aux: { at: [0.50, 0.92, 1.25], view: [52, 30, 6.6] },
  tyre_fl: { at: [0.88, 0.36, 1.405], view: [62, 18, 7.0] },
  tyre_fr: { at: [-0.88, 0.36, 1.405], view: [-62, 18, 7.0] },
  tyre_rl: { at: [0.88, 0.36, -1.335], view: [118, 18, 7.0] },
  tyre_rr: { at: [-0.88, 0.36, -1.335], view: [-118, 18, 7.0] },
};

// Azimuth and elevation in degrees, distance in metres. The diagnostic view looks from higher up,
// which spreads the pins apart.
const HOME_VIEW = { car: [38, 17, 6.5], diag: [48, 31, 6.6], drive: [146, 15, 7.2] };
const TARGET = new Vector3(0, 0.72, 0);
const TONE_GLOW = { warn: [0xffa726, 0.55], danger: [0xff3b30, 0.8] };
const GHOST = { color: 0x8ea6dc, opacity: 0.11 };

function supported() {
  try {
    const canvas = document.createElement("canvas");
    return Boolean(canvas.getContext("webgl2") || canvas.getContext("webgl") || canvas.getContext("experimental-webgl"));
  } catch (unavailable) {
    return false;
  }
}

function floorTexture(dark) {
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = 256;
  const context = canvas.getContext("2d");
  const fade = context.createRadialGradient(128, 128, 0, 128, 128, 128);
  // A black car needs a lit floor under it to read on a dark panel; on a light one, a shadow.
  fade.addColorStop(0, dark ? "rgba(196,214,255,0.34)" : "rgba(20,28,48,0.34)");
  fade.addColorStop(0.55, dark ? "rgba(150,176,235,0.12)" : "rgba(20,28,48,0.12)");
  fade.addColorStop(1, "rgba(0,0,0,0)");
  context.fillStyle = fade;
  context.fillRect(0, 0, 256, 256);
  return new CanvasTexture(canvas);
}

function create(canvas, options) {
  const settings = Object.assign({ model: "assets/song-plus.glb", paint: "#0b0b0d", maxPixelRatio: 1.5 }, options);
  const renderer = new WebGLRenderer({ canvas, antialias: true, alpha: true, powerPreference: "high-performance" });
  renderer.setClearColor(0x000000, 0);
  renderer.outputColorSpace = SRGBColorSpace;
  renderer.toneMapping = ACESFilmicToneMapping;
  renderer.useLegacyLights = false;
  renderer.localClippingEnabled = true;

  const scene = new Scene();
  const camera = new PerspectiveCamera(30, 1, 0.1, 60);
  scene.add(new HemisphereLight(0xffffff, 0x30343c, 0.9));
  const key = new DirectionalLight(0xffffff, 2.2);
  key.position.set(4, 7, 5);
  scene.add(key);
  try {
    const pmrem = new PMREMGenerator(renderer);
    scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
    pmrem.dispose();
  } catch (noEnvironment) {
    // The two lights above still show the car on a GPU that cannot build the reflection map.
  }

  const floor = new Mesh(new CircleGeometry(4.2, 48), new MeshBasicMaterial({ transparent: true, depthWrite: false }));
  floor.rotation.x = -Math.PI / 2;
  floor.position.y = 0.002;
  floor.scale.set(0.72, 1, 1);
  scene.add(floor);

  const state = {
    view: HOME_VIEW.car.slice(), goal: HOME_VIEW.car.slice(), fit: 1, shift: 0, shiftGoal: 0,
    hinges: {}, windows: {}, wheels: [], spinners: [], dashes: [], steer: 0, steerGoal: 0, speed: 0, speedGoal: 0, driving: false, travelled: 0, lamps: [], lenses: [], lightsOn: null, brake: false, body: [], inner: {}, paint: null, mode: "car", interactive: true,
    width: 0, height: 0, dirty: true, running: false, last: 0, loaded: false, frame: null,
  };

  function invalidate() {
    state.dirty = true;
    if (state.running) return;
    state.running = true;
    requestAnimationFrame(tick);
  }

  function setTheme(theme) {
    if (floor.material.map) floor.material.map.dispose();
    floor.material.map = floorTexture(theme !== "light");
    floor.material.needsUpdate = true;
    invalidate();
  }

  function resize() {
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    if (!width || !height || (width === state.width && height === state.height)) return;
    state.width = width;
    state.height = height;
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, settings.maxPixelRatio));
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
    // The car is long: on a narrow panel step back until its whole length fits.
    state.fit = Math.max(1, 1.5 / camera.aspect);
    invalidate();
  }

  function placeCamera() {
    const azimuth = state.view[0] * Math.PI / 180;
    const elevation = state.view[1] * Math.PI / 180;
    const distance = state.view[2] * state.fit;
    camera.position.set(
      TARGET.x + Math.sin(azimuth) * Math.cos(elevation) * distance,
      TARGET.y + Math.sin(elevation) * distance,
      TARGET.z + Math.cos(azimuth) * Math.cos(elevation) * distance);
    camera.lookAt(TARGET);
    // Slides the picture sideways so an open report does not cover the car.
    if (Math.abs(state.shift) > 0.001) camera.setViewOffset(state.width, state.height, state.shift * state.width, 0, state.width, state.height);
    else camera.clearViewOffset();
  }

  // Moves every animated value toward its goal; returns whether anything is still moving.
  function advance(dt) {
    const ease = 1 - Math.exp(-dt / 110);
    let moving = false;
    for (let i = 0; i < 3; i++) {
      let delta = state.goal[i] - state.view[i];
      if (i === 0) delta = ((delta + 540) % 360) - 180;
      if (Math.abs(delta) > 0.02) {
        state.view[i] += delta * ease;
        moving = true;
      } else {
        state.view[i] = state.goal[i];
      }
    }
    const slide = state.shiftGoal - state.shift;
    if (Math.abs(slide) > 0.001) {
      state.shift += slide * ease;
      moving = true;
    } else {
      state.shift = state.shiftGoal;
    }
    for (const name of Object.keys(state.hinges)) {
      const hinge = state.hinges[name];
      const delta = hinge.goal - hinge.angle;
      if (Math.abs(delta) > 0.05) {
        hinge.angle += delta * ease;
        moving = true;
      } else {
        hinge.angle = hinge.goal;
      }
      hinge.node.rotation[hinge.axis] = hinge.angle * Math.PI / 180;
    }
    const turn = state.steerGoal - state.steer;
    if (Math.abs(turn) > 0.05) {
      state.steer += turn * ease;
      moving = true;
    } else {
      state.steer = state.steerGoal;
    }
    for (const wheel of state.wheels) wheel.rotation.y = state.steer * Math.PI / 180;
    // Speed arrives once a second; easing fills the gaps so the wheels do not jerk.
    const gain = state.speedGoal - state.speed;
    state.speed = Math.abs(gain) > 0.02 ? state.speed + gain * (1 - Math.exp(-dt / 450)) : state.speedGoal;
    if (state.speed > 0.02) {
      const step = state.speed / 3.6 * dt / 1000;
      state.travelled += step;
      for (const spinner of state.spinners) spinner.rotation.x += step / WHEEL.roll;
      moving = true;
    }
    placeDashes();
    for (const name of Object.keys(state.windows)) {
      const pane = state.windows[name];
      const delta = pane.goal - pane.open;
      if (Math.abs(delta) > 0.002) {
        pane.open += delta * ease;
        moving = true;
      } else {
        pane.open = pane.goal;
      }
      pane.mesh.position.copy(pane.home).addScaledVector(pane.slide, pane.open);
    }
    return moving;
  }

  const projected = new Vector3();

  function project(name) {
    const anchor = ANCHORS[name];
    if (!anchor) return null;
    projected.set(anchor.at[0], anchor.at[1], anchor.at[2]).project(camera);
    return {
      x: (projected.x + 1) / 2 * state.width,
      y: (1 - projected.y) / 2 * state.height,
      visible: projected.z > -1 && projected.z < 1,
    };
  }

  function tick(now) {
    if (state.speed > 0.02 && state.last && now - state.last < DRIVE_FRAME_MS) {
      requestAnimationFrame(tick);
      return;
    }
    const dt = Math.min(64, state.last ? now - state.last : 16);
    state.last = now;
    const moving = advance(dt);
    if (state.dirty || moving) {
      state.dirty = false;
      placeCamera();
      renderer.render(scene, camera);
      if (state.frame) state.frame(project);
    }
    if (moving) {
      requestAnimationFrame(tick);
    } else {
      state.running = false;
      state.last = 0;
    }
  }

  function applyMode() {
    const xray = state.mode === "diag";
    for (const item of state.body) item.mesh.material = xray ? item.xray : item.solid;
    for (const name of Object.keys(state.inner)) state.inner[name].node.visible = xray;
    invalidate();
  }

  // A front door's glass mesh also holds the mirror's lamp cover. The pane is the part that
  // reaches the top of the mesh; it gets its own mesh so it can move alone.
  function splitPane(mesh) {
    const geometry = mesh.geometry;
    const position = geometry.attributes.position;
    const index = geometry.index;
    if (!index) return null;
    geometry.computeBoundingBox();
    const top = geometry.boundingBox.max.y;
    const count = position.count;
    const parent = Array.from({ length: count }, (_, i) => i);
    const find = (x) => { while (parent[x] !== x) x = parent[x] = parent[parent[x]]; return x; };
    const byPlace = new Map();
    for (let i = 0; i < count; i++) {
      const key = position.getX(i) + "," + position.getY(i) + "," + position.getZ(i);
      if (byPlace.has(key)) parent[find(i)] = find(byPlace.get(key));
      else byPlace.set(key, i);
    }
    for (let t = 0; t < index.count; t += 3) {
      const a = find(index.getX(t));
      parent[find(index.getX(t + 1))] = a;
      parent[find(index.getX(t + 2))] = a;
    }
    const reach = new Map();
    for (let i = 0; i < count; i++) {
      const group = find(i);
      reach.set(group, Math.max(reach.has(group) ? reach.get(group) : -Infinity, position.getY(i)));
    }
    const span = geometry.boundingBox.max.y - geometry.boundingBox.min.y;
    const paneIndex = [];
    const restIndex = [];
    for (let t = 0; t < index.count; t += 3) {
      const into = reach.get(find(index.getX(t))) > top - span * 0.05 ? paneIndex : restIndex;
      into.push(index.getX(t), index.getX(t + 1), index.getX(t + 2));
    }
    if (!paneIndex.length) return null;
    let paneMesh = mesh;
    if (restIndex.length) {
      const paneGeometry = geometry.clone();
      paneGeometry.setIndex(paneIndex);
      geometry.setIndex(restIndex);
      paneMesh = new Mesh(paneGeometry, mesh.material);
      paneMesh.position.copy(mesh.position);
      paneMesh.quaternion.copy(mesh.quaternion);
      paneMesh.scale.copy(mesh.scale);
      mesh.parent.add(paneMesh);
      paneMesh.updateMatrixWorld(true);
    }
    // The pane's lowest and highest points, in the door's own space and in the world.
    let low = null;
    let high = null;
    const point = new Vector3();
    for (const i of paneIndex) {
      point.fromBufferAttribute(position, i).applyMatrix4(paneMesh.matrix);
      if (!low || point.y < low.y) low = point.clone();
      if (!high || point.y > high.y) high = point.clone();
    }
    const belt = low.clone().applyMatrix4(paneMesh.parent.matrixWorld).y;
    paneMesh.material = paneMesh.material.clone();
    // Doors swing about a vertical axis, so this level stays right with the door open.
    paneMesh.material.clippingPlanes = [new Plane(new Vector3(0, 1, 0), -(belt + 0.004))];
    const slide = low.sub(high);
    slide.z = 0; // straight down the slope, not along the car
    return { mesh: paneMesh, home: paneMesh.position.clone(), slide, open: 0, goal: 0 };
  }

  function placeDashes() {
    const shown = state.mode === "car" ? Math.min(1, state.speed / 12) : 0;
    const period = ROAD.dash + ROAD.gap;
    for (const dash of state.dashes) {
      dash.mesh.visible = shown > 0.01;
      if (!dash.mesh.visible) continue;
      const span = period * ROAD.count;
      let z = (dash.slot * period - state.travelled) % span;
      if (z < 0) z += span;
      z -= span / 2;
      dash.mesh.position.z = z;
      const edge = Math.abs(z) / ROAD.reach;
      dash.mesh.material.opacity = ROAD.opacity * shown * Math.max(0, 1 - edge * edge);
    }
  }

  function buildRoad() {
    const shape = new PlaneGeometry(ROAD.width, ROAD.dash);
    for (const side of [1, -1]) {
      for (let slot = 0; slot < ROAD.count; slot++) {
        const mesh = new Mesh(shape, new MeshBasicMaterial({ color: 0xdfe8ff, transparent: true, opacity: 0, depthWrite: false }));
        mesh.rotation.x = -Math.PI / 2;
        mesh.position.set(ROAD.x * side, 0.004, 0);
        mesh.visible = false;
        scene.add(mesh);
        state.dashes.push({ mesh, slot });
      }
    }
  }
  buildRoad();

  // Cuts one wheel out of the meshes that hold all four. The pivot at its hub steers; the spinner
  // inside it rolls. Brake parts hang on the pivot, so the calipers do not go round with the rim.
  function splitWheel(root, side, z) {
    const pivot = new Group();
    pivot.position.set(WHEEL.x * side, WHEEL.y, z);
    root.add(pivot);
    const spinner = new Group();
    pivot.add(spinner);
    pivot.updateMatrixWorld(true);
    const point = new Vector3();
    const sources = [];
    root.traverse((mesh) => {
      if (mesh.isMesh && mesh.geometry.index && WHEEL.meshes.test(mesh.name)) sources.push(mesh);
    });
    let found = 0;
    for (const mesh of sources) {
      const position = mesh.geometry.attributes.position;
      const index = mesh.geometry.index;
      const inWheel = new Uint8Array(position.count);
      for (let i = 0; i < position.count; i++) {
        point.fromBufferAttribute(position, i).applyMatrix4(mesh.matrixWorld);
        const across = point.x * side;
        if (across > WHEEL.inner && across < WHEEL.outer
          && Math.hypot(point.y - WHEEL.y, point.z - z) < WHEEL.radius) inWheel[i] = 1;
      }
      const wheel = [];
      const rest = [];
      for (let t = 0; t < index.count; t += 3) {
        const a = index.getX(t);
        const b = index.getX(t + 1);
        const c = index.getX(t + 2);
        (inWheel[a] && inWheel[b] && inWheel[c] ? wheel : rest).push(a, b, c);
      }
      if (!wheel.length) continue;
      const wheelGeometry = mesh.geometry.clone();
      wheelGeometry.setIndex(wheel);
      mesh.geometry.setIndex(rest);
      const part = new Mesh(wheelGeometry, mesh.material);
      part.name = "wheel";
      mesh.parent.add(part);
      part.position.copy(mesh.position);
      part.quaternion.copy(mesh.quaternion);
      part.scale.copy(mesh.scale);
      part.updateMatrixWorld(true);
      (/Breaks/.test(mesh.name) ? pivot : spinner).attach(part);
      found += wheel.length;
    }
    return found ? { pivot, spinner } : null;
  }

  function applyLamps() {
    const on = state.lightsOn;
    for (const lamp of state.lamps) {
      const red = lamp.material.name === "Light_ON";
      const level = red && state.brake ? 3 : on === null ? 1 : lamp.levels[on ? 0 : 1];
      lamp.material.emissiveIntensity = lamp.base * level;
    }
    for (const lens of state.lenses) {
      const red = lens.material.name === "red_glass";
      const lit = on || (red && state.brake);
      lens.material.emissive = new Color(lit ? lens.color : 0x000000);
      lens.material.emissiveIntensity = !lit ? 0 : red && state.brake ? lens.level * 2.4 : lens.level;
    }
    invalidate();
  }

  function homeView() {
    return state.mode === "car" && state.driving ? HOME_VIEW.drive : HOME_VIEW[state.mode];
  }

  const ready = new Promise((resolve, reject) => {
    new GLTFLoader().load(settings.model, (gltf) => {
      const root = gltf.scene;
      for (const name of Object.keys(HINGES)) {
        const node = root.getObjectByName(name);
        if (node) state.hinges[name] = { node, axis: HINGES[name].axis, open: HINGES[name].open, angle: 0, goal: 0 };
      }
      const innerMeshes = new Set();
      for (const name of Object.keys(INNER_PARTS)) {
        const node = root.getObjectByName(name);
        if (!node) continue;
        const materials = [];
        node.traverse((mesh) => {
          if (!mesh.isMesh) return;
          innerMeshes.add(mesh);
          // Its own copy, so one part can glow without lighting up every part of the same metal.
          mesh.material = mesh.material.clone();
          materials.push(mesh.material);
        });
        state.inner[name] = { node, materials, section: INNER_PARTS[name] };
      }
      const windowMeshes = new Map();
      root.updateMatrixWorld(true);
      for (const side of [1, -1]) {
        const front = splitWheel(root, side, WHEEL.front);
        if (front) {
          state.wheels.push(front.pivot);
          state.spinners.push(front.spinner);
        }
        const rear = splitWheel(root, side, WHEEL.rear);
        if (rear) state.spinners.push(rear.spinner);
      }
      root.traverse((mesh) => {
        if (!mesh.isMesh) return;
        const levels = LAMPS[mesh.material.name];
        if (levels && !state.lamps.some((lamp) => lamp.material === mesh.material)) {
          state.lamps.push({ material: mesh.material, base: mesh.material.emissiveIntensity, levels });
        }
        const lens = LENSES[mesh.material.name];
        if (lens && !state.lenses.some((item) => item.material === mesh.material)) {
          state.lenses.push({ material: mesh.material, color: lens[0], level: lens[1] });
        }
      });
      for (const name of Object.keys(WINDOWS)) {
        const door = root.getObjectByName(WINDOWS[name]);
        const mesh = door && door.children.find((child) => child.isMesh && child.material.name === "glass");
        if (!mesh) continue;
        const pane = splitPane(mesh);
        if (pane) {
          state.windows[name] = pane;
          windowMeshes.set(pane.mesh, pane);
        }
      }
      const xrayByMaterial = new Map();
      root.traverse((mesh) => {
        if (!mesh.isMesh || innerMeshes.has(mesh)) return;
        const pane = windowMeshes.get(mesh);
        if (pane) {
          const ghost = new MeshBasicMaterial({ color: GHOST.color, transparent: true, opacity: GHOST.opacity, depthWrite: false });
          ghost.clippingPlanes = pane.mesh.material.clippingPlanes;
          state.body.push({ mesh, solid: mesh.material, xray: ghost });
          return;
        }
        const solid = mesh.material;
        if (solid.name === "CarPaint") state.paint = solid;
        let xray = xrayByMaterial.get(solid);
        if (!xray) {
          // One plain see-through skin for the whole body: black paint and dark trim would vanish.
          xray = new MeshBasicMaterial({ color: GHOST.color, transparent: true, opacity: GHOST.opacity, depthWrite: false });
          xrayByMaterial.set(solid, xray);
        }
        state.body.push({ mesh, solid, xray });
      });
      if (state.paint) state.paint.color.set(settings.paint);
      scene.add(root);
      state.loaded = true;
      applyMode();
      resolve();
    }, undefined, reject);
  });

  // Dragging turns the car; there is nothing to zoom into at this size.
  let drag = null;
  canvas.addEventListener("pointerdown", (event) => {
    if (!state.interactive || drag || event.button !== 0) return;
    drag = { id: event.pointerId, x: event.clientX, y: event.clientY };
    canvas.setPointerCapture(event.pointerId);
  });
  canvas.addEventListener("pointermove", (event) => {
    if (!drag || drag.id !== event.pointerId) return;
    state.goal[0] -= (event.clientX - drag.x) * 0.35;
    state.goal[1] = Math.max(4, Math.min(62, state.goal[1] + (event.clientY - drag.y) * 0.2));
    drag.x = event.clientX;
    drag.y = event.clientY;
    invalidate();
  });
  const endDrag = (event) => {
    if (drag && drag.id === event.pointerId) drag = null;
  };
  canvas.addEventListener("pointerup", endDrag);
  canvas.addEventListener("pointercancel", endDrag);
  canvas.addEventListener("lostpointercapture", () => { drag = null; });
  canvas.addEventListener("webglcontextlost", (event) => event.preventDefault());
  canvas.addEventListener("webglcontextrestored", invalidate);

  setTheme(settings.theme);
  resize();

  return {
    ready,
    resize,
    setTheme,
    /** open: { door_fl: true, bonnet: false, ... }. Parts that are not named stay as they are. */
    setOpen(open, instant) {
      for (const name of Object.keys(open)) {
        const hinge = state.hinges[name];
        if (!hinge) continue;
        hinge.goal = open[name] ? hinge.open : 0;
        if (instant) hinge.angle = hinge.goal;
      }
      invalidate();
    },
    /** open: { fl: 0..1, fr, rl, rr }, how far each side window is down. Unnamed ones stay. */
    setWindows(open, instant) {
      for (const name of Object.keys(open)) {
        const pane = state.windows[name];
        if (!pane) continue;
        pane.goal = Math.max(0, Math.min(1, Number(open[name]) || 0));
        if (instant) pane.open = pane.goal;
      }
      invalidate();
    },
    /** Road speed in km/h. Above walking pace the wheels roll, lane marks run and the view moves behind. */
    setSpeed(kmh) {
      state.speedGoal = Math.max(0, Math.min(260, Number(kmh) || 0));
      const driving = state.driving ? state.speedGoal > 1 : state.speedGoal > 3;
      if (driving !== state.driving) {
        state.driving = driving;
        state.goal = homeView().slice();
      }
      invalidate();
    },
    /** Steering wheel angle in degrees; positive turns the road wheels to the car's left. */
    setSteering(degrees) {
      const angle = (Number(degrees) || 0) / STEER_RATIO;
      state.steerGoal = Math.max(-STEER_LIMIT, Math.min(STEER_LIMIT, angle));
      invalidate();
    },
    /** true or false for the outside lights; null puts the lamps back as the model has them. */
    setLights(on) {
      state.lightsOn = on === null || on === undefined ? null : Boolean(on);
      applyLamps();
    },
    /** true while the brake pedal is down: the red lamps at the back burn brighter. */
    setBrake(on) {
      state.brake = Boolean(on);
      applyLamps();
    },
    /** "car" shows the body as it is; "diag" makes it see-through and shows the parts inside. */
    setMode(mode) {
      state.mode = mode === "diag" ? "diag" : "car";
      state.goal = homeView().slice();
      if (state.loaded) applyMode();
      else invalidate();
    },
    /** tones: { battery: "ok" | "warn" | "danger" | "muted", motor, aux }. */
    setTones(tones) {
      for (const name of Object.keys(state.inner)) {
        const part = state.inner[name];
        const glow = TONE_GLOW[tones[part.section]];
        for (const material of part.materials) {
          material.emissive = new Color(glow ? glow[0] : 0x000000);
          material.emissiveIntensity = glow ? glow[1] : 0;
        }
      }
      invalidate();
    },
    setPaint(color) {
      if (state.paint) state.paint.color.set(color);
      invalidate();
    },
    /** Turns the camera to a named spot, or back to the usual view with no name. */
    focus(name) {
      const anchor = ANCHORS[name];
      state.goal = (anchor ? anchor.view : homeView()).slice();
      invalidate();
    },
    /** Slides the car sideways by a fraction of the panel width; positive moves it left. */
    setShift(fraction) {
      state.shiftGoal = fraction || 0;
      invalidate();
    },
    setInteractive(interactive) {
      state.interactive = Boolean(interactive);
      if (!state.interactive) drag = null;
    },
    /** Called after every drawn frame with project(name) -> { x, y, visible } in canvas pixels. */
    onFrame(callback) {
      state.frame = callback;
      invalidate();
    },
    /**
     * Draws the car a few times from slightly different sides and times it, for the diagnostic
     * report: this is how the head unit's own GPU copes, which no desk test can tell.
     */
    measure(frames) {
      const gl = renderer.getContext();
      const debug = gl.getExtension("WEBGL_debug_renderer_info");
      const info = {
        webgl2: renderer.capabilities.isWebGL2,
        gpu: debug ? String(gl.getParameter(debug.UNMASKED_RENDERER_WEBGL)) : "",
        width: state.width, height: state.height, pixelRatio: renderer.getPixelRatio(),
        mode: state.mode, loaded: state.loaded, frames: 0, averageMs: 0, slowestMs: 0, calls: 0, triangles: 0,
      };
      if (!state.loaded || !state.width) return info;
      const azimuth = state.view[0];
      let total = 0;
      for (let i = 0; i < (frames || 20); i++) {
        state.view[0] = azimuth + i * 3;
        placeCamera();
        const started = performance.now();
        renderer.render(scene, camera);
        gl.finish();
        const took = performance.now() - started;
        total += took;
        info.slowestMs = Math.max(info.slowestMs, took);
        info.frames++;
      }
      info.averageMs = total / info.frames;
      info.calls = renderer.info.render.calls;
      info.triangles = renderer.info.render.triangles;
      state.view[0] = azimuth;
      invalidate();
      return info;
    },
  };
}

export { create, supported };

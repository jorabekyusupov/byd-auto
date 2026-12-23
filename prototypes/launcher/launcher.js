"use strict";

const byId = (id) => document.getElementById(id);
const nativeLauncher = window.BydLauncher;
const nativeClimate = nativeLauncher && typeof nativeLauncher.vehicleClimate === "function";
const nativeVehicleStatus = nativeLauncher && typeof nativeLauncher.vehicleStatus === "function";
const nativeHealth = nativeLauncher && typeof nativeLauncher.vehicleHealth === "function";
const nativeTrips = nativeLauncher && typeof nativeLauncher.vehicleTrips === "function";
const nativeJournal = nativeLauncher && typeof nativeLauncher.vehicleJournal === "function";
const nativeMedia = nativeLauncher && typeof nativeLauncher.mediaSnapshot === "function";
const nativeApps = nativeLauncher && typeof nativeLauncher.installedApps === "function";
const nativeLocation = nativeLauncher && typeof nativeLauncher.locationSnapshot === "function";
const nativeOfflineMap = nativeLauncher && typeof nativeLauncher.offlineMap === "function";
const nativeMapUpdate = nativeLauncher && typeof nativeLauncher.mapUpdateStatus === "function";
let nativeStatus = null;
let lastStatusSnapshot = null;
let nativeTripsState = null;
let lastTripsSnapshot = null;
let journalState = null;
let lastJournalSnapshot = null;
let lastHealthSnapshot = null;
let healthTone = "muted";
let nativeMediaState = null;
let lastMediaSnapshot = null;
let lastAppsSnapshot = null;
let nativeLocationState = null;
let lastLocationSnapshot = null;
const liveMap = {
  lat: 41.3111,
  lon: 69.2797,
  zoom: 15,
  // The point the user moved the map to; ignored while following the car.
  viewLat: 41.3111,
  viewLon: 69.2797,
  bearing: 0,
  following: true,
  tiles: new Map(),
  source: "yandex",
  offline: null,
  stalledSeconds: 0,
  probeSeconds: 0,
  probeSuccesses: 0,
  probing: false,
};

const TILE_RETRY_MS = [2000, 4000, 8000, 30000];
const LIVE_ZOOM_MIN = 11;
const LIVE_ZOOM_MAX = 18;
// Auto mode: leave Yandex after this long without a new tile, return after two good probes.
const STALL_LIMIT_S = 4;
const STALL_TILES = 3;
const PROBE_EVERY_S = 30;
const PROBE_TIMEOUT_MS = 8000;

function liveTileUrl(z, x, y, stylePath) {
  if (liveMap.source === "osm") {
    // The version keeps WebView from showing cached tiles of the previous map.
    return "tiles/" + stylePath + "/" + z + "/" + x + "/" + y + "?v=" + (liveMap.offline ? liveMap.offline.version : "");
  }
  return "https://core-renderer-tiles.maps.yandex.net/tiles?l=map&lang=uz_UZ&scale=1"
    + "&x=" + x + "&y=" + y + "&z=" + z + (stylePath === "dark" ? "&theme=dark" : "");
}

function liveMapCenter() {
  return liveMap.following
    ? { lat: liveMap.lat, lon: liveMap.lon }
    : { lat: liveMap.viewLat, lon: liveMap.viewLon };
}

function offlineMapCovers(point) {
  if (!liveMap.offline) return false;
  const [west, south, east, north] = liveMap.offline.bounds;
  return point.lon >= west && point.lon <= east && point.lat >= south && point.lat <= north;
}

function refreshOfflineMap() {
  let info = null;
  if (nativeOfflineMap) {
    try {
      info = JSON.parse(nativeLauncher.offlineMap());
    } catch (invalid) {
      info = null;
    }
  }
  liveMap.offline = info && info.available && Array.isArray(info.bounds) ? info : null;
}

const mapUpdateMessages = {
  checking: "Tekshirilmoqda…",
  updated: "Xarita yangilandi",
  current: "Eng yangi xarita o‘rnatilgan",
  noWifi: "Yangilash uchun Wi-Fi’ga ulaning",
  noSpace: "Xotirada joy yetmaydi",
  notPublished: "Yangi xarita hali chiqmagan",
  network: "Yuklab bo‘lmadi, keyinroq davom etadi",
  invalid: "Kelgan fayl yaroqsiz, eski xarita qoldi",
  unpackFailed: "Ilova ichidagi xaritani ochib bo‘lmadi",
  importFailed: "Fleshkadan ko‘chirib bo‘lmadi, eski xarita qoldi",
};
let mapUpdateState = "";

function renderMapUpdate() {
  const status = JSON.parse(nativeLauncher.mapUpdateStatus());
  if (status.state !== mapUpdateState) {
    if (status.state === "updated") {
      refreshOfflineMap();
      applyMapSource();
      renderLiveMap();
    }
    mapUpdateState = status.state;
  }
  const version = liveMap.offline && /^\d{4}-\d{2}-\d{2}$/.test(liveMap.offline.version) ? liveMap.offline.version : "";
  const installed = version ? "Xarita sanasi: " + version.split("-").reverse().join(".")
    : liveMap.offline ? "Xarita sanasi noma’lum" : "Offline xarita o‘rnatilmagan";
  const progress = status.state === "downloading" ? "Yuklanmoqda: " + status.percent + "%"
    : status.state === "unpacking" ? "Ilova ichidagi xarita o‘rnatilmoqda: " + status.percent + "%"
    : status.state === "importing" ? "Fleshkadan ko‘chirilmoqda: " + status.percent + "%"
    : mapUpdateMessages[status.state] || "";
  const text = installed + (progress ? " · " + progress : "");
  const note = byId("map-update-note");
  if (note.textContent !== text) note.textContent = text;
  byId("map-update").disabled = status.busy === true;
  byId("map-import").disabled = status.busy === true;
}

// Traffic comes from the Yandex Maps JavaScript API 2.1 (version 3 offers it on paid plans only).
// Its map widget is laid over the launcher's own tiles with an empty base layer, so only the
// traffic lines and Yandex's logo and copyright show. It needs an API key and the internet.
const trafficKey = window.launcherConfig && typeof window.launcherConfig.yandexMapsKey === "string"
  ? window.launcherConfig.yandexMapsKey.trim() : "";
const traffic = { state: "idle", map: null, provider: null, retryAt: 0, width: 0, height: 0 };
const TRAFFIC_RETRY_MS = 60000;

function trafficWanted() {
  return trafficKey !== "" && settings.traffic === "on" && liveMap.source === "yandex";
}

function loadTraffic() {
  traffic.state = "loading";
  const script = document.createElement("script");
  script.src = "https://api-maps.yandex.ru/2.1/?lang=ru_RU&apikey=" + encodeURIComponent(trafficKey);
  script.onerror = () => {
    script.remove();
    traffic.state = "idle";
    traffic.retryAt = Date.now() + TRAFFIC_RETRY_MS;
  };
  script.onload = () => {
    if (!window.ymaps) return script.onerror();
    window.ymaps.ready(() => {
      const ymaps = window.ymaps;
      ymaps.mapType.storage.add("launcher#empty", new ymaps.MapType("Launcher", []));
      const center = liveMapCenter();
      traffic.map = new ymaps.Map("live-map-traffic", {
        center: [center.lat, center.lon], zoom: Math.round(liveMap.zoom), type: "launcher#empty", controls: [],
      }, { minZoom: LIVE_ZOOM_MIN, maxZoom: LIVE_ZOOM_MAX, avoidFractionalZoom: true });
      traffic.map.behaviors.disable(["drag", "scrollZoom", "dblClickZoom", "multiTouch", "rightMouseButtonMagnifier"]);
      traffic.provider = new ymaps.traffic.provider.Actual({}, { infoLayerShown: false });
      traffic.provider.setMap(traffic.map);
      traffic.state = "ready";
      renderTraffic();
    });
  };
  document.head.append(script);
}

function renderTraffic() {
  const box = byId("live-map-traffic");
  if (!box) return;
  const wanted = trafficWanted();
  // A hidden widget must not keep asking Yandex for traffic.
  if (traffic.provider && wanted !== !box.hidden) traffic.provider.setMap(wanted ? traffic.map : null);
  box.hidden = !wanted;
  if (!wanted) return;
  if (traffic.state === "idle" && navigator.onLine !== false && Date.now() >= traffic.retryAt) loadTraffic();
  if (traffic.state !== "ready") return;
  const width = mapView.clientWidth;
  const height = mapView.clientHeight;
  if (width !== traffic.width || height !== traffic.height) {
    traffic.width = width;
    traffic.height = height;
    traffic.map.container.fitToViewport();
  }
  const center = liveMapCenter();
  const z = Math.max(LIVE_ZOOM_MIN, Math.min(LIVE_ZOOM_MAX, Math.round(liveMap.zoom)));
  traffic.map.setCenter([center.lat, center.lon], z, { checkZoomRange: false, duration: 0 });
}

function renderTrafficSetting() {
  const online = nativeLocation && settings.mapSource !== "offline";
  byId("traffic-setting").hidden = !(online && trafficKey);
  const note = byId("traffic-note");
  note.hidden = !online;
  note.textContent = trafficKey
    ? "Tirbandlik faqat internet bor paytda, Yandex xaritasi ustida ko‘rinadi. © Yandex · yandex.com/legal/maps_termsofuse"
    : "Tirbandlik uchun Yandex Maps API kaliti kerak. Kalit APK yig‘ilayotganda qo‘shiladi.";
}

function setLiveMapSource(source) {
  if (liveMap.source === source) return;
  liveMap.source = source;
  liveMap.stalledSeconds = 0;
  liveMap.probeSeconds = 0;
  liveMap.probeSuccesses = 0;
  updateNativeMapOverlays();
  renderLiveMap();
}

function applyMapSource() {
  if (settings.mapSource === "offline") setLiveMapSource("osm");
  else if (settings.mapSource === "yandex" || !liveMap.offline) setLiveMapSource("yandex");
}

function probeYandex() {
  liveMap.probing = true;
  const center = liveMapCenter();
  const z = LIVE_ZOOM_MIN;
  const world = latLonToWorldPx(center.lat, center.lon, z, "yandex");
  const img = new Image();
  let settled = false;
  const finish = (reachable) => {
    if (settled) return;
    settled = true;
    clearTimeout(timer);
    liveMap.probing = false;
    if (liveMap.source !== "osm" || settings.mapSource !== "auto") return;
    liveMap.probeSuccesses = reachable ? liveMap.probeSuccesses + 1 : 0;
    if (liveMap.probeSuccesses >= 2) setLiveMapSource("yandex");
  };
  const timer = setTimeout(() => finish(false), PROBE_TIMEOUT_MS);
  img.addEventListener("load", () => finish(true));
  img.addEventListener("error", () => finish(false));
  img.src = "https://core-renderer-tiles.maps.yandex.net/tiles?l=map&lang=uz_UZ&scale=1&x="
    + Math.floor(world.x / 256) + "&y=" + Math.floor(world.y / 256) + "&z=" + z + "&probe=" + Date.now();
}

// Counts seconds instead of comparing clocks, so time spent in another app is not a stall.
function tickLiveMap() {
  if (settings.mapSource !== "auto" || !liveMap.offline) return;
  if (liveMap.source === "yandex") {
    let missing = 0;
    for (const img of liveMap.tiles.values()) {
      if (!img.classList.contains("loaded")) missing++;
    }
    const stalled = missing >= STALL_TILES || (missing > 0 && missing === liveMap.tiles.size);
    liveMap.stalledSeconds = stalled ? liveMap.stalledSeconds + 1 : 0;
    if (liveMap.stalledSeconds >= STALL_LIMIT_S && offlineMapCovers(liveMapCenter())) setLiveMapSource("osm");
    return;
  }
  if (!offlineMapCovers(liveMapCenter())) {
    setLiveMapSource("yandex");
    return;
  }
  liveMap.probeSeconds++;
  if (liveMap.probeSeconds >= PROBE_EVERY_S && !liveMap.probing) {
    liveMap.probeSeconds = 0;
    probeYandex();
  }
}

function liveMapProblem(failed) {
  if (liveMap.source === "osm") {
    if (!liveMap.offline) return "Offline xarita fayli topilmadi";
    if (!offlineMapCovers(liveMapCenter())) return "Bu hudud offline xaritada yo‘q";
    return failed ? "Bu hudud offline xaritada yo‘q" : "Xarita yuklanmoqda…";
  }
  if (!failed) return "Xarita yuklanmoqda…";
  return "Xarita yuklanmadi — internet ulanishini tekshiring";
}

function updateLiveMapStatus() {
  const status = byId("live-map-status");
  if (!status) return;
  let visibleLoaded = 0;
  let visibleFailed = 0;
  for (const img of liveMap.tiles.values()) {
    if (img.classList.contains("loaded")) visibleLoaded++;
    else if (img.dataset.failed === "1") visibleFailed++;
  }
  status.hidden = visibleLoaded > 0;
  if (!status.hidden) status.textContent = liveMapProblem(visibleFailed > 0);
}

const routeStart = [[575, 819], [580, 758], [583, 698], [592, 647],
  [607, 563], [595, 551], [586, 536], [588, 520], [597, 505], [620, 490], [649, 500]];

const destinations = {
  city: {
    name: "Tashkent City", query: "Tashkent City", lat: 41.3164, lon: 69.2485,
    meta: "14 daq · 6,4 km", distance: "450 m",
    street: "Amir Temur shoh ko‘chasi", turn: "turn_right",
    path: [...routeStart, [710, 452], [778, 401], [850, 351], [914, 307],
      [945, 279], [976, 231], [1001, 180], [1030, 125], [1088, 127], [1156, 133]],
  },
  square: {
    name: "Amir Temur xiyoboni", query: "Amir Temur xiyoboni", lat: 41.3111, lon: 69.2797,
    meta: "8 daq · 2,8 km", distance: "300 m",
    street: "Mustaqillik shoh ko‘chasi", turn: "turn_left",
    path: [...routeStart, [710, 452], [778, 401], [850, 351], [914, 307]],
  },
  park: {
    name: "Ekopark", query: "Toshkent Ekopark", lat: 41.3156, lon: 69.3137,
    meta: "10 daq · 4,1 km", distance: "350 m",
    street: "Maxtumquli ko‘chasi", turn: "turn_right",
    path: [...routeStart.slice(0, 6), [616, 559], [650, 542], [661, 524],
      [835, 528], [1010, 532], [1185, 520], [1303, 492], [1375, 492]],
  },
};

const mapLabels = [
  { name: "Toshkent", x: 525, y: 353, size: 37, weight: 780 },
  { name: "Ekopark", x: 1031, y: 92, size: 19 },
  { name: "Alisher Navoiy ko‘chasi", x: 267, y: 586, size: 18, angle: -.12 },
  { name: "Abdulla Qodiriy ko‘chasi", x: 366, y: 468, size: 17, angle: .13 },
  { name: "Shota Rustaveli ko‘chasi", x: 289, y: 278, size: 17, angle: -.19 },
  { name: "Amir Temur shoh ko‘chasi", x: 881, y: 403, size: 17, angle: -1.13 },
  { name: "Buyuk Ipak Yo‘li", x: 1272, y: 200, size: 18 },
  { name: "Islom Karimov ko‘chasi", x: 888, y: 832, size: 17, angle: -.08 },
  { name: "Mirobod ko‘chasi", x: 1255, y: 635, size: 17, angle: -.43 },
  { name: "Milliy bog‘", x: 1335, y: 419, size: 19 },
];

const tracks = [
  { title: "Tungi shahar", duration: 236 },
  { title: "Sokin manzil", duration: 198 },
  { title: "Tong yo‘li", duration: 214 },
];

const mileageSamples = {
  STATISTIC_TOTAL_MILEAGE: 48260,
  STATISTIC_DD_MILEAGE1: 124.6,
  STATISTIC_DD_MILEAGE2: 872.3,
};

const settings = { theme: "dark", mapSource: "auto", traffic: "on", lyrics: "on", weather: "on", speedLimit: "off" };
const player = { index: 0, seconds: 84, playing: true };
const climate = {
  ac: nativeClimate ? null : true,
  temperature: nativeClimate ? null : 22,
  unit: "°C",
  min: 16,
  max: 30,
  auto: nativeClimate ? null : true,
  sync: nativeClimate ? null : true,
  frontDefrost: nativeClimate ? null : false,
  rearDefrost: nativeClimate ? null : false,
  fanLevel: nativeClimate ? null : 3,
  windMode: nativeClimate ? null : "face",
  cycleMode: nativeClimate ? null : "internal",
  steeringHeat: nativeClimate ? null : false,
  capabilities: {
    windLevel: !nativeClimate,
    windMode: !nativeClimate,
    cycleMode: !nativeClimate,
    sync: !nativeClimate,
    frontDefrost: !nativeClimate,
    rearDefrost: !nativeClimate,
    auto: !nativeClimate,
    steeringHeat: !nativeClimate,
  },
  seats: { driver: { heat: 0, cool: 0 }, passenger: { heat: 0, cool: 0 } },
};
const nativeVehicle = Boolean(nativeLauncher);
const gearOrder = ["P", "D", "R", "N"];
const gearNames = { P: "Park", D: "Harakat (D)", R: "Orqaga (R)", N: "Neytral (N)" };
const vehicleSdk = {
  gear: "P",
  charging: { active: false, type: "DC", powerKw: 42.0, restMin: 38, limitPct: 90, regen: "high" },
  consumption: { last50: 16.4, totalAvg: 17.1, totalEnergyKwh: 8250, drivingHours: 1142 },
  auxBatteryV: 14.1,
  outsideTempC: 18,
  keyBatteryPct: 85,
  pm25: { inside: 14, outside: 68 },
  smogSim: false,
  tpmsAlertSim: false,
  tpms: {
    fl: { bar: 2.4, temp: 31 },
    fr: { bar: 2.4, temp: 31 },
    rl: { bar: 2.4, temp: 30 },
    rr: { bar: 2.3, temp: 30 },
  },
  body: {
    doorsClosed: true,
    windows: "close",
    sunroofOpen: false,
    mirrorsFolded: false,
    wirelessCharge: true,
    childLock: false,
    screenPortrait: false,
  },
  ambient: { on: true, brightness: 65, color: "ice" },
};
let climateStatus = "loading";
let climatePending = false;
let climateFeedback = "";
let climateFeedbackTimer;
let lastClimateSnapshot;
let vehiclePending = false;
let vehicleFeedback = "";
let vehicleFeedbackTimer;
let climateWatchdog;
let vehicleWatchdog;
// Java answers every command; this only unlocks the UI if that answer never arrives.
const COMMAND_WATCHDOG_MS = 20000;
const seatNames = { driver: "Haydovchi", passenger: "Yo‘lovchi" };
const seatModeNames = { heat: "isitish", cool: "shamollatish" };
const climateReadStatus = { loading: "O‘qilmoqda…", unavailable: "Ulanmagan", denied: "Ruxsat yo‘q" };
const climateErrors = {
  DENIED: "Ruxsat yo‘q", UNAVAILABLE: "Mavjud emas", FAILED: "Bajarilmadi",
  UNCONFIRMED: "Tasdiqlanmadi", CANCELLED: "Bekor qilindi", TIMEOUT: "Javob kelmadi",
};
const temperatureButtons = document.querySelectorAll("[data-temperature]");
const seatButtons = document.querySelectorAll("[data-seat-mode]");
const mapState = { destination: "city", zoom: 1, x: 0, y: 0, expanded: false };
const mapView = byId("map-view");
const mapPanel = mapView.closest(".map-panel");
const mapScene = byId("map-scene");
const atlasSize = byId("atlas").viewBox.baseVal;
const hiddenWhenExpanded = document.querySelectorAll(".topbar, .widgets, .lower-controls");
let mapLayoutPending = false;
let pointer = null;
let dialogOpener = null;
let vehicleValues = null;

function loadPreference(name, allowed) {
  try {
    const value = localStorage.getItem("byd-launcher:" + name);
    return allowed.includes(value) ? value : settings[name];
  } catch {
    return settings[name];
  }
}

function savePreference(name, value) {
  settings[name] = value;
  try {
    localStorage.setItem("byd-launcher:" + name, value);
  } catch {
    // In private or restricted file previews, preferences apply to this tab.
  }
}

// Same order as AppCatalog.resolveMapPackage, so labels name the app that really opens.
let mapAppName = "Yandex Navigator";

function updateMapApp(installed) {
  if (installed.navigator) mapAppName = "Yandex Navigator";
  else if (installed.maps) mapAppName = "Yandex Maps";
  else if (installed.googleMaps) mapAppName = "Google Maps";
  else mapAppName = "Yandex Navigator";
  renderMapAppName();
  if (nativeLocation) updateNativeMapOverlays();
}

function renderMapAppName() {
  byId("map-provider-label").textContent = mapAppName + "’ni ochish";
  byId("apps-map-label").textContent = mapAppName;
}

function applyPreferences() {
  document.documentElement.dataset.theme = settings.theme;
  document.querySelector('meta[name="theme-color"]').content = settings.theme === "dark" ? "#10131c" : "#e6eaf1";
  renderMapAppName();
  for (const input of document.querySelectorAll(".segmented input")) {
    input.checked = settings[input.name] === input.value;
  }
  renderTrafficSetting();
  refreshWeather();
  if (nativeLocation) {
    applyMapSource();
    updateNativeMapOverlays();
    renderLiveMap();
  }
}

function announce(message) {
  byId("announcement").textContent = message;
}

// One failing bridge read must not stop the rest of the launcher (or later polls).
function runGuarded(label, action) {
  try {
    return action();
  } catch (error) {
    if (window.console) console.error("[launcher] " + label + " failed", error);
    return undefined;
  }
}

function renderClimate() {
  const acButton = byId("ac-toggle");
  acButton.disabled = climatePending || climate.ac === null;
  if (climate.ac === null) acButton.removeAttribute("aria-pressed");
  else acButton.setAttribute("aria-pressed", String(climate.ac));
  const acBase = climate.ac === null ? (climateReadStatus[climateStatus] || "Ma’lumot yo‘q")
    : climate.ac ? "Yoniq" : "O‘chiq";
  let acSummary = acBase;
  if (climate.ac && climate.fanLevel !== null) {
    const tags = [climate.auto ? "AUTO" : null, "F" + climate.fanLevel].filter(Boolean);
    acSummary = acBase + " · " + tags.join(" · ");
  }
  byId("ac-status").textContent = climatePending ? "Yuborilmoqda…" : climateFeedback || acSummary;
  const temperature = byId("climate-temperature");
  temperature.textContent = climate.temperature === null ? "—" : climate.temperature + climate.unit;
  temperature.toggleAttribute("data-inactive", !climate.ac);
  for (const button of temperatureButtons) {
    const next = climate.temperature + Number(button.dataset.temperature);
    button.disabled = climatePending || !climate.ac || climate.temperature === null
      || next < climate.min || next > climate.max;
  }
  for (const button of seatButtons) {
    const { seat, seatMode } = button.dataset;
    const level = climate.seats[seat][seatMode];
    button.disabled = climatePending || level === null;
    button.querySelector(".seat-level").textContent = level === null ? "—" : String(level);
    if (level === null) button.removeAttribute("aria-pressed");
    else button.setAttribute("aria-pressed", String(level > 0));
    const value = level === null ? "mavjud emas" : `daraja ${level}`;
    button.setAttribute("aria-label", `${seatNames[seat]} o‘rindig‘ini ${seatModeNames[seatMode]}, ${value}`);
  }
  renderClimateDialog();
}

function renderClimateDialog() {
  const caps = climate.capabilities || {};
  const busy = nativeClimate && climatePending;
  const noAc = climate.ac === null;
  const acOff = !climate.ac;
  for (const btn of document.querySelectorAll("[data-ac-toggle]")) {
    const key = btn.dataset.acToggle;
    const val = climate[key];
    const writable = !nativeClimate || Boolean(caps[key]);
    const needsAcOn = key !== "rearDefrost";
    btn.disabled = busy || noAc || !writable || (needsAcOn && acOff);
    btn.setAttribute("aria-pressed", String(Boolean(val)));
  }

  const fanLabel = byId("fan-level-label");
  const hasFan = climate.fanLevel !== null;
  const fanWritable = !nativeClimate || Boolean(caps.windLevel);
  fanLabel.textContent = !hasFan ? "—" : (acOff ? "O‘chiq" : climate.fanLevel + " / 7");
  byId("fan-down").disabled = busy || noAc || !fanWritable || acOff || !hasFan || climate.fanLevel <= 1;
  byId("fan-up").disabled = busy || noAc || !fanWritable || acOff || !hasFan || climate.fanLevel >= 7;
  for (const bar of document.querySelectorAll("[data-fan]")) {
    const lvl = Number(bar.dataset.fan);
    bar.disabled = busy || noAc || !fanWritable || acOff;
    bar.setAttribute("aria-pressed", String(hasFan && !acOff && climate.fanLevel >= lvl));
  }

  const windWritable = !nativeClimate || Boolean(caps.windMode);
  for (const btn of document.querySelectorAll("[data-wind-mode]")) {
    btn.disabled = busy || noAc || !windWritable || acOff;
    btn.setAttribute("aria-pressed", String(!acOff && climate.windMode === btn.dataset.windMode));
  }

  const cycleWritable = !nativeClimate || Boolean(caps.cycleMode);
  for (const btn of document.querySelectorAll("[data-cycle-mode]")) {
    btn.disabled = busy || !cycleWritable || climate.cycleMode === null;
    btn.setAttribute("aria-pressed", String(climate.cycleMode !== null && climate.cycleMode === btn.dataset.cycleMode));
  }

  const steerBtn = byId("steering-heat-btn");
  const steerWritable = !nativeClimate || Boolean(caps.steeringHeat);
  steerBtn.disabled = busy || !steerWritable;
  steerBtn.setAttribute("aria-pressed", String(Boolean(climate.steeringHeat)));
  byId("steering-heat-state").textContent = climate.steeringHeat === null ? "—" : (climate.steeringHeat ? "Yoniq" : "O‘chiq");

  const pmSummary = byId("climate-pm-summary");
  const advisory = byId("pm25-advisory");
  const advisoryBtn = byId("pm25-enable-recirc");
  if (nativeVehicle) {
    const livePm = nativeStatus && nativeStatus.pm25 ? nativeStatus.pm25 : null;
    pmSummary.textContent = livePm ? livePm.inside + " / " + livePm.outside + " µg/m³" : "—";
    const highPm = Boolean(livePm && livePm.outside >= 50 && climate.cycleMode === "external" && cycleWritable);
    advisory.hidden = !highPm;
    if (highPm) {
      byId("pm25-advisory-title").textContent = "Tashqi havoda PM2.5 yuqori (" + livePm.outside + "\u00a0µg/m³)";
    }
    advisoryBtn.disabled = busy || !cycleWritable;
    byId("climate-dialog-note").textContent = climateFeedback
      ? "Iqlim buyrug‘i: " + climateFeedback + "."
      : "BYD SDK iqlim boshqaruvi faol (shamol, yo‘nalish, aylanish, SYNC, oyna qizdirish). AUTO va rul isitish ushbu modelda faqat o‘qiladi.";
  } else {
    pmSummary.textContent = vehicleSdk.pm25.inside + " / " + vehicleSdk.pm25.outside + " µg/m³";
    const highPm = vehicleSdk.pm25.outside >= 50 && climate.cycleMode === "external";
    advisory.hidden = !highPm;
    if (highPm) {
      byId("pm25-advisory-title").textContent = "Tashqi havoda PM2.5 yuqori (" + vehicleSdk.pm25.outside + "\u00a0µg/m³)";
    }
    advisoryBtn.disabled = false;
  }
}

function tyreTone(bar, leak) {
  if (leak || bar < 1.85) return "danger";
  if (bar < 2.05) return "warn";
  return "ok";
}

// Warns once when the chosen speed is passed and again only after the car has dropped 5 km/h below it.
const speedAlert = { over: false, audio: null };

function speedBeep() {
  const Audio = window.AudioContext || window.webkitAudioContext;
  if (!Audio) return;
  try {
    const audio = speedAlert.audio || (speedAlert.audio = new Audio());
    const tone = audio.createOscillator();
    const volume = audio.createGain();
    tone.frequency.value = 880;
    volume.gain.setValueAtTime(0.25, audio.currentTime);
    volume.gain.exponentialRampToValueAtTime(0.001, audio.currentTime + 0.5);
    tone.connect(volume);
    volume.connect(audio.destination);
    tone.start();
    tone.stop(audio.currentTime + 0.5);
  } catch (silent) {
    // The banner alone still warns.
  }
}

function checkSpeed(speedKmh) {
  const limit = Number(settings.speedLimit);
  const banner = byId("speed-alert");
  if (!limit || typeof speedKmh !== "number") {
    speedAlert.over = false;
    banner.hidden = true;
    return;
  }
  if (!speedAlert.over && speedKmh > limit) {
    speedAlert.over = true;
    speedBeep();
  } else if (speedAlert.over && speedKmh < limit - 5) {
    speedAlert.over = false;
  }
  banner.hidden = !(speedAlert.over && speedKmh > limit);
  if (!banner.hidden) banner.textContent = Math.round(speedKmh) + " km/soat · chegara " + limit;
}

function renderNativeVehicleStatus() {
  checkSpeed(nativeStatus ? nativeStatus.speedKmh : null);
  const alertDot = byId("vehicle-alert-dot");
  const vehicleTrigger = byId("vehicle-trigger");
  const envPill = byId("env-pill");
  const batteryPill = byId("battery-status-pill");
  const gearBtn = byId("gear-indicator");
  const s = nativeStatus;

  // Show clean live body + live control panel instead of unwired browser demo controls
  const demoControls = byId("vehicle-controls-demo");
  const livePanel = byId("vehicle-live-panel");
  if (demoControls) demoControls.hidden = true;
  if (livePanel) livePanel.hidden = false;
  const rightTitle = byId("vehicle-right-title");
  if (rightTitle) rightTitle.textContent = "Kuzov va haydash holati";

  // Gear indicator. Owner decision (2026-12-05): live controls work in every gear.
  const gear = s && s.gear ? s.gear : null;
  const speedKmh = s && typeof s.speedKmh === "number" ? s.speedKmh : null;
  gearBtn.disabled = true;
  byId("park-lock-banner").hidden = true;
  if (gear) {
    gearBtn.hidden = false;
    gearBtn.textContent = gear;
    gearBtn.dataset.gear = gear;
    const gLabel = gearNames[gear] || gear;
    gearBtn.title = "Vites holati: " + gLabel;
    gearBtn.setAttribute("aria-label", "Vites holati: " + gLabel);
  } else {
    gearBtn.hidden = true;
  }

  // Topbar environment pill (live outside temp + PM2.5 when available)
  const pm = s && s.pm25 ? s.pm25 : null;
  const hasOutTemp = s && typeof s.outsideTempC === "number";
  const highPm = Boolean(pm && (pm.inside >= 35 || pm.outside >= 75));
  const outTempEl = byId("topbar-out-temp");
  const sepEl = envPill.querySelector(".env-sep");
  const pmEl = byId("topbar-pm25");
  if (pm || hasOutTemp) {
    envPill.hidden = false;
    if (hasOutTemp) {
      outTempEl.hidden = false;
      outTempEl.textContent = (s.outsideTempC > 0 ? "+" : "") + formatVehicleNumber(s.outsideTempC) + "°C";
    } else {
      outTempEl.hidden = true;
    }
    if (pm) {
      pmEl.hidden = false;
      pmEl.textContent = "PM " + pm.inside;
    } else {
      pmEl.hidden = true;
    }
    if (sepEl) sepEl.hidden = !(pm && hasOutTemp);
    envPill.dataset.tone = highPm ? "warn" : "ok";
    const envParts = [];
    if (hasOutTemp) envParts.push("Tashqi harorat " + formatVehicleNumber(s.outsideTempC) + " daraja");
    if (pm) envParts.push("salon PM2.5 " + pm.inside + ", tashqi " + pm.outside + " mikrogramm");
    envPill.setAttribute("aria-label", envParts.join(", "));
  } else {
    envPill.hidden = true;
  }

  // Charging & Consumption (Battery card + Battery dialog)
  const ch = s && s.charging ? s.charging : null;
  const cons = s && s.consumption ? s.consumption : null;
  if (ch && ch.active) {
    batteryPill.hidden = false;
    batteryPill.dataset.charging = "true";
    batteryPill.textContent = ch.powerKw
      ? (ch.type || "EV") + " · " + formatVehicleNumber(ch.powerKw) + " kW"
      : (ch.type ? ch.type + " · " : "") + "Zaryadlanmoqda";
    byId("sdk-charge-state").textContent = (ch.type ? ch.type + " · " : "") + "Zaryadlanmoqda";
    const powerParts = [];
    if (ch.powerKw) powerParts.push(formatVehicleNumber(ch.powerKw) + "\u00a0kW");
    if (Number.isInteger(ch.restMin)) powerParts.push(ch.restMin + "\u00a0daq");
    byId("sdk-charge-power").textContent = powerParts.length ? powerParts.join(" · ") : "—";
  } else {
    if (cons && typeof cons.last50 === "number") {
      batteryPill.hidden = false;
      batteryPill.dataset.charging = "false";
      batteryPill.textContent = formatVehicleNumber(cons.last50) + " kWh/100";
    } else {
      batteryPill.hidden = true;
    }
    byId("sdk-charge-state").textContent = ch ? (ch.gunConnected ? "Kabel ulangan" : "Ulanmagan") : "—";
    byId("sdk-charge-power").textContent = "—";
  }

  const auxV = s && typeof s.auxBatteryV === "number" ? s.auxBatteryV : null;
  byId("sdk-aux-battery").textContent = auxV !== null
    ? formatVehicleNumber(auxV) + "\u00a0V · " + (auxV < 12.0 ? "Past kuchlanish" : "Me’yor")
    : "—";
  byId("sdk-cons-50").textContent = cons && typeof cons.last50 === "number"
    ? formatVehicleNumber(cons.last50) + "\u00a0kWh/100\u00a0km" : "—";
  byId("sdk-cons-total").textContent = cons && typeof cons.totalAvg === "number"
    ? formatVehicleNumber(cons.totalAvg) + "\u00a0kWh/100\u00a0km" : "—";
  byId("sdk-energy-total").textContent = cons && typeof cons.totalEnergyKwh === "number"
    ? formatVehicleNumber(cons.totalEnergyKwh) + "\u00a0kWh" : "—";
  byId("sdk-drive-time").textContent = cons && typeof cons.drivingHours === "number"
    ? formatVehicleNumber(cons.drivingHours) + "\u00a0soat" : "—";

  const regenWritable = Boolean(s && s.regenWritable && typeof nativeLauncher.setVehicleRegen === "function");
  for (const btn of document.querySelectorAll("[data-regen]")) {
    btn.disabled = vehiclePending || !regenWritable;
    btn.setAttribute("aria-pressed", String(Boolean(s && s.regen && btn.dataset.regen === s.regen)));
  }
  const regenLegend = byId("regen-legend");
  if (regenLegend) {
    regenLegend.textContent = "Rekuperatsiya darajasi";
  }

  const chargeLimitSupported = Boolean(s && s.chargeLimitSupported && typeof nativeLauncher.setVehicleChargeLimit === "function");
  for (const btn of document.querySelectorAll("[data-charge-limit]")) {
    btn.disabled = vehiclePending || !chargeLimitSupported;
    btn.setAttribute("aria-pressed", String(Boolean(s && Number.isInteger(s.chargeLimitPct) && Number(btn.dataset.chargeLimit) === s.chargeLimitPct)));
  }
  const chargeLimitLegend = byId("charge-limit-legend");
  if (chargeLimitLegend) {
    chargeLimitLegend.textContent = chargeLimitSupported
      ? "Zaryad chegarasi"
      : "Zaryad chegarasi (ushbu modelda mavjud emas)";
  }

  // TPMS 4 wheels (live pressure in bar + leak state; no tyre temperature on this firmware)
  const tpms = s && s.tpms ? s.tpms : null;
  const posLabels = { fl: "Old chap", fr: "Old o‘ng", rl: "Orqa chap", rr: "Orqa o‘ng" };
  let worstTone = "ok";
  const alertPositions = [];
  let anyTyre = false;
  for (const pos of ["fl", "fr", "rl", "rr"]) {
    const w = tpms && tpms[pos] ? tpms[pos] : null;
    if (w && typeof w.bar === "number") {
      anyTyre = true;
      const tone = tyreTone(w.bar, Boolean(w.leak));
      if (tone === "danger") { worstTone = "danger"; alertPositions.push(posLabels[pos]); }
      else if (tone === "warn") { if (worstTone !== "danger") worstTone = "warn"; alertPositions.push(posLabels[pos]); }
      byId("tyre-" + pos).dataset.tone = tone;
      byId("svg-wheel-" + pos).dataset.tone = tone;
      byId("tyre-" + pos + "-bar").textContent = formatBar(w.bar) + "\u00a0bar";
      byId("tyre-" + pos + "-meta").textContent = w.leak ? "Sizish aniqlandi"
        : tone === "danger" ? "Past bosim" : tone === "warn" ? "Tekshiring" : "Me’yor";
    } else {
      byId("tyre-" + pos).dataset.tone = "muted";
      byId("svg-wheel-" + pos).dataset.tone = "muted";
      byId("tyre-" + pos + "-bar").textContent = "—";
      byId("tyre-" + pos + "-meta").textContent = "Ma’lumot yo‘q";
    }
  }
  const overall = byId("tpms-overall-badge");
  if (!anyTyre) {
    overall.dataset.tone = "muted";
    overall.textContent = "Ma’lumot yo‘q";
  } else {
    overall.dataset.tone = worstTone;
    overall.textContent = worstTone === "ok" ? "Barchasi me’yorda"
      : (alertPositions.length === 1 ? "Diqqat: " + alertPositions[0] : "Tekshiring (" + alertPositions.length + ")");
  }

  // Bodywork (Doors, Windows, Sunroof) + clean live right-panel summary
  const body = s && s.body ? s.body : null;
  const doorsOpen = Boolean(body && body.doorsClosed === false);
  let doorsLabel = "—";
  if (body && typeof body.doorsClosed === "boolean") {
    const openList = Array.isArray(body.openDoors) && body.openDoors.length ? body.openDoors.join(", ") : "Ochiq";
    doorsLabel = body.doorsClosed ? "Barchasi yopiq" : "Ochiq: " + openList;
    byId("doors-status").textContent = body.doorsClosed ? "Eshiklar: Yopiq" : "Ochiq: " + openList;
  } else {
    byId("doors-status").textContent = "Eshiklar: —";
  }
  let windowsLabel = "—";
  if (body && typeof body.windowsClosed === "boolean") {
    windowsLabel = body.windowsClosed ? "Barchasi yopiq" : body.openWindowCount + " ta ochiq";
    byId("windows-status").textContent = body.windowsClosed
      ? "Oynalar: Yopiq" : "Oynalar: " + body.openWindowCount + " ta ochiq";
  } else {
    byId("windows-status").textContent = "Oynalar: —";
  }
  let sunroofLabel = "—";
  if (body && typeof body.sunroofOpen === "boolean") {
    byId("svg-sunroof").dataset.open = String(body.sunroofOpen);
    sunroofLabel = body.sunroofOpen ? "Ochiq" : "Yopiq";
  } else {
    byId("svg-sunroof").dataset.open = "false";
  }
  let powerLabel = "—";
  if (body && Number.isInteger(body.powerLevel)) {
    const powerNames = { 0: "O‘chiq", 1: "ACC", 2: "Tayyor (ON)", 3: "Tayyor (ON)" };
    powerLabel = powerNames[body.powerLevel] || ("Daraja " + body.powerLevel);
  }
  const driveLabel = gear
    ? gear + " (" + (gearNames[gear] || gear) + ")" + (speedKmh !== null ? " · " + formatVehicleNumber(speedKmh) + " km/soat" : "")
    : "—";
  const maintVal = vehicleValues && vehicleValues.maintenanceKm && typeof vehicleValues.maintenanceKm.value === "number"
    ? formatVehicleNumber(vehicleValues.maintenanceKm.value) + "\u00a0km"
    : "—";

  if (byId("live-doors-val")) byId("live-doors-val").textContent = doorsLabel;
  if (byId("live-windows-val")) byId("live-windows-val").textContent = windowsLabel;
  if (byId("live-sunroof-val")) byId("live-sunroof-val").textContent = sunroofLabel;
  if (byId("live-power-val")) byId("live-power-val").textContent = powerLabel;
  if (byId("live-drive-val")) byId("live-drive-val").textContent = driveLabel;
  if (byId("live-maint-val")) byId("live-maint-val").textContent = maintVal;
  if (byId("vehicle-control-feedback")) {
    byId("vehicle-control-feedback").textContent = vehicleFeedback
      ? "Sozlama holati: " + vehicleFeedback + "."
      : "Kuzov datchiklari jonli o‘qilmoqda. Rekuperatsiya va zaryad chegarasini shu yerdan o‘zgartirishingiz mumkin.";
  }

  // Sensor tiles (live 12V, PM2.5, outside temp, key battery when available)
  if (auxV !== null) {
    const low12v = auxV < 12.0;
    byId("sensor-12v").textContent = formatVehicleNumber(auxV) + "\u00a0V";
    byId("sensor-12v-sub").textContent = low12v ? "Past kuchlanish" : "Me’yor";
    byId("tile-12v").dataset.tone = low12v ? "warn" : "ok";
  } else {
    byId("sensor-12v").textContent = "—";
    byId("sensor-12v-sub").textContent = "Mavjud emas";
    byId("tile-12v").dataset.tone = "muted";
  }

  if (hasOutTemp) {
    byId("sensor-out-temp").textContent = (s.outsideTempC > 0 ? "+" : "") + formatVehicleNumber(s.outsideTempC) + "°C";
  } else {
    byId("sensor-out-temp").textContent = "—";
  }

  if (s && typeof s.keyBatteryPct === "number") {
    const lowKey = s.keyBatteryPct < 20 || s.keyBatteryLow === true;
    byId("sensor-key-bat").textContent = s.keyBatteryPct + "%";
    byId("sensor-key-sub").textContent = lowKey ? "Past zaryad" : "Yaxshi";
  } else if (s && typeof s.keyBatteryLow === "boolean") {
    byId("sensor-key-bat").textContent = s.keyBatteryLow ? "Past" : "Yaxshi";
    byId("sensor-key-sub").textContent = s.keyBatteryLow ? "Batareyani almashtiring" : "Me’yor";
  } else {
    byId("sensor-key-bat").textContent = "—";
    byId("sensor-key-sub").textContent = "Mavjud emas";
  }
  if (pm) {
    byId("sensor-pm25").textContent = pm.inside + " / " + pm.outside;
    byId("tile-pm25").dataset.tone = highPm ? "warn" : "ok";
    byId("sensor-pm25-sub").textContent = (pm.inside >= 35 ? "Salon yuqori" : "Salon toza") + " · µg/m³";
  } else {
    byId("sensor-pm25").textContent = "—";
    byId("tile-pm25").dataset.tone = "muted";
    byId("sensor-pm25-sub").textContent = "Ma’lumot yo‘q";
  }

  // Topbar vehicle alert indicator
  const topAlert = (anyTyre && worstTone === "danger") || doorsOpen || healthTone === "danger" ? "danger"
    : ((anyTyre && worstTone === "warn") || highPm ? "warn" : "");
  alertDot.hidden = !topAlert;
  if (topAlert) vehicleTrigger.dataset.alert = topAlert;
  else vehicleTrigger.removeAttribute("data-alert");

  byId("vehicle-source-info").textContent = s && s.status === "ready"
    ? "BYD SDK jonli sensorlar va rekuperatsiya boshqaruvi faol."
    : "BYD SDK sensorlari o‘qilmoqda…";
  renderClimateDialog();
}

function refreshVehicleStatus() {
  const snapshot = nativeLauncher.vehicleStatus();
  if (snapshot === lastStatusSnapshot) return;
  try {
    nativeStatus = JSON.parse(snapshot);
    lastStatusSnapshot = snapshot;
    renderNativeVehicleStatus();
  } catch (invalid) {
    // Ignore malformed snapshot
  }
}

function renderVehicleSdk() {
  const alertDot = byId("vehicle-alert-dot");
  const vehicleTrigger = byId("vehicle-trigger");
  const envPill = byId("env-pill");
  const batteryPill = byId("battery-status-pill");
  const gearBtn = byId("gear-indicator");

  if (nativeVehicle) {
    renderNativeVehicleStatus();
    return;
  }

  // Browser sample mode: live interactive BYD SDK simulation
  const inPark = vehicleSdk.gear === "P";
  gearBtn.textContent = vehicleSdk.gear;
  gearBtn.dataset.gear = vehicleSdk.gear;
  gearBtn.title = "Vites holati: " + gearNames[vehicleSdk.gear];
  gearBtn.setAttribute("aria-label", "Vites holati: " + gearNames[vehicleSdk.gear] + ". Namunada almashtirish uchun bosing");

  // Topbar environment pill
  const outSign = vehicleSdk.outsideTempC > 0 ? "+" : "";
  byId("topbar-out-temp").textContent = outSign + vehicleSdk.outsideTempC + "°C";
  byId("topbar-pm25").textContent = "PM " + vehicleSdk.pm25.inside;
  const highOutPm = vehicleSdk.pm25.outside >= 75 || vehicleSdk.pm25.inside >= 35;
  envPill.dataset.tone = highOutPm ? "warn" : "ok";

  // Battery card & charging details
  const ch = vehicleSdk.charging;
  if (ch.active) {
    batteryPill.textContent = ch.type + " · " + formatVehicleNumber(ch.powerKw) + " kW";
    batteryPill.dataset.charging = "true";
    byId("battery-footer-label").textContent = "Qolgan zaryad vaqti";
    byId("battery-footer-value").textContent = ch.restMin + " daq · " + ch.limitPct + "% gacha";
    byId("sdk-charge-state").textContent = ch.type + " Tez · Zaryadlanmoqda";
    byId("sdk-charge-power").textContent = formatVehicleNumber(ch.powerKw) + "\u00a0kW · " + ch.restMin + "\u00a0daq";
  } else {
    batteryPill.textContent = formatVehicleNumber(vehicleSdk.consumption.last50) + " kWh/100";
    batteryPill.dataset.charging = "false";
    byId("battery-footer-label").textContent = "Oxirgi 100% zaryad";
    byId("battery-footer-value").textContent = "27.11.2026 · 22:40";
    byId("sdk-charge-state").textContent = "Ulanmagan";
    byId("sdk-charge-power").textContent = "—";
  }

  byId("sdk-aux-battery").textContent = formatVehicleNumber(vehicleSdk.auxBatteryV) + "\u00a0V · Me’yor";
  byId("sdk-cons-50").textContent = formatVehicleNumber(vehicleSdk.consumption.last50) + "\u00a0kWh/100\u00a0km";
  byId("sdk-cons-total").textContent = formatVehicleNumber(vehicleSdk.consumption.totalAvg) + "\u00a0kWh/100\u00a0km";
  byId("sdk-energy-total").textContent = formatVehicleNumber(vehicleSdk.consumption.totalEnergyKwh) + "\u00a0kWh";
  byId("sdk-drive-time").textContent = formatVehicleNumber(vehicleSdk.consumption.drivingHours) + "\u00a0soat";

  for (const btn of document.querySelectorAll("[data-charge-limit]")) {
    btn.setAttribute("aria-pressed", String(Number(btn.dataset.chargeLimit) === ch.limitPct));
  }
  for (const btn of document.querySelectorAll("[data-regen]")) {
    btn.setAttribute("aria-pressed", String(btn.dataset.regen === ch.regen));
  }
  byId("sim-charging-toggle").setAttribute("aria-pressed", String(ch.active));

  // TPMS 4 tyres
  const posLabels = { fl: "Old chap", fr: "Old o‘ng", rl: "Orqa chap", rr: "Orqa o‘ng" };
  let worstTone = "ok";
  let alertPos = "";
  for (const pos of ["fl", "fr", "rl", "rr"]) {
    const t = vehicleSdk.tpms[pos];
    const tone = tyreTone(t.bar);
    if (tone === "danger") { worstTone = "danger"; alertPos = posLabels[pos]; }
    else if (tone === "warn" && worstTone !== "danger") { worstTone = "warn"; alertPos = posLabels[pos]; }
    byId("tyre-" + pos).dataset.tone = tone;
    byId("svg-wheel-" + pos).dataset.tone = tone;
    byId("tyre-" + pos + "-bar").textContent = formatVehicleNumber(t.bar) + "\u00a0bar";
    const statusTxt = tone === "danger" ? "Past bosim" : tone === "warn" ? "Tekshiring" : "Me’yor";
    byId("tyre-" + pos + "-meta").textContent = t.temp + "°C · " + statusTxt;
  }

  const overallBadge = byId("tpms-overall-badge");
  overallBadge.dataset.tone = worstTone;
  overallBadge.textContent = worstTone === "ok" ? "Barchasi me’yorda" : "Diqqat: " + alertPos;

  // Topbar vehicle alert indicator
  const overallAlert = worstTone === "danger" ? "danger" : (worstTone === "warn" || highOutPm ? "warn" : "");
  alertDot.hidden = !overallAlert;
  if (overallAlert) vehicleTrigger.dataset.alert = overallAlert;
  else vehicleTrigger.removeAttribute("data-alert");

  // Chassis & body sensors
  byId("svg-sunroof").dataset.open = String(vehicleSdk.body.sunroofOpen);
  byId("doors-status").textContent = "Eshiklar: " + (vehicleSdk.body.doorsClosed ? "Yopiq" : "Ochiq");
  byId("windows-status").textContent = "Oynalar: " + (vehicleSdk.body.windows === "vent" ? "Shamollatish" : "Yopiq");

  byId("sensor-12v").textContent = formatVehicleNumber(vehicleSdk.auxBatteryV) + "\u00a0V";
  byId("sensor-pm25").textContent = vehicleSdk.pm25.inside + " / " + vehicleSdk.pm25.outside;
  byId("tile-pm25").dataset.tone = highOutPm ? "warn" : "ok";
  byId("sensor-pm25-sub").textContent = (vehicleSdk.pm25.inside >= 35 ? "Salon yuqori" : "Salon toza") + " · µg/m³";
  byId("sensor-out-temp").textContent = outSign + vehicleSdk.outsideTempC + "°C";
  byId("sensor-key-bat").textContent = vehicleSdk.keyBatteryPct + "%";

  // Park safety banner & Park-gated controls
  byId("park-lock-banner").hidden = inPark;
  byId("park-gear-name").textContent = vehicleSdk.gear;
  for (const el of document.querySelectorAll("[data-park-only]")) {
    el.disabled = !inPark;
  }

  for (const btn of document.querySelectorAll("[data-window-action]")) {
    btn.setAttribute("aria-pressed", String(vehicleSdk.body.windows === btn.dataset.windowAction));
  }
  const sunroofBtn = byId("sunroof-toggle");
  sunroofBtn.setAttribute("aria-pressed", String(vehicleSdk.body.sunroofOpen));
  sunroofBtn.textContent = "Lyuk: " + (vehicleSdk.body.sunroofOpen ? "Ochiq" : "Yopiq");

  const mirrorBtn = byId("mirror-fold-btn");
  mirrorBtn.setAttribute("aria-pressed", String(vehicleSdk.body.mirrorsFolded));
  byId("mirror-fold-state").textContent = vehicleSdk.body.mirrorsFolded ? "Buklangan" : "Ochiq";

  const wireBtn = byId("wireless-charge-btn");
  wireBtn.setAttribute("aria-pressed", String(vehicleSdk.body.wirelessCharge));
  byId("wireless-charge-state").textContent = vehicleSdk.body.wirelessCharge ? "Yoniq" : "O‘chiq";

  const childBtn = byId("child-lock-btn");
  childBtn.setAttribute("aria-pressed", String(vehicleSdk.body.childLock));
  byId("child-lock-state").textContent = vehicleSdk.body.childLock ? "Yoqilgan" : "O‘chiq";

  const rotBtn = byId("screen-rotate-btn");
  rotBtn.setAttribute("aria-pressed", String(vehicleSdk.body.screenPortrait));
  byId("screen-rotate-state").textContent = vehicleSdk.body.screenPortrait ? "Vertikal" : "Gorizontal";

  // Ambient lighting
  const amb = vehicleSdk.ambient;
  const ambBtn = byId("ambient-power-btn");
  ambBtn.setAttribute("aria-pressed", String(amb.on));
  ambBtn.innerHTML = (amb.on ? "Yoniq · " : "O‘chiq · ") + '<span id="ambient-pct" class="tabular">' + (amb.on ? amb.brightness : 0) + "%</span>";
  const ambSlider = byId("ambient-brightness");
  ambSlider.disabled = !amb.on;
  ambSlider.value = amb.brightness;
  ambSlider.style.setProperty("--played", amb.brightness + "%");
  ambSlider.setAttribute("aria-valuetext", amb.brightness + " foiz");
  for (const sw of document.querySelectorAll("[data-ambient-color]")) {
    sw.disabled = !amb.on;
    sw.setAttribute("aria-pressed", String(amb.on && amb.color === sw.dataset.ambientColor));
  }

  // Simulation chips
  byId("sim-tpms-alert").setAttribute("aria-pressed", String(vehicleSdk.tpmsAlertSim));
  byId("sim-drive-mode").setAttribute("aria-pressed", String(!inPark));
  byId("sim-smog-mode").setAttribute("aria-pressed", String(vehicleSdk.smogSim));
  renderClimateDialog();
}

function refreshClimate() {
  return runGuarded("climate", refreshClimateNow);
}

function refreshClimateNow() {
  const snapshot = nativeLauncher.vehicleClimate();
  if (snapshot === lastClimateSnapshot) return;
  const packet = JSON.parse(snapshot);
  const available = (value) => Number.isInteger(value) ? value : null;
  climateStatus = packet.status;
  climate.ac = Number.isInteger(packet.power) ? packet.power === 1 : null;
  climate.temperature = available(packet.temperature);
  climate.unit = packet.unit || climate.unit;
  climate.min = Number.isInteger(packet.min) ? packet.min : climate.min;
  climate.max = Number.isInteger(packet.max) ? packet.max : climate.max;
  climate.seats.driver = { heat: available(packet.driverHeat), cool: available(packet.driverVent) };
  climate.seats.passenger = { heat: available(packet.passengerHeat), cool: available(packet.passengerVent) };
  climate.fanLevel = available(packet.fanLevel);
  climate.windMode = typeof packet.windMode === "string" ? packet.windMode : null;
  climate.cycleMode = typeof packet.cycleMode === "string" ? packet.cycleMode : null;
  climate.sync = typeof packet.sync === "boolean" ? packet.sync : null;
  climate.frontDefrost = typeof packet.frontDefrost === "boolean" ? packet.frontDefrost : null;
  climate.rearDefrost = typeof packet.rearDefrost === "boolean" ? packet.rearDefrost : null;
  climate.steeringHeat = typeof packet.steeringHeat === "boolean" ? packet.steeringHeat : null;
  if (packet.capabilities && typeof packet.capabilities === "object") {
    climate.capabilities = {
      windLevel: Boolean(packet.capabilities.windLevel),
      windMode: Boolean(packet.capabilities.windMode),
      cycleMode: Boolean(packet.capabilities.cycleMode),
      sync: Boolean(packet.capabilities.sync),
      frontDefrost: Boolean(packet.capabilities.frontDefrost),
      rearDefrost: Boolean(packet.capabilities.rearDefrost),
      auto: Boolean(packet.capabilities.auto),
      steeringHeat: Boolean(packet.capabilities.steeringHeat),
    };
  }
  lastClimateSnapshot = snapshot;
  renderClimate();
}

function sendClimateCommand(send) {
  if (climatePending) return;
  clearTimeout(climateFeedbackTimer);
  climateFeedback = "";
  climatePending = true;
  renderClimate();
  clearTimeout(climateWatchdog);
  climateWatchdog = setTimeout(() => window.finishClimateCommand("TIMEOUT"), COMMAND_WATCHDOG_MS);
  send();
}

window.finishClimateCommand = (result) => {
  clearTimeout(climateWatchdog);
  clearTimeout(climateFeedbackTimer);
  climatePending = false;
  refreshClimate();
  climateFeedback = climateErrors[result] || "";
  announce(climateFeedback || "Iqlim holati tasdiqlandi.");
  renderClimate();
  if (climateFeedback) {
    climateFeedbackTimer = setTimeout(() => {
      climateFeedback = "";
      renderClimate();
    }, 5000);
  }
};

function sendVehicleCommand(send) {
  if (vehiclePending) return;
  clearTimeout(vehicleFeedbackTimer);
  vehicleFeedback = "";
  vehiclePending = true;
  renderVehicleSdk();
  clearTimeout(vehicleWatchdog);
  vehicleWatchdog = setTimeout(() => window.finishVehicleCommand("TIMEOUT"), COMMAND_WATCHDOG_MS);
  send();
}

window.finishVehicleCommand = (result) => {
  clearTimeout(vehicleWatchdog);
  clearTimeout(vehicleFeedbackTimer);
  vehiclePending = false;
  if (nativeVehicleStatus) refreshVehicleStatus();
  vehicleFeedback = climateErrors[result] || "";
  announce(vehicleFeedback || "Sozlama tasdiqlandi.");
  renderVehicleSdk();
  if (vehicleFeedback) {
    vehicleFeedbackTimer = setTimeout(() => {
      vehicleFeedback = "";
      renderVehicleSdk();
    }, 5000);
  }
};

function requestMapLayout() {
  if (mapLayoutPending) return;
  mapLayoutPending = true;
  requestAnimationFrame(layoutMap);
}

// Yandex raster tiles use elliptical Mercator (EPSG:3395); OpenStreetMap uses Web Mercator (EPSG:3857).
function mercatorShape(source) {
  return source === "osm" ? { e: 0, maxLat: 85.0511 } : { e: 0.0818191908426, maxLat: 85.0840 };
}

function latLonToWorldPx(lat, lon, zoom, source) {
  const n = Math.pow(2, zoom) * 256;
  const { e, maxLat } = mercatorShape(source);
  const rad = Math.max(-maxLat, Math.min(maxLat, lat)) * Math.PI / 180;
  const esin = e * Math.sin(rad);
  const merc = Math.log(Math.tan(Math.PI / 4 + rad / 2) * Math.pow((1 - esin) / (1 + esin), e / 2));
  return { x: (lon + 180) / 360 * n, y: (1 - merc / Math.PI) / 2 * n };
}

function worldPxToLatLon(x, y, zoom, source) {
  const n = Math.pow(2, zoom) * 256;
  const { e, maxLat } = mercatorShape(source);
  const t = Math.exp(-(1 - 2 * y / n) * Math.PI);
  let rad = Math.PI / 2 - 2 * Math.atan(t);
  for (let i = 0; e && i < 6; i++) {
    const esin = e * Math.sin(rad);
    rad = Math.PI / 2 - 2 * Math.atan(t * Math.pow((1 - esin) / (1 + esin), e / 2));
  }
  return {
    lat: Math.max(-maxLat, Math.min(maxLat, rad * 180 / Math.PI)),
    lon: Math.max(-180, Math.min(180, x / n * 360 - 180)),
  };
}

function renderLiveMap() {
  if (!nativeLocation) return;
  const layer = byId("live-map-layer");
  const container = byId("live-map-tiles");
  const carEl = byId("live-map-car");
  if (!layer || !container || !carEl) return;
  layer.hidden = false;
  mapView.classList.add("is-live");

  const width = mapView.clientWidth;
  const height = mapView.clientHeight;
  if (!width || !height) return;

  const z = Math.max(LIVE_ZOOM_MIN, Math.min(LIVE_ZOOM_MAX, Math.round(liveMap.zoom)));
  const source = liveMap.source;
  const maxTile = Math.pow(2, z);
  const carWorld = latLonToWorldPx(liveMap.lat, liveMap.lon, z, source);
  const center = liveMapCenter();
  const centerWorld = latLonToWorldPx(center.lat, center.lon, z, source);
  const topLeftX = centerWorld.x - width / 2;
  const topLeftY = centerWorld.y - height / 2;

  const minTx = Math.floor(topLeftX / 256) - 1;
  const maxTx = Math.floor((topLeftX + width) / 256) + 1;
  const minTy = Math.max(0, Math.floor(topLeftY / 256) - 1);
  const maxTy = Math.min(maxTile - 1, Math.floor((topLeftY + height) / 256) + 1);
  const stylePath = settings.theme === "light" ? "light" : "dark";
  const visibleKeys = new Set();

  for (let ty = minTy; ty <= maxTy; ty++) {
    for (let tx = minTx; tx <= maxTx; tx++) {
      const wrapTx = ((tx % maxTile) + maxTile) % maxTile;
      const key = source + (source === "osm" && liveMap.offline ? liveMap.offline.version : "") + "/" + stylePath + "/" + z + "/" + tx + "/" + ty;
      visibleKeys.add(key);
      let img = liveMap.tiles.get(key);
      if (!img) {
        img = document.createElement("img");
        img.className = "live-map-tile";
        img.alt = "";
        img.draggable = false;
        img.decoding = "async";
        const tileUrl = liveTileUrl(z, wrapTx, ty, stylePath);
        img.addEventListener("load", function () {
          this.dataset.failed = "";
          this.classList.add("loaded");
          liveMap.stalledSeconds = 0;
          updateLiveMapStatus();
        });
        let attempts = 0;
        img.addEventListener("error", function () {
          const tile = this;
          tile.dataset.failed = "1";
          updateLiveMapStatus();
          // A tile missing from the offline file will not appear by itself.
          if (source === "osm") return;
          // Retry while the tile is still on screen (e.g. the network came back).
          setTimeout(() => {
            if (tile.parentNode && !tile.classList.contains("loaded")) {
              tile.src = tileUrl + "&retry=" + Date.now();
            }
          }, TILE_RETRY_MS[Math.min(attempts++, TILE_RETRY_MS.length - 1)]);
        });
        img.src = tileUrl;
        container.appendChild(img);
        liveMap.tiles.set(key, img);
      }
      const px = Math.round(tx * 256 - topLeftX);
      const py = Math.round(ty * 256 - topLeftY);
      img.style.transform = "translate(" + px + "px," + py + "px)";
    }
  }

  for (const [key, img] of liveMap.tiles.entries()) {
    if (!visibleKeys.has(key)) {
      if (img.parentNode) img.parentNode.removeChild(img);
      liveMap.tiles.delete(key);
    }
  }

  updateLiveMapStatus();
  renderTraffic();

  const carScreenX = Math.round(carWorld.x - topLeftX);
  const carScreenY = Math.round(carWorld.y - topLeftY);
  carEl.style.left = carScreenX + "px";
  carEl.style.top = carScreenY + "px";
  carEl.style.transform = "rotate(" + Math.round(liveMap.bearing) + "deg)";
}

function updateNativeMapOverlays() {
  if (!nativeLocation) return;
  const loc = nativeLocationState;
  const turnBtn = byId("map-turn-btn");
  const destBtn = byId("map-dest-btn");
  const credit = byId("map-credit");
  if (credit) {
    credit.textContent = liveMap.source === "osm" ? "Offline xarita · © OpenStreetMap" : "Jonli xarita · © Yandex";
  }
  if (destBtn) {
    destBtn.removeAttribute("data-dialog");
    destBtn.dataset.service = "map";
    byId("destination-name").textContent = mapAppName;
    byId("destination-meta").textContent = "To‘liq navigatsiyani ochish";
  }
  if (turnBtn) {
    byId("turn-icon").textContent = "my_location";
    if (!loc || !loc.permissionGranted) {
      byId("turn-distance").textContent = "GPS ruxsati";
      byId("turn-street").textContent = "Joylashuvni yoqish uchun bosing";
    } else if (loc.hasFix) {
      const spd = nativeStatus && typeof nativeStatus.speedKmh === "number"
        ? nativeStatus.speedKmh
        : (typeof loc.speedKmh === "number" ? loc.speedKmh : 0);
      byId("turn-distance").textContent = formatVehicleNumber(spd) + "\u00a0km/soat";
      byId("turn-street").textContent = "GPS jonli · " + loc.lat.toFixed(4) + ", " + loc.lon.toFixed(4);
    } else {
      byId("turn-distance").textContent = "GPS qidirilmoqda";
      byId("turn-street").textContent = "Toshkent markazi ko‘rsatilmoqda";
    }
  }
}

function refreshNativeLocation() {
  if (!nativeLocation) return;
  const snapshot = nativeLauncher.locationSnapshot();
  if (snapshot === lastLocationSnapshot) return;
  try {
    nativeLocationState = JSON.parse(snapshot);
    lastLocationSnapshot = snapshot;
    if (nativeLocationState.hasFix && typeof nativeLocationState.lat === "number" && typeof nativeLocationState.lon === "number") {
      liveMap.lat = nativeLocationState.lat;
      liveMap.lon = nativeLocationState.lon;
      if (typeof nativeLocationState.bearing === "number") {
        liveMap.bearing = nativeLocationState.bearing;
      }
    }
    updateNativeMapOverlays();
    renderLiveMap();
  } catch (invalid) {
    // Ignore malformed snapshot
  }
}

function layoutMap() {
  mapLayoutPending = false;
  const width = mapView.clientWidth;
  const height = mapView.clientHeight;
  if (!width || !height) return;

  const scale = Math.max(width / atlasSize.width, height / atlasSize.height) * mapState.zoom;
  const x = (width - atlasSize.width * scale) / 2 + mapState.x;
  const y = (height - atlasSize.height * scale) / 2 + mapState.y;
  mapScene.style.transform = `translate(${x}px, ${y}px) scale(${scale})`;
  if (nativeLocation) renderLiveMap();
}

function renderMapLabels() {
  const labels = byId("map-labels");
  for (const label of mapLabels) {
    const text = document.createElementNS(labels.namespaceURI, "text");
    const angle = (label.angle || 0) * 180 / Math.PI;
    text.setAttribute("transform", `translate(${label.x} ${label.y}) rotate(${angle})`);
    text.setAttribute("font-size", label.size);
    text.setAttribute("font-weight", label.weight || 630);
    text.textContent = label.name;
    labels.append(text);
  }
}

function updateMapRoute(points) {
  const path = "M " + points.map((point) => point.join(",")).join(" L ");
  byId("route-outline").setAttribute("d", path);
  byId("route-line").setAttribute("d", path);
  const [startX, startY] = points[0];
  byId("route-start").setAttribute("cx", startX);
  byId("route-start").setAttribute("cy", startY);
  const [endX, endY] = points[points.length - 1];
  byId("route-end").setAttribute("transform", `translate(${endX} ${endY})`);
}

function formatTrackTime(seconds) {
  const minutes = Math.floor(seconds / 60);
  return minutes + ":" + String(seconds % 60).padStart(2, "0");
}

function updateProgress() {
  const duration = tracks[player.index].duration;
  const seek = byId("seek");
  seek.max = duration;
  seek.value = player.seconds;
  seek.style.setProperty("--played", (100 * player.seconds / duration) + "%");
  byId("progress-time").textContent = formatTrackTime(player.seconds);
  byId("duration-time").textContent = formatTrackTime(duration);
  seek.setAttribute("aria-valuetext", formatTrackTime(player.seconds) + " / " + formatTrackTime(duration));
}

// Synced lyrics from lrclib.net for whatever plays, kept on the device so a track asks only once.
const LYRICS_KEEP = 150;
const LYRICS_RETRY_MS = 6 * 3600000;
const lyrics = { key: "", lines: null, loading: "", shown: "" };

function lyricWords(text) {
  return String(text || "").toLowerCase().replace(/\(.*?\)|\[.*?\]|feat\..*$/g, " ").replace(/[^\p{L}\p{N}]+/gu, " ").trim();
}

function parseLrc(text) {
  const lines = [];
  for (const row of String(text || "").split(/\r?\n/)) {
    const stamps = row.match(/\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?\]/g);
    if (!stamps) continue;
    const words = row.replace(/\[[^\]]*\]/g, "").replace(/<[^>]*>/g, "").trim();
    for (const stamp of stamps) {
      const parts = stamp.slice(1, -1).split(/[:.]/);
      const fraction = parts[2] ? Number("0." + parts[2]) : 0;
      lines.push([Number(parts[0]) * 60 + Number(parts[1]) + fraction, words]);
    }
  }
  return lines.sort((a, b) => a[0] - b[0]);
}

/** The best synced candidate, or null: same title, a known artist must match, length within 15 s. */
function pickLyrics(candidates, title, artist, durationSec) {
  let best = null;
  let bestGap = Infinity;
  for (const candidate of Array.isArray(candidates) ? candidates : []) {
    if (!candidate || !candidate.syncedLyrics || candidate.instrumental) continue;
    const name = lyricWords(candidate.trackName);
    if (!name || (name !== title && name.indexOf(title) < 0 && title.indexOf(name) < 0)) continue;
    const by = lyricWords(candidate.artistName);
    if (artist && by && by.indexOf(artist) < 0 && artist.indexOf(by) < 0) continue;
    const gap = durationSec > 0 && candidate.duration > 0 ? Math.abs(candidate.duration - durationSec) : 10;
    if (gap > 15 || gap >= bestGap) continue;
    best = candidate;
    bestGap = gap;
  }
  return best;
}

function readLyricCache() {
  try {
    return JSON.parse(localStorage.getItem("byd-launcher:lyrics-cache")) || {};
  } catch (unreadable) {
    return {};
  }
}

function storeLyrics(key, lines) {
  const cache = readLyricCache();
  cache[key] = { at: Date.now(), lines };
  const keys = Object.keys(cache).sort((a, b) => cache[a].at - cache[b].at);
  while (keys.length > LYRICS_KEEP) delete cache[keys.shift()];
  try {
    localStorage.setItem("byd-launcher:lyrics-cache", JSON.stringify(cache));
  } catch (full) {
    // The text still shows for this track.
  }
}

function loadLyrics(key, title, artist, durationSec) {
  const cached = readLyricCache()[key];
  if (cached && (cached.lines.length || Date.now() - cached.at < LYRICS_RETRY_MS)) {
    lyrics.lines = cached.lines;
    return;
  }
  lyrics.lines = null;
  if (navigator.onLine === false || lyrics.loading === key || typeof fetch !== "function") return;
  lyrics.loading = key;
  const query = "track_name=" + encodeURIComponent(title) + (artist ? "&artist_name=" + encodeURIComponent(artist) : "");
  fetch("https://lrclib.net/api/search?" + query)
    .then((response) => (response.ok ? response.json() : []))
    .then((found) => {
      const match = pickLyrics(found, lyricWords(title), lyricWords(artist), durationSec);
      const lines = match ? parseLrc(match.syncedLyrics) : [];
      storeLyrics(key, lines);
      if (lyrics.key === key) lyrics.lines = lines;
    })
    .catch(() => {
      // No network or no answer: try again when the track comes round.
    })
    .then(() => {
      if (lyrics.loading === key) lyrics.loading = "";
    });
}

function renderLyric(title, artist, durationSec, positionSec) {
  const line = byId("track-lyric");
  const key = title && settings.lyrics === "on" ? lyricWords(title) + "|" + lyricWords(artist) : "";
  if (key !== lyrics.key) {
    lyrics.key = key;
    lyrics.lines = null;
    if (key && lyricWords(title)) loadLyrics(key, title, artist, durationSec);
  }
  let text = "";
  if (key && lyrics.lines) {
    for (const row of lyrics.lines) {
      if (row[0] > positionSec + 0.4) break;
      text = row[1];
    }
  }
  if (text !== lyrics.shown) {
    lyrics.shown = text;
    line.textContent = text;
    line.hidden = text === "";
  }
}

// Today's forecast from open-meteo.com; the car's own sensor stays the temperature shown in the top bar.
const WEATHER_EVERY_MS = 30 * 60000;
const weather = { at: 0, loading: false };
const weatherNames = [
  [0, "Ochiq"], [2, "Biroz bulutli"], [3, "Bulutli"], [48, "Tuman"], [57, "Mayda yomg‘ir"], [67, "Yomg‘ir"],
  [77, "Qor"], [82, "Jala"], [86, "Qor"], [99, "Momaqaldiroq"],
];

function weatherName(code) {
  for (const entry of weatherNames) if (code <= entry[0]) return entry[1];
  return "";
}

function renderWeather(day) {
  const tile = byId("weather-tile");
  tile.hidden = !day;
  if (!day) return;
  const sign = (value) => (value > 0 ? "+" : "") + Math.round(value);
  byId("weather-value").textContent = sign(day.min) + "…" + sign(day.max) + "°C";
  const parts = [weatherName(day.code)];
  if (day.rain >= 20) parts.push("yog‘in " + Math.round(day.rain) + "%");
  if (day.wind >= 8) parts.push("shamol " + Math.round(day.wind) + " m/s");
  byId("weather-sub").textContent = parts.filter(Boolean).join(" · ");
}

function refreshWeather() {
  if (settings.weather !== "on") {
    renderWeather(null);
    weather.at = 0;
    return;
  }
  const place = nativeLocation ? nativeLocationState : { hasFix: true, lat: 41.31, lon: 69.28 };
  if (weather.loading || Date.now() - weather.at < WEATHER_EVERY_MS || navigator.onLine === false
      || !place || !place.hasFix || typeof fetch !== "function") return;
  weather.loading = true;
  // Two decimals is about a kilometre: enough for a forecast, not the car's exact position.
  const url = "https://api.open-meteo.com/v1/forecast?latitude=" + place.lat.toFixed(2) + "&longitude=" + place.lon.toFixed(2)
    + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max"
    + "&wind_speed_unit=ms&timezone=auto&forecast_days=1";
  fetch(url)
    .then((response) => (response.ok ? response.json() : null))
    .then((data) => {
      const daily = data && data.daily;
      if (!daily || !daily.temperature_2m_max || typeof daily.temperature_2m_max[0] !== "number") return;
      weather.at = Date.now();
      renderWeather({
        min: daily.temperature_2m_min[0], max: daily.temperature_2m_max[0], code: daily.weather_code[0],
        rain: (daily.precipitation_probability_max || [0])[0] || 0, wind: (daily.wind_speed_10m_max || [0])[0] || 0,
      });
    })
    .catch(() => {
      // Offline: the tile keeps the last forecast or stays hidden.
    })
    .then(() => {
      weather.loading = false;
    });
}

function renderNativeMedia() {
  const m = nativeMediaState;
  const appBtn = byId("music-app-name");
  const titleEl = byId("track-title");
  const artistEl = byId("track-artist");
  const coverEl = byId("track-cover");
  const artEl = byId("track-art");
  const seek = byId("seek");
  const playBtn = byId("toggle-play");
  const progEl = byId("progress-time");
  const durEl = byId("duration-time");

  coverEl.dataset.track = "0";
  if (m && m.active) {
    if (appBtn) appBtn.textContent = m.appLabel || "Yandex Music";
    titleEl.textContent = m.title || m.appLabel || "Musiqa";
    artistEl.textContent = m.artist || (m.playing ? "Ijro etilmoqda" : "Pauzada");
    if (m.artDataUrl && artEl) {
      if (artEl.src !== m.artDataUrl) artEl.src = m.artDataUrl;
      artEl.hidden = false;
    } else if (artEl) {
      artEl.hidden = true;
    }
    const dur = typeof m.durationSec === "number" && m.durationSec > 0 ? m.durationSec : 0;
    const pos = typeof m.positionSec === "number" && m.positionSec >= 0 ? m.positionSec : 0;
    const clampedPos = dur > 0 ? Math.min(dur, pos) : 0;
    seek.max = dur > 0 ? dur : 1;
    seek.value = clampedPos;
    seek.disabled = !m.canSeek || dur <= 0;
    seek.style.setProperty("--played", dur > 0 ? (100 * clampedPos / dur) + "%" : "0%");
    progEl.textContent = dur > 0 ? formatTrackTime(clampedPos) : "—";
    durEl.textContent = dur > 0 ? formatTrackTime(dur) : "—";
    seek.setAttribute("aria-valuetext", dur > 0 ? formatTrackTime(clampedPos) + " / " + formatTrackTime(dur) : "—");
    playBtn.setAttribute("aria-label", m.playing ? "Pauza" : "Ijro etish");
    playBtn.firstElementChild.textContent = m.playing ? "pause" : "play_arrow";
    renderLyric(m.title || "", m.artist || "", dur, clampedPos);
  } else {
    renderLyric("", "", 0, 0);
    if (appBtn) appBtn.textContent = "Yandex Music";
    if (artEl) artEl.hidden = true;
    const granted = Boolean(m && m.permissionGranted);
    titleEl.textContent = "Yandex Music";
    artistEl.textContent = granted ? "Boshlash uchun ▶ bosing" : "Ruxsat uchun: Sozlamalar";
    seek.max = 1;
    seek.value = 0;
    seek.disabled = true;
    seek.style.setProperty("--played", "0%");
    progEl.textContent = "—";
    durEl.textContent = "—";
    seek.setAttribute("aria-valuetext", "—");
    playBtn.setAttribute("aria-label", "Ijro etish");
    playBtn.firstElementChild.textContent = "play_arrow";
  }
}

function refreshNativeMedia() {
  if (!nativeMedia) return;
  const snapshot = nativeLauncher.mediaSnapshot();
  if (snapshot === lastMediaSnapshot) return;
  try {
    nativeMediaState = JSON.parse(snapshot);
    lastMediaSnapshot = snapshot;
    renderNativeMedia();
  } catch (invalid) {
    // Ignore malformed snapshot
  }
}

function sendMediaControl(action, seekMs) {
  if (!nativeMedia || typeof nativeLauncher.mediaControl !== "function") return false;
  const ok = nativeLauncher.mediaControl(action, seekMs || 0);
  setTimeout(() => { lastMediaSnapshot = null; refreshNativeMedia(); }, 250);
  setTimeout(() => { lastMediaSnapshot = null; refreshNativeMedia(); }, 750);
  // Background start of a closed player takes a few seconds.
  setTimeout(() => { lastMediaSnapshot = null; refreshNativeMedia(); }, 2500);
  setTimeout(() => { lastMediaSnapshot = null; refreshNativeMedia(); }, 5000);
  return ok;
}

function refreshInstalledApps() {
  if (!nativeApps) return;
  const snapshot = nativeLauncher.installedApps();
  if (snapshot === lastAppsSnapshot) return;
  try {
    const data = JSON.parse(snapshot);
    lastAppsSnapshot = snapshot;
    updateMapApp(data);

    const notifBtn = byId("notification-access-btn");
    const notifLabel = byId("notification-access-label");
    if (notifBtn && notifLabel) {
      notifBtn.hidden = false;
      notifLabel.textContent = data.notificationAccess
        ? "Musiqa metama’lumotlari (Yoqilgan)"
        : "Musiqa metama’lumotlari (Ruxsat berish)";
    }

    const section = byId("installed-apps-section");
    const grid = byId("installed-apps-grid");
    const countEl = byId("installed-apps-count");
    const apps = Array.isArray(data.apps) ? data.apps : [];
    if (section && grid && countEl) {
      countEl.textContent = String(apps.length);
      section.hidden = apps.length === 0;
      grid.textContent = "";
      for (const app of apps) {
        const chip = document.createElement("button");
        chip.type = "button";
        chip.className = "installed-app-chip";
        chip.textContent = app.label || app.packageName;
        chip.dataset.launchPkg = app.packageName;
        chip.title = app.packageName;
        grid.appendChild(chip);
      }
    }
  } catch (invalid) {
    // Ignore malformed snapshot
  }
}

function updateTrack() {
  if (nativeMedia) {
    renderNativeMedia();
    return;
  }
  byId("track-title").textContent = tracks[player.index].title;
  byId("track-cover").dataset.track = String(player.index);
  const button = byId("toggle-play");
  button.setAttribute("aria-label", player.playing ? "Pauza" : "Ijro etish");
  button.firstElementChild.textContent = player.playing ? "pause" : "play_arrow";
  updateProgress();
}

function switchTrack(step) {
  player.index = (player.index + step + tracks.length) % tracks.length;
  player.seconds = 0;
  updateTrack();
  announce(tracks[player.index].title);
}

function updateDestination(id) {
  const destination = destinations[id];
  mapState.destination = id;
  updateMapRoute(destination.path);
  byId("destination-name").textContent = destination.name;
  byId("destination-meta").textContent = destination.meta;
  byId("turn-distance").textContent = destination.distance;
  byId("turn-street").textContent = destination.street;
  byId("turn-icon").textContent = destination.turn;
  for (const button of document.querySelectorAll("[data-destination]")) {
    button.setAttribute("aria-pressed", String(button.dataset.destination === id));
  }
  requestMapLayout();
}

function changeZoom(change) {
  if (nativeLocation) {
    const step = change > 0 ? 1 : change < 0 ? -1 : 0;
    liveMap.zoom = Math.min(LIVE_ZOOM_MAX, Math.max(LIVE_ZOOM_MIN, liveMap.zoom + step));
    byId("zoom-in").disabled = liveMap.zoom >= LIVE_ZOOM_MAX;
    byId("zoom-out").disabled = liveMap.zoom <= LIVE_ZOOM_MIN;
    requestMapLayout();
    return;
  }
  mapState.zoom = Math.min(2.2, Math.max(0.8, Math.round((mapState.zoom + change) * 100) / 100));
  byId("zoom-in").disabled = mapState.zoom === 2.2;
  byId("zoom-out").disabled = mapState.zoom === 0.8;
  requestMapLayout();
}

function recenterMap() {
  if (nativeLocation) {
    liveMap.following = true;
    liveMap.zoom = 15;
    changeZoom(0);
    return;
  }
  mapState.x = 0;
  mapState.y = 0;
  mapState.zoom = 1;
  changeZoom(0);
}

function setMapExpanded(expanded) {
  mapState.expanded = expanded;
  mapPanel.classList.toggle("expanded", expanded);
  const button = byId("expand-map");
  button.setAttribute("aria-expanded", String(expanded));
  button.setAttribute("aria-label", expanded ? "Bosh ekranga qaytish" : "Xaritani kattalashtirish");
  button.firstElementChild.textContent = expanded ? "fullscreen_exit" : "fullscreen";
  hiddenWhenExpanded.forEach((element) => {
    if ("inert" in element) element.inert = expanded;
    else element.style.visibility = expanded ? "hidden" : "";
  });
  button.focus({ preventScroll: true });
  requestMapLayout();
}

function shiftMap(dx, dy) {
  if (nativeLocation) {
    const center = liveMapCenter();
    const world = latLonToWorldPx(center.lat, center.lon, liveMap.zoom, liveMap.source);
    const moved = worldPxToLatLon(world.x - dx, world.y - dy, liveMap.zoom, liveMap.source);
    liveMap.viewLat = moved.lat;
    liveMap.viewLon = moved.lon;
    liveMap.following = false;
    requestMapLayout();
    return;
  }
  const limitX = mapView.clientWidth * .65;
  const limitY = mapView.clientHeight * .65;
  mapState.x = Math.max(-limitX, Math.min(limitX, mapState.x + dx));
  mapState.y = Math.max(-limitY, Math.min(limitY, mapState.y + dy));
  requestMapLayout();
}

function present(dialogName, trigger) {
  const next = byId(dialogName + "-dialog");
  const previous = document.querySelector("dialog[open]");
  if (previous === next) return;
  if (!previous) dialogOpener = trigger || document.activeElement;
  if (previous) previous.close();
  if (nativeApps && (dialogName === "apps" || dialogName === "settings")) {
    lastAppsSnapshot = null;
    refreshInstalledApps();
  }
  next.showModal();
}

function handleLauncherBack() {
  const dialog = document.querySelector("dialog[open]");
  if (dialog) {
    dialog.close();
    return true;
  }
  if (!mapState.expanded) return false;
  setMapExpanded(false);
  return true;
}

const services = {
  music: { name: "Yandex Music", icon: "music_note", detail: "Launcher’dagi Musiqa tugmasi BYD’da o‘rnatilgan Yandex Music ilovasini ochadi." },
  "android-auto": { name: "Android Auto", icon: "navigation", detail: "DiAuto proyeksiyasi Xiaomi 17’da USB yoki simsiz ulanish orqali ochiladi." },
  byd: { name: "BYD bosh ekrani", icon: "directions_car", detail: "Bu tugma avtomobilning zavod bosh ekraniga qaytaradi." },
};

function showService(key, trigger, error) {
  const selected = key === "map"
    ? { name: mapAppName, icon: "map", detail: "Xarita tugmasi BYD’da o‘rnatilgan Yandex Navigator’ni ochadi." }
    : services[key];
  byId("service-name").textContent = selected.name;
  byId("service-icon").textContent = selected.icon;
  byId("service-description").textContent = error == null ? selected.detail : error;
  const note = byId("service-note");
  note.hidden = Boolean(error);
  note.textContent = window.BydLauncher
    ? "Ushbu ilova ulanishi keyingi bosqichda qo‘shiladi."
    : "Brauzer prototipida ilova ochilishi namoyish qilinadi.";
  present("service", trigger);
}

function showLauncherAppError(key, message) {
  showService(key, undefined, message);
}

function openService(key, trigger) {
  if (nativeLauncher && (key === "android-auto" || key === "byd" || key === "music" || key === "map")) {
    const fromDestinations = Boolean(trigger && trigger.closest && trigger.closest("#destinations-dialog"));
    const dialog = document.querySelector("dialog[open]");
    if (dialog) dialog.close();
    if (key === "android-auto") {
      nativeLauncher.openDiAuto();
      return;
    }
    if (key === "byd") {
      nativeLauncher.openBydHome();
      return;
    }
    if (key === "music" && typeof nativeLauncher.openMusic === "function") {
      nativeLauncher.openMusic();
      return;
    }
    if (key === "map" && typeof nativeLauncher.openMap === "function") {
      if (fromDestinations) {
        const dest = destinations[mapState.destination];
        nativeLauncher.openMap(dest.query || dest.name, dest.lat || 0, dest.lon || 0);
      } else {
        nativeLauncher.openMap("", 0, 0);
      }
      return;
    }
  }
  showService(key, trigger);
}

function respondToCommand(raw) {
  const command = raw.trim().normalize("NFKC").toLocaleLowerCase("uz").replace(/[‘’ʻʼ']/g, "");
  let response;

  if (command.includes("chegara") || command.includes("80 foiz") || command.includes("90 foiz")) {
    if (nativeVehicle) {
      response = "Zaryad chegarasini o‘zgartirish keyingi APK bosqichida ulanadi.";
    } else {
      const target = command.includes("80") ? 80 : command.includes("100") ? 100 : 90;
      vehicleSdk.charging.limitPct = target;
      renderVehicleSdk();
      response = "Zaryad chegarasi " + target + " foizga o‘rnatildi.";
    }
  } else if (command.includes("shina") || command.includes("bosim") || command.includes("tpms")) {
    if (nativeVehicle) {
      const tpms = nativeStatus && nativeStatus.tpms ? nativeStatus.tpms : null;
      if (tpms && tpms.fl && tpms.fr && tpms.rl && tpms.rr) {
        response = "Shina bosimi: old " + formatBar(tpms.fl.bar) + " / " + formatBar(tpms.fr.bar)
          + " bar, orqa " + formatBar(tpms.rl.bar) + " / " + formatBar(tpms.rr.bar) + " bar.";
      } else {
        response = "Shina bosimi ma’lumoti hali mavjud emas.";
      }
    } else {
      const t = vehicleSdk.tpms;
      const low = t.rr.bar < 2.0 ? " Diqqat: orqa o‘ng shina bosimi past!" : " Barcha shinalar me’yorda.";
      response = "Namuna shina bosimi: old " + formatVehicleNumber(t.fl.bar) + " / " + formatVehicleNumber(t.fr.bar)
        + " bar, orqa " + formatVehicleNumber(t.rl.bar) + " / " + formatVehicleNumber(t.rr.bar) + " bar." + low;
    }
  } else if (command.includes("havo") || command.includes("pm2") || command.includes("pm 2")) {
    if (nativeVehicle) {
      const pm = nativeStatus && nativeStatus.pm25 ? nativeStatus.pm25 : null;
      response = pm
        ? "Havo sifati: salonda PM2.5 " + pm.inside + ", tashqarida " + pm.outside + " µg/m³."
        : "PM2.5 havo sifati ma’lumoti hali mavjud emas.";
    } else {
      response = "Havo sifati: salonda PM2.5 " + vehicleSdk.pm25.inside + ", tashqarida " + vehicleSdk.pm25.outside
        + " µg/m³. Havo aylanishi: " + (climate.cycleMode === "internal" ? "ichki aylanish." : "tashqi havo.");
    }
  } else if (command.includes("ichki aylanish") || command.includes("aylanish")) {
    if (nativeClimate) {
      if (typeof nativeLauncher.setClimateCycleMode === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateCycleMode("internal"));
        response = "Ichki aylanish buyrug‘i yuborildi.";
      } else {
        response = "Ichki aylanish boshqaruvi mavjud emas.";
      }
    } else {
      climate.cycleMode = "internal";
      renderClimate();
      response = "Salon havosi ichki aylanish rejimiga o‘tkazildi.";
    }
  } else if (command.includes("rul") && command.includes("isit")) {
    if (nativeClimate) {
      response = "Ushbu modelda rul isitish boshqaruvi zavod SDK’da mavjud emas.";
    } else {
      climate.steeringHeat = true;
      renderClimate();
      response = "Rul isitish yoqildi.";
    }
  } else if (command.includes("trip") || command.includes("safar")) {
    if (vehicleValues !== null) {
      const t1 = vehicleValues.trip1Km;
      const t2 = vehicleValues.trip2Km;
      if (t1 || t2) {
        const parts = [];
        if (t1) parts.push("Trip 1: " + formatVehicleNumber(t1.value) + " kilometr");
        if (t2) parts.push("Trip 2: " + formatVehicleNumber(t2.value) + " kilometr");
        response = parts.join(", ") + ".";
      } else {
        response = "Safar masofasi ma’lumoti hali mavjud emas.";
      }
    } else {
      response = "Namuna: Trip 1 " + formatVehicleNumber(mileageSamples.STATISTIC_DD_MILEAGE1)
        + " kilometr, Trip 2 " + formatVehicleNumber(mileageSamples.STATISTIC_DD_MILEAGE2) + " kilometr.";
    }
  } else if (command.includes("12 volt") || command.includes("12v")) {
    if (nativeVehicle) {
      const auxV = nativeStatus && typeof nativeStatus.auxBatteryV === "number" ? nativeStatus.auxBatteryV : null;
      response = auxV !== null
        ? "12V akkumulyator: " + formatVehicleNumber(auxV) + " volt."
        : "12V akkumulyator ma’lumoti mavjud emas.";
    } else {
      response = "Namuna: 12V akkumulyator " + formatVehicleNumber(vehicleSdk.auxBatteryV) + " volt, holati me’yorda.";
    }
  } else if (command.includes("oyna") && command.includes("yop")) {
    if (nativeVehicle) {
      response = "Oynalarni boshqarish keyingi APK bosqichida ulanadi.";
    } else if (vehicleSdk.gear !== "P") {
      response = "Oynalarni yopish uchun avtomobil Park (P) holatida bo‘lishi kerak.";
    } else {
      vehicleSdk.body.windows = "close";
      renderVehicleSdk();
      response = "Barcha oynalar yopildi.";
    }
  } else if (command.includes("zaryad") || command.includes("batareya")) {
    if (vehicleValues === null) {
      response = "Namuna: zaryad 97 foiz, qolgan masofa 465 kilometr.";
    } else {
      const soc = vehicleValues.socPct;
      const range = vehicleValues.estimatedRangeKm;
      const answers = [];
      if (soc) answers.push(`${soc.stale ? "So‘nggi ma’lum " : ""}zaryad ${formatVehicleNumber(soc.value)} foiz.`);
      if (range) answers.push(`${range.stale ? "So‘nggi ma’lum " : ""}qolgan masofa ${formatVehicleNumber(range.value)} kilometr.`);
      response = answers.join(" ") || "Avtomobilning zaryad ma’lumoti mavjud emas.";
    }
  } else if (command.includes("ekopark") || command.includes("tashkent city") || command.includes("amir temur")) {
    const destId = command.includes("ekopark") ? "park" : command.includes("amir temur") ? "square" : "city";
    updateDestination(destId);
    recenterMap();
    const dest = destinations[destId];
    if (nativeLauncher && typeof nativeLauncher.openMap === "function") {
      nativeLauncher.openMap(dest.query || dest.name, dest.lat || 0, dest.lon || 0);
      response = mapAppName + " orqali " + dest.name + " manziliga marshrut ochildi.";
    } else {
      response = dest.name + " uchun namuna marshruti tanlandi.";
    }
  } else if (command.includes("keyingi")) {
    if (nativeMedia) {
      sendMediaControl("next", 0);
      response = "Keyingi qo‘shiqqa o‘tkazildi.";
    } else {
      switchTrack(1);
      response = "Tanlandi: " + tracks[player.index].title + ".";
    }
  } else if (command.includes("oldingi")) {
    if (nativeMedia) {
      sendMediaControl("previous", 0);
      response = "Oldingi qo‘shiqqa qaytarildi.";
    } else {
      switchTrack(-1);
      response = "Tanlandi: " + tracks[player.index].title + ".";
    }
  } else if (command.includes("xarita") && command.includes("och")) {
    openService("map");
    return;
  } else if (command.includes("musiqa") && command.includes("och")) {
    openService("music");
    return;
  } else if (command.includes("pauza") || command.includes("toxtat")) {
    if (nativeMedia) {
      sendMediaControl("pause", 0);
      response = "Musiqa pauzaga qo‘yildi.";
    } else {
      player.playing = false;
      updateTrack();
      response = "Namuna ijrosi pauzada.";
    }
  } else if (command.includes("musiqa") && (command.includes("qoy") || command.includes("davom"))) {
    if (nativeMedia) {
      sendMediaControl("play", 0);
      response = "Musiqa ijro etilmoqda.";
    } else {
      player.playing = true;
      updateTrack();
      response = "Namuna ijrosi davom etmoqda.";
    }
  } else {
    response = "Buyruq tanilmadi.";
  }

  return response;
}

document.addEventListener("click", (event) => {
  const button = event.target.closest("button");
  if (!button) return;

  if (button.id === "map-turn-btn" && nativeLocation && nativeLocationState && !nativeLocationState.permissionGranted
      && typeof nativeLauncher.requestLocationPermission === "function") {
    nativeLauncher.requestLocationPermission();
    return;
  }
  if (button.hasAttribute("data-close")) button.closest("dialog").close();
  if (button.dataset.dialog) present(button.dataset.dialog, button);
  if (button.dataset.service) openService(button.dataset.service, button);
  if (button.dataset.launchPkg && nativeLauncher && typeof nativeLauncher.launchApp === "function") {
    const dialog = button.closest("dialog");
    if (dialog) dialog.close();
    nativeLauncher.launchApp(button.dataset.launchPkg);
    return;
  }
  if (button.dataset.destination) {
    updateDestination(button.dataset.destination);
    recenterMap();
    button.closest("dialog").close();
    announce(destinations[mapState.destination].name + " tanlandi.");
  }
});

for (const dialog of document.querySelectorAll("dialog")) {
  dialog.addEventListener("close", () => {
    if (!document.querySelector("dialog[open]")) {
      if (dialogOpener) dialogOpener.focus({ preventScroll: true });
      dialogOpener = null;
    }
  });
  dialog.addEventListener("click", (event) => {
    if (event.target !== dialog) return;
    const bounds = dialog.getBoundingClientRect();
    if (event.clientX < bounds.left || event.clientX > bounds.right
      || event.clientY < bounds.top || event.clientY > bounds.bottom) dialog.close();
  });
}

byId("settings-dialog").addEventListener("change", (event) => {
  const { name, value } = event.target;
  if (name === "theme" || name === "mapSource" || name === "traffic" || name === "lyrics" || name === "weather" || name === "speedLimit") {
    savePreference(name, value);
    applyPreferences();
  }
});

if (nativeLauncher && typeof nativeLauncher.openNotificationAccessSettings === "function") {
  const notifBtn = byId("notification-access-btn");
  if (notifBtn) {
    notifBtn.hidden = false;
    notifBtn.addEventListener("click", () => nativeLauncher.openNotificationAccessSettings());
  }
}

if (nativeLauncher && typeof nativeLauncher.showDiagnostics === "function") {
  const diagnostics = byId("adb-diagnostics");
  diagnostics.hidden = false;
  diagnostics.addEventListener("click", () => nativeLauncher.showDiagnostics());
}

if (nativeLauncher && typeof nativeLauncher.showMicTest === "function") {
  const micTest = byId("mic-test");
  micTest.hidden = false;
  micTest.addEventListener("click", () => nativeLauncher.showMicTest());
}

if (nativeLauncher && typeof nativeLauncher.showKeyTest === "function") {
  const keyTest = byId("key-test");
  keyTest.hidden = false;
  keyTest.addEventListener("click", () => nativeLauncher.showKeyTest());
}

byId("ac-toggle").addEventListener("click", () => {
  if (nativeClimate) {
    if (climate.ac !== null) sendClimateCommand(() => nativeLauncher.setClimatePower(!climate.ac));
    return;
  }
  climate.ac = !climate.ac;
  renderClimate();
  announce(climate.ac ? "Konditsioner yoqildi." : "Konditsioner o‘chirildi.");
});

for (const button of temperatureButtons) {
  button.addEventListener("click", () => {
    const step = Number(button.dataset.temperature);
    if (nativeClimate) {
      sendClimateCommand(() => nativeLauncher.stepClimateTemperature(step));
      return;
    }
    climate.temperature += step;
    renderClimate();
    announce(`Konditsioner harorati ${climate.temperature} daraja.`);
  });
}

for (const button of seatButtons) {
  button.addEventListener("click", () => {
    const { seat, seatMode } = button.dataset;
    const current = climate.seats[seat][seatMode];
    if (current === null) return;
    const level = (current + 1) % 3;
    if (nativeClimate) {
      sendClimateCommand(() => nativeLauncher.setSeatClimate(seat === "driver" ? 1 : 2, seatMode === "heat", level));
      return;
    }
    climate.seats[seat][seatMode] = level;
    renderClimate();
    const status = level ? `${level}-daraja` : "o‘chiq";
    announce(`${seatNames[seat]} o‘rindig‘ini ${seatModeNames[seatMode]}: ${status}.`);
  });
}

// Extended Climate Dialog controls (BYDAutoAcDevice / BYDAutoSettingDevice)
for (const button of document.querySelectorAll("[data-ac-toggle]")) {
  button.addEventListener("click", () => {
    const key = button.dataset.acToggle;
    if (nativeClimate) {
      if (key === "sync" && typeof nativeLauncher.setClimateSync === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateSync(!climate.sync));
      } else if (key === "frontDefrost" && typeof nativeLauncher.setClimateDefrost === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateDefrost(1, !climate.frontDefrost));
      } else if (key === "rearDefrost" && typeof nativeLauncher.setClimateDefrost === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateDefrost(2, !climate.rearDefrost));
      }
      return;
    }
    climate[key] = !climate[key];
    if (key === "frontDefrost" && climate.frontDefrost) climate.auto = false;
    renderClimate();
    announce(button.textContent.trim() + ": " + (climate[key] ? "yoqildi." : "o‘chirildi."));
  });
}

byId("fan-down").addEventListener("click", () => {
  if (!climate.ac || climate.fanLevel === null || climate.fanLevel <= 1) return;
  const target = Math.max(1, climate.fanLevel - 1);
  if (nativeClimate) {
    if (typeof nativeLauncher.setClimateWindLevel === "function") {
      sendClimateCommand(() => nativeLauncher.setClimateWindLevel(target));
    }
    return;
  }
  climate.fanLevel = target;
  climate.auto = false;
  renderClimate();
  announce("Ventilyator tezligi " + climate.fanLevel + ".");
});

byId("fan-up").addEventListener("click", () => {
  if (!climate.ac || climate.fanLevel === null || climate.fanLevel >= 7) return;
  const target = Math.min(7, climate.fanLevel + 1);
  if (nativeClimate) {
    if (typeof nativeLauncher.setClimateWindLevel === "function") {
      sendClimateCommand(() => nativeLauncher.setClimateWindLevel(target));
    }
    return;
  }
  climate.fanLevel = target;
  climate.auto = false;
  renderClimate();
  announce("Ventilyator tezligi " + climate.fanLevel + ".");
});

for (const bar of document.querySelectorAll("[data-fan]")) {
  bar.addEventListener("click", () => {
    if (!climate.ac) return;
    const target = Number(bar.dataset.fan);
    if (nativeClimate) {
      if (typeof nativeLauncher.setClimateWindLevel === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateWindLevel(target));
      }
      return;
    }
    climate.fanLevel = target;
    climate.auto = false;
    renderClimate();
    announce("Ventilyator tezligi " + climate.fanLevel + ".");
  });
}

for (const button of document.querySelectorAll("[data-wind-mode]")) {
  button.addEventListener("click", () => {
    if (!climate.ac) return;
    const target = button.dataset.windMode;
    if (nativeClimate) {
      if (typeof nativeLauncher.setClimateWindMode === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateWindMode(target));
      }
      return;
    }
    climate.windMode = target;
    climate.auto = false;
    renderClimate();
    announce("Havo yo‘nalishi: " + button.textContent.trim() + ".");
  });
}

for (const button of document.querySelectorAll("[data-cycle-mode]")) {
  button.addEventListener("click", () => {
    const target = button.dataset.cycleMode;
    if (nativeClimate) {
      if (typeof nativeLauncher.setClimateCycleMode === "function") {
        sendClimateCommand(() => nativeLauncher.setClimateCycleMode(target));
      }
      return;
    }
    climate.cycleMode = target;
    if (!nativeVehicle && vehicleSdk.smogSim) {
      vehicleSdk.pm25.inside = climate.cycleMode === "internal" ? 16 : 44;
      renderVehicleSdk();
    } else {
      renderClimate();
    }
    announce(climate.cycleMode === "internal" ? "Ichki aylanish yoqildi." : "Tashqi havo rejimi tanlandi.");
  });
}

byId("pm25-enable-recirc").addEventListener("click", () => {
  if (nativeClimate) {
    if (typeof nativeLauncher.setClimateCycleMode === "function") {
      sendClimateCommand(() => nativeLauncher.setClimateCycleMode("internal"));
    }
    return;
  }
  climate.cycleMode = "internal";
  if (!nativeVehicle) {
    vehicleSdk.pm25.inside = vehicleSdk.smogSim ? 16 : 14;
    renderVehicleSdk();
  } else {
    renderClimate();
  }
  announce("PM2.5 uchun ichki aylanish yoqildi.");
});

byId("steering-heat-btn").addEventListener("click", () => {
  if (nativeClimate) return;
  climate.steeringHeat = !climate.steeringHeat;
  renderClimate();
  announce(climate.steeringHeat ? "Rul isitish yoqildi." : "Rul isitish o‘chirildi.");
});

// Vehicle SDK controls & simulation triggers
byId("gear-indicator").addEventListener("click", () => {
  if (nativeVehicle) return;
  const idx = gearOrder.indexOf(vehicleSdk.gear);
  vehicleSdk.gear = gearOrder[(idx + 1) % gearOrder.length];
  renderVehicleSdk();
  announce("Vites: " + gearNames[vehicleSdk.gear] + ".");
});

for (const button of document.querySelectorAll("[data-charge-limit]")) {
  button.addEventListener("click", () => {
    const pct = Number(button.dataset.chargeLimit);
    if (nativeVehicle) {
      if (typeof nativeLauncher.setVehicleChargeLimit === "function") {
        sendVehicleCommand(() => nativeLauncher.setVehicleChargeLimit(pct));
      }
      return;
    }
    vehicleSdk.charging.limitPct = pct;
    renderVehicleSdk();
    announce("Zaryad chegarasi " + vehicleSdk.charging.limitPct + " foiz.");
  });
}

for (const button of document.querySelectorAll("[data-regen]")) {
  button.addEventListener("click", () => {
    const mode = button.dataset.regen;
    if (nativeVehicle) {
      if (typeof nativeLauncher.setVehicleRegen === "function") {
        sendVehicleCommand(() => nativeLauncher.setVehicleRegen(mode));
      }
      return;
    }
    vehicleSdk.charging.regen = mode;
    renderVehicleSdk();
    announce("Rekuperatsiya: " + (vehicleSdk.charging.regen === "high" ? "Kuchli." : "Standart."));
  });
}

byId("sim-charging-toggle").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.charging.active = !vehicleSdk.charging.active;
  renderVehicleSdk();
  announce(vehicleSdk.charging.active ? "DC zaryad namunasi yoqildi." : "DC zaryad namunasi o‘chirildi.");
});

for (const button of document.querySelectorAll("[data-window-action]")) {
  button.addEventListener("click", () => {
    if (nativeVehicle || vehicleSdk.gear !== "P") return;
    vehicleSdk.body.windows = button.dataset.windowAction;
    renderVehicleSdk();
    announce(vehicleSdk.body.windows === "vent" ? "Oynalar shamollatish holatida." : "Barcha oynalar yopildi.");
  });
}

byId("sunroof-toggle").addEventListener("click", () => {
  if (nativeVehicle || vehicleSdk.gear !== "P") return;
  vehicleSdk.body.sunroofOpen = !vehicleSdk.body.sunroofOpen;
  renderVehicleSdk();
  announce(vehicleSdk.body.sunroofOpen ? "Lyuk ochildi." : "Lyuk yopildi.");
});

byId("mirror-fold-btn").addEventListener("click", () => {
  if (nativeVehicle || vehicleSdk.gear !== "P") return;
  vehicleSdk.body.mirrorsFolded = !vehicleSdk.body.mirrorsFolded;
  renderVehicleSdk();
  announce(vehicleSdk.body.mirrorsFolded ? "Ko‘zgular buklandi." : "Ko‘zgular ochildi.");
});

byId("wireless-charge-btn").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.body.wirelessCharge = !vehicleSdk.body.wirelessCharge;
  renderVehicleSdk();
  announce(vehicleSdk.body.wirelessCharge ? "Simsiz zaryad yoqildi." : "Simsiz zaryad o‘chirildi.");
});

byId("child-lock-btn").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.body.childLock = !vehicleSdk.body.childLock;
  renderVehicleSdk();
  announce(vehicleSdk.body.childLock ? "Bolalar qulfi yoqildi." : "Bolalar qulfi o‘chirildi.");
});

byId("screen-rotate-btn").addEventListener("click", () => {
  if (nativeVehicle || vehicleSdk.gear !== "P") return;
  vehicleSdk.body.screenPortrait = !vehicleSdk.body.screenPortrait;
  renderVehicleSdk();
  announce(vehicleSdk.body.screenPortrait ? "Ekran vertikal holatga burildi." : "Ekran gorizontal holatga qaytdi.");
});

byId("ambient-power-btn").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.ambient.on = !vehicleSdk.ambient.on;
  renderVehicleSdk();
  announce(vehicleSdk.ambient.on ? "Salon yoritishi yoqildi." : "Salon yoritishi o‘chirildi.");
});

byId("ambient-brightness").addEventListener("input", (event) => {
  if (nativeVehicle) return;
  vehicleSdk.ambient.brightness = Number(event.target.value);
  renderVehicleSdk();
});

for (const sw of document.querySelectorAll("[data-ambient-color]")) {
  sw.addEventListener("click", () => {
    if (nativeVehicle || !vehicleSdk.ambient.on) return;
    vehicleSdk.ambient.color = sw.dataset.ambientColor;
    renderVehicleSdk();
    announce("Salon yoritish rangi: " + sw.getAttribute("aria-label") + ".");
  });
}

byId("sim-tpms-alert").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.tpmsAlertSim = !vehicleSdk.tpmsAlertSim;
  vehicleSdk.tpms.rr.bar = vehicleSdk.tpmsAlertSim ? 1.8 : 2.3;
  vehicleSdk.tpms.rr.temp = vehicleSdk.tpmsAlertSim ? 39 : 30;
  renderVehicleSdk();
  announce(vehicleSdk.tpmsAlertSim ? "Orqa o‘ng shina past bosim namunasi yoqildi." : "Shina bosimi me’yorga qaytdi.");
});

byId("sim-drive-mode").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.gear = vehicleSdk.gear === "P" ? "D" : "P";
  renderVehicleSdk();
  announce("Vites holati: " + gearNames[vehicleSdk.gear] + ".");
});

byId("sim-smog-mode").addEventListener("click", () => {
  if (nativeVehicle) return;
  vehicleSdk.smogSim = !vehicleSdk.smogSim;
  vehicleSdk.pm25.outside = vehicleSdk.smogSim ? 112 : 68;
  if (vehicleSdk.smogSim) {
    climate.cycleMode = "external";
    vehicleSdk.pm25.inside = 44;
  } else {
    climate.cycleMode = "internal";
    vehicleSdk.pm25.inside = 14;
  }
  renderVehicleSdk();
  announce(vehicleSdk.smogSim ? "Yuqori PM2.5 namunasi yoqildi." : "PM2.5 namunasi me’yorga qaytdi.");
});

byId("toggle-play").addEventListener("click", () => {
  if (nativeMedia) {
    sendMediaControl("toggle", 0);
    return;
  }
  player.playing = !player.playing;
  updateTrack();
});
byId("previous-track").addEventListener("click", () => {
  if (nativeMedia) {
    sendMediaControl("previous", 0);
    return;
  }
  switchTrack(-1);
});
byId("next-track").addEventListener("click", () => {
  if (nativeMedia) {
    sendMediaControl("next", 0);
    return;
  }
  switchTrack(1);
});
byId("seek").addEventListener("input", (event) => {
  if (nativeMedia) {
    const sec = Number(event.target.value);
    const maxSec = Number(event.target.max) || 1;
    event.target.style.setProperty("--played", (100 * sec / maxSec) + "%");
    byId("progress-time").textContent = formatTrackTime(sec);
    return;
  }
  player.seconds = Number(event.target.value);
  updateProgress();
});
byId("seek").addEventListener("change", (event) => {
  if (nativeMedia) {
    sendMediaControl("seek", Math.round(Number(event.target.value) * 1000));
  }
});

window.setInterval(() => {
  if (nativeMedia || !player.playing || document.hidden) return;
  if (player.seconds < tracks[player.index].duration) {
    player.seconds += 1;
    updateProgress();
  } else {
    switchTrack(1);
  }
}, 1000);

byId("zoom-in").addEventListener("click", () => changeZoom(0.2));
byId("zoom-out").addEventListener("click", () => changeZoom(-0.2));
byId("center-map").addEventListener("click", () => {
  recenterMap();
  announce("Xarita markazga qaytdi.");
});
byId("expand-map").addEventListener("click", () => setMapExpanded(!mapState.expanded));
byId("home-button").addEventListener("click", () => {
  recenterMap();
  window.scrollTo(0, 0);
});

document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && mapState.expanded && !document.querySelector("dialog[open]")) {
    setMapExpanded(false);
  }
});

mapView.addEventListener("keydown", (event) => {
  const moves = { ArrowLeft: [32, 0], ArrowRight: [-32, 0], ArrowUp: [0, 32], ArrowDown: [0, -32] };
  const direction = moves[event.key];
  if (!direction) return;
  event.preventDefault();
  shiftMap(...direction);
});

mapView.addEventListener("pointerdown", (event) => {
  if (pointer || event.button !== 0) return;
  pointer = { id: event.pointerId, x: event.clientX, y: event.clientY, dragging: false };
  mapView.setPointerCapture(event.pointerId);
});

mapView.addEventListener("pointermove", (event) => {
  if (!pointer || pointer.id !== event.pointerId) return;
  const dx = event.clientX - pointer.x;
  const dy = event.clientY - pointer.y;
  if (!pointer.dragging && Math.hypot(dx, dy) < 7) return;
  pointer.dragging = true;
  shiftMap(dx, dy);
  pointer.x = event.clientX;
  pointer.y = event.clientY;
});

mapView.addEventListener("pointerup", (event) => {
  if (!pointer || pointer.id !== event.pointerId || pointer.dragging) return;
  const rect = mapView.getBoundingClientRect();
  shiftMap(rect.left + rect.width / 2 - event.clientX, rect.top + rect.height / 2 - event.clientY);
});

mapView.addEventListener("lostpointercapture", () => { pointer = null; });

new ResizeObserver(requestMapLayout).observe(mapView);
const clockFormatter = new Intl.DateTimeFormat("uz-UZ", {
  hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "Asia/Tashkent",
});
const fullDateFormatter = new Intl.DateTimeFormat("uz-UZ", {
  day: "2-digit", month: "2-digit", year: "numeric",
  hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "Asia/Tashkent",
});
function formatFullChargeTime(epochMs) {
  const parts = {};
  for (const p of fullDateFormatter.formatToParts(new Date(epochMs))) {
    parts[p.type] = p.value;
  }
  return parts.day + "." + parts.month + "." + parts.year + " · " + parts.hour + ":" + parts.minute;
}
const mileageFormatter = new Intl.NumberFormat("uz-UZ", { maximumFractionDigits: 1 });
const barFormatter = new Intl.NumberFormat("uz-UZ", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const mileageSeparators = { group: "\u00a0", decimal: "," };
function formatVehicleNumber(value) {
  return mileageFormatter.formatToParts(value)
    .map((part) => mileageSeparators[part.type] || part.value)
    .join("");
}
function formatBar(value) {
  return barFormatter.formatToParts(value)
    .map((part) => mileageSeparators[part.type] || part.value)
    .join("");
}

if (nativeLauncher && typeof nativeLauncher.vehicleTelemetry === "function") {
  const mileageMetrics = {
    STATISTIC_TOTAL_MILEAGE: "odometerKm",
    STATISTIC_DD_MILEAGE1: "trip1Km",
    STATISTIC_DD_MILEAGE2: "trip2Km",
  };
  const readouts = [...document.querySelectorAll("[data-telemetry], [data-mileage]")];
  const sources = {
    byd: "BYD SDK",
    estimate: "Qolgan energiya va SOC asosidagi taxmin",
    local: "Launcher hisoblagichi (0,1 km ODO)",
  };
  const bydStatus = {
    loading: "BYD ma’lumoti o‘qilmoqda.",
    denied: "Bu APK’ga BYD telemetriyasini o‘qish ruxsati berilmagan.",
    unavailable: "Bu Android qurilmasida BYD SDK mavjud emas.",
    no_data: "BYD SDK qiymat qaytarmadi.",
    ready: "Manba · BYD SDK.",
  };

  document.querySelector(".gear").hidden = true;
  document.querySelectorAll("[data-browser-telemetry]").forEach((element) => { element.hidden = true; });
  byId("battery-energy-row").hidden = false;
  if (!nativeClimate) byId("climate-heading").textContent = "Iqlim · Namuna";
  const fullCharge = document.querySelector(".last-full-charge time");
  fullCharge.removeAttribute("datetime");
  fullCharge.textContent = "—";

  function refreshVehicleTelemetry() {
    return runGuarded("telemetry", refreshVehicleTelemetryNow);
  }

  function refreshVehicleTelemetryNow() {
    const now = new Date();
    const clock = byId("sample-clock");
    clock.textContent = clockFormatter.format(now);
    clock.dateTime = now.toISOString();
    const packet = JSON.parse(nativeLauncher.vehicleTelemetry());
    vehicleValues = Object.fromEntries(Object.entries(packet.values).map(([name, reading]) => [
      name, { ...reading, stale: reading.stale || !reading.observedAt || now.getTime() - reading.observedAt > 30000 },
    ]));
    for (const element of readouts) {
      const name = element.dataset.telemetry || mileageMetrics[element.dataset.mileage];
      const reading = vehicleValues[name];
      const prefix = element.hasAttribute("data-approx") ? "≈ " : "";
      const unit = element.dataset.unit || "";
      element.textContent = reading ? prefix + formatVehicleNumber(reading.value) + unit : "—";
      element.dataset.reading = !reading ? "unavailable" : reading.stale ? "stale" : "ready";
      element.title = !reading ? "Ma’lumot mavjud emas"
        : (reading.stale ? "Eskirgan · " : "") + sources[reading.source];
    }
    const soc = vehicleValues.socPct;
    const progress = document.querySelector(".charge-track");
    document.querySelector(".charge-unit").hidden = !soc;
    progress.value = soc ? soc.value : 0;
    progress.setAttribute("aria-valuetext", !soc ? "Ma’lumot mavjud emas"
      : formatVehicleNumber(soc.value) + "%" + (soc.stale ? ", eskirgan" : ""));

    const readings = Object.values(vehicleValues);
    const live = readings.some((reading) => !reading.stale);
    const stale = readings.some((reading) => reading.stale);
    const status = byId("telemetry-status");
    status.dataset.state = live ? "ready" : stale ? "stale" : "unavailable";
    const sdkLabel = { loading: "O‘qilmoqda", denied: "Ruxsat yo‘q", no_data: "Ma’lumot yo‘q" }[packet.byd] || "Ulanmagan";
    status.textContent = live ? (stale ? "Qisman eski" : "Jonli") : stale ? "Eskirgan" : sdkLabel;
    byId("battery-oem-cap-row").hidden = !vehicleValues.oemCapacityKwh;
    byId("battery-ah-row").hidden = !vehicleValues.factoryCapacityAh;
    byId("battery-to-row").hidden = !vehicleValues.maintenanceKm;
    if (byId("live-maint-val")) {
      byId("live-maint-val").textContent = vehicleValues.maintenanceKm && typeof vehicleValues.maintenanceKm.value === "number"
        ? formatVehicleNumber(vehicleValues.maintenanceKm.value) + "\u00a0km"
        : "—";
    }
    const observations = readings.map((reading) => reading.observedAt).filter((time) => time > 0);
    const latest = observations.length ? " So‘nggi o‘qish " + clockFormatter.format(new Date(Math.max(...observations))) + "." : "";
    const calcParts = [bydStatus[packet.byd]];
    if (vehicleValues.remainingEnergyKwh && vehicleValues.socPct && vehicleValues.estimatedCapacityKwh) {
      calcParts.push("Hisob: " + formatVehicleNumber(vehicleValues.remainingEnergyKwh.value) + " kWh ÷ "
        + formatVehicleNumber(vehicleValues.socPct.value) + "% = ≈ "
        + formatVehicleNumber(vehicleValues.estimatedCapacityKwh.value) + " kWh.");
    }
    if (vehicleValues.estimatedSohPct && vehicleValues.nominalCapacityKwh && vehicleValues.estimatedCapacityKwh) {
      calcParts.push("Hisoblangan SOH: " + formatVehicleNumber(vehicleValues.estimatedCapacityKwh.value) + " ÷ "
        + formatVehicleNumber(vehicleValues.nominalCapacityKwh.value) + " kWh = ≈ "
        + formatVehicleNumber(vehicleValues.estimatedSohPct.value) + "%.");
    }
    if (vehicleValues.oemSohPct && vehicleValues.oemCapacityKwh) {
      calcParts.push("BYD SOH: " + formatVehicleNumber(vehicleValues.oemSohPct.value) + "% → ≈ "
        + formatVehicleNumber(vehicleValues.oemCapacityKwh.value) + " kWh.");
    }
    if (stale) calcParts.push("* Eskirgan qiymat.");
    byId("battery-source-info").textContent = calcParts.filter(Boolean).join(" ") + latest;
    document.documentElement.dataset.telemetryReady = "";
  }

  refreshVehicleTelemetry();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) refreshVehicleTelemetry();
  });
  setInterval(() => {
    if (!document.hidden) refreshVehicleTelemetry();
  }, 1000);
} else {
  byId("sample-clock").textContent = clockFormatter.format(new Date("2026-11-28T13:37:00+05:00"));
  for (const value of document.querySelectorAll("[data-mileage]")) {
    value.textContent = formatVehicleNumber(mileageSamples[value.dataset.mileage]);
  }
}
settings.theme = loadPreference("theme", ["dark", "light"]);
settings.mapSource = loadPreference("mapSource", ["auto", "offline", "yandex"]);
settings.traffic = loadPreference("traffic", ["on", "off"]);
settings.lyrics = loadPreference("lyrics", ["on", "off"]);
settings.weather = loadPreference("weather", ["on", "off"]);
settings.speedLimit = loadPreference("speedLimit", ["off", "70", "100", "120"]);
if (nativeOfflineMap) {
  byId("map-source-setting").hidden = false;
  refreshOfflineMap();
}
if (nativeMapUpdate) {
  byId("map-update").hidden = false;
  byId("map-update-note").hidden = false;
  if (typeof nativeLauncher.importMap === "function") {
    byId("map-import").hidden = false;
    byId("map-import").addEventListener("click", () => nativeLauncher.importMap());
  }
  byId("map-update").addEventListener("click", () => {
    nativeLauncher.updateMap();
    runGuarded("map update", renderMapUpdate);
  });
  runGuarded("map update", renderMapUpdate);
  setInterval(() => {
    if (!document.hidden) runGuarded("map update", renderMapUpdate);
  }, 1000);
}
applyPreferences();
renderMapLabels();
updateDestination("city");
updateTrack();
if (nativeClimate) {
  refreshClimate();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) refreshClimate();
  });
  setInterval(() => {
    if (!document.hidden) refreshClimate();
  }, 1000);
} else {
  renderClimate();
}
if (nativeVehicleStatus) {
  refreshVehicleStatus();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) refreshVehicleStatus();
  });
  setInterval(() => {
    if (!document.hidden) refreshVehicleStatus();
  }, 500);
} else {
  renderVehicleSdk();
}

function renderNativeTrips() {
  const t = nativeTripsState;
  const fullChargeEl = byId("sdk-last-full-charge");
  const cardTime = byId("battery-footer-value");
  if (t && t.lastFullChargeAt > 0) {
    const formatted = formatFullChargeTime(t.lastFullChargeAt);
    fullChargeEl.textContent = formatted;
    fullChargeEl.classList.remove("value-unverified");
    cardTime.textContent = formatted;
    cardTime.dateTime = new Date(t.lastFullChargeAt).toISOString();
  } else {
    fullChargeEl.textContent = "100% zaryad kutilmoqda";
    fullChargeEl.classList.add("value-unverified");
    if (!nativeStatus || !nativeStatus.charging || !nativeStatus.charging.active) {
      cardTime.textContent = "—";
      cardTime.removeAttribute("datetime");
    }
  }
  for (const slot of [1, 2]) {
    const obj = t ? t["trip" + slot] : null;
    const extraEl = byId("trip" + slot + "-extra");
    if (obj && typeof obj.kwh === "number" && obj.kwh > 0) {
      extraEl.textContent = " · " + formatVehicleNumber(obj.kwh) + "\u00a0kWh";
    } else {
      extraEl.textContent = "";
    }
  }
}

const healthLabels = { ok: "Yaxshi", warn: "E’tibor bering", danger: "Muammo", muted: "Ma’lumot yo‘q" };
const healthDisclaimer = "Xulosa faqat shu yerdagi qiymatlarga asoslangan. ABS, airbag va boshqa bloklarning xato kodlari o‘qilmaydi, "
  + "shuning uchun bu oyna servis skanerining o‘rnini bosmaydi. “Tasdiqlanmagan” qatorlar xulosaga kirmaydi.";
const healthSample = {
  status: "ready", tone: "warn", summary: "1 ta bo‘limga e’tibor bering", historyDays: 14,
  sections: [
    { title: "Yuqori kuchlanishli batareya", tone: "ok", value: "91% SOH", notes: ["Hisoblangan sig‘im: ≈ 68,0 kWh", "Oxirgi 50 km sarfi: 16,4 kWh/100 km", "Yacheykalar: 3,224–3,237 V, farqi 13 mV", "Batareya harorati: 22…24 °C"],
      unconfirmed: ["Umumiy kuchlanish: 534 V", "Izolyatsiya: 7 094 kΩ"] },
    { title: "12 V akkumulyator", tone: "ok", value: "13,7 V", notes: ["14 kunda: 13,7 → 13,7 V"] },
    { title: "Shinalar", tone: "warn", value: "2,08–2,22 bar", notes: ["Orqa chap: 14 kunda boshqalardan 0,13 bar ko‘p yo‘qotdi."] },
    { title: "Texnik xizmat", tone: "muted", value: "O‘rnatilmagan", notes: ["Avtomobil xizmat oralig‘ini bermayapti. Muddatni servis daftarchasidan kuzating."] },
    { title: "Kuzov", tone: "ok", value: "Eshiklar yopiq", notes: ["Oynalar yopiq", "Lyuk yopiq"] },
    { title: "Motor", tone: "muted", value: "41 °C", notes: [], unconfirmed: ["Old motor: 41 °C", "Old invertor: 38 °C"] },
    { title: "Nosozliklar", tone: "ok", value: "BYD hisobida: 0 ta", notes: ["Tormoz suyuqligi: me’yorda", "Zaryadlovchi: nosozlik yo‘q"],
      unconfirmed: ["Faol muammolar soni: 0", "Nosozlik ro‘yxati bo‘sh", "ABS signali: 0", "Airbag (SRS) signali: 0"] },
    { title: "Launcher aloqasi", tone: "ok", value: "Ishlayapti", notes: ["ADB xizmati ulangan"] },
  ],
};

function healthNotes(lines) {
  const list = document.createElement("ul");
  list.className = "health-notes";
  for (const line of lines) {
    const item = document.createElement("li");
    item.textContent = line;
    list.append(item);
  }
  return list;
}

function renderHealth(health) {
  const ready = health.status === "ready";
  healthTone = ready ? health.tone : "muted";
  const summary = byId("health-summary");
  summary.dataset.tone = healthTone;
  // Rewriting the same text would make a screen reader repeat it.
  const text = ready ? health.summary : "Avtomobil qiymatlari o‘qilmoqda…";
  if (summary.textContent !== text) summary.textContent = text;
  const grid = byId("health-grid");
  grid.textContent = "";
  for (const section of ready ? health.sections : []) {
    const card = document.createElement("section");
    card.className = "sub-card health-card";
    const head = document.createElement("div");
    head.className = "sub-card-head";
    const title = document.createElement("h3");
    title.textContent = section.title;
    const badge = document.createElement("span");
    badge.className = "status-badge";
    badge.dataset.tone = section.tone;
    const unconfirmed = section.unconfirmed || [];
    badge.textContent = section.tone === "muted" && unconfirmed.length ? "Tasdiqlanmagan"
      : healthLabels[section.tone] || healthLabels.muted;
    head.append(title, badge);
    const value = document.createElement("p");
    value.className = "health-value tabular";
    value.textContent = section.value;
    card.append(head, value);
    if (section.notes.length) card.append(healthNotes(section.notes));
    if (unconfirmed.length) {
      // The badge already says it when the whole section is unconfirmed.
      if (section.tone !== "muted") {
        const label = document.createElement("p");
        label.className = "health-unconfirmed";
        label.textContent = "Tasdiqlanmagan";
        card.append(label);
      }
      card.append(healthNotes(unconfirmed));
    }
    grid.append(card);
  }
  const days = ready && health.historyDays ? " Tarix: " + health.historyDays + " kun." : "";
  byId("health-note").textContent = (nativeHealth ? "" : "Namuna ma’lumotlari. ") + healthDisclaimer + days;
}

function refreshHealth() {
  const snapshot = nativeLauncher.vehicleHealth();
  if (snapshot === lastHealthSnapshot) return;
  lastHealthSnapshot = snapshot;
  const before = healthTone;
  renderHealth(JSON.parse(snapshot));
  if (healthTone !== before && nativeVehicleStatus) renderNativeVehicleStatus();
}

const journalSample = {
  parking: [
    { from: Date.now() - 15 * 3600000, to: Date.now() - 3600000, minutes: 840, asleepMinutes: 838, startSoc: 41, endSoc: 40,
      startKwh: 26.6, endKwh: 26.1, lostKwh: 0.5, lostSoc: 1, avgWatts: 36, socPerDay: 1.7, startRangeKm: 168, endRangeKm: 165, startV: 13.6, endV: 12.9 },
    { from: Date.now() - 40 * 3600000, to: Date.now() - 38 * 3600000, minutes: 125, asleepMinutes: 122, startSoc: 58, endSoc: 58,
      startKwh: 37.6, endKwh: 37.6, lostKwh: 0, lostSoc: 0 },
  ],
  charges: [
    { startedAt: Date.now() - 62 * 3600000, endedAt: Date.now() - 53 * 3600000, minutes: 540, startSoc: 30, endSoc: 90, socGain: 60, kwh: 38.9, watched: false },
    { startedAt: Date.now() - 130 * 3600000, endedAt: Date.now() - 129 * 3600000, minutes: 48, startSoc: 22, endSoc: 80, socGain: 58, kwh: 37.6, avgKw: 47, type: "DC", watched: true },
  ],
};
const tripsSample = {
  recentTrips: [
    { startedAt: Date.now() - 2 * 3600000, endedAt: Date.now() - 3600000, distanceKm: 18.4, durationMinutes: 34, energyKwh: 3.1, startSocPct: 45, endSocPct: 41 },
    { startedAt: Date.now() - 16 * 3600000, endedAt: Date.now() - 15.5 * 3600000, distanceKm: 7.2, durationMinutes: 19, energyKwh: 1.4, startSocPct: 43, endSocPct: 41 },
  ],
};

function formatDuration(minutes) {
  if (minutes < 60) return minutes + " daq";
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  if (hours < 24) return hours + " soat" + (rest ? " " + rest + " daq" : "");
  const days = Math.floor(hours / 24);
  return days + " kun" + (hours % 24 ? " " + (hours % 24) + " soat" : "");
}

function journalItem(title, lines) {
  const item = document.createElement("li");
  const head = document.createElement("strong");
  head.className = "tabular";
  head.textContent = title;
  item.append(head);
  for (const line of lines) {
    const row = document.createElement("span");
    row.className = "tabular";
    row.textContent = line;
    item.append(row);
  }
  return item;
}

function fillJournal(id, records, empty, build) {
  const list = byId(id);
  list.textContent = "";
  if (!records.length) {
    const item = document.createElement("li");
    item.className = "journal-empty";
    item.textContent = empty;
    list.append(item);
    return;
  }
  for (const record of records.slice(0, 6)) list.append(build(record));
}

function parkingItem(p) {
  const lines = [];
  if (typeof p.startSoc === "number" && typeof p.endSoc === "number") {
    lines.push("Zaryad: " + formatVehicleNumber(p.startSoc) + "% → " + formatVehicleNumber(p.endSoc) + "%");
  }
  if (typeof p.startRangeKm === "number" && typeof p.endRangeKm === "number") {
    lines.push("Masofa: " + formatVehicleNumber(p.startRangeKm) + " → " + formatVehicleNumber(p.endRangeKm) + "\u00a0km");
  }
  if (typeof p.avgWatts === "number") {
    lines.push("O‘rtacha " + p.avgWatts + "\u00a0Vt" + (typeof p.socPerDay === "number" ? " · sutkasiga " + formatVehicleNumber(p.socPerDay) + "%" : ""));
  }
  if (typeof p.startV === "number" && typeof p.endV === "number") {
    lines.push("12 V: " + formatVehicleNumber(p.startV) + " → " + formatVehicleNumber(p.endV) + "\u00a0V");
  }
  lines.push(formatFullChargeTime(p.from) + " dan");
  let loss = "o‘zgarmadi";
  if (typeof p.lostKwh === "number") {
    if (p.lostKwh > 0) loss = "−" + formatVehicleNumber(p.lostKwh) + "\u00a0kWh";
    else if (p.lostKwh < 0) loss = "+" + formatVehicleNumber(-p.lostKwh) + "\u00a0kWh (BMS qayta hisobladi)";
  } else if (typeof p.lostSoc === "number" && p.lostSoc !== 0) {
    loss = (p.lostSoc > 0 ? "−" : "+") + formatVehicleNumber(Math.abs(p.lostSoc)) + "%";
  }
  return journalItem(formatDuration(p.minutes) + " · " + loss, lines);
}

function chargeItem(c) {
  const lines = [];
  if (typeof c.startSoc === "number" && typeof c.endSoc === "number") {
    lines.push("Zaryad: " + formatVehicleNumber(c.startSoc) + "% → " + formatVehicleNumber(c.endSoc) + "%");
  }
  if (c.watched) {
    lines.push(formatDuration(c.minutes) + (typeof c.avgKw === "number" ? " · o‘rtacha " + formatVehicleNumber(c.avgKw) + "\u00a0kW" : ""));
  } else {
    lines.push("Launcher yopiq paytda zaryadlangan, davomiyligi noma’lum");
  }
  lines.push(formatFullChargeTime(c.watched ? c.startedAt : c.endedAt) + (c.watched ? " dan" : " da ko‘rildi"));
  const gained = typeof c.kwh === "number" ? "+" + formatVehicleNumber(c.kwh) + "\u00a0kWh"
    : "+" + formatVehicleNumber(c.socGain || 0) + "%";
  return journalItem((c.type ? c.type + " · " : "") + gained, lines);
}

function tripItem(t) {
  const lines = [formatDuration(t.durationMinutes)];
  if (typeof t.energyKwh === "number" && t.energyKwh > 0) {
    lines[0] += " · " + formatVehicleNumber(t.energyKwh) + "\u00a0kWh";
    if (t.distanceKm >= 1) {
      lines.push("Sarf: " + formatVehicleNumber(Math.round(t.energyKwh * 1000 / t.distanceKm) / 10) + "\u00a0kWh/100\u00a0km");
    }
  }
  if (typeof t.startSocPct === "number" && typeof t.endSocPct === "number") {
    lines.push("Zaryad: " + formatVehicleNumber(t.startSocPct) + "% → " + formatVehicleNumber(t.endSocPct) + "%");
  }
  lines.push(formatFullChargeTime(t.startedAt) + " dan");
  return journalItem(formatVehicleNumber(t.distanceKm) + "\u00a0km", lines);
}

/** Average of the launcher's own recent trips, or null while they cover too little distance. */
function ownConsumption(trips) {
  let km = 0;
  let kwh = 0;
  for (const trip of trips) {
    if (typeof trip.energyKwh !== "number" || trip.energyKwh <= 0 || trip.distanceKm < 1) continue;
    km += trip.distanceKm;
    kwh += trip.energyKwh;
  }
  return km >= 20 ? kwh * 100 / km : null;
}

function telemetryValue(name) {
  if (!nativeLauncher) return name === "remainingEnergyKwh" ? 26.6 : null;
  const reading = typeof vehicleValues === "object" && vehicleValues ? vehicleValues[name] : null;
  return reading && typeof reading.value === "number" ? reading.value : null;
}

function renderJournal() {
  const journal = journalState || (nativeJournal ? { parking: [], charges: [] } : journalSample);
  const trips = nativeTrips ? (nativeTripsState && nativeTripsState.recentTrips) || [] : tripsSample.recentTrips;
  const charges = (journal.activeCharge ? [journal.activeCharge] : []).concat(journal.charges || []);
  fillJournal("journal-parking", journal.parking || [], "Hali yozuv yo‘q. Mashina kamida 20 daqiqa o‘chiq turgach paydo bo‘ladi.", parkingItem);
  fillJournal("journal-charges", charges, "Hali zaryadlash qayd etilmagan.", chargeItem);
  fillJournal("journal-trips", trips, "Hali safar qayd etilmagan.", tripItem);
  byId("journal-note").textContent = (nativeJournal ? "" : "Namuna ma’lumotlari. ")
    + "Launcher mashinani faqat ekranda turganida o‘qiydi: yozuvlar oxirgi va keyingi o‘qish orasidagi farqdan olinadi. "
    + "1% zaryad taxminan 0,65 kWh, shuning uchun kichik yo‘qotishlar kWh bo‘yicha aniqroq ko‘rinadi.";
  const average = ownConsumption(trips);
  const remaining = telemetryValue("remainingEnergyKwh");
  const row = byId("own-range-row");
  row.hidden = average === null || remaining === null;
  if (!row.hidden) {
    byId("own-range").textContent = "≈ " + formatVehicleNumber(Math.round(remaining * 100 / average)) + "\u00a0km · "
      + formatVehicleNumber(Math.round(average * 10) / 10) + "\u00a0kWh/100\u00a0km";
  }
}

function refreshJournal() {
  if (!nativeJournal) return;
  const snapshot = nativeLauncher.vehicleJournal();
  if (snapshot === lastJournalSnapshot) return;
  try {
    journalState = JSON.parse(snapshot);
    lastJournalSnapshot = snapshot;
    renderJournal();
  } catch (invalid) {
    // Keep the previous journal on screen.
  }
}

function refreshNativeTrips() {
  if (!nativeTrips) return;
  const snapshot = nativeLauncher.vehicleTrips();
  if (snapshot === lastTripsSnapshot) return;
  try {
    nativeTripsState = JSON.parse(snapshot);
    lastTripsSnapshot = snapshot;
    renderNativeTrips();
    renderJournal();
  } catch (invalid) {
    // Ignore malformed snapshot
  }
}

for (const btn of document.querySelectorAll("[data-reset-trip]")) {
  btn.addEventListener("click", () => {
    const slot = Number(btn.dataset.resetTrip);
    if (nativeTrips && typeof nativeLauncher.resetTrip === "function") {
      if (nativeLauncher.resetTrip(slot)) {
        lastTripsSnapshot = null;
        refreshNativeTrips();
        announce("Trip " + slot + " nolga tushirildi.");
      }
      return;
    }
    const key = slot === 1 ? "STATISTIC_DD_MILEAGE1" : "STATISTIC_DD_MILEAGE2";
    mileageSamples[key] = 0;
    for (const el of document.querySelectorAll('[data-mileage="' + key + '"]')) {
      el.textContent = formatVehicleNumber(0);
    }
    announce("Trip " + slot + " nolga tushirildi.");
  });
}

if (nativeHealth) {
  runGuarded("health", refreshHealth);
  setInterval(() => {
    if (!document.hidden) runGuarded("health", refreshHealth);
  }, 1000);
} else {
  renderHealth(healthSample);
}

refreshWeather();
setInterval(() => {
  if (!document.hidden) refreshWeather();
}, 60000);
renderJournal();
if (nativeJournal) {
  refreshJournal();
  setInterval(() => {
    if (!document.hidden) refreshJournal();
  }, 2000);
}
if (nativeTrips) {
  refreshNativeTrips();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) refreshNativeTrips();
  });
  setInterval(() => {
    if (!document.hidden) refreshNativeTrips();
  }, 1000);
}

if (nativeMedia) {
  refreshNativeMedia();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
      lastMediaSnapshot = null;
      refreshNativeMedia();
    }
  });
  setInterval(() => {
    if (!document.hidden) refreshNativeMedia();
  }, 1000);
}

if (nativeApps) {
  refreshInstalledApps();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
      lastAppsSnapshot = null;
      refreshInstalledApps();
    }
  });
}

if (nativeLocation) {
  updateNativeMapOverlays();
  refreshNativeLocation();
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
      lastLocationSnapshot = null;
      liveMap.stalledSeconds = 0;
      // The map file may have been copied while another app was open.
      refreshOfflineMap();
      applyMapSource();
      refreshNativeLocation();
    }
  });
  setInterval(() => {
    if (!document.hidden) runGuarded("live map", tickLiveMap);
  }, 1000);
  setInterval(() => {
    if (!document.hidden) refreshNativeLocation();
  }, 1500);
}

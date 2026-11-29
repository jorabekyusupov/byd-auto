"use strict";

const byId = (id) => document.getElementById(id);
const nativeLauncher = window.BydLauncher;
const nativeClimate = nativeLauncher && typeof nativeLauncher.vehicleClimate === "function";

const routeStart = [[575, 819], [580, 758], [583, 698], [592, 647],
  [607, 563], [595, 551], [586, 536], [588, 520], [597, 505], [620, 490], [649, 500]];

const destinations = {
  city: {
    name: "Tashkent City", meta: "14 daq · 6,4 km", distance: "450 m",
    street: "Amir Temur shoh ko‘chasi", turn: "turn_right",
    path: [...routeStart, [710, 452], [778, 401], [850, 351], [914, 307],
      [945, 279], [976, 231], [1001, 180], [1030, 125], [1088, 127], [1156, 133]],
  },
  square: {
    name: "Amir Temur xiyoboni", meta: "8 daq · 2,8 km", distance: "300 m",
    street: "Mustaqillik shoh ko‘chasi", turn: "turn_left",
    path: [...routeStart, [710, 452], [778, 401], [850, 351], [914, 307]],
  },
  park: {
    name: "Ekopark", meta: "10 daq · 4,1 km", distance: "350 m",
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

const settings = { theme: "dark", provider: "navigator" };
const player = { index: 0, seconds: 84, playing: true };
const climate = {
  ac: nativeClimate ? null : true,
  temperature: nativeClimate ? null : 22,
  unit: "°C",
  min: 16,
  max: 30,
  seats: { driver: { heat: 0, cool: 0 }, passenger: { heat: 0, cool: 0 } },
};
let climateStatus = "loading";
let climatePending = false;
let climateFeedback = "";
let climateFeedbackTimer;
let lastClimateSnapshot;
const seatNames = { driver: "Haydovchi", passenger: "Yo‘lovchi" };
const seatModeNames = { heat: "isitish", cool: "shamollatish" };
const climateReadStatus = { loading: "O‘qilmoqda", unavailable: "Ulanmagan", denied: "Ruxsat yo‘q" };
const climateErrors = {
  DENIED: "Ruxsat yo‘q", UNAVAILABLE: "Mavjud emas", FAILED: "Bajarilmadi",
  UNCONFIRMED: "Tasdiqlanmadi", CANCELLED: "Bekor qilindi",
};
const temperatureButtons = document.querySelectorAll("[data-temperature]");
const seatButtons = document.querySelectorAll("[data-seat-mode]");
const mapState = { destination: "city", zoom: 1, x: 0, y: 0, expanded: false };
const canvas = byId("atlas");
const context = canvas.getContext("2d");
const mapView = byId("map-view");
const mapPanel = mapView.closest(".map-panel");
const mapImage = new Image();
const atlasSize = { width: 1672, height: 941 };
const themedAtlas = document.createElement("canvas");
themedAtlas.width = atlasSize.width;
themedAtlas.height = atlasSize.height;
const hiddenWhenExpanded = document.querySelectorAll(".topbar, .widgets, .lower-controls");
let palette = {};
let atlasTheme;
let drawPending = false;
let pointer = null;
let dialogOpener = null;
let vehicleValues = null;

mapImage.addEventListener("load", requestMapDraw);
mapImage.src = "assets/atlas.jpg";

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

function currentMapApp() {
  return settings.provider === "maps" ? "Yandex Maps" : "Yandex Navigator";
}

function applyPreferences() {
  document.documentElement.dataset.theme = settings.theme;
  document.querySelector('meta[name="theme-color"]').content = settings.theme === "dark" ? "#0e1318" : "#edf1ef";
  byId("map-provider-label").textContent = currentMapApp() + "’ni ochish";
  byId("apps-map-label").textContent = currentMapApp();
  for (const input of document.querySelectorAll(".segmented input")) {
    input.checked = settings[input.name] === input.value;
  }
  const style = getComputedStyle(document.documentElement);
  palette = Object.fromEntries(
    ["map-base", "map-label", "map-shadow", "route", "outline"]
      .map((name) => [name, style.getPropertyValue("--" + name).trim()])
  );
  requestMapDraw();
}

function announce(message) {
  byId("announcement").textContent = message;
}

function renderClimate() {
  const acButton = byId("ac-toggle");
  acButton.disabled = climatePending || climate.ac === null;
  if (climate.ac === null) acButton.removeAttribute("aria-pressed");
  else acButton.setAttribute("aria-pressed", String(climate.ac));
  const acStatus = climate.ac === null ? (climateReadStatus[climateStatus] || "Ma’lumot yo‘q")
    : climate.ac ? "Yoniq" : "O‘chiq";
  byId("ac-status").textContent = climatePending ? "Yuborilmoqda" : climateFeedback || acStatus;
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
}

function refreshClimate() {
  const snapshot = nativeLauncher.vehicleClimate();
  if (snapshot === lastClimateSnapshot) return;
  const packet = JSON.parse(snapshot);
  const available = (value) => Number.isInteger(value) ? value : null;
  climateStatus = packet.status;
  climate.ac = Number.isInteger(packet.power) ? packet.power === 1 : null;
  climate.temperature = available(packet.temperature);
  climate.unit = packet.unit;
  climate.min = packet.min;
  climate.max = packet.max;
  climate.seats.driver = { heat: available(packet.driverHeat), cool: available(packet.driverVent) };
  climate.seats.passenger = { heat: available(packet.passengerHeat), cool: available(packet.passengerVent) };
  lastClimateSnapshot = snapshot;
  renderClimate();
}

function sendClimateCommand(send) {
  if (climatePending) return;
  clearTimeout(climateFeedbackTimer);
  climateFeedback = "";
  climatePending = true;
  renderClimate();
  send();
}

window.finishClimateCommand = (result) => {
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

function requestMapDraw() {
  if (drawPending) return;
  drawPending = true;
  requestAnimationFrame(drawMap);
}

function drawMap() {
  drawPending = false;
  const width = mapView.clientWidth;
  const height = mapView.clientHeight;
  if (!width || !height) return;

  const pixelRatio = Math.min(window.devicePixelRatio || 1, 2);
  const bufferWidth = Math.round(width * pixelRatio);
  const bufferHeight = Math.round(height * pixelRatio);
  if (canvas.width !== bufferWidth || canvas.height !== bufferHeight) {
    canvas.width = bufferWidth;
    canvas.height = bufferHeight;
  }

  const scale = Math.max(width / atlasSize.width, height / atlasSize.height) * mapState.zoom;
  context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0);
  context.fillStyle = palette["map-base"];
  context.fillRect(0, 0, width, height);
  context.save();
  context.translate(width / 2 + mapState.x, height / 2 + mapState.y);
  context.scale(scale, scale);
  context.translate(-atlasSize.width / 2, -atlasSize.height / 2);

  if (mapImage.complete && mapImage.naturalWidth) {
    if (atlasTheme !== settings.theme) {
      // Isolate the photo filter so older WebViews render the route and labels in their own colors.
      const atlasContext = themedAtlas.getContext("2d");
      atlasContext.clearRect(0, 0, atlasSize.width, atlasSize.height);
      atlasContext.filter = settings.theme === "light"
        ? "invert(.91) hue-rotate(180deg) saturate(.53)"
        : "brightness(.86) saturate(.88)";
      atlasContext.drawImage(mapImage, 0, 0, atlasSize.width, atlasSize.height);
      atlasTheme = settings.theme;
    }
    context.globalAlpha = settings.theme === "light" ? .68 : .92;
    context.drawImage(themedAtlas, 0, 0);
    context.globalAlpha = 1;
  }

  drawMapLabels();
  drawRoute(destinations[mapState.destination].path);
  context.restore();
}

function drawMapLabels() {
  context.textAlign = "center";
  context.textBaseline = "middle";
  context.lineJoin = "round";
  context.lineWidth = 5;
  for (const label of mapLabels) {
    context.save();
    context.translate(label.x, label.y);
    context.rotate(label.angle || 0);
    context.font = (label.weight || 630) + " " + label.size + "px Jakarta, sans-serif";
    context.strokeStyle = palette["map-shadow"];
    context.fillStyle = palette["map-label"];
    context.strokeText(label.name, 0, 0);
    context.fillText(label.name, 0, 0);
    context.restore();
  }
}

function drawRoute(points) {
  const [startX, startY] = points[0];
  const [endX, endY] = points[points.length - 1];
  context.beginPath();
  context.moveTo(startX, startY);
  for (const [x, y] of points.slice(1)) context.lineTo(x, y);
  context.lineCap = "round";
  context.lineJoin = "round";
  context.strokeStyle = palette.outline;
  context.lineWidth = 17;
  context.stroke();
  context.strokeStyle = palette.route;
  context.lineWidth = 11;
  context.stroke();

  context.beginPath();
  context.arc(startX, startY, 13, 0, Math.PI * 2);
  context.fillStyle = palette.route;
  context.fill();
  context.lineWidth = 4;
  context.strokeStyle = "#f3f5ef";
  context.stroke();

  context.save();
  context.translate(endX, endY);
  context.beginPath();
  context.moveTo(0, 0);
  context.bezierCurveTo(-10, -14, -22, -26, -22, -41);
  context.arc(0, -41, 22, Math.PI, 0);
  context.bezierCurveTo(22, -26, 10, -14, 0, 0);
  context.closePath();
  context.fillStyle = palette.route;
  context.fill();
  context.beginPath();
  context.arc(0, -41, 8, 0, Math.PI * 2);
  context.fillStyle = palette.outline;
  context.fill();
  context.restore();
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

function updateTrack() {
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
  byId("destination-name").textContent = destination.name;
  byId("destination-meta").textContent = destination.meta;
  byId("turn-distance").textContent = destination.distance;
  byId("turn-street").textContent = destination.street;
  byId("turn-icon").textContent = destination.turn;
  for (const button of document.querySelectorAll("[data-destination]")) {
    button.setAttribute("aria-pressed", String(button.dataset.destination === id));
  }
  requestMapDraw();
}

function changeZoom(change) {
  mapState.zoom = Math.min(2.2, Math.max(0.8, Math.round((mapState.zoom + change) * 100) / 100));
  byId("zoom-in").disabled = mapState.zoom === 2.2;
  byId("zoom-out").disabled = mapState.zoom === 0.8;
  requestMapDraw();
}

function recenterMap() {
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
  requestMapDraw();
}

function shiftMap(dx, dy) {
  const limitX = mapView.clientWidth * .65;
  const limitY = mapView.clientHeight * .65;
  mapState.x = Math.max(-limitX, Math.min(limitX, mapState.x + dx));
  mapState.y = Math.max(-limitY, Math.min(limitY, mapState.y + dy));
  requestMapDraw();
}

function present(dialogName, trigger) {
  const next = byId(dialogName + "-dialog");
  const previous = document.querySelector("dialog[open]");
  if (previous === next) return;
  if (!previous) dialogOpener = trigger || document.activeElement;
  if (previous) previous.close();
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
    ? { name: currentMapApp(), icon: "map", detail: "Xarita tugmasi BYD’da o‘rnatilgan Yandex ilovasini ochadi." }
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
  if (nativeLauncher && (key === "android-auto" || key === "byd")) {
    const dialog = document.querySelector("dialog[open]");
    if (dialog) dialog.close();
    if (key === "android-auto") nativeLauncher.openDiAuto();
    else nativeLauncher.openBydHome();
    return;
  }
  showService(key, trigger);
}

function respondToCommand(raw) {
  const command = raw.trim().normalize("NFKC").toLocaleLowerCase("uz").replace(/[‘’ʻʼ']/g, "");
  let response;

  if (command.includes("zaryad") || command.includes("batareya")) {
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
  } else if (command.includes("ekopark")) {
    updateDestination("park");
    recenterMap();
    response = "Ekopark uchun namuna marshruti tanlandi.";
  } else if (command.includes("keyingi")) {
    switchTrack(1);
    response = "Tanlandi: " + tracks[player.index].title + ".";
  } else if (command.includes("xarita") && command.includes("och")) {
    openService("map");
    return;
  } else if (command.includes("musiqa") && command.includes("och")) {
    openService("music");
    return;
  } else if (command.includes("pauza")) {
    player.playing = false;
    updateTrack();
    response = "Namuna ijrosi pauzada.";
  } else {
    response = "Buyruq tanilmadi.";
  }

  return response;
}

document.addEventListener("click", (event) => {
  const button = event.target.closest("button");
  if (!button) return;

  if (button.hasAttribute("data-close")) button.closest("dialog").close();
  if (button.dataset.dialog) present(button.dataset.dialog, button);
  if (button.dataset.service) openService(button.dataset.service, button);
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
  if (name === "theme" || name === "provider") {
    savePreference(name, value);
    applyPreferences();
  }
});

if (nativeLauncher && typeof nativeLauncher.showDiagnostics === "function") {
  const diagnostics = byId("adb-diagnostics");
  diagnostics.hidden = false;
  diagnostics.addEventListener("click", () => nativeLauncher.showDiagnostics());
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

byId("toggle-play").addEventListener("click", () => {
  player.playing = !player.playing;
  updateTrack();
});
byId("previous-track").addEventListener("click", () => switchTrack(-1));
byId("next-track").addEventListener("click", () => switchTrack(1));
byId("seek").addEventListener("input", (event) => {
  player.seconds = Number(event.target.value);
  updateProgress();
});

window.setInterval(() => {
  if (!player.playing || document.hidden) return;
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

new ResizeObserver(requestMapDraw).observe(mapView);
document.fonts.ready.then(requestMapDraw);
const clockFormatter = new Intl.DateTimeFormat("uz-UZ", {
  hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "Asia/Tashkent",
});
const mileageFormatter = new Intl.NumberFormat("uz-UZ", { maximumFractionDigits: 1 });
const mileageSeparators = { group: "\u00a0", decimal: "," };
function formatVehicleNumber(value) {
  return mileageFormatter.formatToParts(value)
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
  const sources = { byd: "BYD SDK", estimate: "Qolgan energiya va SOC asosidagi taxmin" };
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
    const observations = readings.map((reading) => reading.observedAt).filter((time) => time > 0);
    const latest = observations.length ? " So‘nggi o‘qish " + clockFormatter.format(new Date(Math.max(...observations))) + "." : "";
    byId("battery-source-info").textContent = [
      bydStatus[packet.byd], vehicleValues.estimatedCapacityKwh ? "Sig‘im qolgan energiya va SOC asosida hisoblandi." : "",
      stale ? "* Eskirgan qiymat." : "",
    ].filter(Boolean).join(" ") + latest;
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
settings.provider = loadPreference("provider", ["navigator", "maps"]);
applyPreferences();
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

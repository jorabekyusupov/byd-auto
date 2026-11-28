import { open } from "node:fs/promises";

const sample = {
  socPct: 97,
  estimatedRangeKm: 465,
  estimatedCapacityKwh: 65.5,
  oemSohPct: 91,
  estimatedSohPct: 95,
  odometerKm: 48260,
  trip1Km: 124.6,
  trip2Km: 872.3,
  lastFullChargeAt: "2026-11-27T22:40:00+05:00",
  recentTrips: [
    { distanceKm: 16.8, durationMinutes: 31, energyKwh: 2.6 },
    { distanceKm: 22.4, durationMinutes: 35, energyKwh: 3.7 },
    { distanceKm: 11.2, durationMinutes: 24, energyKwh: 1.8 },
  ],
};

const fields = {
  socPct: 100, estimatedRangeKm: 2000, estimatedCapacityKwh: 250,
  oemSohPct: 100, estimatedSohPct: 100, odometerKm: 10_000_000,
  trip1Km: 10_000_000, trip2Km: 10_000_000,
};

const timestamp = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/;
const validNumber = (value, max) => Number.isFinite(value) && value >= 0 && value <= max;
const round = (value) => Number(value.toFixed(1));

function normalize(input, source) {
  if (!input || typeof input !== "object" || Array.isArray(input)) throw new Error("Invalid snapshot");
  const values = { ...input, estimatedSohPct: input.estimatedSohPct ?? input.panoptesSohPct };
  const snapshot = { source };
  for (const [field, max] of Object.entries(fields)) {
    const value = values[field];
    if (value == null) continue;
    if (!validNumber(value, max)) throw new Error("Invalid telemetry");
    snapshot[field] = value;
  }
  for (const field of ["capturedAt", "lastFullChargeAt"]) {
    const value = input[field];
    if (value == null) continue;
    if (typeof value !== "string" || !timestamp.test(value) || !Number.isFinite(Date.parse(value))) {
      throw new Error("Invalid timestamp");
    }
    snapshot[field] = value;
  }

  if (input.recentTrips != null) {
    if (!Array.isArray(input.recentTrips)) throw new Error("Invalid trip history");
    const trips = input.recentTrips.slice(0, 20);
    if (trips.length) {
      let distanceKm = 0;
      let durationMinutes = 0;
      let measuredDistanceKm = 0;
      let measuredEnergyKwh = 0;
      let measuredTrips = 0;
      for (const trip of trips) {
        if (!validNumber(trip?.distanceKm, 2000) || !validNumber(trip?.durationMinutes, 2880)) {
          throw new Error("Invalid trip");
        }
        distanceKm += trip.distanceKm;
        durationMinutes += trip.durationMinutes;
        if (trip.energyKwh == null) continue;
        if (!validNumber(trip.energyKwh, 1000)) throw new Error("Invalid trip energy");
        measuredDistanceKm += trip.distanceKm;
        measuredEnergyKwh += trip.energyKwh;
        measuredTrips += 1;
      }
      snapshot.recentTrips = { count: trips.length, distanceKm: round(distanceKm), durationMinutes: round(durationMinutes) };
      if (measuredTrips) {
        snapshot.recentTrips.measuredTrips = measuredTrips;
        snapshot.recentTrips.measuredEnergyKwh = round(measuredEnergyKwh);
        if (measuredDistanceKm > 0) {
          snapshot.recentTrips.kwhPer100Km = round(measuredEnergyKwh * 100 / measuredDistanceKm);
        }
      }
    }
  }
  if (Object.keys(snapshot).every((key) => ["source", "capturedAt"].includes(key))) {
    throw new Error("Empty snapshot");
  }
  return snapshot;
}

export async function loadTelemetry(file) {
  if (!file) return normalize(sample, "sample");

  const handle = await open(file, "r");
  try {
    const limit = 256 * 1024;
    const stat = await handle.stat();
    if (!stat.isFile() || stat.size > limit) throw new Error("Invalid snapshot file");
    const data = Buffer.alloc(limit + 1);
    const { bytesRead } = await handle.read(data);
    if (bytesRead > limit) throw new Error("Snapshot too large");
    return normalize(JSON.parse(data.toString("utf8", 0, bytesRead)), "file");
  } finally {
    await handle.close();
  }
}

"use strict";

(() => {
  const voiceDialog = byId("voice-dialog");
  const voiceModel = byId("voice-model");
  const voiceButton = byId("voice-record");
  const voiceAnswer = byId("voice-response");
  const voiceTranscript = byId("voice-transcript");
  const voiceAudio = byId("voice-audio");
  const voiceAudioNote = byId("voice-audio-note");
  const analyticsDialog = byId("analytics-dialog");
  const analyticsModel = byId("analytics-model");
  const analyticsRun = byId("analytics-run");
  const analyticsResult = byId("analytics-result");
  const analyticsFacts = byId("analytics-facts");
  const analyticsSource = byId("analytics-source");
  const androidLauncher = Boolean(window.BydLauncher);
  const serverPage = location.protocol !== "file:" && !androidLauncher;
  const microphoneSupported = Boolean(navigator.mediaDevices && navigator.mediaDevices.getUserMedia
    && window.MediaRecorder && window.OfflineAudioContext);
  const networkError = "Launcher serveriga ulanib bo‘lmadi. Qayta urinib ko‘ring.";
  let capabilities;
  let voiceOperation;
  let audioUrl;
  let analyticsRequest;
  let hasSnapshot = false;

  function setMessage(element, text) {
    element.textContent = text;
    element.hidden = !text;
  }

  async function assistantRequest(path, options) {
    const response = await fetch("/api/assistant" + path, options);
    const result = await response.json();
    if (!response.ok) throw new Error(result.error || networkError);
    return result;
  }

  function isRecording(operation) {
    return Boolean(operation && operation.recorder && operation.recorder.state === "recording");
  }

  function renderVoiceControls() {
    const sample = voiceModel.value === "local";
    const recording = isRecording(voiceOperation);
    voiceButton.hidden = sample;
    voiceButton.disabled = !microphoneSupported || Boolean(voiceOperation && !recording);
    voiceButton.toggleAttribute("data-recording", recording);
    byId("voice-record-icon").textContent = recording ? "" : "mic";
    byId("voice-record-label").textContent = recording ? "To‘xtatish" : "Gapirish";
    byId("voice-examples").hidden = !sample;

    let hint = "Mikrofon bilan ishlash uchun Launcher’ni mahalliy serverdan oching.";
    if (!sample) {
      hint = microphoneSupported
        ? "O‘zbekcha gapiring. Ovoz shu qurilmada qayta ishlanadi, tanilgan so‘zlar DeepSeek’ga yuboriladi."
        : "Bu brauzerda mikrofon ishlamayapti.";
    } else if (capabilities && capabilities.voiceAvailable) {
      hint = "Mikrofonni ishlatish uchun DeepSeek modelini tanlang.";
    } else if (capabilities && capabilities.available) {
      hint = "Mikrofon uchun Launcher serverida o‘zbekcha nutq modullarini sozlang.";
    } else if (capabilities) {
      hint = "Ovozli yordamchi uchun Launcher serverida DeepSeek API kalitini sozlang.";
    }
    byId("voice-hint").textContent = hint;
  }

  function clearVoicePlayback() {
    voiceAudio.pause();
    if (audioUrl) {
      voiceAudio.removeAttribute("src");
      voiceAudio.load();
      URL.revokeObjectURL(audioUrl);
      audioUrl = null;
    }
    voiceAudio.hidden = true;
    voiceAudioNote.hidden = true;
    setMessage(voiceTranscript, "");
  }

  function releaseMicrophone(operation) {
    clearTimeout(operation.timer);
    if (operation.stream) operation.stream.getTracks().forEach((track) => track.stop());
  }

  function cancelVoice() {
    const operation = voiceOperation;
    voiceOperation = null;
    if (operation) {
      operation.controller.abort();
      if (isRecording(operation)) operation.recorder.stop();
      releaseMicrophone(operation);
    }
    clearVoicePlayback();
    setMessage(voiceAnswer, "");
    renderVoiceControls();
  }

  async function encodeVoiceWav(chunks) {
    const sampleRate = 16000;
    const decoder = new OfflineAudioContext(1, 1, sampleRate);
    const input = await decoder.decodeAudioData(await new Blob(chunks).arrayBuffer());
    const sampleCount = Math.min(input.length, 13 * sampleRate);
    if (sampleCount < 4000) throw new Error("Yozuv juda qisqa. Yana bir bor gapiring.");

    const wav = new ArrayBuffer(44 + sampleCount * 2);
    const header = new DataView(wav);
    header.setUint32(0, 0x52494646);
    header.setUint32(4, wav.byteLength - 8, true);
    header.setUint32(8, 0x57415645);
    header.setUint32(12, 0x666d7420);
    header.setUint32(16, 16, true);
    header.setUint16(20, 1, true);
    header.setUint16(22, 1, true);
    header.setUint32(24, sampleRate, true);
    header.setUint32(28, sampleRate * 2, true);
    header.setUint16(32, 2, true);
    header.setUint16(34, 16, true);
    header.setUint32(36, 0x64617461);
    header.setUint32(40, sampleCount * 2, true);

    const channels = Array.from({ length: input.numberOfChannels }, (_, index) => input.getChannelData(index));
    for (let index = 0; index < sampleCount; index++) {
      const value = channels.reduce((total, channel) => total + channel[index], 0) / channels.length;
      const clipped = Math.max(-1, Math.min(1, value));
      header.setInt16(44 + index * 2, Math.round(clipped * (clipped < 0 ? 32768 : 32767)), true);
    }
    return wav;
  }

  async function sendRecording(operation, chunks) {
    releaseMicrophone(operation);
    if (voiceOperation !== operation) return;
    renderVoiceControls();
    setMessage(voiceAnswer, "Ovoz tahlil qilinmoqda…");
    try {
      const wav = await encodeVoiceWav(chunks);
      if (voiceOperation !== operation) return;
      const result = await assistantRequest("/voice", {
        method: "POST",
        headers: { "Content-Type": "audio/wav", "X-Launcher-Model": operation.model },
        body: wav,
        signal: operation.controller.signal,
      });
      if (voiceOperation !== operation) return;
      setMessage(voiceTranscript, "Tanildi: " + result.transcript);
      setMessage(voiceAnswer, result.answer);
      if (result.audio) {
        const bytes = Uint8Array.from(atob(result.audio), (character) => character.charCodeAt(0));
        audioUrl = URL.createObjectURL(new Blob([bytes], { type: "audio/wav" }));
        voiceAudio.src = audioUrl;
        voiceAudio.hidden = false;
        voiceAudio.play().catch(() => {
          // The playback button remains available if autoplay is blocked.
        });
      } else {
        voiceAudioNote.hidden = false;
      }
    } catch (error) {
      if (voiceOperation !== operation) return;
      setMessage(voiceAnswer, error instanceof DOMException
        ? "Mikrofon yozuvini o‘qib bo‘lmadi. Qayta urinib ko‘ring."
        : error instanceof TypeError ? networkError : error.message);
    } finally {
      if (voiceOperation === operation) {
        voiceOperation = null;
        renderVoiceControls();
      }
    }
  }

  voiceButton.addEventListener("click", async () => {
    if (isRecording(voiceOperation)) {
      voiceOperation.recorder.stop();
      renderVoiceControls();
      return;
    }
    if (voiceOperation) return;
    clearVoicePlayback();
    const operation = { model: voiceModel.value, controller: new AbortController() };
    voiceOperation = operation;
    renderVoiceControls();
    setMessage(voiceAnswer, "Mikrofonga ulanmoqda…");
    try {
      operation.stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1 }, video: false });
      if (voiceOperation !== operation) {
        releaseMicrophone(operation);
        return;
      }
      const recorder = new MediaRecorder(operation.stream);
      operation.recorder = recorder;
      const chunks = [];
      recorder.addEventListener("dataavailable", ({ data }) => {
        if (data.size) chunks.push(data);
      });
      recorder.addEventListener("stop", () => sendRecording(operation, chunks), { once: true });
      recorder.addEventListener("error", () => {
        if (voiceOperation !== operation) return;
        cancelVoice();
        setMessage(voiceAnswer, "Ovoz yozilmadi. Qayta urinib ko‘ring.");
      }, { once: true });
      recorder.start();
      operation.timer = setTimeout(() => {
        if (recorder.state !== "recording") return;
        recorder.stop();
        renderVoiceControls();
      }, 12000);
      setMessage(voiceAnswer, "Tinglayapman…");
      renderVoiceControls();
      voiceButton.focus();
    } catch (error) {
      if (voiceOperation !== operation) return;
      cancelVoice();
      setMessage(voiceAnswer, error.name === "NotAllowedError"
        ? "Mikrofonga ruxsat bering va qayta urinib ko‘ring."
        : "Mikrofonni ishga tushirib bo‘lmadi. Ulanganini tekshiring.");
    }
  });

  voiceModel.addEventListener("change", cancelVoice);
  voiceDialog.addEventListener("close", cancelVoice);
  byId("voice-examples").addEventListener("click", (event) => {
    const button = event.target.closest("[data-command]");
    if (button) setMessage(voiceAnswer, respondToCommand(button.dataset.command) || "");
  });

  const dateFormat = new Intl.DateTimeFormat("uz-UZ", {
    day: "2-digit", month: "2-digit", year: "numeric",
    hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: "Asia/Tashkent",
  });
  const formatNumber = (number, unit) => Number.isFinite(number)
    ? formatVehicleNumber(number) + unit
    : null;
  function formatTimestamp(value) {
    const parts = Object.fromEntries(dateFormat.formatToParts(new Date(value)).map(({ type, value }) => [type, value]));
    return `${parts.day}.${parts.month}.${parts.year} · ${parts.hour}:${parts.minute}`;
  }

  function renderSnapshot(snapshot) {
    hasSnapshot = true;
    analyticsSource.textContent = snapshot.source === "sample" ? "Manba · Namuna ma’lumotlari" : "Manba · Avtomobil telemetriyasi fayli";
    if (snapshot.capturedAt) analyticsSource.textContent += " · " + formatTimestamp(snapshot.capturedAt);
    const trips = snapshot.recentTrips;
    const facts = [
      ["Zaryad (SOC)", formatNumber(snapshot.socPct, "%")],
      ["Qolgan masofa", formatNumber(snapshot.estimatedRangeKm, " km")],
      ["Taxminiy sig‘im", formatNumber(snapshot.estimatedCapacityKwh, " kWh")],
      ["BYD SOH", formatNumber(snapshot.oemSohPct, "%")],
      ["Hisoblangan SOH", formatNumber(snapshot.estimatedSohPct, "%")],
      ["ODO", formatNumber(snapshot.odometerKm, " km")],
      ["Trip 1", formatNumber(snapshot.trip1Km, " km")],
      ["Trip 2", formatNumber(snapshot.trip2Km, " km")],
      ["Oxirgi 100% zaryad", snapshot.lastFullChargeAt && formatTimestamp(snapshot.lastFullChargeAt)],
      ["Oxirgi safarlar", trips && `${trips.count} ta · ${formatNumber(trips.distanceKm, " km")} · ${formatNumber(trips.durationMinutes, " daq")}`],
      [trips ? `O‘rtacha sarf (${trips.measuredTrips || 0}/${trips.count} safar)` : "", formatNumber(trips && trips.kwhPer100Km, " kWh/100 km")],
    ];
    analyticsFacts.textContent = "";
    for (const [label, value] of facts) {
      if (value == null) continue;
      const group = document.createElement("div");
      const name = document.createElement("dt");
      const measurement = document.createElement("dd");
      name.textContent = label;
      measurement.textContent = value;
      group.append(name, measurement);
      analyticsFacts.append(group);
    }
    analyticsFacts.hidden = false;
  }

  function renderAnalyticsControls() {
    const available = capabilities && capabilities.available;
    analyticsModel.disabled = !available || Boolean(analyticsRequest);
    analyticsRun.disabled = analyticsModel.disabled || !hasSnapshot;
    byId("analytics-hint").textContent = available
      ? "Batareya, masofa va safar ko‘rsatkichlari tahlil uchun DeepSeek’ga yuboriladi."
      : "Tahlil uchun Launcher serverida DeepSeek API kalitini sozlang.";
  }

  async function runAnalytics(analyze) {
    if (!serverPage || analyticsRequest) return;
    const request = new AbortController();
    analyticsRequest = request;
    renderAnalyticsControls();
    setMessage(analyticsResult, analyze ? "DeepSeek tahlili tayyorlanmoqda…" : "");
    if (!analyze) analyticsSource.textContent = "Avtomobil ma’lumotlari yuklanmoqda…";
    try {
      const options = { signal: request.signal };
      if (analyze) {
        options.method = "POST";
        options.headers = { "Content-Type": "application/json" };
        options.body = JSON.stringify({ model: analyticsModel.value });
      }
      const result = await assistantRequest("/analytics", options);
      if (analyticsRequest !== request) return;
      renderSnapshot(result.snapshot);
      if (analyze) {
        setMessage(analyticsResult, result.answer);
        analyticsResult.scrollIntoView({ block: "nearest" });
      }
    } catch (error) {
      if (analyticsRequest !== request) return;
      if (!analyze) analyticsSource.textContent = "Avtomobil ma’lumotlari mavjud emas.";
      setMessage(analyticsResult, error instanceof TypeError ? networkError : error.message);
    } finally {
      if (analyticsRequest === request) {
        analyticsRequest = null;
        renderAnalyticsControls();
      }
    }
  }

  document.querySelector('[data-dialog="analytics"]').addEventListener("click", () => runAnalytics(false));
  analyticsRun.addEventListener("click", () => runAnalytics(true));
  analyticsDialog.addEventListener("close", () => {
    if (analyticsRequest) analyticsRequest.abort();
    analyticsRequest = null;
    hasSnapshot = false;
    analyticsFacts.hidden = true;
    setMessage(analyticsResult, "");
    renderAnalyticsControls();
  });

  if (!serverPage) {
    analyticsModel.options[0].textContent = androidLauncher ? "Mavjud emas" : "Server orqali tanlanadi";
    if (androidLauncher) {
      byId("voice-hint").textContent = "Mahalliy buyruq namunasini tanlang.";
      analyticsSource.textContent = "Avto analitikasi keyingi bosqichda ulanadi.";
      byId("analytics-hint").hidden = true;
    }
    return;
  }
  assistantRequest("").then((result) => {
    capabilities = result;
    analyticsModel.textContent = "";
    for (const model of result.models) {
      const option = new Option(model.name, model.id);
      option.disabled = !result.voiceAvailable || !microphoneSupported;
      voiceModel.add(option);
      analyticsModel.add(new Option(model.name, model.id));
    }
    if (result.voiceAvailable && microphoneSupported && !voiceDialog.open) voiceModel.selectedIndex = 1;
    renderVoiceControls();
    renderAnalyticsControls();
  }).catch(() => {
    analyticsModel.options[0].textContent = "Serverga ulanib bo‘lmadi";
  });
})();

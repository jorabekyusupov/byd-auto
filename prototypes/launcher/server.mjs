import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import { pathToFileURL } from "node:url";
import { createLocalSpeech } from "./speech.mjs";
import { loadTelemetry } from "./telemetry.mjs";

const models = [
  { id: "deepseek-flash", name: "DeepSeek Flash" },
  { id: "deepseek-v4-pro", name: "DeepSeek V4 Pro" },
];
const apiEndpoint = "https://api.deepseek.com/chat/completions";
const maximumWavBytes = 44 + 13 * 16_000 * 2;
const assets = new Map([
  ["/", "text/html; charset=utf-8"],
  ["/index.html", "text/html; charset=utf-8"],
  ["/launcher.css", "text/css; charset=utf-8"],
  ["/launcher.js", "text/javascript; charset=utf-8"],
  ["/assistant.js", "text/javascript; charset=utf-8"],
  ["/car3d.js", "text/javascript; charset=utf-8"],
  ["/assets/car.webp", "image/webp"],
  ["/assets/song-plus.glb", "model/gltf-binary"],
  ["/assets/symbols.woff2", "font/woff2"],
  ["/assets/type.woff2", "font/woff2"],
]);
const unavailableMessage = "DeepSeek vaqtincha javob bermayapti. Keyinroq qayta urinib ko‘ring.";
const providerErrors = new Map([
  [401, { status: 502, message: "DeepSeek API kalitini tekshiring." }],
  [403, { status: 502, message: "DeepSeek ushbu API so‘roviga ruxsat bermadi." }],
  [402, { status: 402, message: "DeepSeek hisobida mablag‘ yetarli emas." }],
  [429, { status: 429, message: "DeepSeek so‘rovlar chegarasiga yetdi. Birozdan keyin qayta urinib ko‘ring." }],
]);

function sendJson(response, status, value) {
  if (response.destroyed) return;
  response.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
  });
  response.end(JSON.stringify(value));
}

async function readBody(request, limit) {
  const chunks = [];
  let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size <= limit) chunks.push(chunk);
  }
  if (size > limit) throw new RangeError("Request too large");
  return Buffer.concat(chunks);
}

const includesModel = (id) => models.some((model) => model.id === id);
const mediaType = (request) => request.headers["content-type"]?.split(";")[0].trim().toLowerCase();
const systemPrompt = "Sen BYD Song Plus EV Launcher yordamchisisan. O‘zbek (lotin) tilida javob ber. "
  + "Faqat yuborilgan telemetriyadagi qiymatlardan foydalan. source=sample bo‘lsa, namuna ekanini ayt. "
  + "source=file bo‘lsa, fayldagi yozuv deb ta’rifla, jonli qiymat deb aytma. "
  + "Qiymat yetishmasa, shu ma’lumot mavjud emasligini ayt. BYD bildirgan SOH va hisoblangan SOH qiymatlarini alohida talqin qil. "
  + "Avtomobil yoki ilovalarda amallar bajarishingni yoki bajarganingni da’vo qilma.";

async function askDeepSeek({ model, content, instructions, maxTokens, client, apiKey, requestUpstream }) {
  const deadline = AbortSignal.timeout(30_000);
  try {
    const upstream = await requestUpstream(apiEndpoint, {
      method: "POST",
      headers: { Authorization: `Bearer ${apiKey}`, "Content-Type": "application/json" },
      redirect: "error",
      signal: AbortSignal.any([client.signal, deadline]),
      body: JSON.stringify({
        model,
        messages: [
          { role: "system", content: systemPrompt + " " + instructions },
          { role: "user", content: JSON.stringify(content) },
        ],
        thinking: { type: "disabled" },
        max_tokens: maxTokens,
      }),
    });
    if (!upstream.ok) {
      await upstream.body?.cancel();
      return providerErrors.get(upstream.status) ?? { status: 502, message: unavailableMessage };
    }

    const result = await upstream.json();
    const answer = result?.choices?.[0]?.message?.content;
    if (typeof answer !== "string" || !answer.trim()) {
      return { status: 502, message: "DeepSeek bo‘sh javob qaytardi." };
    }
    return { answer: answer.trim() };
  } catch {
    if (client.signal.aborted) return {};
    if (deadline.aborted) {
      return { status: 504, message: "DeepSeek javob berish vaqtidan oshdi. Qayta urinib ko‘ring." };
    }
    return { status: 502, message: unavailableMessage };
  }
}

function validWav(wav) {
  return wav.length >= 44 + 8_000 && (wav.length - 44) % 2 === 0
    && wav.toString("ascii", 0, 4) === "RIFF" && wav.readUInt32LE(4) === wav.length - 8
    && wav.toString("ascii", 8, 16) === "WAVEfmt " && wav.readUInt32LE(16) === 16
    && wav.readUInt16LE(20) === 1 && wav.readUInt16LE(22) === 1 && wav.readUInt32LE(24) === 16_000
    && wav.readUInt32LE(28) === 32_000 && wav.readUInt16LE(32) === 2 && wav.readUInt16LE(34) === 16
    && wav.toString("ascii", 36, 40) === "data" && wav.readUInt32LE(40) === wav.length - 44;
}

export function createLauncherServer({
  apiKey = process.env.DEEPSEEK_API_KEY,
  requestUpstream = globalThis.fetch,
  speech = createLocalSpeech(),
  telemetryFile = process.env.LAUNCHER_TELEMETRY_FILE,
} = {}) {
  const key = apiKey?.trim();
  const telemetryError = "Telemetriya faylini o‘qib bo‘lmadi. Launcher serveridagi ma’lumot manbasini tekshiring.";

  async function serveAssistant(path, request, response) {
    const isVoice = path.endsWith("/voice");
    const isAnalytics = path.endsWith("/analytics");
    const method = request.method;
    const allow = isAnalytics ? ["GET", "POST"] : [isVoice ? "POST" : "GET"];
    if (!allow.includes(method)) {
      response.setHeader("Allow", allow.join(", "));
      return sendJson(response, 405, { error: "So‘rov usuli qo‘llanmaydi." });
    }
    if (method === "GET" && !isAnalytics) {
      return sendJson(response, 200, { available: Boolean(key), voiceAvailable: Boolean(key) && await speech.available(), models });
    }
    if (method === "POST" && !key) {
      return sendJson(response, 503, { error: "Launcher serverida DeepSeek API kaliti sozlanmagan." });
    }

    const client = new AbortController();
    response.once("close", () => client.abort());
    let snapshot;
    try {
      snapshot = await loadTelemetry(telemetryFile);
    } catch {
      if (isAnalytics) return sendJson(response, 503, { error: telemetryError });
      snapshot = { source: "unavailable" };
    }
    if (method === "GET") return sendJson(response, 200, { snapshot });

    const expectedType = isVoice ? "audio/wav" : "application/json";
    if (mediaType(request) !== expectedType) {
      return sendJson(response, 415, { error: isVoice ? "Mikrofon yozuvi WAV formatida bo‘lishi kerak." : "So‘rov JSON formatida bo‘lishi kerak." });
    }
    let model;
    let body;
    try {
      body = await readBody(request, isVoice ? maximumWavBytes : 4096);
      model = isVoice ? request.headers["x-launcher-model"] : JSON.parse(body.toString("utf8"))?.model;
    } catch (error) {
      if (client.signal.aborted) return;
      return sendJson(response, error instanceof RangeError ? 413 : 400, { error: "So‘rov hajmi yoki formati yaroqsiz." });
    }
    if (!includesModel(model)) {
      return sendJson(response, 400, { error: "DeepSeek modelini ro‘yxatdan tanlang." });
    }

    let transcript;
    if (isVoice) {
      if (!validWav(body)) return sendJson(response, 400, { error: "Ovoz yozuvi juda qisqa yoki yaroqsiz." });
      if (!await speech.available()) {
        return sendJson(response, 503, { error: "Launcher serverida o‘zbekcha nutq modullari sozlanmagan." });
      }
      try {
        transcript = (await speech.transcribe(body, client.signal)).slice(0, 500);
      } catch {
        return sendJson(response, 502, { error: "Ovozni matnga aylantirib bo‘lmadi. Qayta urinib ko‘ring." });
      }
      if (!transcript) return sendJson(response, 422, { error: "Ovoz tanilmadi. Mikrofonga yaqinroq gapiring." });
    }

    const result = await askDeepSeek({
      model, client, apiKey: key, requestUpstream,
      content: isVoice ? { transcript, snapshot } : { snapshot },
      instructions: isVoice
        ? "Ovozdan tanilgan BYD savoli yoki buyrug‘iga bir-ikki qisqa, ovozda o‘qishga mos oddiy gap bilan javob ber."
        : "Zaryad, batareya, masofa va oxirgi safarlarni tahlil qil. Faqat mavjud bo‘limlar bo‘yicha 2–4 qisqa xulosa yoz. "
          + "Sarf faqat energiyasi yozilgan safarlarga tegishli. Safar ma’lumotlarini butun tarix deb talqin qilma. Oddiy matn yoz.",
      maxTokens: isVoice ? 160 : 480,
    });
    if (client.signal.aborted) return;
    if (result.status) return sendJson(response, result.status, { error: result.message });
    if (!isVoice) return sendJson(response, 200, { answer: result.answer, snapshot });

    let audio;
    try {
      audio = (await speech.speak(result.answer, client.signal)).toString("base64");
    } catch {
      // A recognized request still has a visible answer if playback is unavailable.
    }
    sendJson(response, 200, { answer: result.answer, transcript, audio });
  }

  return createServer(async (request, response) => {
    const { host, origin } = request.headers;
    if (!/^(127\.0\.0\.1|localhost)(:\d+)?$/i.test(host ?? "")
      || (origin && origin !== `http://${host}`)) {
      return sendJson(response, 403, { error: "So‘rov Launcher sahifasidan yuborilishi kerak." });
    }

    const path = request.url.split("?")[0];
    if (["/api/assistant", "/api/assistant/voice", "/api/assistant/analytics"].includes(path)) {
      try {
        return await serveAssistant(path, request, response);
      } catch {
        return sendJson(response, 500, { error: "Launcher so‘rovni yakunlay olmadi. Qayta urinib ko‘ring." });
      }
    }

    const contentType = assets.get(path);
    if (!contentType || !["GET", "HEAD"].includes(request.method)) {
      return sendJson(response, 404, { error: "Sahifa topilmadi." });
    }
    try {
      const file = await readFile(new URL(path === "/" ? "./index.html" : "." + path, import.meta.url));
      response.writeHead(200, {
        "Content-Type": contentType,
        "Content-Length": file.length,
        "X-Content-Type-Options": "nosniff",
      });
      response.end(request.method === "HEAD" ? undefined : file);
    } catch {
      sendJson(response, 500, { error: "Launcher fayli ochilmadi." });
    }
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const host = "127.0.0.1";
  const port = Number(process.env.LAUNCHER_PORT ?? 8787);
  const server = createLauncherServer();
  server.listen(port, host, () => {
    console.log(`BYD Launcher: http://${host}:${server.address().port}`);
  });
}

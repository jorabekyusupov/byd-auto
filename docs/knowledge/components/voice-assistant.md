---
type: "Component"
title: "O‘zbekcha Voice Assistant"
description: "Push-to-talk, ASR/TTS, ovoz buyruqlari, til va MVP yo‘li."
tags: ["voice-assistant","uz-uz","asr","tts","vosk"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: c
    resource: "/references/chat-c.md"
    title: "Loyiha chati, C-004 va C-028"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: vosk
    resource: "https://alphacephei.com/vosk/models"
    title: "Vosk modellari katalogi"
  - id: espeak
    resource: "https://github.com/espeak-ng/espeak-ng/blob/master/docs/languages.md"
    title: "eSpeak NG tillari"
  - id: audioin
    resource: "https://developer.android.com/media/platform/sharing-audio-input"
    title: "Android mikrofon almashinuvi"
  - id: audiofocus
    resource: "https://developer.android.com/media/optimize/audio-focus"
    title: "Android audio focus"
---

# Mahsulot talabi

Egasi salonda zavod orqali boshqarish mumkin bo‘lgan funksiyalarni o‘zbekcha chaqirishni xohlaydi. Bosqichlar qurilma dalili va qobiliyat bo‘yicha kengayadi. Bosh ekranda **Ovoz → Gapirish** va dastlab SOC, qolgan masofa hamda zaryad holatini o‘qish ko‘zda tutiladi. Iqlimda ekranda yoki ovozda zona va qiymatni qaytarib aytish, tasdiq, ijro va readback. Rul tugmasi va maxsus uyg‘otish iborasi alohida integratsiya. B-029–B-030, B-051, B-079, A-029–A-030 va C-028.[^a][^b][^c][^space]

# Motorlar

| Qatlam | Nomzodlar va cheklovlar |
| --- | --- |
| Mahalliy ASR | Panoptes v0.1.43.22 da Vosk va lug‘atga asoslangan bosib gapirish. Real modellari DE/EN, FR/IT/NL interfeys matnlari model ishlashini bildirmaydi. Mac prototipida o‘zbekcha `vosk-model-small-uz-0.22` 49 MB ishlatilgan. DiLink’da grammar, APK ABI, tezlik, RAM va shovqinda aniqlik sinovi ochiq. |
| Mahalliy alternativ | Multilingual Whisper tiny/base va whisper.cpp ARM64. `uz` til belgisi bor. Kechikish, CPU, qizish va RAM o‘lchanadi. |
| Bulutli ASR | Azure Speech `uz-UZ` yoki Google Cloud Speech-to-Text V2’ning tegishli tili/modeli. Onlayn rejim foydalanuvchi tanlovi bilan. Tarmoq uzilishida oflayn asosiy buyruqlar ko‘zda tutiladi. |
| TTS | Mac prototipida eSpeak NG `uz` WAV javob beradi. Qurilmada mahalliy, tarqatish huquqi aniq WAV/Opus va dinamik TTS kerak. Azure MadinaNeural va SardorNeural taqqoslash nomzodlari. Meta MMS o‘zbek kirill varianti uchun lotin–kirill moslash va CC BY-NC 4.0 hamda mobil tezlik sinovi kerak. |
| Android default | Qurilmada standart ASR/TTS provider topilmagan. Android API mavjudligini startda tekshirish va mos provider bo‘lmasa o‘z motoriga o‘tish. |

[^space][^vosk][^espeak][^audioin] · [Azure tillari](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/language-support?tabs=text-to-speech) · [Google Cloud ASR](https://docs.cloud.google.com/speech-to-text/docs/speech-to-text-supported-languages) · [Whisper](https://github.com/openai/whisper/blob/main/whisper/tokenizer.py) · [whisper.cpp](https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android) · [Meta MMS](https://huggingface.co/facebook/mms-tts)

Panoptes’da iqlim yoqish/o‘chirish, issiqroq/sovuqroq, uy marshruti, oldingi/keyingi/pauza va joy/masofa kabi iboralar bor. «Ha/yo‘q» tasdiqlari ishlatiladi. O‘rganilgan sozlamalarda tinglash 7 soniyagacha, tasdiqlash 6 soniyagacha. Ixtiyoriy uyg‘onish rejimida 120 daqiqalik cheklov va indikator. Alohida APK uchun mavjud ovoz marshrutining chaqiruvchi autentifikatsiyasi bor. Variantlar [mahsulot arxitekturasi](../integrations/product.md) va [qarorlar](../decisions/project.md) sahifalarida.[^space][^b]

# Buyruqlar va mahalliylashtirish

- **Holat va eslatma.** «Zaryad necha foiz?», «Qancha yo‘l qoldi?», «Zaryad olayaptimi?». Keyin ulagich, maqsad SOC, 12 V, shina, harorat, PM2.5 va odatiy zaryad eslatmalari. Ma’lumotning manbasi va yangiligi tekshiriladi.
- **Media va navigatsiya.** Play/pause, trek, radio, ovoz balandligi, ilova va marshrut, uy/ish, yaqin zaryad bekati yoki manzil qidirish. Media sessiyasi, nav ko‘rsatmasi va manzilni tushunish alohida qobiliyat.
- **Telefon.** Ruxsatli kontakt qidiruvi va dialer ko‘rinishi. Bir xil ismda aniqlashtirish, telefon ulanmagan bo‘lsa xabar, call mic ustuvorligi.
- **Salon.** Tasdiqlangan adapterda AC, harorat, fan, zona, AUTO/SYNC, aylanish, defrost, o‘rindiq/rul. Yoritish va kuzovda avval holat o‘qish. Har bir yozuvchi amal uskunaga moslik va park sinoviga bog‘liq.
- **Diagnostika.** Tasdiqlangan telemetriya va ogohlantirishni izohlash. DTC va OEM xavfsizlik qatlamlari [avtomobil interfeysiga](../integrations/vehicle-interface.md) bog‘liq.

O‘zbek lotin `uz-UZ`. Apostrofning turli Unicode shakllari, o‘/g‘, raqam va yozma son, birlik, zona, aralash o‘zbekcha-ruscha nutq, viloyat talaffuzi, ism, mahalla va joy nomlari qamrab olinadi. Nomning xom matni saqlanadi. «Yoq/o‘chir», «chap/o‘ng», «old/orqa» noaniq bo‘lsa aniqlashtiriladi.[^space]

# Audio va qabul

Faol sessiyada `RECORD_AUDIO`, `AudioRecord` va `VOICE_RECOGNITION` manbasi bilan mono PCM. Provayder sample rate’i, jim namuna, OEM mic raqobati, chiqish va fokus sinovdan o‘tadi. Ekranda matnli javob, audio yo‘q bo‘lsa matn saqlanadi. Tasdiq va xatolar uchun mahalliy ovoz to‘plami, dinamik sonlar uchun TTS. Ovoz paketi til, ovoz, versiya, checksum, format, litsenziya, gain va qaytish ma’lumotiga ega.[^space][^audioin][^audiofocus]

[Audio/nav integratsiyasi](../integrations/audio-and-navigation.md) · [Qabul sinovlari](../tests/acceptance.md) · [Mac prototipi sinovlari](../tests/launcher-prototype.md) · [OEM ovoz inventari](oem-voice.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^vosk]: [Vosk modellari katalogi](https://alphacephei.com/vosk/models)
[^espeak]: [eSpeak NG tillari](https://github.com/espeak-ng/espeak-ng/blob/master/docs/languages.md)
[^audioin]: [Android mikrofon almashinuvi](https://developer.android.com/media/platform/sharing-audio-input)
[^audiofocus]: [Android audio focus](https://developer.android.com/media/optimize/audio-focus)

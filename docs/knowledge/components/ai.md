---
type: "Component"
title: "AI va BYD Assistant NG tahlili"
description: "BYD Assistant NG tahlili, Launcher’dagi DeepSeek ovozli yordamchisi va avto analitikasi."
tags: ["ai","deepseek","gemini-live","assistant-ng","intent","tools"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: c
    resource: "/references/chat-c.md"
    title: "Loyiha chati, C-027 va C-028"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: ng
    resource: "https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/architecture.md"
    title: "BYD Assistant NG arxitekturasi, cc15a5f"
  - id: nglab
    resource: "https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/byd-internals/platforms.md"
    title: "BYD Assistant NG model va firmware sinovlari"
  - id: deepseek
    resource: "https://api-docs.deepseek.com/api/create-chat-completion/"
    title: "DeepSeek Chat Completions API"
  - id: models
    resource: "https://api-docs.deepseek.com/quick_start/pricing/"
    title: "DeepSeek API model identifikatorlari"
  - id: asr
    resource: "https://api-docs.deepseek.com/guides/asr/"
    title: "DeepSeek ASR tillari"
  - id: tts
    resource: "https://api-docs.deepseek.com/guides/tts/"
    title: "DeepSeek TTS tillari"
---

# O‘rganilgan BYD Assistant NG

B-049–B-052 da `3freet/BYD-Assistant-NG` reviziya **`cc15a5f`** tahlil qilingan. `WheelKeyService` foydalanuvchi tanlagan tugmani Android `AccessibilityService` orqali ushlaydi. Uchinchi tomon APK’ga ushbu Song Plus’dagi BYD tugma hodisasi yetishi sinovdan o‘tmagan.[^b][^ng]

Android mikrofon audiosi WebSocket orqali Gemini Live’ga uzatiladi, javob audio oqimi qaytariladi. Gap tugashi, salon shovqini, javobni uzib gapirish, aks-sado bilan operator ovozini ajratish va audio play/pause mexanizmlari bor. Gemini oldindan ta’riflangan funksiyani nom va tiplangan parametrlar bilan taklif qiladi. Android ilovasi imkoniyat, parametr va holatni tekshiradi. O‘qish mumkin bo‘lsa natijani tekshiradi. Bir xil yaqin muvaffaqiyatli buyruq uchun natijani qayta ishlatadi.[^ng]

Android amallari media, ilova va navigatsiya uchun. Mahalliy avtomobil integratsiyasi mos firmware va egasi tasdiqlagan yordamchi jarayonga bog‘liq. Loyiha stable/beta relizlarini o‘z kaliti bilan imzolaydi va APK yangilanishida o‘rnatilgan sertifikat bilan yangisini solishtiradi. Bu reliz imzosi OEM signature ruxsatlarini avtomatik bermaydi.[^b][^ng]

# Boshqa qurilma sinovi

NG hujjatida `Di3.0_3.5UI`, Android 10, **QKQ1.210910.001** buildida AC yoqilishi, harorat va fan readback bilan tasdiqlangan. Oyna va salon chirog‘i amallarida tizim javobi qayd etilgan, yakuniy fizik holat tasdiqlanmagan. Ushbu loyiha nishoni buildi **QKQ1.200816.002**. NG APK egasining mashinasida o‘rnatib sinab ko‘rilmagan. `CarDiagnostics` versiya, ruxsat va qobiliyatni tekshiradi. `read_car` harorat, havo sifati va shina kabi telemetriyani ko‘radi. BMS/ABS va boshqa barcha ECU’larni DTC skanerlash funksiyasi tahlilda topilmagan.[^b][^nglab]

# Mahsulotimizga tatbiq

- Bulutli suhbat ixtiyoriy. Panoptes kodida OpenAI yoki Gemini bilan real vaqt audio seansi bor. O‘zbekcha aniqlik, kechikish, ulanish va API xarajati ushbu qurilmada o‘lchanmagan.[^space]
- Cheklangan lokal lug‘at va o‘qish buyruqlari tarmoqsiz ishlashi ko‘zda tutilgan. LLM matn yoki ruxsatli funksiya taklifini qaytaradi. Mahalliy qatlam tip, chegara, zona, yangi telemetriya, qurilma mosligi, ruxsat, P/tezlik, tasdiq va seansni tekshiradi.
- Natija statusi haqiqiy ijro va readbackka tayanadi. Timeout alohida natija. Avtomobilga yozish amali tarmoq qaytganda o‘zicha qayta bajarilmaydi.
- Tokenlar APK va log ichiga yozilmaydi. Raqamli buyruq yoki ovoz yuborilishiga foydalanuvchi roziligi, saqlash chegaralari, kontakt va joy kabi sezgir qiymatlar auditdan ajratiladi.

# Launcher’dagi DeepSeek

Egasi ovozli yordamchi va avto analitikasi uchun DeepSeek Platform API kalitini tanladi. Ikkala oqim `deepseek-flash` yoki `deepseek-v4-pro` orqali ishlaydi. Kalitni mahalliy Node.js serveri `DEEPSEEK_API_KEY` dan oladi. Dastlabki matn kiritish maydoni C-028 da olib tashlandi.[^c][^deepseek][^models]

- **Ovozli yordamchi.** «Ovoz → Gapirish» bosilganda brauzer 12 soniyagacha audio yozadi. Mahalliy serverda Vosk o‘zbekcha nutqni taniydi, eSpeak NG javobni WAV’ga aylantiradi. DeepSeek tanilgan gap va mavjud avtomobil ko‘rsatkichlarini oladi. Mikrofon yozuvi mahalliy qayta ishlanadi. DeepSeek ASR va TTS tillari ro‘yxatida o‘zbek tili ko‘rsatilmagan.[^asr][^tts]
- **Avto analitikasi.** «Ilovalar → Avto analitikasi» avval manba va mavjud ko‘rsatkichlarni chiqaradi. Server `LAUNCHER_TELEMETRY_FILE` orqali mahalliy JSON’ni o‘qiydi. Manba sozlanmasa, belgilangan namuna ishlatiladi. Fayl sozlangan va yaroqsiz bo‘lsa, analitika xato ko‘rsatadi. SOC, qolgan masofa, taxminiy sig‘im, BYD va Panoptes SOH, ODO, Trip 1/2, oxirgi tasdiqlangan 100% sana-vaqti va so‘nggi safarlar jamlanmasi mavjud bo‘lsa ko‘rinadi.
- **Sarf va manba.** Eksportdagi safarlar yangidan eskiga keladi. Birinchi 20 safarning masofasi va davomiyligi jamlanadi. kWh/100 km uchun faqat energiyasi qayd etilgan safarlar ishlatiladi. DeepSeek’ga tekshirilgan, ruxsatli maydonlar yuboriladi. Ayni prototipda Launcher Bosh ekranining namuna kartalari alohida. Bosh ekran, ovoz va analitikani jonli umumiy telemetriyaga ulash qurilma ishidir.
- **Sinov holati.** Chrome’da audio yozuv, mahalliy Vosk va eSpeak NG, audio ijro va JSON analitika tekshirilgan. Vosk ayrim iboralarni noto‘g‘ri tanigan. DeepSeek uchun sinov javoblari ishlatilgan. Jonli API, DiLink 3.0 mikrofoni, telemetriya eksportchisi, 100% hodisasi va fizik boshqaruv ochiq. [Natijalar](../tests/launcher-prototype.md) · [T-26–T-27](../tests/acceptance.md).

[O‘zbekcha yordamchi](voice-assistant.md) · [Modullar diagrammasi](../integrations/product.md) · [Avtomobil interfeysi](../integrations/vehicle-interface.md)

[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^ng]: [BYD Assistant NG arxitekturasi, cc15a5f](https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/architecture.md)
[^nglab]: [BYD Assistant NG model va firmware sinovlari](https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/byd-internals/platforms.md)
[^deepseek]: [DeepSeek Chat Completions API](https://api-docs.deepseek.com/api/create-chat-completion/)
[^models]: [DeepSeek API modeli identifikatorlari](https://api-docs.deepseek.com/quick_start/pricing/)
[^asr]: [DeepSeek ASR tillari](https://api-docs.deepseek.com/guides/asr/)
[^tts]: [DeepSeek TTS tillari](https://api-docs.deepseek.com/guides/tts/)

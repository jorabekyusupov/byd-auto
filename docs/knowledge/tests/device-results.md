---
type: "Test Record"
title: "Avvalgi qurilma sinovlari jurnali"
description: "Natija, shart va aniqlanmagan qismlarni qurilma sinovlari bo‘yicha saqlaydi."
tags: ["device-test","evidence","regression","song-plus-ev"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:32:26+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: c
    resource: "/references/chat-c.md"
    title: "Loyiha chati, C-005–C-007 va C-012"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
---

# Ulanish va Launcher

| Sinov | Tarixiy natija | Qolgan qism |
| --- | --- | --- |
| MacBook USB ADB, A-001–A-006 | **Ishlamadi.** Android debugging ko‘rsatildi, macOS USB inventari va adb devices bo‘sh qoldi. | Kabel, port, rollar yoki konfiguratsiya sabablaridan qaysi biri. |
| Termux SSH, A-007–A-013 | **Ishladi.** Ikkalasi bir Wi‑Fi’da, OpenSSH javob berdi, sessiya ochildi. BYD USB hub va xotirani ko‘rdi. | Wi‑Fi tarmog‘i o‘zgarganda va uyqudan keyingi mavjudlik. |
| MacBook Wi‑Fi ADB, A-017–A-024 | **Ishladi.** BYD ekranida ishonch berilgach `device`, APK o‘rnatish va log tekshirish ishladi. | Ruxsatni bekor qilish va qayta juftlash. |
| Kinex 0.5.8, A-015–A-020 | **O‘rnatildi, Mizu ochilmadi.** Qayta o‘rnatish va ADB dan qayta ochish ham bir xil. ADB authorization prompt chiqmadi. | Batafsil Kinex startup logi. OEM NoSuchFieldError bilan bog‘liqlik noma’lum. |
| Panoptes Home va Cockpit, A-022–A-024 | **Ishladi.** Launcher 0.1.43.12, asosiy APK 0.1.43.22. Template qo‘llandi, Home faol, jonli ma’lumot. | Restart va yordamchi APK bilan integratsiya. |
| To‘liq ekran, A-025–A-026 | **Ishladi.** Launcher’da yuqori va pastki BYD panellari yashirildi. Panoptes asosiy ilovasida qaytdi. | Proyeksiya bilan almashish va OEM Home tiklanishi. |
| Birinchi o‘chirib-yoqish, A-027 | **Qisman.** Cockpit qisqa ochildi. BYD Home uni bosib, bir daqiqa oldinda qoldi. | Foreground eng so‘nggi egasi. |
| Kechiktirilgan startup, A-028 | **Oxirgi urinishda ishladi.** Quvvat hodisasi, 15 soniya, P va 0 km/soat. Cockpit taxminan 17 soniyada to‘liq chiqdi. | Ko‘p sikl, sovuq start, qisqa/chuqur uyqu. |

[^a][^lab]

# Proyeksiya, avtomobil ma’lumoti va ovoz

| Sinov | Tarixiy natija | Qolgan qism |
| --- | --- | --- |
| Xiaomi 17 USB Android Auto, B-003 | **Ishladi.** DiAuto orqali markaziy ekran. | Launcher bilan almashish, media/audio va versiya qaydi. |
| Xiaomi 17 simsiz Android Auto, B-003–B-013, C-006–C-007 | **Egasi ishlaganini tasdiqladi.** Ilk urinishda simsiz ulanish bo‘lmagan va qayta yoqilganda hotspot o‘chiq qolgan. Keyingi xabarlar «simsiz ham ishladi» va «barchasi ishlamoqda». | Muvaffaqiyatli Wi‑Fi rejimi va quvvat siklidan keyingi avtomatik ulanish uchun alohida qayd kerak. |
| BYD’dagi Yandex ilovalari, C-012 | **Egasi tasdiqlagan.** Yandex Music ishlaydi, Yandex musiqa va xarita ilovalari o‘rnatilgan. | Launcher’dan ochish, yonma-yon xarita, media sessiyasi va audio fokus. |
| SIM/Wi‑Fi, B-025–B-026 | **Wi‑Fi tasdiqlangan.** SIM LOADED/ABSENT, operator bo‘sh. | OEM SIM, modem va 24/7 Cloud aloqasi. |
| SOC va masofa, A-023–A-026 | **Ishladi.** 97%, 465 va 464 km; Space misolida 463 km. | Ma’lumot yangilanish va eski qiymatni ko‘rsatish. |
| Iqlim, B-056–B-059, B-077–B-078 | **Panoptes ishlaganini egasi aytgan.** Ayrim bevosita ADB yo‘llarida dump bo‘sh va AC_GET −1. | Aniq AC amali, SDK logi, harorat/fan/zonalar readback. |
| Batareya SOH/kWh, B-062–B-069, B-077, A-023 | **Qisman.** Tizim power_supply bo‘sh, SOH konstanta bor, skript namunada ishlagan. Panoptes ekranida `Car 91% · estimate 95%`, ya’ni BYD SOH va Panoptes SOH ko‘ringan. | Shu qurilmadan nominal va taxminiy kWh qiymatlarini olish, sig‘im manbasi va skript chiqishi. |
| DTC, B-038–B-046 | **Inventar topildi.** diagnosticsrv, autoservice, airconditioning va signature. Birinchi so‘rovda Failed transaction va dexdump xatolari. | ECU ro‘yxati, ruxsatli blok skani, tegishli DTC qiymati. |
| Rul qisqa bosish, A-030 va B-044/B-046 | **Ishladi.** BTN_THUMB2/290 → OEM AUTO_MEDIA_VOICE, Android 304, XiaoDi oyna. | Uchinchi tomon APK va Android Auto marshruti. |
| Mandarin uyg‘otish, A-030 | **Ishladi.** 你好小迪, iFlytek logi, oyna ochilgan, shu vaqtda rul hodisasi yo‘q. | O‘zbekcha push-to-talk/mustaqil wake word, mikrofon zonalari. |
| Markaz va cluster, A-031–A-033 | **Markaziy sirt tasdiqlangan.** 1920 × 1080, Android ikkinchi displey bermagan, xizmat topilmadi. Egasi Concise’ni ko‘rgan. | Cluster/HUD metadata va custom proyeksiya uchun shu firmware’da dalil. |

# Mustaqil BYD Launcher (`0.2.4–0.4.1`, 2026-11-29)

| Versiya / Sinov | Fizik Song Plus EV (`trinket`, `15.1.22.2304160.1`) natijasi | Qolgan qism |
| --- | --- | --- |
| `0.2.4–0.2.8` Telemetriya va sensorlar | **Tasdiqlandi (`0` crash, `0` ruxsat rad etilishi).** Panoptes’siz `UID 2000` daemon orqali SOC, masofa, `BYD SOH 91%`, `126 Ah`, `12V 13,7 V`, tashqi harorat `+13°C`, `TPMS`, `PM2.5`, 6 eshik, 4 oyna, lyuk, vites, sarf jonli o‘qildi. | — |
| `0.2.9` Mahalliy `TripStore` va TO | **Tasdiqlandi (`0` crash, `0` JS xato).** `0,1 km` ODO (`0x3D9AA024`), `TO 20 001 km` (`0x4C800028`), `Reset`li `Trip 1/2` (`byd_launcher_trips.xml` `force-stop` dan saqlandi); `0.4.0` da haqiqiy **3,6 km** yurishda `3,6 km · 1,3 kWh` qayd etildi. | `100%` zaryad sanasini keyingi to‘liq zaryadda kuzatish. |
| `0.3.0–0.3.1` Iqlim va Park-Regen setterlari | **5/6 setter `CONFIRMED` va asl holatga qaytdi.** `WindLevel`, `WindMode`, `CycleMode`, `Defrost(2)`, Park-himoyalangan `Regen` (`1/2`) tasdiqlandi; `0.3.1` da `formatMileage` xatosi tuzatildi va `setClimateSync` `TOUCH_CONTROL (0)` ga o‘tkazildi. | AC yoniq paytda `setClimateSync` ni qayta sinash. |
| `0.4.0` MediaSession va `AppCatalog` | **Tasdiqlandi (`0` crash, `0` JS xato).** `LauncherNotificationListener` yoqildi (`permissionGranted: true`), 43 ilova (`ru.yandex.music`, `ru.yandex.yandexnavi`, Google Maps, DiAuto) topildi. | — |
| `0.4.1` 1-bosish Yandex Music + jonli GPS xarita | **APK yig‘ildi va lint (`0` xato) o‘tdi.** Yandex Music yopiq bo‘lganda `▶` ilovani ochib ijro yuboradi; chap panelga `LocationManager` + CartoDB jonli GPS xarita ulandi. | `0.4.2` da CARTO o‘rniga Yandex plitalari; fizik sinov `0.4.3` bilan birga. |
| `0.4.2` Yandex plitalari + Yandex Music fonda | **APK yig‘ildi.** Jonli xarita `core-renderer-tiles.maps.yandex.net` (EPSG:3395) plitalarida; `▶` `MediaBrowserService` orqali Yandex Music’ni ekranga chiqarmasdan ijroga tushiradi. | Fizik mashinada GPS fix, plitalar va fonda ijro. |
| `0.4.3` yozish xavfsizligi | **APK yig‘ildi, lint `0` xato, `24` JVM unit test o‘tdi.** Yozuv ko‘pi bilan bir marta (D-029), daemon HMAC + UID + allowlist (D-030), park himoyasi olib tashlandi (D-026), buyruq va UI qotib qolmasligi tuzatildi. SHA-256 `7101727ff84e6541b7298ea76cec808dd7dc6dbf5e73384d4e64b6ee78d33dad` (debug, mahalliy yig‘ish). | T-29, T-30 va `0.4.1–0.4.2` dagi xarita/musiqa sinovlari. |

[^a][^b][^c][^lab][^space]

[Birlamchi dalillar](../references/device-evidence.md) · [Mac prototipi natijalari](launcher-prototype.md) · [Keyingi qabul sinovlari](acceptance.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

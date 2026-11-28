---
type: "Component"
title: "Panoptes va uning ekotizimi"
description: "Main APK, Launcher, ulanish, telemetriya va qo‘shimcha mijozlar."
tags: ["panoptes","telemetry","rules","launcher"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:32:26+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: pan18
    resource: "https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f"
    title: "Panoptes tekshirilgan 0.1.43.18 kod nusxasi"
  - id: pan22
    resource: "https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22"
    title: "Panoptes 0.1.43.22 relizi"
  - id: launcher
    resource: "https://byd.serveone.at/launcher/en/"
    title: "Panoptes Launcher qo‘llanmasi"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
---

# Relizlar va qurilma natijasi

Avvalgi tadqiqot Panoptes **0.1.43.18** va shu relizdagi Launcher **0.1.43.12** APK’lariga tayangan. Asosiy kod tahlili `480345f4339df86b1b2ac5959b5223e3ca51da9f`. 28-noyabr qurilma sinovida **0.1.43.22** hamda **0.1.43.12 Launcher** o‘rnatilgan. Launcher 0.1.43.4 dan mustaqil ochilishi hujjatlashtirilgan. Cockpit’ning jonli kartalari uchun asosiy APK va uning avtomobil telemetriyasi ishlashi kerak.[^a][^b][^pan18][^pan22][^launcher]

- A-023–A-026 da **97%** SOC va **465 / 464 km** qolgan masofa ko‘ringan. Space’da oldingi kuzatuvlardan **463 km** misoli ham bor. A-023 ekran iyerarxiyasida `Battery health` ostida `Car 91% · estimate 95%` yozilgan. 91% BYD bildirgan SOH, 95% Panoptes hisoblagan SOH. Shu ekran qaydida sig‘imning kWh qiymati yo‘q. [Qurilma dalili](../references/device-evidence.md) · [Sig‘im va SOH maydonlari](../integrations/vehicle-interface.md).[^a][^space]
- B-077 da egasi konditsioner va batareya sig‘imi ko‘rsatkichini ishlatgani haqida yozgan. Iqlimda aniq harakatning SDK yo‘li, harorat/fan/zonalar va haqiqiy kWh manbasi ochiq.[^b]
- A-024 da Panoptes’ning mustaqil ADB ishonchi va BYD avtoishga tushish ruxsati ko‘rilgan. B-072–B-074 onboardingdagi `NO_ROW` va kulrang `Next` oldingi bosqichga tegishli. [Launcher](launcher.md) · [Sinov jurnali](../tests/device-results.md)

# Ekotizim

| Qism | Ish qamrovi va cheklov |
| --- | --- |
| [Panoptes](https://byd.serveone.at/panoptes/) | IVI’da telemetriya, zaryad va safar jurnali, kamera va Guardian, sarf va xarajat, navigatsiya, qoidalar, bildirishnoma hamda ruxsatli salon funksiyalari. Kamera modeli bo‘yicha zarba, shaxs va favqulodda hodisaga asoslangan yozuvlar. 12 V saqlash uchun uyqu yo‘li. |
| [Panoptes Launcher](https://byd.serveone.at/launcher/en/) | IVI uchun alohida APK, Home va vidjetlar, Cockpit/Vehicle, media, xarita, ko‘rinishlar, mos bo‘lsa iqlim va o‘rindiq boshqaruvi. |
| [Phone App](https://byd.serveone.at/app/) | Android APK, iPhone Safari veb-ilovasi. QR juftlashuvi. Masofaviy ruxsatga qarab holat, kamera, konditsioner, yozuvlar, marshrut va Launcher. Android’dagi AV o‘rnatish yo‘li beta, iPhone’da qamrov cheklangan. |
| [EV Cockpit](https://github.com/samuelvoltarius/byd-ev-cockpit) | macOS, Windows, Linux, Raspberry Pi. Zaryad, qolgan masofa, xarita, safar/kWh, ayrim energiya, devor zaryadlovchi va tarif integratsiyasi. Ma’lumot manbasi Panoptes, BYD Cloud yoki Home Assistant. |
| [EV Route Planner](https://byd.serveone.at/ev/) | Brauzerda zaryad bekatlari bilan marshrut. Sig‘im, SoC, tezlik, sarf, shamol, ob-havo, balandlik, to‘xtash vaqti. Mahalliy bandlik/tarif qamrovi tasdiqlanmagan. |
| [Home Assistant](https://github.com/samuelvoltarius/panoptes-homeassistant) | HACS beta va MQTT yo‘li. Zaryad, 12 V, iqlim, geoyetib kelish yoki Guardian hodisasi kabi signallar. Masofaviy boshqaruv doirasi ruxsat va qoidalarga bog‘liq. |

B-070 da inventar besh asosiy mahsulot va bitta Home Assistant qo‘shimchasi deb yuritilgan. Uchinchi tomon mijozlari uchun juftlashuv va ruxsat darajasi alohida.[^b]

# Reuse va chegaralar

- Avtomobilga ulanadigan daemon, Panoptes Rules va o‘z ichidagi ovoz buyruqlari mavjud. ADB ishga tushirish, BYD SDK ijrosi, huquqlar hamda tekshiriladigan natijalar [avtomobil interfeysida](../integrations/vehicle-interface.md).
- Ovoz marshruti lokal va chaqiruvchini tekshiradi. Alohida APK qo‘llashi uchun ruxsati aniq versiyalangan adapter yoki Panoptes forkidagi ichki interfeys kerak. [Ovoz yordamchisi](voice-assistant.md) · [Mahsulot integratsiyasi](../integrations/product.md)
- Asosiy kod litsenziyasi MIT sifatida qayd etilgan. Repozitoriyda alohida AGPL/GPL/DashCast kabi komponent litsenziyalari bor. Tarqatishdan oldin native kod, xarita, ovoz va model aktivlari reviziya bo‘yicha inventarlanadi.[^pan18][^space]
- Qoidalar katalogidagi mavjudlik bu firmware’dagi boshqaruvni tasdiqlamaydi. [Qoidalar inventari](panoptes-rules.md) · [Qabul sinovlari](../tests/acceptance.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^pan18]: [Panoptes tekshirilgan 0.1.43.18 kod nusxasi](https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f)
[^pan22]: [Panoptes 0.1.43.22 relizi](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22)
[^launcher]: [Panoptes Launcher qo‘llanmasi](https://byd.serveone.at/launcher/en/)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

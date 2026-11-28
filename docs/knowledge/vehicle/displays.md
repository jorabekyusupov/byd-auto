---
type: "Compatibility"
title: "Markaziy ekran, asboblar paneli va HUD"
description: "Markaziy displey, rul ortidagi tablo va old oyna HUD bo‘yicha alohida qurilma dalillari."
tags: ["display","cluster","hud","dilink"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: dianav
    resource: "https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md"
    title: "DiAuto navigatsiya va panel chiqishlari"
---

# Sizning Song Plus EV

| Sirt | Dalil | Natija |
| --- | --- | --- |
| Markaziy IVI | `dumpsys display` ichki `displayId=0`, 1920 × 1080 va 60 Hz ga yaqin rejimni ko‘rsatgan | Cockpit, Android Auto, Launcher va Voice Assistant uchun tasdiqlangan sirt |
| Rul ortidagi asboblar paneli | Panoptes diagnostikasi zavod tablo proyeksiya xizmatini topmagan. Android alohida ikkinchi displeyni chiqarmagan. Egasi rul menyusidan **Concise** uslubini ko‘rgan | Zavod uslubi tasdiqlangan. Custom UI uchun ishlaydigan yo‘l topilmagan |
| HUD | Aynan shu qurilmada navigatsiya signali yoki custom chiqish bo‘yicha natija qayd etilmagan | App uchun tekshirilmagan imkoniyat |

A-031–A-033. Markaziy Theme Store’da uchta tayyor tema ko‘ringan. Tablo temasining o‘zi o‘sha do‘konda ko‘rinmagan. DiLink menyusida tablo yorqinligi 40% bo‘lgan. Tekshiruvda tema yoki yorqinlik o‘zgartirilmagan.[^a][^lab]

# Boshqa modellardan olingan dalillar

- [Birinchi avlod Song Plus EV ko‘rigi](https://www.sohu.com/a/408643997_448326) Concise, Classic va Fashion uslublarini ko‘rsatgan. Classic hamda Fashion aynan egadagi firmware’da alohida tasdiqlanmagan.
- [DiAuto #78](https://github.com/shihabal3amri/DiAuto/issues/78) boshqa Song Plus’da panelga xarita chiqqanini ko‘rsatgan. Aniq yil va firmware berilmagan. Yuan Up’dagi DiLink 3.0 dalili burilish ko‘rsatmalari, masofa va ko‘cha nomiga taalluqli. To‘liq xarita video oqimi boshqa integratsiya.[^b][^dianav]
- [DashCast / bydcast](https://github.com/IzioSettanta/bydcast) bo‘yicha 2024 BYD Seal, [DiPlay](https://github.com/shihabal3amri/DiPlay/blob/main/docs/BYD_NAVIGATION.md) bo‘yicha DiLink 3.0 Han EV sinovi topilgan. Bular tegishli proyeksiya xizmatiga bog‘liq. Eski Song Plus EV’da teng yo‘l tasdiqlanmagan.[^a]

Launcher Bosh ekrani, paneldagi navigatsiya belgisi, paneldagi to‘liq xarita va custom cluster UI uchun alohida [qabul sinovlari](../tests/acceptance.md) yuritiladi.

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^dianav]: [DiAuto navigatsiya va panel chiqishlari](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md)

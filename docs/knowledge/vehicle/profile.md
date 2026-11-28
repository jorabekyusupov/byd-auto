---
type: "Device Profile"
title: "2023 BYD Song Plus EV — sinov qurilmasi"
description: "Champion’dan oldingi Song Plus EV multimedia blokining tekshirilgan identifikatorlari va amaldagi sinov holati."
tags: ["song-plus-ev","dilink","firmware"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:20:43+05:00" }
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
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
---

# Maqsad qurilma

Egasi ishlab chiqarilgan yilni **2023**, avtomobilni **Champion’dan oldingi Song Plus EV** deb belgilagan. Avvalgi chatlarda «2022» birinchi avlod varianti ma’nosida ishlatilgan. Texpasportga tayangan B-034 va egasining loyiha talabi ishlab chiqarilgan yil uchun ustuvor. Dastur muvofiqligining asosiy mezoni multimedia blokining aniq profili va undagi sinov natijasi.[^b]

| Maydon | Qiymat |
| --- | --- |
| DiLink / interfeys | DiLink 3.0 / UI 3.5, `ro.vehicle.type=Di3.0_3.5UI` |
| Tashqi firmware | `15.1.22.2304160.1` |
| Ichki firmware | Qurilma hisobotida `Di3.0_USER_SIGN_SM099_202304162337_Q2700` |
| Android | 10, API 29, avvalgi tekshiruvda `QKQ1.200816.002` |
| Qurilma / plata | `trinket` / `trinket` |
| ABI | `arm64-v8a`, `armeabi-v7a`, `armeabi` |
| Markaziy ekran | Ichki displey 0, 1920 × 1080, taxminan 60 Hz |
| Til | 28-noyabr tekshiruvida `ru-RU` |
| Yangilanish sxemasi | Avvalgi Termux tekshiruvida A/B, faol slot `_b` |
| Ishlab chiqish muhiti | Termux, Magisk orqali root, MacBook’dan Wi‑Fi ADB va SSH sinovdan o‘tgan |
| Telefon | DiAuto sinovida Xiaomi 17 |
| Panoptes | 28-noyabrda asosiy ilova 0.1.43.22 va Launcher 0.1.43.12 |

Versiya satrlari va ABI mahalliy diagnostika faylidan olindi. Ekran hamda paketlar bo‘yicha 28-noyabr kuzatuvlari MacBook jurnali va Space sahifasida bor.[^lab][^a][^space]

B-018 xulosasida ichki firmware tarkibida `SW099` deb yozilgan. B-044 dagi bevosita qurilma hisobotida **`SM099`** qayd etilgan va yuqoridagi profil shu dalilga tayangan. Yangilanish yoki qayta o‘rnatish bo‘yicha qarordan avval qiymatni qurilmadan yangidan o‘qish kerak.[^b][^lab]

# Dasturga ta’siri

- Android 10/API 29 va ARM64 muhitida APK, native kutubxona va audio model sinovi kerak. Markaziy ekran uchun 1920 × 1080 ishchi profil.
- DiAuto USB va simsiz proyeksiyasi, Panoptes Cockpit telemetriyasi va XiaoDi’ning ikki uyg‘otish usuli uchun tajriba mavjud. Tafsilotlar [qurilma sinovlari](../tests/device-results.md) sahifasida.
- Lokal tizimga o‘rnatilgan modullar, OEM ruxsatlar va turli avlod DiLink xizmatlarini alohida hisobga olish uchun [firmware](firmware.md), [ekranlar](displays.md) va [avtomobil interfeysi](../integrations/vehicle-interface.md) sahifalariga qarang.

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

---
type: "Runbook"
title: "MacBook va DiLink ulanishlari"
description: "USB orqali aniqlanmagan multimedia, Termux SSH va ruxsat berilgan Wi‑Fi ADB dalillari."
tags: ["adb","ssh","termux","usb"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: adb
    resource: "https://developer.android.com/tools/adb"
    title: "Android Debug Bridge"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
---

# Ulanish yo‘llari

| Ulanish | Tajriba | Ishlatilishi |
| --- | --- | --- |
| MacBook ↔ BYD USB ADB | MacBook USB ro‘yxati va `adb devices` orqali BYD ko‘rinmagan. DiLink’dagi debugging bayrog‘i va `adb` USB holati qayd etilganidan keyin ham natija o‘zgarmagan | USB ADB muammosi ochiq |
| MacBook ↔ Termux SSH | Bitta Wi‑Fi orqali Termux OpenSSH serveriga ulanish tasdiqlangan. Termux foydalanuvchisi sifatida kirilgan | Terminal tekshiruvi va fayl uzatish |
| MacBook ↔ DiLink Wi‑Fi ADB | Avval ADB xizmatini ko‘rish yoki avtorizatsiya yetishmagan. BYD ekranida MacBook kaliti tasdiqlangach qurilma `device` holatiga o‘tgan | APK yuklash, Android jurnali, ekranni kuzatish |
| Panoptes ↔ qurilmaning o‘z ADB xizmati | Panoptes uchun alohida ruxsat va doimiy ishonch qayd etilgan | Panoptes fon xizmati va qurilma telemetriyasi |
| BYD USB periferiyasi | BYD USB 2.0 hub `1a40:0101` va taxminan 64 GB xotira `05e3:0761`, `sdg/sdg1` ni ko‘rgan | BYD USB host ishlaganini ko‘rsatadi |

A-001–A-013, A-016–A-024. Android Auto’ning Xiaomi bilan ishlagan USB rejimi alohida tajriba va MacBook USB ADB haqida xulosa bermaydi.[^a][^b]

# Ruxsat va tiklash

- MacBook ADB ishonchi, Panoptes ADB ishonchi va Kinex ichki ADB mijozi uchta alohida holat. MacBook ulanishi `device` bo‘lishi boshqa APK ruxsat olganini ko‘rsatmaydi.
- ADB tasdiqlangan sessiyasi odatda Android `shell` foydalanuvchisida ishlaydi. Termux root va avtomobil xizmatlarining `signature` ruxsatlari alohida qatlamlardir.[^adb][^lab]
- SSH uchun Termux OpenSSH odatda 8022-portda. Ulangan Wi-Fi, telefondagi hotspot va Android Auto proyeksiyasi turli tarmoq holatlari yaratishi mumkin. Oldingi IP va autentifikatsiya ma’lumotlari saqlanmadi.
- USB diagnostikasida BYD ekrani `adb` rejimida ekanini ko‘rsatgan bo‘lsa ham, MacBook tomonida qurilma USB darajasida paydo bo‘lishi kerak. Kabel, port yoki rollar sabablaridan qaysi biri ekanligi aniqlanmagan.
- Keyingi APK sinovlarida [avtomobil interfeysining](../integrations/vehicle-interface.md) ruxsatlari, avtoishga tushish va uyqudan qaytish alohida tekshiriladi.

# Launcher ichidagi ADB diagnostikasi

Launcher 0.2.1 da **Sozlamalar → ADB diagnostikasi → Tekshirish** tugmasi bor. U Android 10 usulida faqat `127.0.0.1:5555` manzilidagi faol `adbd` xizmatiga ulanadi. Ilovaning o‘z RSA kaliti Android KeyStore’da yaratiladi. Birinchi ulanishda Android tasdiqlash oynasi chiqishi mumkin. Tizimdagi **Doim ruxsat berish** tanlovi tasdiqlansa, keyingi ulanishlarda ayni kalit ishlatiladi. MacBook yoki boshqa ilovaga berilgan ADB ishonchi Launcher kalitiga tatbiq etilmaydi.[^adb]

Diagnostika firmware, ADB UID va `autoservice` holatini o‘qiydi. Launcher o‘z processida `Statistic`, `Instrument` va `Power` SDK klasslari, e’lon qilingan ruxsat turi hamda Launcher va `com.android.shell` paketlari uchun o‘qish ruxsatini ko‘rsatadi. 0.2.2 da shu ekranda yangi BYD SDK namunasi va getter javoblari ham chiqadi. ADB vakolati, Termux root va Launcher’ning BYD SDK ruxsati mustaqil tekshiriladi. [Telemetriya sinovlari](../tests/launcher-telemetry.md#launcher-022-dilink-30-da-birinchi-oqish) · [Qurilma diagnostikasi](../references/device-evidence.md).

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^adb]: [Android Debug Bridge](https://developer.android.com/tools/adb)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)

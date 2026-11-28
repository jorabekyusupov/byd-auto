---
type: "Test Record"
title: "Launcher APK va DiAuto almashinuvi"
description: "1-bosqichdagi imzolangan test APK, Android 10 emulyatori va ochiq DiLink sinovlari."
tags: ["launcher","android","apk","diauto","emulator"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T20:14:14+05:00" }
sources:
  - id: build
    resource: "../../../android/README.md"
    title: "Launcher APK qurish va o‘rnatish"
  - id: captures
    resource: "../../launcher-preview/android-29/visual-evidence.json"
    title: "Android 10 emulyatori vizual dalillari"
  - id: diauto
    resource: "https://github.com/shihabal3amri/DiAuto/releases/tag/v0.3.12"
    title: "DiAuto 0.3.12 rasmiy relizi"
---

# APK

`uz.bydauto.launcher` 0.1.0, minimal API 29, debug imzoli. `assembleDebug`, `lintDebug`, APK Signature Scheme v2 tekshiruvi va `zipalign` muvaffaqiyatli. APK HTML, CSS, shriftlar va xarita namunasini ichidan yuklaydi. Android Auto tugmasi `com.andrerinas.headunitrevived` paketini ochadi. Dastur odatiy APK sifatida ishlaydi.[^build]

2026-11-28 test APK uchun SHA‑256 `3bdeb9662bdf685d64cc0ffadfccdca420560fe6a9d6ab44c21391d40243ba6d`.

# Emulyator natijasi

MacBook, ARM64 Android 10 (API 29), Android System WebView 91.0.4472.114, 1920×1080, 160 va 240 dpi. Rasmiy DiAuto v0.3.12 APK o‘rnatildi.[^captures][^diauto]

| Sinov | Kuzatilgan natija |
| --- | --- |
| Bosh ekran | APK o‘rnatildi va to‘liq ekran ochildi. Tun va kun mavzulari mos HTML ko‘rinishi bilan solishtirildi. Xarita, marshrut, batareya, iqlim va pastki tugmalar sig‘di. WebView 91 da dastlab marshrut qora chizilgan, xarita rasmining filtri alohida canvasga o‘tkazilgach ranglar tiklandi. |
| 240 dpi Bosh ekran | 1920×1080 fizik ekranda WebView 1280×720 CSS o‘lcham berdi. Ixcham joylashuvda Android Auto va boshqa barcha pastki tugmalar ekranga sig‘di. Ikkala yo‘nalishda siljish kuzatilmadi. |
| DiAuto’ni ochish va Car Home | Android Auto tugmasi haqiqiy DiAuto ilovasini ochdi. DiAuto’ning **Car Home** tugmasi Launcher vazifasini qayta oldinga chiqardi. |
| Bildirishnoma orqali qaytish | DiAuto oldinda turganda **Bosh ekranga qaytish** bildirishnomasi chiqdi. Bosilganda Launcher oldingi kun mavzusi bilan qaytdi va bildirishnoma yopildi. |
| DiAuto o‘chirilgan | Android Auto tugmasi o‘zbekcha sabab oynasini chiqardi. Orqaga tugmasi oynani yopdi. Orqaga tugmasi to‘liq xaritadan ham Bosh ekranga qaytardi. |
| BYD bosh ekrani tugmasi | Emulyatordagi standart Android Home ochildi. BYD zavod Home komponenti uchun fizik DiLink sinovi ochiq. |

Xiaomi 17 proyeksiyasi, fizik DiLink WebView va BYD Home, uyqudan qaytish hamda quvvat siklidan keyingi avtomatik ulanish shu sinovda tekshirilmagan. Oldingi avtomobil natijalari o‘z dalilida saqlanadi. [Qurilma sinovlari](device-results.md) · [T-07, T-08, T-17](acceptance.md).

[^build]: [Launcher APK qurish va o‘rnatish](../../../android/README.md)
[^captures]: [Android 10 emulyatori vizual dalillari](../../launcher-preview/android-29/visual-evidence.json)
[^diauto]: [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/releases/tag/v0.3.12)

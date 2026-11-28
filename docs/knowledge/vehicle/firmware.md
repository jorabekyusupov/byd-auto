---
type: "Compatibility"
title: "Firmware, Magisk va ruslashtirish"
description: "Joriy firmware, A/B yangilanish sxemasi va Special 2.0 modulining dalillari."
tags: ["firmware","magisk","compatibility"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: ab
    resource: "https://source.android.com/docs/core/ota/ab"
    title: "Android A/B yangilanishlari"
  - id: magisk
    resource: "https://topjohnwu.github.io/Magisk/guides.html#magisk-modules"
    title: "Magisk modullari hujjati"
---

# Joriy holat

Termux va Magisk orqali root ishlagani tasdiqlangan. Egasi multimedia tizimini avval dasturchi yordamida o‘zgartirganini va menyu ruslashtirilganini aytgan. Magisk ekranida `Special 2.0` / `Tuning_Special` ko‘ringan. Modul tarkibida tizim sozlamalari (`CarSetting.apk`, `SystemSettings.apk`), System UI (`SystemUIWithLegacyRecents.apk`), Bluetooth, media va avtoishga tushishga oid APK nomlari ko‘ringan. Rus tarjimasi aynan qaysi APK ichida ekanligi fayl nomlaridan aniqlanmagan. B-011, B-016–B-021.[^b][^magisk]

Aktiv versiya `15.1.22.2304160.1`. Birinchi chatda 28-noyabrda 1920 × 1080 ekran va ruscha IVI muhiti qayta ko‘rilgan. Qurilmadan olingan aniq identifikatorlar [profil](profile.md) va [dalillar](../references/device-evidence.md) sahifalarida.[^lab]

B-016 da qayta ishga tushganda xitoycha **向新而行** logotipi ko‘ringan. Ruscha menyu va OEM boot logotipi alohida qatlamlar.

# Ko‘rilgan yangilanish nomzodi

- Uchinchi tomon [firmware katalogi](https://modhub24.com/firmware) `15.1.22.2605271.1_0` ni 2021–2022 Song Plus EV oilasi uchun ko‘rsatgan. ZIP metadata, imzo, apparat mosligi, rasmiy o‘zgarishlar va foydasi tekshirilmagan. Egada paket yoki yuklab olish havolasi bo‘lmagan.
- OEM OTA ekrani yangilanish taklif qilmagan. A/B va `_b` holati kuzatilgan. Faqat slot borligidan tiklash mumkin degan xulosa chiqmaydi.[^b][^ab]
- Yangilanish Magisk overlay va tizim APK’lari bilan muvofiqlikni o‘zgartirishi mumkin. Ruscha menyu, ADB, avtoishga tushish, DiAuto va Panoptes qayta sinovdan o‘tadi. Yangilashdan oldin rasmiy moslik, aniq foyda, paket manbasi va tiklash yo‘li kerak.
- USB DiAuto va ruscha menyu ishlayotgan paytda amaldagi firmware dastur sinovi uchun boshlang‘ich muhit. Tasdiqlangan yangilash qarori yo‘q. YouTube menyusi uchun firmware yangilanishi foyda berishi isbotlanmagan. B-017–B-021.[^b]

# O‘qish orqali tekshiriladigan maydonlar

`ro.vehicle.type`, `apps.setting.product.outswver`, `apps.setting.product.inswver`, `ro.product.device`, `ro.board.platform`, `ro.build.fingerprint`, `ro.vendor.build.fingerprint`, `ro.build.ab_update` va `ro.boot.slot_suffix`. Qurilma yoki firmware o‘zgarsa yangi natija sanasi va qabul sinovlari bilan yoziladi.

[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^ab]: [Android A/B yangilanishlari](https://source.android.com/docs/core/ota/ab)
[^magisk]: [Magisk modullari hujjati](https://topjohnwu.github.io/Magisk/guides.html#magisk-modules)

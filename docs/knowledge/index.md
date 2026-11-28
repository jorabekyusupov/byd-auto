---
okf_version: "0.3"
title: "BYD Auto — loyiha bilimlari"
description: "2023-yilgi, Champion’dan oldingi Song Plus EV uchun Launcher, DiAuto, Panoptes va o‘zbekcha Voice Assistant + AI bo‘yicha tekshirilgan bilimlar."
---

# Boshlash

- [Qurilma profili](vehicle/profile.md) - 2023 EV, DiLink 3.0 / UI 3.5, Android 10 va firmware 15.1.22.2304160.1.
- [Mahsulot va modullar](integrations/product.md) - Launcher, proyeksiya, telemetriya, salon boshqaruvi, ovoz va AI chegaralari.
- [Launcher yaratish bosqichlari](integrations/product.md#launcher-yaratish-bosqichlari) - HTML prototipidan Android APK, qurilma integratsiyasi va relizgacha.
- [Ochiq savollar va qabul sinovlari](tests/acceptance.md) - keyingi sinovlar va ularning muvaffaqiyat mezonlari.
- [Qarorlar va tanlovlar](decisions/project.md) - egasi belgilagan talablar, takliflar va hali tanlanmagan variantlar.

# Qurilma va muhit

- [Firmware va mahalliy o‘zgartirishlar](vehicle/firmware.md) - Magisk, ruslashtirish, A/B slot va yangilanish nomzodi.
- [MacBook, USB, SSH va ADB](vehicle/development-access.md) - kuzatilgan ulanishlar va ikki xil ADB ishonchi.
- [SIM, Wi-Fi va BYD Cloud](vehicle/connectivity.md) - tarmoq, USB modem va Master Account holati.
- [Markaziy ekran, asboblar paneli va HUD](vehicle/displays.md) - fizik ekranlar, Concise, proyeksiya va moslik chegarasi.

# Modullar

- [Launcher va Bosh ekran](components/launcher.md) - xarita, Yandex Music, batareya, safar hisoblagichlari, iqlim va avtoishga tushish.
- [DiAuto](components/diauto.md) - Android Auto arxitekturasi, sinovlar, ulanish rejimlari va boshqa platformalar.
- [Panoptes](components/panoptes.md) - asosiy ilova, Launcher va ekotizimdagi komponentlar.
- [Panoptes qoidalari katalogi](components/panoptes-rules.md) - 66 signal va 129 amal turining tadqiqot inventari.
- [XiaoDi katalogi va OEM ovozlari](components/oem-voice.md) - paketlar, ishga tushirish, zavod buyruqlari va ovoz qatlamlari.
- [O‘zbekcha yordamchi](components/voice-assistant.md) - ASR, TTS, buyruqlar, mahalliylashtirish va ovoz paketi.
- [Ovozli yordamchi va avto analitikasi uchun AI](components/ai.md) - DeepSeek prototipi, telemetriya va BYD Assistant NG tadqiqoti.

# Integratsiya va sinovlar

- [Avtomobil ma’lumoti va boshqaruvi](integrations/vehicle-interface.md) - BYD SDK, ruxsatlar, telemetriya, SOH va DTC.
- [Ovoz, media va navigatsiya](integrations/audio-and-navigation.md) - mikrofon, audio focus, Android Auto, OEM va xarita.
- [Qurilmadagi sinovlar jurnali](tests/device-results.md) - dalillar, muvaffaqiyatsiz urinishlar va natijasi tasdiqlanmagan tajribalar.
- [Launcher prototipi sinovlari](tests/launcher-prototype.md) - Mac, Chrome, mahalliy nutq va DeepSeek sinov javoblari.
- [Launcher APK va DiAuto sinovi](tests/launcher-android.md) - Android 10 emulyatorida o‘rnatish, DiAuto’ni ochish va Bosh ekranga qaytish.
- [BYD telemetriyasi APK sinovi](tests/launcher-telemetry.md) - Launcher 0.2’dagi zavod SDK o‘qishlari, kWh hisobi va ruxsat holati.

# Manbalar va qamrov

- [BYD Song Plus ulanishini tekshirish](references/chat-a.md) - A-001–A-033, MacBook va amaliy qurilma sinovlari.
- [DiAuto loyihasini to‘liq o‘rganish](references/chat-b.md) - B-001–B-079, loyiha tahlillari va avvalgi avtomobil sinovlari.
- [BYD Song Plus uchun dastur yaratish](references/chat-c.md) - C-001–C-029, ushbu suhbatdagi qarorlar, HTML prototipi va tekshiruvlar.
- [Qurilma dalillari](references/device-evidence.md) - mahalliy hisobotlardan va MacBook jurnalidan tanlangan parchalar.
- [Manbalar va versiyalar](references/sources.md) - chatlar, Space, kod reviziyalari, hujjatlar va artefaktlar.
- [Tashqi texnik havolalar](references/link-index.md) - har bir ochiq havola qaysi chat navbatida keltirilganini ko‘rsatadi.
- [Qamrovni tekshirish usuli](references/coverage-method.md) - ikki tadqiqot chatidagi 112 navbat va joriy loyiha chatidagi 29 navbat.
- [O‘zgarishlar jurnali](log.md) - bilimlar bazasining yangilanishlari.

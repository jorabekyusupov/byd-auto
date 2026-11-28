---
type: "Component"
title: "DiAuto — Android Auto proyeksiyasi"
description: "USB va simsiz Android Auto transporti, build, aniqlangan cheklovlar va moslik."
tags: ["diauto","android-auto","projection","xiaomi-17"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:22:21+05:00" }
sources:
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va foydalanish natijalari"
  - id: diauto
    resource: "https://github.com/shihabal3amri/DiAuto/tree/v0.3.12"
    title: "DiAuto v0.3.12"
  - id: diaconnect
    resource: "https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/CONNECTION_SETUP.md"
    title: "DiAuto ulanish rejimlari"
  - id: dianav
    resource: "https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md"
    title: "DiAuto navigatsiya va panel chiqishlari"
  - id: aa
    resource: "https://support.google.com/androidauto/answer/6348029"
    title: "Android Auto ulanish talablari"
  - id: aaroadmap
    resource: "https://developer.android.com/training/cars/whats-new"
    title: "Android Auto platformasi reliz ma’lumotlari"
---

# Kod va reliz

21-noyabr tahlilida **v0.3.12** asos bo‘lgan. Reliz tegi `d53dad7` va o‘sha paytdagi `main` `f304672` solishtirilgan. `app` va `contract` bir xil, farq yuklab olish sayti va hisoblagichda. O‘sha auditda APK va manba arxivi SHA‑256 mos kelgan, arxivdagi 856 fayl teg bilan bir xil, 0.3.11 va 0.3.12 APK sertifikatlari bir xil. GitHub CI’da 684 test o‘tgan. Tarjima tekshiruvi va besh tilli sayt generatsiyasi lokal bajarilgan. Android build uchun CI natijasi ishlatilgan. B-001 dagi auditning o‘zi mashinada sinov qilmagan.[^b][^diauto]

- Open Headunit’dan kelgan loyiha Kotlin/Java va USB/HEVC yo‘llarida native C/C++ ishlatadi. v0.3.12 build tahlilida JDK 17, Gradle 8.13, Android SDK 36, contract SDK 34, NDK 29.0.14206865, CMake 3.22.1 va `github` CI varianti qayd etilgan.
- Asosiy kod AGPL‑3.0. Ayrim BYDMate HUD ikonkalari alohida notijorat litsenziyasida. O‘zbekcha UI alohida tarjima va manba inventarini talab qiladi.
- Diagnostika eksporti ayrim IP, MAC va sirlarni maskalaydi. Sozlama zaxirasida hotspot paroli ochiq JSON sifatida qolishi mumkin. Auditdagi AAP TLS yo‘lida `NoCheckTrustManager` bor va qarshi tomon sertifikati tekshirilmaydi. Integratsiya va tarqatish tanlovida shu chegaralar qayta ko‘riladi.[^b][^diauto]

# Ishlash oqimi

| Qism | Dizayn |
| --- | --- |
| USB | Telefon USB data kabelida Android Open Accessory rejimida. CommManager sessiyani boshqaradi. |
| Simsiz | Bluetooth dastlabki kelishuvi. IVI ichki hotspot yoki Wi‑Fi Direct orqali telefon proyeksiyasi. |
| IVI video va boshqaruv | Telefon xaritani va ilovalarni chizadi. IVI H.264/H.265 dekodlaydi. Sensorli ekran, mikrofon va mos rul tugmalari telefonga uzatilishi mumkin. |
| Audio | Android Auto media, navigatsiya va mic audio oqimlari. Ayrim DiLink 5.1 konfiguratsiyalarida media avtomobil Bluetooth’i orqali uzatiladi. |
| HUD va tablo | HUD burilish, masofa va ko‘cha nomi uchun metadata. To‘liq panel xaritasi mos qurilmada alohida video oqimi. Ayrim DiLink 5.1 konfiguratsiyalarida tema avtomatik kuzatuvi Usage access’ga bog‘liq. |

[^diauto][^diaconnect][^dianav]

# Sizdagi natija va diagnostika

- **USB tasdiqlangan.** B-003 da Xiaomi 17 bilan markaziy ekranda Android Auto ishlagan. MacBook USB ADB bo‘yicha bu boshqa aloqa konteksti.
- **Simsiz Android Auto ham ishlagan.** Egasi Xiaomi 17 bilan «simsiz ham ishladi» va keyin «barchasi ishlamoqda» degan. Muvaffaqiyatli sessiyaning Wi‑Fi rejimi va quvvat siklidan keyingi avtomatik ulanish uchun alohida qayd kerak. [Loyiha chati C-005–C-007](../references/chat-c.md).[^lab]
- **Dastlabki simsiz urinish va hotspot.** B-003 da o‘sha simsiz urinish ishlamagan. B-004–B-012 da BYD hotspot qayta yoqilganda o‘chiq qolishi, ilovaning ruxsat sahifasini ocholmasligi va BYD ro‘yxati `0/0` ekani ko‘rilgan. `Modify system settings` bilan BYD `Auto Setting Info` alohida. DiAuto paketi `com.andrerinas.headunitrevived`, hotspotga doir app-op `WRITE_SETTINGS`. Bu dastlabki sinovdagi ruxsat va hotspot holati. B-013 dagi «hammasi yaxshi» xabarida aniq ulanish rejimi ko‘rsatilmagan.[^b]
- **Alohida tekshiriladigan bosqichlar.** OEM hotspotni qo‘lda sinash, telefon bilan Bluetooth juftlashuvi, `Connect phone`, Wi‑Fi IP sessiya va proyeksiya. Muqobil Wi‑Fi Direct’da `Static BSSID = Auto`. 5 GHz, Xiaomi Wi‑Fi tarmoqlaridan avtomatik almashishga oid sozlama, eski pairing va Disconnect’dan keyin qayta urinish muammo qayerdaligini aniqlash uchun alohida o‘zgaruvchilar. Muammo qaytganda `Settings → Diagnostics → Save diagnostic report` foydali. B-003 va B-005.[^b][^diaconnect][^aa]
- **Telefon.** Tarixiy tahlilda Google Android Auto USB uchun telefon Android 11+, wireless uchun mos telefon va 5 GHz talablarini ko‘rsatgan. Mintaqaviy mavjudlik va aniq telefon versiyasi reliz oldidan qayta tekshiriladi. Ushbu loyiha Android telefon proyeksiyasi. Muallifning [DiPlay](https://github.com/shihabal3amri/DiPlay) loyihasi iPhone uchun alohida yo‘l.[^b][^aa]

# Boshqa BYD sinovlari

| Model | Manbadagi holat |
| --- | --- |
| Han L, DiLink 5.1 / Android 13 | USB va wireless, HUD va panel xaritasi Map/Scenario/Simple temalarida tekshirilgan. |
| Yuan Up, DiLink 3.0 / Android 10 | Burilish belgisi, masofa va ko‘cha nomi chiqishi tasdiqlangan. To‘liq xarita uchun alohida dalil kerak. |
| [Song Plus #78](https://github.com/shihabal3amri/DiAuto/issues/78) | Markaziy Android Auto va panel xaritasi ko‘rinadi. Aniq yil va firmware berilmagan. |
| [Tang L #64](https://github.com/shihabal3amri/DiAuto/issues/64), DiLink 5.1 | Simsiz Android Auto ishlagan, panel chiqish so‘rovi firmware tomonidan rad etilgan, HUD chiqmagan. |
| [Sealion 06 PR #60](https://github.com/shihabal3amri/DiAuto/pull/60), DiLink 5.0 | Moslash taklifi v0.3.12 tarkibiga kirmagan. [DiLink 4.1.3 #50](https://github.com/shihabal3amri/DiAuto/issues/50) va [Han GCC #69](https://github.com/shihabal3amri/DiAuto/issues/69) qo‘shimcha moslik xabarlari. |

[^b][^dianav] · [Sizdagi ekranlar](../vehicle/displays.md)

# YouTube va media

B-013, B-075 va B-076 da odatiy YouTube video Android Auto menyusida ko‘rinmagan. Uchinchi tomon yechimlaridan [Fermata Web+](https://github.com/quangtruong2003/YTBAndroidAutoSupport) Android 16 va Open Headunit’da, [YouTube Data API v3 tajribasi](https://github.com/avishaynaim/youtube-android-auto) Desktop Head Unit’da ko‘rib chiqilgan. Data API metadata qidiruvi beradi, avtomobilda video ijrosini kafolatlamaydi. Tarixiy Google e’lonida park rejimi, Android 17+ telefon va mos avtomobil shartlari ko‘rsatilgan. Xiaomi 17’ning aniq o‘rnatilgan versiyasi tekshirilmagan. YouTube Music audio uchun, Chrome yoki [NewPipe](https://github.com/TeamNewPipe/NewPipe) alohida IVI video ilovalari sifatida o‘rganilgan. Bu variantlarning sizdagi proyeksiyada ishlashi tasdiqlanmagan.[^b][^aaroadmap]

[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^lab]: [Qurilma dalillari va egasining keyingi tasdig‘i](../references/device-evidence.md)
[^diauto]: [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/tree/v0.3.12)
[^diaconnect]: [DiAuto ulanish rejimlari](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/CONNECTION_SETUP.md)
[^dianav]: [DiAuto navigatsiya va panel chiqishlari](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md)
[^aa]: [Android Auto ulanish talablari](https://support.google.com/androidauto/answer/6348029)
[^aaroadmap]: [Android Auto platformasi reliz ma’lumotlari](https://developer.android.com/training/cars/whats-new)

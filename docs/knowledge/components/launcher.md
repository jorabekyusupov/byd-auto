---
type: "Component"
title: "Launcher bosh ekrani"
description: "Egaga mos vidjetlar, Panoptes Launcher sinovi va Kinex muqobili."
tags: ["launcher","cockpit","home","immersive"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:42:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: c
    resource: "/references/chat-c.md"
    title: "BYD Song Plus uchun dastur yaratish"
  - id: launcher
    resource: "https://byd.serveone.at/launcher/en/"
    title: "Panoptes Launcher qo‘llanmasi"
  - id: pan22
    resource: "https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22"
    title: "Panoptes 0.1.43.22 relizi"
  - id: climate
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/server/LauncherKlimaBefehl.java#L138"
    title: "Panoptes 0.1.43.22 Launcher iqlim boshqaruvi"
---

# Vazifa

O‘z ilovamiz **Launcher**, uning markaziy sahifasi **Bosh ekran**. Panoptes Launcher’dagi **Cockpit** va **Vehicle** uning shablon nomlari. Avvalgi qurilma dalillarida shu nomlar saqlangan.[^a][^c][^launcher]

HTML prototipida 1920×1080 ekranning taxminan 70 foizida keng xarita, o‘ngda batareya va Yandex Music, pastda iqlim hamda tezkor tugmalar bor. Yuqorida masofa hisoblagichlari, uzatma holati, soat va sozlamalar chiqadi. Pastki tugmalar Bosh ekran, Android Auto, Ovoz, Ilovalar va BYD bosh ekraniga qaytish uchun. Avto analitikasi **Ilovalar** orqali ochiladi. [Prototip tekshiruvi](../tests/launcher-prototype.md) · [AI va telemetriya](ai.md).[^c]

# Batareya kartasi

Egasi batareya sig‘imini **kWh** da ko‘rsatishni Launcher talabi sifatida belgiladi. Bosh ekranda zaryad foizi, qolgan masofa va **taxminiy to‘liq sig‘im** alohida qiymatlar. Launcher BYD’dan o‘qilgan qolgan energiya va SOC orqali sig‘imni hisoblaydi va ≈ belgisi bilan ko‘rsatadi. Qiymat yetishmasa `—` chiqadi. Eskirgan qiymat yulduzcha bilan belgilanadi. [D-023](../decisions/project.md) · [Telemetriya sinovlari](../tests/launcher-telemetry.md).

Batareya kartasida «Oxirgi 100% zaryad» uchun sana va mahalliy vaqt chiqadi. HTML prototipidagi sana-soat namunaviy. Jonli qiymat uchun [100% ga yetish va zaryad tugashini qayd etish](../integrations/vehicle-interface.md#avtomatik-safar-va-100-zaryad-tarixi) tartibi qo‘llanadi.

Android’dagi **Batafsil** oynasi qolgan energiya, taxminiy to‘liq sig‘im, BYD bergan SOH, manba holati va so‘nggi o‘qish vaqtini ko‘rsatadi. Brauzerdagi mustaqil maket namunaviy nominal qiymatni ham ko‘rsatadi. Jonli o‘qishlar [avtomobil interfeysi](../integrations/vehicle-interface.md) va [T-13](../tests/acceptance.md) bo‘yicha tekshiriladi.

Yuqori panelda **ODO**, **Trip 1** va **Trip 2** km da chiqadi. Ular mos ravishda `STATISTIC_TOTAL_MILEAGE`, `STATISTIC_DD_MILEAGE1` va `STATISTIC_DD_MILEAGE2` ga moslangan. HTML prototipida yuqori panel va «Batafsil» oynasi bir xil namuna qiymatlarini ko‘rsatadi. Oxirgi zaryad tugagan vaqtning zavod manbasi tasdiqlanmagan. Tablo safar hisoblagichlari qurilmada tekshirilmagan. [BYD zavod interfeyslari](../integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa) · [T-22 qurilma sinovi](../tests/acceptance.md)

# Musiqa

2026-12-26 dan musiqa telefondan DiAuto (Android Auto) orqali eshitiladi. Launcher Yandex Music’ni ochmaydi va ishga tushirmaydi. Bosh ekranda 3D model o‘ng tomonida ixcham ijro bloki bor: manba, qo‘shiq nomi, ijrochi, oldingi/pauza/keyingi. U `MediaSession` orqali istalgan faol pleyerni o‘qiydi (DiAuto, BYD radio va Bluetooth) va hech narsa chalinmasa yashirinadi. DiAuto qo‘shiq nomini faqat o‘zining «AA now playing on media session» sozlamasi yoqilganda beradi. [Media integratsiyasi](../integrations/audio-and-navigation.md).

# Xarita

**2026-12-26 dan (0.5.0):** egasi qaroriga ko‘ra bosh ekranda xarita yo‘q, navigatsiya DiAuto orqali. Xarita o‘rnida avtomobilning 3D modeli turadi; quyidagi matn avvalgi variantlar tarixi. [O‘zgarishlar](../log.md)

Egasi xarita uchun Yandex Navigator yoki Yandex Maps tanladi va Yandex xarita ilovasi BYD’da o‘rnatilganini aytdi. Prototipdagi standart **Yandex Navigator**, sozlamada Yandex Maps muqobili bor. DiLink integratsiyasida Xarita tugmasi va «Xaritani och» buyrug‘i tanlangan ilovani ochishi kerak. Brauzer xaritasi mahalliy tasvir va namuna marshrutdan foydalanadi.[^c]

Manzil va marshrut yuborish, shu jumladan «Uyga yo‘l ko‘rsat», [Yandex navigatsiya integratsiyasi](../integrations/audio-and-navigation.md) bo‘yicha alohida sinovdan o‘tadi.

Muhokamadagi variantda bosh ekran ochiq turganda **xarita doim ko‘rinadi**. Xarita keng maydonni, batareya va Yandex Music qolgan joyni egallaydi. Avval BYD’da o‘rnatilgan Yandex ilovasini Launcher bilan yonma-yon ko‘rsatish imkoniyati tekshiriladi. Launcher ichidagi alohida jonli xarita uchun MapKit muqobil. Android Auto yoki Yandex to‘liq ekranda ochilganda bosh ekranga qaytish oqimi saqlanadi.

# Iqlim paneli

Bosh ekranning pastida konditsionerning yoniq/o‘chiq holati va harorat tugmalari bor. Haydovchi va old yo‘lovchi uchun isitish hamda shamollatish alohida boshqariladi. HTML namunasida har bir o‘rindiq tugmasi 0 → 1 → 2 → 0 tartibida aylanadi va ekran boshqaruvning namuna holatini ko‘rsatadi.

Egasi B-077 da konditsioner Panoptes orqali ishlaganini qayd etgan. Panoptes 0.1.43.22 kodi o‘rindiqning o‘qilgan darajasiga qarab keyingi bosqichni tanlaydi va qolgan zonalar holatini saqlaydi. Shu BYD’da o‘rindiq isitishi va shamollatishi, harorat turi va amaldagi holatni qayta o‘qish [T-05](../tests/acceptance.md) qurilma sinovida tekshiriladi. Launcher jonli integratsiyada qurilma tasdiqlagan holatni chiqaradi va mavjud imkoniyatlarni ko‘rsatadi.[^b][^climate]

# Qurilmada tasdiqlangan

- Dastlab OEM Home komponenti `com.android.launcher3/.Launcher`. B-061 da Launcher APK Android 9+ talabi, reliz SHA‑256 qiymati va imzosi tekshirilgan deb qayd etilgan.[^b]
- A-022 da Panoptes Launcher **0.1.43.12** Wi‑Fi ADB orqali o‘rnatilgan, **Cockpit** shabloni qo‘llangan va Home sifatida ko‘ringan. Launcher mustaqil ochilganda soat va ilova tugmalari ko‘ringan. Asosiy Panoptes o‘rnatilgach jonli telemetriya ishlagan.[^a][^pan22]
- A-025–A-026 da dastlab BYD status va navigatsiya panellari ustida qolgan. Launcher oynasiga xos to‘liq ekran rejimi tekshirilgan, asosiy Panoptes’ga o‘tilganda tizim panellari qaytgan. Custom mahsulotda to‘liq ekran va Home roli alohida sinovlar.
- B-072–B-074 da onboarding `Starts by itself` ruxsatiga kelib to‘xtagan. Avtomatik qidiruvning `NO_ROW` natijasi qator topilmaganini bildirgan. Qo‘lda sozlashdan keyin `Next` kulrang bo‘lgan. A-024 da keyinroq BYD avtoishga tushish, overlay va daemonga doimiy ADB ishonchi tekshirilgan.
- A-027 da Cockpit bir zum ochilgan, BYD Home oldinga chiqib bir daqiqa qolgan. To‘liq ekran sozlamasi saqlangan. A-028 da `Cockpit on startup` quvvat hodisasida taxminan 15 soniya kutishi, **P** va **0 km/soat** shartida ochishi sozlangan. Oxirgi o‘chirib-yoqishda taxminan **17 soniyada** Cockpit to‘liq ekranga chiqqan. Qisqa uyqu, chuqur uyqu va sovuq start bo‘yicha takroriy natija ochiq.[^a][^b]
- **Mustaqil `uz.bydauto.launcher` (`0.2.4–0.4.1`, 2026-11-29):** Panoptes’siz `UID 2000` daemon orqali barcha asosiy BYD SDK sensorlari (`SOC`, `BYD SOH 91%`, `126 Ah`, `12V`, `+13°C`, `TPMS`, `PM2.5`, eshik/oyna/lyuk, `TO 20 001 km`, `0,1 km` ODO), mahalliy `TripStore` (`3,6 km · 1,3 kWh`), 5 ta tasdiqlangan iqlim/rekuperatsiya setteri, `LauncherNotificationListener` media sessiyasi va 43 ilovali `AppCatalog` fizik Song Plus EV’da `0` crash va `0` JS xato bilan tasdiqlandi. `0.4.1` da Yandex Music 1 bosishda ishga tushirish va jonli GPS plitali xarita qo‘shildi. [Telemetriya sinovi](../tests/launcher-telemetry.md).

# Muqobillar

| Variant | Dalil va cheklov |
| --- | --- |
| [Kinex](https://github.com/lexwah/kinex-dist) | 0.5.8 o‘rnatilgan va qayta o‘rnatilgan. Mizu ochilmagan. Ilova ichki ADB kaliti va ruxsat bosqichigacha yetgani ko‘rinmagan. Log ildiz sababni ko‘rsatmagan. OEM Multimedia tafsilotidagi NoSuchFieldError bilan bog‘liqlik aniqlanmagan. Vaqtinchalik xotira ruxsati qaytarilgan va BYD Home qayta ochilgan. |
| [Kim Launcher](https://kimlauncher.pro/) | Muallif ro‘yxatida Song Plus EV va DiLink 3 bor. 3D avtomobil, batareya va zaryad holati ko‘rsatiladi. Aynan shu firmware’da sinov yo‘q. |
| [Dashline](https://github.com/metehankaygsz/dashline) | Ilovalar, media va Android Auto tugmalari bor. Yotiq va tik ekranlarni ko‘zda tutadi. Shu BYD’da sinov yo‘q. |
| [Open Car Launcher](https://github.com/Breakeridis/open-car-launcher) | MIT, Android 10+ va odatiy ilova sifatida ishga tushirish nomzodi. Shu BYD’da sinov yo‘q. |

A-014–A-021, B-060–B-061. Kinex’ning Mizu skrinshot va xususiyatlari ishlab chiquvchi materialidan. Maker yo‘riqnomasidagi APK o‘rnatish usuli firmware’dagi Package Installer holatiga bog‘liq.[^a][^b]

# Qolgan sinovlar

Odatiy APK sifatida ochish, Android Home roliga chiqish, BYD Home’ga qaytish tugmasi, OEM panellarining qaytishi, Android Auto’dan Bosh ekranga qaytish va qisqa/uzoq uyqudan qaytish. [Mahsulot integratsiyasi](../integrations/product.md) · [Qurilmadagi sinovlar](../tests/device-results.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^launcher]: [Panoptes Launcher qo‘llanmasi](https://byd.serveone.at/launcher/en/)
[^pan22]: [Panoptes 0.1.43.22 relizi](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22)
[^climate]: [Panoptes 0.1.43.22 Launcher iqlim boshqaruvi](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/server/LauncherKlimaBefehl.java#L138)

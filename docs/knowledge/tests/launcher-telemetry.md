---
type: "Test Record"
title: "Launcher 0.2 BYD telemetriyasi sinovi"
description: "Bevosita BYD SDK adapteri, telemetriya holatlari va fizik DiLink uchun qolgan tekshiruv."
tags: ["launcher","android","byd-sdk","telemetry","test"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T20:33:55+05:00" }
sources:
  - id: methods
    resource: "https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Framework_Methods.md"
    title: "DiLink 3.0 BYD framework metodlari"
  - id: parser
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/byd/BydDataCollector.java"
    title: "BYD getterlari va birliklari o‘rganilgan birlamchi kod"
  - id: apk
    resource: "../../../android/README.md"
    title: "Launcher APK qurish va o‘rnatish"
---

# APK va o‘qish usuli

Paket `uz.bydauto.launcher` 0.2.0, minimal API 29. `assembleDebug`, `lintDebug`, APK imzosi va `zipalign` tekshiruvi o‘tdi. 0.1.0 ustiga yangilash sinovdan o‘tdi. SHA-256 `31b4eb0b5fda342d46523646b3040e6e13c82d4b262f349510e5f20ffb806e66`.[^apk]

Ilova zavod SDK getterlarini oldingi planda taxminan har 5 soniyada o‘qiydi. Panoptes bu getterlar uchun tadqiqot manbasi. APK’da uning ilovasi, daemoni yoki HTTP ulanishi ishlatilmaydi. BYD bildirgan SOH va qolgan energiyadan hisoblangan sig‘im alohida ko‘rsatiladi. [Manbalar va birliklar](../integrations/vehicle-interface.md#launcher-02-uchun-byd-telemetriyasi).[^methods][^parser]

| Muhit | Natija |
| --- | --- |
| Android 10 ARM64, 1920×1080 | APK ochildi. Emulyatorda BYD SDK mavjud bo‘lmagani sabab zaryad, ODO va ikkala Trip uchun `—` chiqdi. DiAuto’ni ochish va bildirishnomadan Launcher’ga qaytish saqlandi. |
| Java test muhitidagi sintetik OEM metodlari | SOC, masofa, mustaqil Trip 1/2, ODO, SOH getter va registr javobi, km/mil konversiyasi, kWh hisobi, haqiqiy nol va yaroqsiz sentinel tekshirildi. Ruxsat rad etilganda SDK qurilmasi chaqirilmadi. |
| Chrome, sintetik Android bridge | 1920×1080 va 1280×720 oynada jonli, qisman eski, nol, mavjud bo‘lmagan hamda ruxsat rad etilgan holatlar tekshirildi. Qolgan energiya va SOH **Batafsil** oynasida ko‘rindi. HTML prototipining regressiya sinovida xato qayd etilmadi. |

[Android emulyatori — SDK ulanmagan holat](../../launcher-preview/telemetry-02/android-unavailable.png) · [Brauzer — sintetik Bosh ekran](../../launcher-preview/telemetry-02/browser-fixture.png) · [Brauzer — sintetik Batafsil oynasi](../../launcher-preview/telemetry-02/browser-fixture-details.png) · [Vizual sinov dalili](../../launcher-preview/telemetry-02/visual-evidence.json).

Fizik DiLink 3.0, firmware 15.1.22.2304160.1, ushbu sinovlarda ulanmagan. Zavodning imzo darajasidagi o‘qish ruxsatlari OEM tomonidan berilishi kerak. Oddiy debug APK imzosi ularni bermaydi. OEM ruxsati, SOH registri, kWh o‘lchovi va Trip 1/2 ning zavod tablo qiymatlari bilan mosligi ochiq. [T-03, T-13, T-22](acceptance.md).

# Launcher 0.2.1 ADB ishonchi

`assembleDebug`, `lintDebug`, APK imzosi va `zipalign` tekshiruvi o‘tdi. Paket 0.2.0 ustiga yangilandi. SHA-256 `2d63d397df5ec30fdd5ff29540b23108fb2684b2c5053c1d0199f99ce239b20e`.

Android 10 ARM64 emulyatorida mahalliy port tinglamayotgan holat tekshirildi. Emulyatorga ulangan sinov ADB xizmati real Android KeyStore kaliti imzosini tasdiqladi. Yangi kalit rad etilganda diagnostika buyrug‘i yuborilmadi. Yangi kalit tasdiqlanishi va saqlangan kalit bilan qayta ulanish sinovida hisobot ochildi. Javobdagi ADB UID va `autoservice` holati sinov ma’lumotidir. Fizik BYD tasdiqlash oynasi va jonli OEM qiymatlari hali sinovdan o‘tmagan. Avvalgi qurilma hisobotida `autoservice` va `BYDAUTO_STATISTIC_GET` imzo ruxsati qayd etilgan. [T-28](acceptance.md) · [Ulanish runbook’i](../vehicle/development-access.md#launcher-ichidagi-adb-diagnostikasi) · [Avvalgi qurilma dalili](../references/device-evidence.md).

# Launcher 0.2.2 DiLink 3.0 da birinchi o‘qish

`assembleDebug`, `lintDebug`, APK imzosi va `zipalign` tekshiruvi o‘tdi. SHA-256 `875b7aec57dffd01595f5d50b93850125e818628b5ed0a16afde6a5170a05761`.

Android 10 ARM64 emulyatori va sinov ADB xizmati bilan 0.2.1 ustiga yangilash, ADB kalitini rad etish, tasdiqlash, qayta ulanish hamda `trinket` / `15.1.22.2304160.1` profilini aniqlash tekshirildi. Profil sinov xizmati bergan ma’lumotdan olingan. Emulyatorda BYD SDK yo‘qligi sabab barcha avtomobil qiymatlari `—` bo‘lib qoldi. Sintetik SDK sinovida SOC, masofa, ODO, mustaqil Trip 1/2, kWh, SOH, haqiqiy nol, yaroqsiz qiymat, ruxsat rad etilishi va alohida getter xatosi tekshirildi.

Fizik sinov tartibi:

1. Parkdagi Song Plus EV multimedia ekranida **Sozlamalar → ADB diagnostikasi → Tekshirish** ni oching. Tizim tasdiq so‘rasa, Launcher kalitini tasdiqlang.
2. Hisobotda `trinket`, `15.1.22.2304160.1`, `autoservice` holati va `Statistic`, `Instrument`, `Power` ruxsatlarini qayd qiling.
3. **BYD SDK o‘qishi** bo‘limidagi zaryad, qolgan masofa, ODO va ikkala Trip qiymatini ayni paytdagi zavod tablosi bilan solishtiring. kWh uchun **qolgan energiya** va **taxminiy to‘liq sig‘im** alohida. SOH uchun BYD getteri, natija va manba qayd qilinadi. Hisobot oxiridagi xom qiymatlar birlikka oid farqlarni aniqlashga yordam beradi.

ADB kalitining tasdiqlanishi Launcher APK’ga BYD `signature` ruxsatini bermaydi. Ruxsat yetishmasa, hisobotda tegishli getter uchun rad holati chiqadi. Jonli qiymatlar va birliklar fizik DiLink tekshiruvi bilan tasdiqlanadi. [T-03, T-13, T-22, T-28](acceptance.md) · [Avvalgi qurilma dalili](../references/device-evidence.md).

# Fizik DiLink ADB tasdig‘i va WebView 74

2026-11-28 kuni MacBookProM2 Wi‑Fi ADB orqali fizik BYD’ni tekshirdi. `com.android.webview` versiyasi `74.0.3729.186`. Launcher 0.2.2 dagi `launcher.js` va `assistant.js` yangi JavaScript sintaksisi sabab yuklanmadi. Veb menyu ishlamagani sabab ADB tekshirish tugmasiga yetib bo‘lmadi. MacBook ilovaning mavjud mahalliy diagnostika oynasini ochdi, Android `UsbDebuggingActivity` ni chiqardi va Launcher o‘z RSA kaliti bilan muvaffaqiyatli ulandi. ADB jarayoni `UID 2000`. Tizimdagi ADB tasdig‘i va BYD SDK o‘qish ruxsati alohida tekshirildi. Zaryad hamda qolgan masofa so‘rovi `ruxsat yo‘q` holatini qaytardi. [MacBookProM2 fizik tekshiruvi](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020) · [Chrome 80 sintaksis dalili](https://developer.chrome.com/blog/new-in-chrome-80).

Launcher 0.2.3 skriptlari ECMAScript 2019 parserida tekshirildi. Eski CSS o‘lchamlari ishlatilgan brauzer sinovida sozlamalar orqali diagnostikaga o‘tish 1920×1080, 1920×990 va 1280×720 o‘lchamlarida ishladi. Android 10 emulyatorida 0.2.2 ustiga yangilash, veb menyu, mahalliy ADB oynasi va sinov ADB kaliti bilan ulanish o‘tdi. `assembleDebug`, `lintDebug`, APK imzosi va `zipalign` tekshiruvi o‘tdi. SHA-256 `05305398323f261a6b45eeaf0aa90e401e17985a36bf0c7573907a741272edd4`. 0.2.3 ning fizik WebView 74 dagi menyusi navbatdagi o‘rnatishda tekshiriladi.

## Oddiy ADB shell orqali zaryad va masofani tekshirish

2026-11-28 kuni MacBookProM2 fizik `trinket`, firmware `15.1.22.2304160.1` qurilmasiga Wi‑Fi ADB orqali ulandi. Diagnostika qobig‘i `UID 2000` ekanini `id -u` qaytardi. Launcher o‘z tasdiqlangan kaliti bilan oldingi sinovda ham `UID 2000` olgan.

| Tekshiruv | Qurilmadagi natija |
| --- | --- |
| `android.permission.BYDAUTO_STATISTIC_GET` | `com.byd.auto.permission` e’lon qiladi. Himoya darajasi `signature`. |
| `com.android.shell` va `android.uid.shell` | Paket va umumiy UID bo‘yicha Android hisobotida ushbu ruxsatning granti topilmadi. |
| `uz.bydauto.launcher` | APK ruxsatni manifestda e’lon qilgan. Paket hisobotida grant topilmadi. Launcher avvalgi fizik SDK sinovida zaryad va qolgan masofa uchun `ruxsat yo‘q` ko‘rsatgan. |
| `autoservice` xizmatining standart shell yordami | Xizmat ro‘yxatda bor. `cmd autoservice help` `Failed transaction (2147483646)` qaytardi. |
| `autoservice` diagnostika chiqishi | `dumpsys -t 4 autoservice` chiqish kodi `0`. Chiqishda bo‘sh bo‘lmagan satr yoki ikkala o‘lchovga oid qiymat topilmadi. |

Tekshirilgan standart ADB yo‘li jonli zaryad va masofa qiymatlarini bermadi. BYD rasmiy SDK hujjatining 6.2.3 va 6.2.4 bo‘limlari ikkala o‘lchov uchun `BYDAutoStatisticDevice` getterlarini belgilaydi. [Fizik sinov jurnali](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020) · [BYD SDK v1.0.5](https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf).

## Magisk root bilan zaryad va masofa sinovi

2026-11-28 kuni MacBookProM2 Wi‑Fi ADB orqali aynan `trinket`, firmware `15.1.22.2304160.1` qurilmasiga ulandi. Odatiy `id -u` `2000` qaytardi. Magisk orqali `su -c 'id -u'` `0` qaytardi. `UID 0` ostida `cmd autoservice help` `Failed transaction (2147483646)` xatosi va chiqish kodi `2` ni qaytardi. `dumpsys -t 4 autoservice` chiqish kodi `0` bilan tugadi, rasmiy diagnostika chiqishi bo‘sh qoldi.

Ikkala standart diagnostika yo‘li orqali traktsion batareya foizi yoki qolgan EV masofasi olinmadi. Sinov MacBook ADB’dan ochilgan Magisk root sessiyasida bajarildi. Launcher’ning bevosita SDK o‘quvchisi o‘z Android jarayonida ishlaydi va uning `signature` ruxsati alohida tekshiriladi. [Fizik root sinovi](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020) · [Android dumpsys](https://developer.android.com/tools/dumpsys).

## Panoptes telemetriya manbasining jonli dalili

2026-11-28 kuni MacBookProM2 aynan `trinket`, firmware `15.1.22.2304160.1` qurilmasida Panoptes `0.1.43.22` (`versionCode 106`) jurnalini kuzatdi. Toshkent vaqti bilan `21:50:43.586` da `BYDAutoStatisticDevice` jurnali quyidagi javoblarni qayd etdi.

| BYD SDK metodi | Jonli jurnaldagi javob |
| --- | --- |
| `getElecPercentageValue()` | `95.0`. Kollektor `21:50:43.596` da `95.0%` deb qayd etdi. |
| `getElecDrivingRangeValue()` | `449`. Jurnalda birlik belgisi yo‘q. Rasmiy SDK metod qiymatini km da hujjatlashtiradi. |

Ikkala getter Panoptes fon kollektorining bir xil jarayonida (`PID 25317`, `UID 2000`) taxminan har 5 soniyada chaqirilgan. Kuzatilgan satrlarda kesh yoki muqobil manba belgisi yo‘q. Panoptes `BydDataCollector.collectStatistic()` kodi ikkala getterdan mos ravishda `socPercent` va `elecRangeKm` maydonlarini to‘ldiradi. Shu getterlar Launcher `BydTelemetry` adapterida ham bor. Launcher o‘z Android jarayonida BYD statistika ruxsatidan o‘ta olmagan. Panoptes’dan mustaqil, ruxsatli jonli ulanish mazkur sinovda tasdiqlanmadi. [Jonli logcat sinovi](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020) · [Kollektor kodi](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/byd/BydDataCollector.java#L5407) · [BYD SDK v1.0.5](https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf).

## SDK ruxsati farqi va Android Car tekshiruvi

Panoptes 0.1.43.22 kodida fon kollektoriga BYD SDK ichidagi ruxsat tekshiruvini chetlab o‘tadigan moslik qatlami orqali ulanish berilgan. Jonli sinovda shu fon jarayoni `UID 2000` edi. Launcher’ning ADB diagnostikasi ham `UID 2000` oladi. Jonli SDK getterlari Launcher’ning o‘z Android jarayonidan chaqiriladi va adapter SDK qurilmasini ochishdan oldin `BYDAUTO_STATISTIC_GET` ruxsatini tekshiradi. Fizik APK bu ruxsatdan o‘tmadi.

MacBookProM2 fizik `trinket`, firmware `15.1.22.2304160.1` da muqobil Android Car interfeysini tekshirdi. `car_service` topilmadi. Tizim ro‘yxatlarida `android.hardware.type.automotive`, `android.car` va `android.car.permission.CAR_ENERGY` ham topilmadi. Tekshirilgan oltita VINTF manifesti va Binder servislarida standart Vehicle HAL ko‘rinmadi. `lshal` qisman ro‘yxat chiqardi va `136` kodi bilan tugadi. Bu chiqish alohida holda HAL yo‘qligini isbotlamaydi. Shu firmware uchun BYD’ning hujjatlashtirilgan, ochiq muqobil o‘qish interfeysi topilmadi. Panoptes’dan mustaqil jonli o‘qish tasdiqlanmadi. [Fizik qurilma tekshiruvi](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020) · [Android Car energiya ko‘rsatkichlari](https://developer.android.com/reference/android/car/VehiclePropertyIds).

## Launcher 0.2.3 `BydSdk` qatlami

2026-11-28 da `BydTelemetry` ichidagi to‘g‘ridan-to‘g‘ri `Class.forName` va `checkSelfPermission` mantiqi `BydSdk`ga ko‘chirildi. `BydSdk` SDK’ga beriladigan `Context`ni o‘raydi, faqat `android.permission.BYD*` tekshiruvlarini `GRANTED` deb ko‘rsatadi va qurilma singletonlarini keshlaydi. Boshqa Android ruxsatlari haqiqiy ilova kontekstidan tekshiriladi.

Keyin Panoptes uslubidagi `BydSdkDaemon` qo‘shildi. Direct transport `DENIED` qaytarsa, `BydSdk` loopback ADB orqali `app_process`ni `UID 2000` da ishga tushiradi. Daemon APK’dan chiqarilgan `classes*.dex` fayllaridan ko‘tariladi, `127.0.0.1` portida token bilan himoyalangan socket ochadi va SDK chaqiruvlarini o‘sha jarayonda bajaradi. `BydSdk` transportni avtomatik tanlaydi; `BydTelemetry` o‘zgarishni sezmaydi. `assembleDebug` va `lintDebug` o‘tdi: `0` xato, `4` avvaldan mavjud ogohlantirish.

Android 10 ARM64 emulyatorida `app_process` APK classpath’i va alohida `classes2.dex` bilan `BydSdkDaemon` `UID 2000` da ko‘tarildi. `hello`, `probe`, `call` va noto‘g‘ri token rad etilishi tekshirildi; BYD SDK yo‘qligi sabab qurilma javobi `SDK_MISSING` bo‘ldi. Fizik DiLink’da hali sinalmagan.

Kutilgan tekshiruv:

1. **Sozlamalar → ADB diagnostikasi → Tekshirish** ni oching.
2. Hisobotda `SDK ruxsat ko‘prigi: faol` ko‘rinsin.
3. `So‘nggi SDK transporti` qatorida `direct` yoki `shell` ko‘rinsin. Har bir SDK chaqiruvi avval `direct` yo‘lini sinaydi.
4. **BYD SDK javoblari** bo‘limida `Statistic.getElecPercentageValue` uchun `95` kabi son yoki `ruxsat yo‘q` holati yozilsin.
5. Son chiqsa, joriy transport yetarli. `direct`da `ruxsat yo‘q` qolsa, ADB kaliti tasdiqlanganini tekshiring; `BydSdk` 30 soniyada shell’ni qayta sinaydi.
6. `shell` transportida ham `ruxsat yo‘q` qolsa, HAL chaqiruvchi UID’ni o‘z jarayonida tekshiryapti.
7. Daemon sababi kerak bo‘lsa: `adb shell cat /data/local/tmp/byd_sdk_daemon.log`.

## Iqlim boshqaruvi va transport sinovi

Android 10 emulyatorida sinov SDK’si bilan AC yoqish va o‘chirish, °C va °F harorat qadami, old o‘rindiqlarning isitish va shamollatishi hamda mavjud bo‘lmagan funksiya tekshirildi. SDK buyruqni qabul qilib, holat o‘zgarmaganida natija tasdiqlanmadi. Haqiqiy SDK’siz APK noma’lum qiymatlarni `—` bilan ko‘rsatdi va iqlim tugmalarini o‘chirdi.

Sinov daemonida aloqa uzilgach getter bir marta qayta yuborildi. Yozish javobi yo‘qolganda daemon faqat bitta buyruq oldi va `OUTCOME_UNKNOWN` qaytdi. Shell uzilgandan keyin `direct` orqali ochilgan metodlar ishladi. Fizik DiLink’da iqlim boshqaruvi [T-05](acceptance.md) bo‘yicha tekshiriladi.

## 2026-11-29 transport tuzatishlari

`LoopbackAdb.exec()` endi ADB `OPEN` payload’ini `shell:` prefiksi bilan yuboradi; prefikssiz buyruq Android 10 adbd tomonidan servis sifatida tanilmagan edi. `BydSdk` read chaqiruvi `ERROR` qaytarsa shell transportini sinaydi va o‘lik Binder handle’ini `invalidate()` qiladi; daemon `reset` operatsiyasi bilan o‘z keshini tozalaydi. `BydSdkDaemon` socket serverini alohida thread’ga ko‘chirib, asosiy threadda `Looper.loop()` ishga tushirildi.

`assembleDebug` va `lintDebug` o‘tdi: `0` xato, `4` avvaldan mavjud ogohlantirish. Emulyatorda daemon `Looper.loop` bilan ko‘tarildi va `hello`, `probe`, `reset` tekshirildi. Emulyatorning adbd TCP `5555` porti ilova jarayoniga ochilmagani sabab Launcher’dan to‘liq shell zanjiri emulyatorda tasdiqlanmadi; fizik DiLink sinovi qoladi.

[^methods]: [DiLink 3.0 BYD framework metodlari](https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Framework_Methods.md)
[^parser]: [BYD ma’lumotlarini yig‘uvchi kod](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/byd/BydDataCollector.java)
[^apk]: [Launcher APK qurish va o‘rnatish](../../../android/README.md)

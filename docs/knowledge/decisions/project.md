---
type: "Decision Record"
title: "Loyiha qarorlari va tanlovlar"
description: "Egasi tasdiqlagan doira, vaqtinchalik bazaviy tanlovlar va keyingi qaror mezonlari."
tags: ["decisions","scope","packaging","firmware"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:37:09+05:00" }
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
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: okf
    resource: "https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md"
    title: "Open Knowledge Format v0.3"
---

# Egasi tasdiqlagan

| ID | Qaror | Asos |
| --- | --- | --- |
| D-001 | Nishon 2023, Champion’dan oldingi Song Plus EV | Egasi va texpasport konteksti. Aniq [qurilma profili](../vehicle/profile.md) kod mosligi mezoni. |
| D-002 | Launcher, DiAuto va Voice Assistant + AI bitta loyiha | Mahsulot ko‘lami. Panoptes’ning dastlabki o‘rni D-023 bilan tadqiqot manbasi sifatida belgilandi. |
| D-003 | Avval bilimlar bazasini OKF v0.3 formatida yozish | Egasi butun 112 navbat keyingi chatga o‘tishini so‘ragan. [Qamrov](../references/coverage-method.md). |
| D-012 | Batareya kartasi uchun sig‘im va SOH | Dastlab Panoptes ko‘rsatkichlari namuna sifatida tanlangan. Joriy dastur manbasi D-023 da belgilangan. [Batareya kartasi](../components/launcher.md). |
| D-013 | Launcher xaritasi uchun Yandex Navigator yoki Yandex Maps | Egasi Yandex’ni tanladi. Taklifdagi standart Yandex Navigator, sozlamada Yandex Maps muqobili. [Xarita integratsiyasi](../integrations/audio-and-navigation.md). |
| D-014 | Launcher musiqa kartasi uchun Yandex Music | Egasi Yandex Music BYD’da o‘rnatilgani va ishlayotganini tasdiqladi. [Musiqa kartasi](../components/launcher.md). |
| D-015 | 100% zaryad tarixini kabel DiLink’ni uyg‘otadi degan ishchi faraz bilan loyihalash | Fon xizmati BYD signallaridan 100% ga yetish va zaryad tugash vaqtlarini alohida saqlaydi. Qurilmada yozuv chiqmasa, diagnostika orqali uyg‘onish, xizmat starti va BYD signali bosqichlari tekshiriladi. [Integratsiya](../integrations/vehicle-interface.md#mashina-ochiq-paytdagi-zaryad-va-android) · [T-24 va T-25](../tests/acceptance.md). |
| D-016 | O‘z ilovamiz **Launcher**, uning asosiy sahifasi **Bosh ekran** | C-014. Cockpit Panoptes Launcher’dagi shablon nomi sifatida tarixiy dalillarda saqlanadi. [Launcher](../components/launcher.md). |
| D-017 | Bosh ekranda xarita doim ko‘rinadigan joylashuvni prototiplash | C-013 va C-015. Keng xarita chapda, batareya va Yandex Music o‘ngda. Yandex’ni yonma-yon ochish va MapKit/NaviKit qurilma integratsiyasi variantlari. [Xarita integratsiyasi](../integrations/audio-and-navigation.md). |
| D-018 | Bosh ekranga iqlim holati va old o‘rindiqlar boshqaruvini qo‘yish | C-016. AC holati va harorat, haydovchi va old yo‘lovchi isitishi hamda shamollatishi. Brauzerda namuna amallari, jonli boshqaruv T-05 da. [Iqlim](../components/launcher.md#iqlim-paneli). |
| D-019 | Yuqori panelda zavod **ODO**, **Trip 1** va **Trip 2** | C-018 va C-025. ODO `STATISTIC_TOTAL_MILEAGE`, safar masofalari `STATISTIC_DD_MILEAGE1` va `STATISTIC_DD_MILEAGE2`. Tablo bilan moslik T-22 da. [Avtomobil interfeysi](../integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa). |
| D-020 | Batareya kartasida oxirgi **100% zaryad** sana-soati. Yangi safar va zaryadlarni BYD signallaridan saqlash | C-018–C-020 va C-026. OEM tarixi uchun tasdiqlangan lokal manba qidiriladi. Panoptes sessiya jurnali alohida ilova ma’lumoti. 100% ga yetish va zaryad yakuni alohida hodisalar. Tablo taymeri/reset va safar davomiyligi, km, SOC hamda kWh ham tekshiriladi. [Tarix yozuvi](../integrations/vehicle-interface.md#avtomatik-safar-va-100-zaryad-tarixi). |
| D-021 | **DeepSeek Platform API** orqali **Ovozli yordamchi** va **Avto analitikasi** | C-027 va C-028. Flash va V4 Pro tanlanadi. Bosib gapirish, mahalliy o‘zbekcha nutqni tanish va ovozli javob. Analitika mavjud raqamlar va safarlar jamlanmasidan foydalanadi. Dastlabki matn kiritish maydoni C-028 da olib tashlangan. [AI](../components/ai.md). |
| D-022 | Ko‘rinish va amallarni avval HTML prototipida kelishish | C-015. 1920×1080 asosiy o‘lcham. Egasi ui-taste, uizze-ui, ui-ux-pro-max va web-design-guidelines’dan foydalanishni so‘radi. [Brauzer sinovlari](../tests/launcher-prototype.md). |
| D-023 | Jonli telemetriyani to‘g‘ridan-to‘g‘ri BYD SDK’dan o‘qish | Egasi Panoptes’ni tadqiqot manbasi sifatida qoldirdi. Launcher o‘sha turdagi BYD zavod funksiyalaridan Android bergan ruxsat doirasida foydalanadi. SOC, masofa, SOH, ODO, Trip 1/2 va kWh qamrab olindi. [APK sinovi](../tests/launcher-telemetry.md). |
| D-024 | Launcher mahalliy ADB uchun o‘z kalitidan foydalanadi | Egasi Launcher’ning o‘zida ADB ulanishini so‘radi. Launcher 0.2.1 da egasi boshlaydigan mahalliy diagnostika ishlatiladi. Telemetriya uchun D-023 amal qiladi. [Ulanish runbook’i](../vehicle/development-access.md#launcher-ichidagi-adb-diagnostikasi). |
| D-025 | Mahalliy `TripStore` (`0,1 km` ODO + `kWh` delta) orqali `Trip 1/2`, safar jurnali va `100%` zaryad vaqti | Fizik Song Plus EV’da zavod `Trip 1/2` (`-10011`) va `EC_database.db` topilmadi, lekin `STATISTIC_TOTAL_MILEAGE_ACCURACY` (`0x3D9AA024`) `0,1 km` jonli qaytardi. `0.2.9` da `TripStore` (`byd_launcher_trips.xml`) yaratildi va `0.4.0` da haqiqiy 3,6 km yurishda tasdiqlandi. [Telemetriya sinovi](../tests/launcher-telemetry.md). |
| D-026 | Kengaytirilgan iqlim va avtomobil sozlamalari (`BydClimate` + `BydVehicleControl`) | Har bir setter readback bilan tasdiqlanadi. `setVehicleRegen` (`1=standard, 2=high`) va `setVehicleChargeLimit` dastlab faqat `gear == P && speed <= 0.5` holatida ishlagan. **2026-12-05 da egasi park himoyasini olib tashladi:** barcha boshqaruvlar har qanday holatda ishlaydi, xavfsizlik D-029 va D-030 ga tayanadi. Firmware’da mavjud bo‘lmagan kuzov tugmalari native rejimda yashirilib, jonli datchik paneli ko‘rsatiladi. [Telemetriya sinovi](../tests/launcher-telemetry.md). |
| D-027 | Yandex Music `MediaSession` + 1 bosishda ishga tushirish va `AppCatalog` | `LauncherNotificationListener` orqali jonli trek/muqova/progress o‘qiladi; Yandex Music yopiq bo‘lganda `▶` tugmasi ilovani ochib `KEYCODE_MEDIA_PLAY` yuboradi va bo‘sh tizim sessiyasini (`com.byd.mediacenter`) e’tiborsiz qoldiradi. `0.4.2` da `▶` Yandex Music’ni ekranga chiqarmasdan `MediaBrowserService` orqali fonda ijroga tushiradi; rad etilsa aniq `MEDIA_BUTTON`, oxirgi chora sifatida ilovani ochib Launcher’ga qaytadi. [Audio va navigatsiya](../integrations/audio-and-navigation.md). |
| D-028 | Bosh ekranda jonli GPS plitali xarita + 1 bosishda `Yandex Navigator` | Android 10 uchinchi tomon `Activity` (`ru.yandex.yandexnavi`) ni oddiy ilova ichiga vidjet qilib joylashga ruxsat bermaydi. Chap panelda `LocationManager` GPS + Yandex raster plitalari (`core-renderer-tiles.maps.yandex.net`, EPSG:3395, o‘zbekcha yozuvlar, tungi mavzu; oflayn Toshkent zaxirasi bilan) ko‘rsatiladi, pastki tugma 1 bosishda to‘liq `Yandex Navigator` ni ochadi. `0.4.2` da CARTO plitalari «API KEY REQUIRED» qaytara boshlagani uchun Yandex’ga o‘tildi. [Launcher](../components/launcher.md). |
| D-029 | Yozuv ko‘pi bilan bir marta | Javobi yo‘qolgan yoki xato bergan yozuv `OUTCOME_UNKNOWN` bo‘ladi va qayta yuborilmaydi. Boshqa transport yoki umumiy `set(...)` yo‘li faqat birinchi urinish aniq bajarilmaganda ishlatiladi (`SDK_MISSING`, `METHOD_MISSING`, `DENIED`, `NOT_SENT`). [APK README](../../../android/README.md#yozish-buyruqlari-d-029) · [Tuzatish rejasi](../../plans/2026-12-05-tuzatish-rejasi.md). |
| D-030 | `UID 2000` daemon himoyasi | HMAC challenge-response (token socket’ga chiqmaydi), `/proc/net/tcp` bo‘yicha UID tekshiruvi va `BydSdkPolicy` allowlist’i: getterlar hamda Launcher ishlatadigan 14 ta setter, diapazonlari bilan. [APK README](../../../android/README.md#daemon-xavfsizligi-d-030). |

[^a][^b][^c][^okf]

# Takliflar va hali ochiq qarorlar

| ID | Tanlov | Dalil yoki kelgusi shart |
| --- | --- | --- |
| D-004 | Avval markaziy Bosh ekran, bosib gapirish va jonli SOC/masofa | Markaziy sirt hamda Panoptes’dagi jonli qiymatlar avvalgi qurilma sinovida ko‘ringan. Yangi Launcher’dagi jonli oqim, rul, salon ASR va tablo integratsiyasi ochiq. |
| D-005 | Mustaqil APK va ruxsatli BYD SDK interfeysi | D-023. OEM ruxsatlari va tegishli SDK metodlari aniq firmware’da tekshiriladi. |
| D-006 | Birinchi bosqichda Launcher + Voice bitta APK, DiAuto alohida APK degan tavsiya | C-004. Launcher avval odatiy APK sifatida sinovdan o‘tadi. Xiaomi 17 bilan USB va simsiz proyeksiya ishlagan. Yakuniy paketlash, litsenziya va Home roli integratsiya sinovidan keyin. |
| D-007 | Mahalliy o‘zbekcha ASR/TTS motorlarini qurilmada tanlash | Mac prototipi Vosk va eSpeak NG ishlatadi. DiLink ARM64 yuklamasi, salon aniqligi, TTS va birinchi ishga tushish sinovi ochiq. Whisper muqobil sifatida o‘rganilgan. |
| D-008 | Iqlim tasdiqdan keyin. Oyna, o‘rindiq, qulflar, yoritish va ilovalar bosqichma-bosqich | Har bir yozuvchi amal uchun capability, joriy holat, tasdiq va iloji bo‘lsa readback. OEM xavfsizlik ovozlari va tizimlari uchun OEM yo‘li. |
| D-009 | Hozirgi firmware’da bazaviy sinov | Yangilanishga dalil va tiklash yo‘li ochiq. [Firmware](../vehicle/firmware.md). |
| D-010 | OEM ovoz paketi va barcha ECU diagnostikasi bo‘yicha rasmiy yoki tasdiqlangan interfeys | Signature ruxsatlar va boshqa avtomobil natijalari allaqachon hujjatlangan. Rasmiy SDK, ruxsat, mos servis hisoboti yoki ruxsatli read-only integratsiya kerak. |
| D-011 | Keyingi bosqichda ovozdan tiplangan amal taklifini mahalliy ijroga ulash | Mahalliy ijro qatlami ruxsat, joriy holat, tasdiq va natijani tekshiradi. D-021 dagi DeepSeek prototipi ovozli javob va o‘qish tahlilini beradi. Avtomobil amalini bajarish uchun qurilma adapteri va T-18 kerak. |

Panoptes asosida o‘zbekcha prototip B-079 da tavsiya qilingan. Space’da tugmadan dizayn, boshqariladigan audio va qabul sinovlari batafsil. Ushbu bazadagi takliflar arxitektura uchun boshlang‘ich variantlar.[^b][^space]

[Mahsulot integratsiyasi](../integrations/product.md) · [Ochiq savollar](../tests/acceptance.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^okf]: [Open Knowledge Format v0.3](https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md)

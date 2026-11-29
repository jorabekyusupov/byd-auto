# Bilimlar bazasi o‘zgarishlari

## 2026-11-29

- `LoopbackAdb.exec()` ADB `OPEN` payload’iga majburiy `shell:` servis prefiksini qo‘shdi. Android 10 adbd prefikssiz daemon launch/copy buyruqlarini servis sifatida qabul qilmaydi.
- `BydSdk` read chaqiruvi `ERROR` qaytarsa shell transportini sinaydi va o‘lik Binder handle’ini `invalidate()` qiladi. Daemon `reset` operatsiyasi bilan o‘z qurilma keshini tozalaydi.
- `BydSdkDaemon` socket serverini alohida thread’ga ko‘chirib, asosiy threadda `Looper.loop()` ishga tushirildi; BYD callback xabarlari endi navbatda qolmaydi.

## 2026-11-28

- OKF v0.3 bazasi yaratildi. [Qurilma profili](vehicle/profile.md), [modullar o‘rtasidagi bog‘lanishlar](integrations/product.md) va [qarorlar](decisions/project.md) jamlandi.
- [MacBook chatidagi 33 navbat](references/chat-a.md) va [DiAuto chatidagi 79 navbat](references/chat-b.md) mazmuni va manbalari bilan xaritalandi.
- [Qurilma dalillari](references/device-evidence.md), [sinovlar jurnali](tests/device-results.md) va [qabul sinovlari](tests/acceptance.md) yozildi.
- OKF v0.3 validatorida 26 fayl tekshirildi. Xato va ogohlantirish chiqmagan. Qamrov jadvali asl 112 turn ID bilan solishtirildi.
- Egasi Xiaomi 17 bilan USB va simsiz DiAuto ishlaganini aniqlashtirdi. [Qurilma natijasi](tests/device-results.md) yangilandi, simsiz transport turi va avtomatik qayta ulanish [sinov ro‘yxatida](tests/acceptance.md) qoldi.
- Egasi Xiaomi 17 bilan «barchasi ishlamoqda» deb yozdi. O‘sha paytdagi xulosa avtomatik qayta ulanishni ham qamragan. Asl xabar qayta ko‘rilgach, Wi‑Fi rejimi va quvvat siklidan keyingi avtomatik ulanish uchun alohida o‘lchov ochiq qoldirildi. [C-005–C-007](references/chat-c.md) · [Qurilma jurnali](tests/device-results.md).
- [Launcher batareya kartasi](components/launcher.md) uchun sig‘imni kWh da ko‘rsatish talabi va T-13 qabul mezoni yozildi.
- A-023 ekran qaydidan BYD SOH 91% va Panoptes taxmini 95% aniqlandi. [Avtomobil interfeysida](integrations/vehicle-interface.md) 0.1.43.22 kodidagi nominal va hisoblangan sig‘im semantikasi yozildi.
- Egasi Launcher’da Panoptes batareya ko‘rsatkichlari va Yandex xaritasidan foydalanishni tasdiqladi. [Navigatsiya integratsiyasi](integrations/audio-and-navigation.md) va T-09 yangilandi.
- Egasi Yandex Music BYD’da ishlayotgani va Yandex xaritasi o‘rnatilganini tasdiqladi. [Launcher musiqa kartasi](components/launcher.md) va T-06 yangilandi.
- Bosh ekrandagi [iqlim paneli](components/launcher.md#iqlim-paneli) va Panoptes manbasi yozildi. [T-05](tests/acceptance.md) ga old o‘rindiqlarni alohida tekshirish qo‘shildi.
- [Zaryad tarixi, ODO va tablo safar masofasi](integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa) uchun Panoptes 0.1.43.22 manbalari hamda T-22 qurilma sinovi yozildi.
- ODO va ikki safar hisoblagichi uchun zavod SDK maydonlari topildi. Oxirgi zaryadning lokal OEM sana-soat manbasi tasdiqlanmagan holatga o‘tkazildi. [BYD zavod interfeyslari](integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa)
- Tablo taymeri, OEM safar bazasi va [100% zaryad hamda safarlarni avtomatik saqlash](integrations/vehicle-interface.md#avtomatik-safar-va-100-zaryad-tarixi) shartlari o‘rganildi. T-22 va T-23 qurilma sinovlari yangilandi.
- OFF holatidagi zaryad uchun [Android uyg‘onishi va Magisk avtostart](integrations/vehicle-interface.md#mashina-ochiq-paytdagi-zaryad-va-android) shartlari, dalil chegarasi hamda T-24 sinovi yozildi.
- [Linux yadrosida kabel hodisasi va uyg‘onish](integrations/vehicle-interface.md#linux-yadrosida-zaryad-kabeli-bilan-uygonish) uchun faqat o‘qish diagnostikasi va T-25 qabul mezoni yozildi.
- Egasi DiLink kabel ulanganda uyg‘onadi degan ishchi faraz bilan davom etishni tanladi. [D-015](decisions/project.md) da yozuv chiqmasa dastur diagnostikasidan foydalanish qayd etildi.
- Launcher va **Bosh ekran** nomlari, doim ko‘rinadigan xarita, iqlim boshqaruvlari, yuqori paneldagi ODO va Trip 1/2, batareya kartasidagi oxirgi 100% zaryad sana-soati yozildi. [D-016–D-020](decisions/project.md) · [Launcher](components/launcher.md).
- DeepSeek Platform API ko‘lami **Ovozli yordamchi** va **Avto analitikasi** deb belgilandi. HTML prototipi, aytilgan gapni Mac’da tanish va javob audiosi hamda mahalliy telemetriya sinovlari yozildi. [D-021–D-022](decisions/project.md) · [Brauzer sinovlari](tests/launcher-prototype.md).
- Joriy loyiha chatining 29 navbati asl turn ID bo‘yicha OKF mavzulariga bog‘landi. Jonli DeepSeek va DiLink telemetriya eksporti T-26–T-27 ga qo‘shildi. [Qamrov](references/coverage-method.md) · [Qabul sinovlari](tests/acceptance.md).
- Launcher yaratish 0–7-bosqichlarga bo‘lindi. Har bir bosqich uchun natija, qabul mezoni va bog‘liq sinovlar yozildi. [Launcher yo‘l xaritasi](integrations/product.md#launcher-yaratish-bosqichlari).
- 1-bosqichdagi Launcher APK 0.1.0 yig‘ildi. Android 10 emulyatorida haqiqiy DiAuto v0.3.12 ochildi. Car Home va Launcher bildirishnomasi orqali qaytish tasdiqlandi. Fizik DiLink sinovi ochiq. [APK sinov jurnali](tests/launcher-android.md).
- 2-bosqichdagi Launcher APK 0.2.0 tayyorlandi. D-023 bo‘yicha Panoptes tadqiqot manbasi, jonli telemetriya esa BYD SDK orqali o‘qiladi. Sintetik raqamlar va SDK mavjud bo‘lmagan Android 10 holati tekshirildi. Fizik DiLink va OEM ruxsat sinovi ochiq. [BYD telemetriyasi sinovi](tests/launcher-telemetry.md).
- Launcher 0.2.1 ga o‘z RSA kalitidan foydalanadigan mahalliy ADB diagnostikasi qo‘shildi. [D-024](decisions/project.md) · [T-28](tests/acceptance.md) · [Ulanish runbook’i](vehicle/development-access.md#launcher-ichidagi-adb-diagnostikasi).
- Launcher 0.2.2 da ADB diagnostikasidan keyin yangi BYD SDK o‘qishi olinadi. Hisobotda ko‘rsatiladigan qiymat, SDK qaytargan asl son va getter holati bor. [DiLink’da birinchi o‘qish](tests/launcher-telemetry.md#launcher-022-dilink-30-da-birinchi-oqish).
- Fizik DiLink’da Launcher’ning ADB kaliti tasdiqlandi. BYD SDK zaryad va masofa getteri imzo ruxsatida rad etildi. Launcher 0.2.3 da WebView 74 sabab ochilmagan veb menyu uchun moslik tuzatildi. [Fizik sinov](tests/launcher-telemetry.md#fizik-dilink-adb-tasdigi-va-webview-74).
- Fizik DiLink’da `UID 2000` shell va Launcher uchun BYD statistika ruxsati paket hisobotida berilgan deb ko‘rsatilmagan. `autoservice` ning standart shell va diagnostika so‘rovlari zaryad yoki masofani qaytarmadi. [ADB shell sinovi](tests/launcher-telemetry.md#oddiy-adb-shell-orqali-zaryad-va-masofani-tekshirish).
- Fizik DiLink’da Magisk root `UID 0` tasdiqlandi. Root ostidagi `cmd autoservice help` xato qaytardi, `dumpsys` chiqishi bo‘sh qoldi. Zaryad va qolgan masofa olinmadi. [Magisk root sinovi](tests/launcher-telemetry.md#magisk-root-bilan-zaryad-va-masofa-sinovi).
- Fizik DiLink’dagi Panoptes jurnalida OEM `BYDAutoStatisticDevice` zaryad va EV masofa getterlari bir xil `UID 2000` fon jarayonida qiymat qaytardi. [Jonli manba dalili](tests/launcher-telemetry.md#panoptes-telemetriya-manbasining-jonli-dalili).
- Panoptes fon kollektorining SDK ruxsat tekshiruviga ta’sir qiladigan qatlami kodda aniqlandi. Fizik DiLink’da standart Android Car xizmati va energiya ruxsati topilmadi. [SDK ruxsati va Android Car sinovi](tests/launcher-telemetry.md#sdk-ruxsati-farqi-va-android-car-tekshiruvi).
- Launcher’ning BYD SDK ulanishi `BydSdk` qatlamida markazlashdi. `BydTelemetry` endi qurilmalarni bevosita `Class.forName` bilan ochmaydi; `BydSdk` faqat `android.permission.BYD*` Context tekshiruvlarini neytrallashtiradi, qolgan ruxsatlarni o‘zgartirmaydi. Direct `DENIED` bo‘lsa, loopback ADB orqali `UID 2000` dagi `BydSdkDaemon` ishga tushadi. [SDK ulanishi](../../android/README.md#sdk-ulanishi).

# Tashqi BYD DiLink loyihalari: bizda yo‘q imkoniyatlar va joriy qilish

Sana: 2026-12-05. Asos: `e5d64e1` (`0.4.2`) + ishchi daraxtdagi o‘zgarishlar (`BydSdkPolicy.java`).
Usul: deep-research workflow (5 qidiruv yo‘nalishi, 15 manba, 73 da’vo, 25 tasi 3 ovozli tekshiruvdan o‘tgan: 21 tasdiqlandi, 4 rad etildi) + kod bazasini qo‘lda solishtirish.

> **Muhim cheklov.** Gitee, Coding.net, GitCode, 52pojie, 懂车帝, 汽车之家, XDA va 4PDA’dan tekshiruvdan o‘tgan birorta da’vo qolmadi. Hisobot amalda **faqat GitHub**’ni qamraydi. «BYD助手», «DiLink工具箱» kabi xitoy vositalari alohida xitoycha qidiruvni talab qiladi.
> Ko‘rib chiqilgan loyihalarning **hech biri Song Plus EV’da sinalmagan** (Seal, Dolphin, Han EV, Qin PLUS, DiLink 5.1). Har bir «mumkin» bahosi bizning `15.1.22.2304160.1` firmware’da alohida tekshiriladi.

## 1. Asosiy xulosa

1. **Kirish yo‘li bo‘yicha biz orqada emasmiz.** Root’siz ishlaydigan barcha loyihalar biz bilan bir xil usulni qo‘llaydi: bir martalik ADB ruxsati → `uid 2000` shell jarayoni (`app_process` yoki loopback ADB) → `android.hardware.bydauto.*` stub’lari. Java tarafidagi `BYDAUTO_*` tekshiruvi `BydPermissionContext` bilan o‘tkaziladi. Bizda ikkalasi ham bor: [`BydSdk.java:583`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdk.java) va [`LoopbackAdb.java`](../../android/app/src/main/java/uz/bydauto/launcher/LoopbackAdb.java).
2. **Farq ustiga qurilgan funksiyalarda:**
   - masofaviy eksport (MQTT, Home Assistant, ABRP, Telegram);
   - masofaviy boshqaruv;
   - Sentry va dashcam;
   - parkovka radarlari;
   - 360° kamera;
   - asboblar paneliga navigatsiya chiqarish;
   - CarPlay va telefon ekranini ko‘rsatish;
   - CAN darajasidagi amallar.
3. **Birinchi to‘siq fon xizmati.** Bizda `Service`/`startForeground`, `BOOT_COMPLETED` qabul qiluvchisi va watchdog yo‘q, manifestda faqat `LauncherNotificationListener` bor. Raqobatchilarning eksport, sentry va zaryad kuzatuvi aynan shu qatlamga tayanadi. Egasi buni Q-3 da allaqachon ma’qullagan ([tuzatish rejasi](2026-12-05-tuzatish-rejasi.md)).

## 2. Tekshirilgan loyihalar

| Loyiha | Litsenziya | Platforma / sinov mashinasi | Asosiy imkoniyatlar | Kodni qayta ishlatish |
| --- | --- | --- | --- | --- |
| [OverDrive](https://github.com/yash-srivastava/Overdrive-release) | MIT (rasmiy APK’da yopiq overlay bor) | DiLink 3, Android 10+, BYD Seal | Sentry/dashcam, 8 radar bilan yozish, 4 AVM kamera Live View, MQTT/HA, Telegram, Cloudflared/Tailscale/WireGuard, MQTT orqali opt-in boshqaruv, ACC whitelist | Mumkin, muallifni ko‘rsatgan holda |
| [byd-trip-stats](https://github.com/angoikon/byd-trip-stats) | **BUSL-1.1** (open source emas) | DiLink 3.0 / 5.0 / 100 | MQTT (Electro JSON) + HA Discovery (~50 sensor), ABRP, Telegram, CSV/JSON/HTML safar eksporti, Tailscale + PIN veb-kompanyon | **Faqat g‘oya**, kodni ko‘chirib bo‘lmaydi |
| [DiPlay](https://github.com/shihabal3amri/DiPlay) | **GPL-3.0** (+ AGPL UI qismlari) | DiLink 3 (Han EV) / DiLink 5.1 | CarPlay qabul qiluvchisi, `AutoContainer` orqali asboblar paneliga navigatsiya, HUD (faqat DiLink 5.x) | Faqat protokol bilimi; kod ko‘chirilsa butun ilova GPL bo‘ladi |
| [wheregoes/byd-dolphin-hacking](https://github.com/wheregoes/byd-dolphin-hacking) | MIT | DiLink 3.0, Android 10, Dolphin | `bmmcamera.jar` orqali 360° kadrlar, ClusterDebug → CAN, DRL rejimi, AVAS, panel skrinshoti | Mumkin |
| [dilink-auto-android](https://github.com/andersonlucasg3/dilink-auto-android) | MIT | DiLink 4.0 (Qin PLUS, Android 9) | Android telefon ekranini Wi‑Fi orqali (H.264) ko‘rsatish | Alohida APK sifatida |
| [byd-hass](https://github.com/jkaberg/byd-hass) → [hass-byd-vehicle](https://github.com/jkaberg/hass-byd-vehicle) | MIT | Termux Go binari (arxivlangan) / HA serveri | Diplus → MQTT/ABRP; vorisi BYD bulutidan foydalanadi | Mumkin |
| [byd-seat-memory](https://github.com/Maheidem/byd-seat-memory) | MIT | Dolphin Plus | O‘rindiq xotirasi (tugallanmagan tadqiqot) | Amaliy foydasi yo‘q |

Bilimlar bazasida avvaldan bor manbalar: Panoptes, BYDMate, Trip-Recorder-NG va `adricl/byd-tablet-decompiled` ([vehicle-interface.md](../knowledge/integrations/vehicle-interface.md)).

## 3. Bizda yo‘q imkoniyatlar: joriy qilish bahosi

Baholar: **Imkon** — DiLink 3.0 / Android 10 / `uid 2000` sharoitida amalga oshirish ehtimoli. **Xavf** — mashina, batareya va maxfiylik uchun. **Hajm**: S kichik, M o‘rta, L katta.

| # | Imkoniyat | Kim qilgan | Imkon | Xavf | Hajm | Kerakli API / ruxsat |
| --- | --- | --- | --- | --- | --- | --- |
| G-0 | **Fon xizmati + boot + watchdog** (asos) | byd-trip-stats, OverDrive | Yuqori | Past (12 V sarfi) | M | Android `Service`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`; yangi BYD API kerak emas |
| G-1 | **MQTT + Home Assistant Discovery** | byd-trip-stats, OverDrive, byd-hass | Yuqori | Past (maxfiylik, kalitlarni saqlash) | M | Faqat `INTERNET`; MQTT mijozi (Paho/HiveMQ). Mavjud o‘qishlardan foydalanadi |
| G-2 | **ABRP telemetriya yuborish** | byd-trip-stats, byd-hass | Yuqori | Past | S | ABRP HTTP API + foydalanuvchi tokeni. SOC, tezlik, quvvat, GPS, harorat, shina bosimi (kPa) |
| G-3 | **Telegram bot ogohlantirishlari** (zaryad 100%, past SOC, eshik ochiq) | OverDrive, byd-trip-stats | Yuqori | Past | S | Telegram Bot API |
| G-4 | **Masofaviy kirish** (Tailscale/Cloudflared + PIN’li veb-panel) | OverDrive, byd-trip-stats | O‘rta | O‘rta (tashqaridan ochiq yuza) | M | Tashqi tunnel ilovasi; daemon hech qachon tashqariga ochilmaydi |
| G-5 | **Parkovka radarlari** (8 datchik masofasi) | OverDrive | O‘rta (tekshirilmagan) | Past (faqat o‘qish) | S | Radar `*Device` klassi. Nomi va ruxsati `BydSdkProbe` bilan qurilmada aniqlanadi; manifestda hozir yo‘q |
| G-6 | **Kuzov boshqaruvi** (oyna, lyuk, bagaj, bolalar qulfi, DRL, simsiz zaryadlovchi) | OverDrive (MQTT), Panoptes | O‘rta | **Yuqori** | M | `BYDAutoBodyworkDevice`, `BYDAutoLightDevice`, `BYDAutoSettingDevice` setter’lari. `BydSdkPolicy` hozir ularni ataylab rad etadi |
| G-7 | **Masofaviy boshqaruv** (MQTT/Telegram orqali iqlim, zaryad chegarasi va boshqalar) | OverDrive | O‘rta | **Yuqori** | M | G-1 + G-6; standart holatda o‘chiq |
| G-8 | **Asboblar paneliga navigatsiya** (burilish kartasi, xarita proyeksiyasi) | DiPlay | O‘rta (Han EV’da 2-1 ovoz) | Past–o‘rta | M | `service call AutoContainer 2 i32 1000 i32 <cmd>` (39 karta, 16/17 proyeksiya, 18 o‘chirish, 35 Di4.0), `com.example.amapservice` qo‘shimchalari |
| G-9 | **Panel skrinshoti** (diagnostika) | wheregoes | O‘rta | Past | S | `fission_screencap -d 1 -p <fayl>` (shell) |
| G-10 | **Sentry / dashcam** (radar trigger, pre-event bufer) | OverDrive | O‘rta–past | O‘rta (12 V, firmware ilovani o‘ldirishi) | L | G-0 + G-5 + kamera + ACC whitelist |
| G-11 | **360° / AVM kamera kadrlari** | wheregoes (1 commit, 1 mashina) | Past–o‘rta | O‘rta | L | `uid 2000` jarayonida `/system/framework/bmmcamera.jar` + `JNIBMMCamera`; oddiy ilovada SELinux to‘sadi |
| G-12 | **CarPlay / telefon ekranini ko‘rsatish** | DiPlay, dilink-auto-android | Yuqori (alohida APK) | Past | S | Qayta yozilmaydi: `AppCatalog`ga plitka/intent sifatida qo‘shiladi |
| G-13 | **Avtomatlashtirish qoidalari** (hodisa → shart → amal) | Panoptes (66 signal, 129 amal) | Yuqori (o‘qishlar bor) | Amalga bog‘liq | L | Mavjud o‘qishlar + allowlist’dagi yozuvlar |
| G-14 | CAN yozish / yashirin kodlash (ClusterDebug → `BYDAutoTestDevice`) | wheregoes | Past | **Juda yuqori** | — | **Tavsiya etilmaydi** |
| G-15 | Old oynadagi HUD navigatsiyasi | DiPlay | **Yo‘q** (faqat DiLink 5.x) | — | — | DiLink 3’da HUD bo‘sh qolgan |
| G-16 | O‘rindiq xotirasi | byd-seat-memory | **Yo‘q** | — | — | Taklif qilingan API rad etildi (1-2) |
| G-17 | BYD bulut API (pyBYD) | hass-byd-vehicle | Noma’lum | O‘rta | — | O‘zbekiston bozori mashinasida BYD akkaunti va T-Box ishlashi tekshirilmagan |

**Egasi qarori bilan ziddiyat.** byd-trip-stats’dagi CSV/JSON safar eksporti va Telegram zaxira nusxasi Q-1 qaroriga zid: «safar eksport/importi qilinmaydi». Shuning uchun ular rejaga kiritilmagan. G-3 faqat ogohlantirishlarni yuboradi.

## 4. Har bir yo‘nalish bo‘yicha kod bazasiga ulanish

### G-0. Fon xizmati

- Yangi `VehicleService` (`foregroundServiceType` Android 10’da ixtiyoriy) `VehicleTelemetry` so‘rovini Activity’dan ajratadi. `MainActivity` faqat obunachiga aylanadi.
- `BOOT_COMPLETED` qabul qiluvchisi va 60 soniyalik watchdog daemon ulanishini `LoopbackAdb` orqali tiklaydi.
- `TripStore` va 100% zaryad yozuvi ekran o‘chiq paytda ham ishlaydi. Bu D-015, D-020 va T-24 talabini yopadi.
- Qabul mezoni: ekran o‘chiq, 30 daqiqalik zaryad davomida SOC yozuvi uzilmaydi.

### G-1…G-3. Eksport

- Yangi `TelemetryExporter` ilova jarayonida ishlaydi. Daemon’ga hech qanday tarmoq kodi qo‘shilmaydi va `BydSdkPolicy` o‘zgarmaydi.
- Manba `TelemetryReading` bo‘ladi (qiymat, birlik, vaqt, holat). `stale` va `unavailable` qiymatlar yuborilmaydi.
- MQTT: `homeassistant/sensor/<id>/config` discovery, `byd_song_plus/<id>/state`, Last-Will `availability`. Faqat o‘zgargan qiymat yuboriladi, soatlik heartbeat bilan.
- ABRP: `utc`, `soc`, `speed`, `lat/lon`, `is_charging`, `power`, `ext_temp`, `tire_pressure_*` (kPa) maydonlari 10 soniyada bir marta.
- Kalitlar `EncryptedSharedPreferences`da saqlanadi, logga yozilmaydi.
- MIT kod (OverDrive, byd-hass) g‘oya va topik tuzilmasi uchun ishlatiladi. byd-trip-stats kodi ko‘chirilmaydi.

### G-5. Radarlar

- Avval `BydSdkProbe`ga radar qurilmasini qo‘shib, getter ro‘yxati va ruxsat nomi qurilmada olinadi.
- O‘qish `BydSdkPolicy.isGetter` bilan allaqachon ruxsat etilgan, allowlist o‘zgarmaydi.
- UI: Bosh ekranda P/R holatida radar masofalari; keyinchalik sentry uchun trigger.

### G-6 / G-7. Kuzov va masofaviy boshqaruv

- [`BydSdkPolicy`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdkPolicy.java) izohi bolalar qulfi va oynalarni ataylab bloklaydi. Bu to‘g‘ri standart.
- Har bir yangi setter alohida: `BydSdkProbe.inspectSetters` → qurilmada readback → allowlist’ga aniq tur va diapazon bilan qo‘shish (D-008).
- Q-4 lokal boshqaruv uchun park himoyasini olib tashlagan. **Masofaviy** yo‘l uchun quyidagilar majburiy:
  - `gear == P && speed <= 0.5`;
  - standart holatda o‘chiq;
  - TLS + login yoki Tailscale;
  - alohida masofaviy allowlist;
  - audit jurnali;
  - 1.1-banddagi «yozish ko‘pi bilan bir marta» qoidasi.
- Bolalar qulfi va oynalar masofadan boshqarilmaydi, ular faqat lokal va tasdiq bilan ishlaydi.

### G-8 / G-9. Asboblar paneli

- `LoopbackAdb` shell kanali orqali alohida, qat’iy shablonli buyruqlar ishlatiladi: faqat `AutoContainer 2 i32 1000 i32 {16|17|18|35|39}` va `fission_screencap -d 1`. Bu `BydSdkPolicy`ga o‘xshash allowlist bilan qilinadi.
- Ochiq savol: Yandex Navigator qolgan masofa va ETA’ni ommaviy API orqali bermaydi. Nomzod manba `LauncherNotificationListener` orqali navigator bildirishnomasi. Bundan tashqari, DiPlay ETA maydonlari faqat xitoycha formatni tushunadi.
- Muqobil: 16 → 35 → 18 ketma-ketligidan keyin hosil bo‘ladigan 1920×720 virtual displeyga o‘z xarita Activity’mizni chiqarish. Han EV’da tasdiqlangan, Song Plus’da yo‘q.
- DiPlay GPL bo‘lgani uchun faqat hujjatdagi protokol bilimi ishlatiladi, kod ko‘chirilmaydi.

### G-12. CarPlay / ekran ko‘rsatish

- [`AppCatalog`](../../android/app/src/main/java/uz/bydauto/launcher/AppCatalog.java)ga DiPlay va dilink-auto paketlari o‘rnatilgan bo‘lsa, plitka qo‘shiladi. Litsenziya muammosi yo‘q, chunki ular alohida APK.

### G-13. Avtomatlashtirish

- Minimal dvigatel: signal (SOC, gear, zaryad holati, eshik, vaqt) → shart → amal (bildirishnoma, TTS, allowlist’dagi iqlim, MQTT).
- Birinchi qoidalar: «zaryad 100% → Telegram», «P + eshik ochiq + qulf → ogohlantirish», «issiq kunda ishga tushganda AC».
- G-0 ga bog‘liq.

## 5. Tavsiya etilgan tartib

| Bosqich | Tarkib | Nega |
| --- | --- | --- |
| 1 | G-0 fon xizmati | Qolgan hamma narsa unga tayanadi; Q-3 ma’qullangan |
| 2 | G-1 MQTT/HA, G-2 ABRP, G-3 Telegram ogohlantirish | Yangi BYD API kerak emas, mashina uchun xavfsiz, foydasi darhol ko‘rinadi |
| 3 | G-5 radar, G-9 panel skrinshoti, G-12 CarPlay plitkasi | Faqat o‘qish yoki alohida APK; qurilmada tez tekshiriladi |
| 4 | G-8 asboblar paneli navigatsiyasi | Han EV’da ishlagan; Song Plus’da probe kerak |
| 5 | G-13 qoidalar dvigateli | Ma’lumotlar va eksport tayyor bo‘lgach |
| 6 | G-6 kuzov, keyin G-7 masofaviy boshqaruv | Xavf yuqori; har bir setter alohida readback bilan |
| 7 (tadqiqot) | G-11 360° kamera → G-10 sentry | Bitta manba, SELinux va 12 V xavfi |
| Qilinmaydi | G-14 CAN, G-15 HUD, G-16 o‘rindiq xotirasi | Xavfli yoki DiLink 3’da mavjud emas |

## 6. Mashinada tekshiriladigan savollar

1. Radar qurilma klassi, getter’lari va `BYDAUTO_*` ruxsati qanday, `uid 2000` daemon o‘qishi `SUCCESS` qaytaradimi?
2. `service call AutoContainer 2 i32 1000 i32 39/16/35/18` Song Plus panelida javob beradimi? Qaysi virtual displey hosil bo‘ladi (1920×720 yoki 1280×480)?
3. `/system/framework/bmmcamera.jar` va `bmmcameraserver` binder’i bormi? Bizning mashinada AVM opsiyasi bormi?
4. Kuzov setter’lari (oyna, lyuk, bagaj, DRL) `BydSdkProbe.inspectSetters` ro‘yxatida bormi va daemon yozuvi `DENIED` qaytaradimi?
5. BYD akkaunti va bulut xizmatlari O‘zbekiston bozori mashinasi uchun ishlaydimi (G-17)?
6. Xitoy platformalari (Gitee, 52pojie, 懂车帝) uchun alohida xitoycha qidiruv o‘tkaziladi.

## 7. Rad etilgan da’volar (ishlatmang)

- byd-trip-stats’ning «qo‘shimcha BMS maydonlari» ro‘yxati (hujayra kuchlanishi diapazoni, termal delta, 48 soatlik 12 V/HV grafik) — 1-2. Tasdiqlangan boyroq BMS maydonlari ro‘yxati yo‘q.
- byd-seat-memory’dagi `setDriverComfortStage/setPassengerComfortStage` (-2…+2) — 1-2.
- hass-byd-vehicle’dagi «beshta raw-fetch servis amali» — 0-3.
- byd-trip-stats’ning loyiha tavsifi aytilgan ko‘rinishda — 0-3.

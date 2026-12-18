---
title: "byd-trip-stats va OverDrive’dan kod ko‘chirish rejasi"
description: "0.4.3 xavfsizlik darvozasidan keyingi A–E fazalari, litsenziya tartibi va qurilma sinovlari."
status: "blocked"
created: "2026-12-06"
target: "2023 Song Plus EV · DiLink 3.0 · Android 10 · 15.1.22.2304160.1"
---

# 1. Xulosa

Reja tayyor, lekin **bajarish boshlanmadi**. Sabab: topshiriqda oldindan shart qilib qo‘yilgan
**0.4.3 xavfsizlik fazasi ushbu repoda yo‘q**, u bilan birga keladigan reja hujjatlari ham
yo‘q. Qoidaga muvofiq A fazasidan oldin to‘xtadim.

| Darvoza | Holat | Dalil |
| --- | --- | --- |
| 0.4.3 xavfsizlik fazasi | ❌ topilmadi | `android/app/build.gradle` da `versionName '0.2.4'`, `versionCode 6`; `BydSdkPolicy`, HMAC va allowlist yo‘q |
| `docs/plans/2026-12-05-tuzatish-rejasi.md` | ❌ yo‘q | `docs/plans/` katalogi umuman mavjud emas |
| `docs/plans/2026-12-05-tashqi-loyihalar-tahlili.md` | ❌ yo‘q | shu sabab |
| byd-trip-stats manba checkout’i | ❌ yo‘q | `/private/tmp/claude-501/s/439884448912/scratchpad/dastur-two-src/dastur-two` mavjud emas |
| BUSL-1.1 yozma ruxsat havolasi/sanasi | ❌ to‘ldirilmagan | topshiriqda `<ruxsat havolasi/sanasi>` ko‘rinishida |
| JDK 17 | ❌ yo‘q | `java -version` “Unable to locate a Java Runtime” |
| Android SDK 35 / Build Tools 35 | ❌ yo‘q | `ANDROID_HOME` bo‘sh, `~/Library/Android/sdk` yo‘q |
| `T-31` va `2.2` qabul mezonlari | ❌ topilmadi | `docs/knowledge/tests/acceptance.md` faqat `T-01…T-28` ni biladi |
| Ishchi daraxt toza | ✅ | `git status --porcelain` bo‘sh, `HEAD = bafb978` |

# 2. Repo bilan topshiriq orasidagi farq

Topshiriq ilgari surilgan holatni tasvirlaydi, repo esa undan ancha orqada:

| Topshiriqda bor | Repoda haqiqatda |
| --- | --- |
| `VehicleTelemetryService`, `BootReceiver`, watchdog | yo‘q; telemetriya faqat `MainActivity` ochiq paytda ishlaydi |
| `VehicleTelemetry` va `TripStore` yagona nusxasi | `VehicleTelemetry` `MainActivity` ichida yaratiladi; `TripStore` yo‘q |
| `BydSdkPolicy` allowlist + HMAC | yo‘q; daemon faqat jarayon uchun tasodifiy tokenni tekshiradi |
| Room/SQLite `trips`, `trip_points`, … | yo‘q; SharedPreferences’dagi `byd_launcher_trips.xml` ham yo‘q |
| `LauncherNotificationListener` | yo‘q |
| 0.4.3 xavfsizlik fazasi | yo‘q; joriy versiya 0.2.4 |

Shu sababli A–E fazalarini “0.2.4 ustiga” deb boshlash noto‘g‘ri bo‘ladi. Avval 0.4.3
holatini qayta tiklash yoki uning mavjudligini tasdiqlash kerak. Aks holda A fazasidagi
xizmat, B fazasidagi baza va D fazasidagi kalitlar 0.4.3 talab qilgan poydevorga tayanmaydi.

# 3. Maqsad va chegaralar

## 3.1 Maqsad

1. Fon xizmati va ishonchli qayta ishga tushish (0.4.4).
2. Safar va zaryad tarixini SQLite’da saqlash (0.4.5).
3. Qo‘shimcha read-only telemetriya va moslik probe’i (0.4.6).
4. MQTT, ABRP va Telegram eksporti (0.4.7).
5. OverDrive imkoniyatlarini alohida hisobotdan keyin o‘rganish (tadqiqot).

## 3.2 Qat’iy chegaralar

- Kotlin qo‘shilmaydi; barcha port Java 17 da.
- Compose UI ko‘chirilmaydi; UI faqat WebView (`prototypes/launcher/*`).
- Matnlar o‘zbekcha (lotin).
- Safar eksporti/importi va Telegram zaxira nusxasi yo‘q (Q-1).
- Yandex plitalari qoladi (Q-2).
- Foreground service bor (Q-3).
- Lokal boshqaruv har qanday holatda; masofaviy boshqaruv faqat P va 0 km/soat (Q-4).
- DiLink 5 va DiLink 100 (AAOS) kodlari olinmaydi.
- `BydSdkPolicy` allowlist, HMAC va “yozish ko‘pi bilan bir marta” buzilmaydi.
- Yangi setter faqat qurilmada readback bilan tasdiqlangandan keyin allowlist’ga qo‘shiladi.
- Quyidagi zaifliklar takrorlanmaydi: autentifikatsiyasiz `127.0.0.1:28200`; `0.0.0.0` HTTP server;
  oddiy SharedPreferences’da kalit; zaxira nusxada parol; Tailscale kaliti shell argv’da;
  litterbox.catbox.moe’ga diagnostika; ruxsatsiz eksport qilingan service.
- Doimiy `PARTIAL_WAKE_LOCK` yo‘q (T-24).

# 4. 0-faza — bloklovchilarni yopish

Bu faza kod yozmaydi. Har bir band bajarilmaguncha A fazasi boshlanmaydi.

## B-1. 0.4.3 holatini aniqlash

- Variant A: 0.4.3 boshqa repo/branch/tag’da bor — aniq commit va APK SHA bilan ko‘rsatiladi.
- Variant B: 0.4.3 yo‘q — u alohida topshiriq sifatida yoziladi va bajariladi.
- **Done:** `versionName 0.4.3`, `BydSdkPolicy`, HMAC handshake va allowlist repo’da;
  `assembleDebug`, `lintDebug`, `testDebugUnitTest` o‘tadi.

0.4.3 qabul ro‘yxati (topshiriqdan kelib chiqib):

- [ ] `BydSdkPolicy` faqat allowlist’dagi getter/setter’larga ruxsat beradi.
- [ ] Daemon autentifikatsiyasi HMAC challenge-response; token argv’da va log’da yo‘q.
- [ ] Yozuv ko‘pi bilan bir marta; `OUTCOME_UNKNOWN` da qayta yuborilmaydi.
- [ ] Har bir yangi setter qurilmada readback bilan tasdiqlangan.
- [ ] `127.0.0.1:28200` uslubidagi autentifikatsiyasiz socket yo‘q.
- [ ] `0.0.0.0` da ochiq HTTP server yo‘q.
- [ ] Kalitlar oddiy SharedPreferences’da emas.
- [ ] Eksport qilingan service faqat zarur va ruxsat bilan himoyalangan.

## B-2. Yo‘qolgan reja hujjatlarini tiklash

- `docs/plans/2026-12-05-tuzatish-rejasi.md` — fazalar tartibi, T-31 va 2.2 qabul mezonlari.
- `docs/plans/2026-12-05-tashqi-loyihalar-tahlili.md` — byd-trip-stats/OverDrive tahlili.
- **Done:** ikkala hujjat repo’da yoki ularning o‘rnini bosuvchi qarorlar yozma ravishda qayd etilgan.

## B-3. Manba snapshot’larini pin qilish

- byd-trip-stats: aniq commit SHA, `LICENSE.md`, `THIRD_PARTY_NOTICES.md`.
- OverDrive: aniq commit SHA, `LICENSE` (MIT), `THIRD_PARTY_NOTICES.md`.
- Manbalar repo ichiga to‘liq vendor qilinmaydi; `third_party/` gitignore’da, SHA va fayl
  ro‘yxati `docs/third-party/port-manifest.md` da.
- **Done:** ikkala SHA va litsenziya fayllarining hash’i yozilgan.

## B-4. BUSL-1.1 ruxsatini tasdiqlash

- Yozma ruxsatning havolasi, sanasi va qamrovi (qaysi fayllar, qaysi maqsad) yoziladi.
- Ruxsat bo‘lmasa, BUSL kodidan **hech qanday blok ko‘chirilmaydi**; faqat xatti-harakat
  spetsifikatsiyasi asosida mustaqil qayta yoziladi.
- **Done:** `THIRD_PARTY_NOTICES.md` da ruxsat matni yoki aniq havola.

## B-5. Toolchain

- JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Platform Tools.
- `JAVA_HOME`, `ANDROID_HOME` sozlanadi.
- **Done:** `./android/gradlew -p android :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`
  muvaffaqiyatli; baseline lint ogohlantirishlari soni yoziladi.

## B-6. Qurilma va qabul matni

- T-24, T-31 va 2.2 ning aniq qadamlari va o‘lchanadigan natijalari tayyorlanadi.
- Qurilmaga ADB, Launcher kaliti va zarur ruxsatlar tayyorlanadi.
- **Done:** qurilma sessiyasi va testlar ro‘yxati kelishilgan.

## B-7. Litsenziya infratuzilmasi

- `THIRD_PARTY_NOTICES.md` yaratiladi: MIT to‘liq matni + BUSL ruxsat yozuvi.
- Har bir ko‘chirilgan fayl/blok sarlavhasi shabloni tasdiqlanadi.
- **Done:** birinchi port fayli qo‘shilishidan oldin notices va shablon repo’da.

# 5. Umumiy arxitektura

```
LauncherApplication / process singleton
        │
        └── VehicleRuntime (bitta nusxa)
              ├── VehicleService          (foreground, START_STICKY)
              ├── PollingScheduler        (holatga qarab interval)
              ├── VehicleTelemetry        (snapshot nashr etadi)
              ├── TripRepository          (0.4.5)
              ├── ChargingRepository      (0.4.5)
              └── BydVehicleDataSource    (0.4.6)

MainActivity / WebView  ── faqat o‘qiydi, poll qilmaydi ──► VehicleRuntime
BydSdk ──► BydSdkPolicy (0.4.3) ──► direct yoki HMAC daemon
```

Qoidalar:

- `VehicleRuntime` ilova kontekstida yaratiladi; `Activity` uni yaratmaydi va yo‘q qilmaydi.
- Servis o‘lsa, `MainActivity` oxirgi snapshot’ni “eskirgan” belgisi bilan ko‘rsatadi.
- Barcha yozuvlar bitta yozuvchi oqimda; o‘qishlar parallel, har biri 4 s timeout bilan.
- Timeout bo‘lgan getter qayta navbatga qo‘yilmaydi; keyingi rejalashtirilgan tick’da yangidan chaqiriladi.
- `VehicleRuntime` hech qanday maxfiy kalitni log’ga chiqarmaydi.

# 6. A faza — 0.4.4: Fon xizmati

## A-1. `VehicleService`

Fayllar: `VehicleService.java`, `VehicleRuntime.java`, `PollingScheduler.java`,
`ServiceNotification.java`.

- `foregroundServiceType="dataSync|location"`.
- `IMPORTANCE_LOW` kanal; doimiy, jim bildirishnoma; `setOngoing(true)`.
- `START_STICKY`, `exported=false`, `stopWithTask=false`.
- `onTaskRemoved` va `onDestroy` da 8 s’lik qayta ishga tushish alarm’i.
- Qayta ishga tushishlarni cheklash: soatiga ko‘pi bilan 10 urinish, eksponensial backoff;
  cheksiz restart halqasi taqiqlanadi.
- `LocationManager` obunasi: haydashda faol, to‘xtaganda 30 s, o‘chiqda olib tashlanadi.
  `ACCESS_FINE_LOCATION` berilmasa, xizmat `dataSync` bilan ishlaydi va diagnostikada qayd etiladi.
- `PARTIAL_WAKE_LOCK` ishlatilmaydi; T-24 natijasi OKF’da yoziladi.

## A-2. Polling siyosati

| Holat | Interval |
| --- | --- |
| Haydash (speed > 2 yoki D/R) | 1–5 s (default 2 s) |
| DC zaryad | 1 s |
| AC zaryad | 30 s |
| Uyg‘oq, harakatsiz | 5 s |
| O‘chiq | 5 daqiqa |

- Holat o‘zgarishi 3 ta ketma-ket namunada tasdiqlanadi (flapping’ni oldini olish).
- Daemonning 120 s idle timeout’i bilan moslashtiriladi: faol rejimda tanaffus 120 s dan oshmaydi;
  o‘chiq rejimda daemon uxlab qolishi normal, keyingi uyg‘onishda qayta ulanadi.
- Har bir getter alohida worker’da, 4 s timeout bilan; timeout sababi diagnostikaga yoziladi.

## A-3. `BootReceiver`

- `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `USER_UNLOCKED`.
- `com.byd.action.ACC_ON`, `com.byd.action.ACC_OFF`, `com.byd.action.IGN_ON`,
  `com.byd.accmode.ACC_MODE_CHANGED`.
- `LOCKED_BOOT_COMPLETED` / `USER_UNLOCKED`: foydalanuvchi ochilmaguncha xizmat starti kechiktiriladi;
  `UserManager.isUserUnlocked()` bilan tekshiriladi.
- `startForegroundService` faqat ruxsat bo‘lgan kontekstda; istisnolar ushlanadi va auditga yoziladi.
- BYD action nomlari qurilmada `dumpsys activity broadcasts` bilan tasdiqlanadi.

## A-4. QuickBoot

- `LauncherNotificationListener extends NotificationListenerService`,
  `BIND_NOTIFICATION_LISTENER_SERVICE` bilan himoyalangan.
- Boot paytida `LoopbackAdb.exec("cmd notification allow_listener uz.bydauto.launcher/.LauncherNotificationListener")`
  bir marta beriladi; natija tekshiriladi.
- Qo‘shimcha app alarm zanjiri qurilmaydi; QuickBoot’da ishlamaydigan zanjir yaratilmaydi.
- Listener bog‘lanmasa, diagnostikada aniq sabab ko‘rsatiladi; cheksiz qayta urinish yo‘q.

## A-5. Watchdog

- `ServiceWatchdogWorker` (WorkManager, 15 daqiqa) + `ServiceWatchdogJobService` (JobScheduler).
- SDK 10 daqiqa jim tursa — mashina o‘chiq deb hisoblanadi.
- 5 daqiqa “o‘chiq va zaryadsiz” bo‘lsa — Deep Sleep: xizmat o‘zini to‘xtatadi, idle bayrog‘i qo‘yiladi.
- Deep Sleep’dan chiqish: ACC_ON, boot, `USER_UNLOCKED`, notification listener yoki keyingi watchdog.
- `BootSessionTracker`: `boot_id`, boot soni, xizmat start/stop vaqti, hit-rate.
- Diagnostika: xizmat holati, so‘nggi 20 ta tiklanish, boot hit-rate,
  `com.byd.appstartmanagement` holati, har o‘rnatishdan keyin “Avtostartni qayta yoqing” eslatmasi.

## A qabul mezonlari

- [ ] Xizmat qurilma qayta yuklanganda ishga tushadi.
- [ ] `onTaskRemoved` dan keyin 8 s ichida qayta tiklanadi.
- [ ] O‘chiq holatda 5 daqiqalik interval bilan ishlaydi; DC’da 1 s.
- [ ] Hech qanday doimiy wakelock yo‘q.
- [ ] T-24 va T-31 qurilmada o‘tadi (T-31 matni B-2 dan keyin).
- [ ] Bildirishnoma jim, `IMPORTANCE_LOW`, xizmat `exported=false`.

# 7. B faza — 0.4.5: Safar va zaryad v2

## B-1. Baza

**Tanlov:** `SQLiteOpenHelper` (Java 17, qo‘shimcha annotation processor yo‘q). Room’ga
o‘tish faqat egasi talab qilsa. Schema versiyasi 1.

Jadvallar:

- `trips(id TEXT PK, started_at INTEGER, ended_at INTEGER, start_odo REAL, end_odo REAL,
  distance_km REAL, start_soc REAL, end_soc REAL, energy_kwh REAL, status TEXT, ...)`
- `trip_points(id INTEGER PK AUTOINCREMENT, trip_id TEXT, timestamp INTEGER, odo_km REAL,
  soc REAL, speed REAL, power_kw REAL, lat REAL, lon REAL, ...)`
- `charging_sessions(id TEXT PK, started_at INTEGER, ended_at INTEGER, start_soc REAL,
  end_soc REAL, energy_kwh REAL, peak_kw REAL, kind TEXT, status TEXT, ...)`
- `charging_points(id INTEGER PK AUTOINCREMENT, session_id TEXT, timestamp INTEGER,
  soc REAL, power_kw REAL, energy_kwh REAL, ...)`

Indekslar: `trips(started_at)`, `trip_points(trip_id, timestamp)`,
`charging_sessions(started_at)`, `charging_points(session_id, timestamp)`.
WAL yoqiladi; yozuvlar bitta yozuvchi oqimda, 5 s’lik partiyalarda.

Migratsiya: `byd_launcher_trips.xml` topilsa, bir martalik import; topilmasa, no-op.
Bu repo’da bunday fayl hozir yo‘q — B-2 bilan birga tekshiriladi.

## B-2. Safar holati

Boshlanish: `(isCarOn yoki drivetrain alive) && gear D/R && (speed > 2 yoki ODO o‘sishi ≥ 0,01 km)`.

- ODO `0 → haqiqiy qiymat` sakrashi harakat emas; baseline yangilanadi.
- ODO pasayishi yoki bir tick’da g‘ayritabiiy sakrash safar bo‘linishi sifatida qayd etiladi.
- Tugash: car-off 3 daqiqa; 8 daqiqa jimlik watchdog’i.
- Uzoq uzilishda safar bo‘linadi; qayta ishga tushganda oxirgi saqlangan nuqtalardan tiklanadi.
- Nuqta chastotasi: haydashda 1 s, to‘xtashda 5 s.

## B-3. Energiya

- BMS discharge hisoblagichining har tick’dagi **net** yig‘indisi.
- Off → on o‘tishidagi reset sakrashi tashlanadi (counter kamaysa, delta 0).
- Bir tick’da ±50 kWh’dan katta qiymat xato; rad etiladi.
- `0xFFFFFF` sentinel rad etiladi.
- Natija `2 × batareya kWh` dan oshsa, quvvat integrali ishlatiladi.
- Hisoblagich mavjud bo‘lmasa, integral fallback; `estimated` bayrog‘i saqlanadi.

## B-4. Zaryad

- 3 daqiqalik pauza ushlab turiladi.
- 90 s’dan qisqa “flap” sessiyalar tashlanadi.
- `energyReceived`: integral faqat `1,01–1,5 × SOC delta` oralig‘ida saqlanadi; aks holda SOC asosidagi baho.
- ≥ 90% da 4 daqiqalik settle oynasi.
- Uyqudagi zaryadni tiklash: baseline faqat mashina yoniq paytda `commit()` bilan yoziladi.
- Uyg‘onishdagi guard’lar: rest-rebound < 3 punkt; > 400 kW imkonsiz; BMS va panel farqi > 20;
  dublikat va rebase guard’i.
- “Oxirgi 100% zaryad”: panel SOC, settle’dan keyin; `observedAt` va `estimated` alohida (D-020).

## B-5. Testlar (JUnit 4)

`android/app/src/test/java/uz/bydauto/launcher/`:

- `OdometerMovementTest`
- `CarOffStopDecisionTest`
- `ChargePauseAndRebaseTest`
- `BmsRestReboundTest`
- `ImplausibleReconstructionTest`
- `ChargingEnergyTest`

Domain mantiq `android.*` import qilmaydigan sinflarda bo‘ladi; shunda JVM testlari tez va barqaror.
`build.gradle` ga `testImplementation 'junit:junit:4.13.2'` qo‘shiladi.

## B qabul mezonlari

- [ ] Safar va zaryad qurilma qayta yuklanishidan omon qoladi.
- [ ] Indekslar bor; `EXPLAIN QUERY PLAN` ularni ishlatadi.
- [ ] Eski XML bo‘lsa, bir marta migratsiya bo‘ladi; dublikat yo‘q.
- [ ] ODO reset, sentinel, sakrash va uzoq uzilish testlari o‘tadi.
- [ ] 6 ta JUnit 4 testi `testDebugUnitTest` da o‘tadi.

# 8. C faza — 0.4.6: Qo‘shimcha telemetriya

- `BydVehicleDataSource` getter deskriptorlari: sinf, ruxsat, metod, birlik, tier.
- Har bir getter avval `BydSdkProbe` hisobotida qurilmada tekshiriladi; keyin allowlist’ga.
- Tier’lar: tez (har poll), har 5-chaqiruv, har 30-chaqiruv.
- Nomzod getterlar: hujayra kuchlanishi min/max, batareya va hujayra harorati,
  motor quvvati/RPM, HV kuchlanish/tok, shina harorati, salon harorati.
- `VehicleCompatibilityProbe` natijasi `BydSdkProbe` hisobotiga qo‘shiladi; tashqi upload yo‘q.
- Har bir getter 4 s timeout; osilib qolgan chaqiruv qayta yuborilmaydi.
- Yangi setter bu fazada qo‘shilmaydi.

**Qabul:** probe hisobotida har bir getter uchun `OK / DENIED / METHOD_MISSING / TIMEOUT`
holati va xom qiymat; qurilmada tasdiqlanmagan getter UI’da `—`.

# 9. D faza — 0.4.7: Eksport

## D-1. MQTT

- HiveMQ client; TLS standart bo‘yicha o‘chiq (yoqilsa, sertifikat tekshiriladi; trust-all yo‘q).
- Last-Will `offline`; availability topic.
- fingerprint asosidagi HA discovery; barqaror `device.id`.
- Payload’da faqat o‘qilgan qiymatlar, metrik birliklarda.
- Kiruvchi buyruqlar qabul qilinmaydi; command topic’larga obuna bo‘linmaydi.
- Qayta ulanish va backoff; tarmoq yo‘qligida navbat cheklangan.

## D-2. ABRP

- Token query string’da emas, body’da (yoki ruxsat berilgan header’da).
- API query-only bo‘lsa, query fallback **qilinmaydi**; cheklov hujjatlashtiriladi.
- Token log’ga tushmaydi.

## D-3. Telegram

- Faqat ogohlantirishlar: 100%, past SOC, eshik ochiq.
- `chat_id` bog‘lash bir martalik kod bilan.
- 429 / `retry_after` qayta ishlanadi; eksponensial backoff.
- Token xato xabarlaridan va log’dan yashiriladi.
- Zaxira nusxa, safar eksporti va import **yo‘q** (Q-1).

## D-4. Kalitlar

- Android Keystore (AES-GCM); har yozuvda yangi IV; AAD bilan kontekst.
- SharedPreferences’da faqat shifrmatn; ochiq kalit yo‘q.
- `allowBackup=false` saqlanadi; kalitlar zaxiraga tushmaydi.
- Logcat’da token/parol/URL query yo‘q.

**Qabul:** MQTT publish read-only; ABRP token URL’da emas; Telegram 429 testi; kalitlar Keystore’da;
`grep` bilan repo’da ochiq token yo‘q.

# 10. E faza — OverDrive tadqiqoti (kod ko‘chirishdan oldin)

Alohida hisobot: `docs/plans/2026-12-06-overdrive-tadqiqot.md`.

## E-1. Inventar

- 8 ta parkovka radari: qaysi BYDAuto klassi/metodi, signal birligi, chastota.
- Sentry/dashcam: kamera API’lari, yozuv, saqlash, ruxsatlar.
- ACC whitelist: ACC holati, tezlik, gear.
- AVM kamera: mavjud kameralar, bir vaqtda ochish chegarasi.

Har biri Song Plus’da `BydSdkProbe` bilan tekshiriladi; mavjud bo‘lmagan funksiya rejaga kirmaydi.

## E-2. Masofaviy boshqaruv

- Standart holatda o‘chiq.
- Alohida allowlist; har amal audit jurnalida.
- Faqat P + 0 km/soat.
- Bolalar qulfi va oynalar masofadan boshqarilmaydi.
- DiLink 5/100 yo‘llari olinmaydi.

**Qabul:** hisobotda har bir funksiya uchun “bor / yo‘q / noma’lum” va qurilma dalili; kod
hisobot tasdiqlanguncha yozilmaydi.

# 11. Litsenziya va provenance

Har bir ko‘chirilgan fayl yoki blok tepasida:

```java
/*
 * Manba: byd-trip-stats (https://github.com/angoikon/byd-trip-stats)
 * Commit: <sha>
 * Fayl: app/src/main/java/.../VehicleTelemetryService.kt
 * Litsenziya: BUSL-1.1; yozma ruxsat < sana / havola >
 * O‘zgarish: Kotlin -> Java 17, Android service integratsiyasi.
 */
```

OverDrive (MIT) uchun:

```java
/*
 * Manba: OverDrive (https://github.com/yash-srivastava/Overdrive-release)
 * Commit: <sha>
 * Fayl: app/src/main/java/.../...
 * Litsenziya: MIT (THIRD_PARTY_NOTICES.md)
 * O‘zgarish: Kotlin -> Java 17, faqat DiLink 3 yo‘li.
 */
```

`THIRD_PARTY_NOTICES.md`:

- MIT to‘liq matni.
- BUSL-1.1 havolasi + yozma ruxsat sanasi/havolasi/qamrovi.
- Manba repo, commit va ko‘chirilgan fayllar jadvali.
- “Ruxsat doirasidan tashqaridagi kod olinmagan” degan ro‘yxat.

`docs/third-party/port-manifest.md`:

| Yangi fayl | Manba repo | Commit | Manba fayl | Litsenziya | Ko‘chirilgan blok | Tekshiruvchi |
| --- | --- | --- | --- | --- | --- | --- |

Qoida: manifestda qatori bo‘lmagan fayl commit qilinmaydi.

# 12. Tekshirish va qurilma sinovi

Har faza:

```sh
./android/gradlew -p android :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

- Lint’da yangi xato bo‘lmasligi; mavjud ogohlantirishlar soni o‘zgarmasligi.
- Unit testlar JVM’da; Android’ga bog‘liq testlar instrumentatsiyaga.
- Qurilmada: T-24, T-31, 2.2 (matnlari B-2 dan keyin), kerak bo‘lsa T-03, T-05, T-13, T-22.
- Natijalar `docs/knowledge/tests/` ga OKF formatida: frontmatter, muhit, qadamlar,
  kuzatilgan natija, xulosa, ochiq cheklovlar.
- Har fazadan keyin hisobot: ko‘chirilgan fayllar jadvali, o‘zgargan yo‘llar, testlar,
  qurilmada tasdiqlanmagan narsalar.

# 13. Versiya va commit tartibi

| Faza | Versiya | Commit | Darvoza |
| --- | --- | --- | --- |
| 0 | — | hujjat/toolchain | B-1…B-7 |
| A | 0.4.4 | bitta faza commit’i | build + lint + test + T-24/T-31 |
| B | 0.4.5 | bitta faza commit’i | build + lint + 6 JUnit + qurilma |
| C | 0.4.6 | bitta faza commit’i | probe hisoboti + qurilma |
| D | 0.4.7 | bitta faza commit’i | build + lint + MQTT/ABRP/Telegram testlari |
| E | — | hisobot commit’i | egasi tasdiqi |

Amaliy tartib: feature branch’da kod + test; qurilmada tasdiqlash; keyin `main` ga bitta
faza commit’i (versiya bump + OKF yozuvi bilan). Qurilmada tasdiqlanmagan faza “code complete,
device-unverified” deb belgilanadi va reliz deb e’lon qilinmaydi.

# 14. Risklar

| Risk | Ta’sir | Chora |
| --- | --- | --- |
| 0.4.3 yo‘qligi | butun reja to‘xtaydi | B-1; boshqa repo/branch yoki alohida faza |
| BUSL ruxsati tasdiqlanmasligi | kod ko‘chirish taqiqlanadi | B-4; faqat mustaqil qayta yozish |
| JDK/SDK yo‘qligi | build/test yo‘q | B-5 |
| DiLink fon cheklovi | xizmat o‘ladi | T-24, watchdog, BootReceiver, diagnostika |
| OEM getterlari yo‘q | C fazasi qisqaradi | probe; `—` va allowlist’ga qo‘shmaslik |
| 12V batareya | mashina o‘ladi | 5 daqiqalik off interval, Deep Sleep, wakelock yo‘q |
| SQLite yeyilishi | flash umri | partiyalash, WAL, indekslar, retention qarori |
| MQTT xavfsizligi | masofaviy boshqaruv | read-only default, TLS, allowlist, audit |
| Litsenziya ifloslanishi | huquqiy risk | manifest + sarlavha + notices |
| T-31/2.2 yo‘qligi | qabul mezoni noaniq | B-2 |
| `0xFFFFFF` birligi noaniq | noto‘g‘ri kWh | probe + test + sentinel rad |
| Location ruxsati yo‘q | location qismi ishlamaydi | dataSync fallback + diagnostika |

# 15. Ochiq savollar

1. 0.4.3 qayerda? Boshqa repo, branch yoki tag bormi?
2. `2026-12-05-*` reja hujjatlari qayerda?
3. byd-trip-stats va OverDrive qaysi commit’larda pin qilinadi?
4. BUSL ruxsatining aniq havolasi/sanasi/qamrovi qanday?
5. T-31 va 2.2 ning to‘liq matni qanday?
6. Baza uchun `SQLiteOpenHelper` (tavsiya) yoki Room?
7. `LauncherNotificationListener` 0.4.3 da bormi yoki A fazasida yaratiladi?
8. `BydSdkPolicy` va HMAC dizayni qayerda hujjatlashtirilgan?
9. Safar/zaryad yozuvlari uchun retention siyosati qanday?
10. “TLS standart bo‘yicha o‘chiq” — foydalanuvchi yoqishi kerakmi yoki majburiy TLS’mi?

# 16. Keyingi qadam

B-1 va B-2 bajarilmasa, kod yozilmaydi. Eng tez yo‘l:

1. 0.4.3 joylashuvini ko‘rsatish (yoki uni alohida topshiriq qilish).
2. Ikki reja hujjatini qaytarish.
3. Manba commit’larini va BUSL ruxsatini berish.
4. JDK 17 + Android SDK 35 ni o‘rnatish.
5. Shundan keyin A fazasini boshlash.

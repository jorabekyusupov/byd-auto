# BYD Launcher: kamchiliklarni bartaraf etish rejasi

Sana: 2026-12-05. Asos: `e5d64e1` (`0.4.2`, `versionCode 16`) bo‘yicha to‘liq kod ko‘rigi.
Har bir band kodning aniq joyiga, yechimga va qabul mezoniga bog‘langan.

Ustuvorlik tartibi:

1. Mashinaga yoziladigan buyruqlar xavfsizligi.
2. Ma’lumot to‘g‘riligi.
3. Barqarorlik va UX.
4. Texnik qarz.
5. Hujjatlar.

Har bir bosqich alohida versiya bo‘lib chiqadi va fizik Song Plus EV’da sinovdan o‘tadi.

## Holat

| Bosqich | Holat |
| --- | --- |
| 0 | **Bajarildi.** Asboblar o‘rnatildi; JUnit 4 + `org.json` test bog‘liqliklari qo‘shildi. |
| 1 | **Kodda bajarildi (`0.4.3`), fizik sinov ochiq (T-29, T-30).** Lint `0` xato, `24` unit test o‘tdi, native UI soxta bridge bilan brauzerda tekshirildi. 1.3 dagi `LocalSocket` + `SO_PEERCRED` varianti o‘rniga TCP + HMAC + `/proc/net/tcp` UID tekshiruvi tanlandi: u SELinux spike’isiz ishlaydi. «Ilova jarayoni o‘lsa daemon 60 s da yopiladi» bandi qilinmadi: token socket’ga chiqmaydi, shuning uchun ilovadan qolgan daemon tokensiz ishlatilmaydi. |
| 2–5 | Navbatda. |

## Egasining qarorlari (2026-12-05)

| # | Savol | Qaror |
| --- | --- | --- |
| Q-1 | Release imzosiga o‘tish | **Kerak emas.** Debug imzo qoladi, safar eksport/importi qilinmaydi. |
| Q-2 | Yandex plitalari | **Hozircha qoladi.** |
| Q-3 | Fonda safar yozish uchun foreground service | **Rozi.** |
| Q-4 | Boshqaruvlar qaysi holatda ishlaydi | **Har qanday holatda.** Iqlim, rekuperatsiya va zaryad chegarasi uchun park himoyasi (`gear == P && speed <= 0.5`) olib tashlanadi. Xavfsizlik endi «yozuv ko‘pi bilan bir marta» (1.1–1.2) va daemon allowlist’iga (1.3) tayanadi. |

## 0-bosqich: ish muhiti (bloklovchi)

Bu Mac’da hozir JDK va Android SDK yo‘q, shuning uchun APK yig‘ilmaydi va lint ishlamaydi.

- **0.1. Asboblarni o‘rnatish.** JDK 17 (masalan, `brew install --cask temurin@17`), `android-commandlinetools`, `platforms;android-35` va `build-tools;35.0.0`. `JAVA_HOME` va `ANDROID_HOME` sozlanadi.
  - Qabul mezoni: `./android/gradlew -p android :app:assembleDebug :app:lintDebug` o‘tadi.
- **0.2. Unit test infratuzilmasi.** `android/app/src/test/java` va JUnit 4 qo‘shiladi.
  - Mavjud test konstruktorlari (`TripStore()`, `BydSdk(..., ShellClient)`) ishga solinadi.
  - Qabul mezoni: `:app:testDebugUnitTest` CI’siz, lokal ravishda o‘tadi.

## 1-bosqich: yozish xavfsizligi (`0.4.3`)

### 1.1. Yozish buyrug‘i ko‘pi bilan bir marta yuboriladi

**Muammo.** [`BydSdk.call`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdk.java) (303–331-qatorlar) yozishni bir nechta yo‘l orqali qayta yuborishi mumkin:

- shell `ERROR` qaytarsa, direct `invoke()` chaqiriladi;
- direct `DENIED` bo‘lsa, yana shell chaqiriladi.

[`BydSdkDaemon.handle`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdkDaemon.java) (225–229-qatorlar) HAL’ning 4 soniyalik timeout’ini `ERROR` deb qaytaradi. Aslida bunday buyruq bajarilgan bo‘lishi mumkin.

**Yechim.**

- `write == true` bo‘lsa, buyruq faqat bitta transportga yuboriladi.
- Boshqa transportga faqat birinchisi buyruq **aniq bajarilmagan** holatni qaytarganda o‘tiladi. Bunday holatlar:
  - `SDK_MISSING`;
  - `METHOD_MISSING`;
  - Java qatlamidagi `DENIED`;
  - shell ulanmagan (so‘rov socket’ga yozilmagan).
- Yozuvdagi `ERROR` mijoz tomonda `OUTCOME_UNKNOWN` ga aylantiriladi. U boshqa yo‘lga o‘tkazilmaydi.
- `BydSdkWire` so‘roviga `write` bayrog‘i qo‘shiladi. Daemon yozuvda `TimeoutException` yoki chaqiruvdan keyingi xatoni `OUTCOME_UNKNOWN` deb qaytaradi.
- `hal call lane busy/stalled` holati (buyruq navbatga ham tushmagan) yangi `NOT_SENT` holatini beradi. Faqat shu holatda boshqa transport ruxsat etiladi.

**Testlar.** Soxta `ShellClient` bilan har bir holat uchun yozish chaqiruvlari sanaladi. Hech bir ssenariyda bitta `write()` dan bittadan ortiq HAL chaqiruvi chiqmasligi kerak.

### 1.2. Iqlim zaxira yozuvlari

**Muammo.** [`BydClimate`](../../android/app/src/main/java/uz/bydauto/launcher/BydClimate.java) ning `setWindLevel` (244–250), `setCycleMode` (277–283), `setDefrost` (299–312) va `setSync` (327–332) metodlari `UNCONFIRMED`, `ERROR` yoki `FAILED` dan keyin ikkinchi yozuvni yuboradi. Defrost uchinchi yozuv sifatida toggle `2` ni ham yuboradi.

**Yechim.**

- Generic `set(1000, featureId, v)` yo‘li va `VOICE_CONTROL` zaxirasi faqat asosiy setter `METHOD_MISSING` yoki `SDK_MISSING` qaytarganda ishlatiladi. Boshqacha aytganda, faqat shu firmware’da metod umuman yo‘q bo‘lsa.
- Toggle `2` yo‘li butunlay olib tashlanadi.
- Readback oynasi 1,25 s dan 3 s ga uzaytiriladi (12×250 ms).
- `UNCONFIRMED` dan keyin keyingi poll haqiqiy holatni UI’ga chiqaradi. Hech narsa qayta yuborilmaydi.

**Testlar.** Unit testlar:

- primary `ERROR` → zaxira yozuv yuborilmaydi;
- primary `METHOD_MISSING` → zaxira bir marta yuboriladi.

Qurilmada: `0.3.0` dagi 5 setter (`wind 1→2→1`, `foot→face→foot`, `internal→external→internal`, `defrost false→true→false`, `regen 2→1→2`) qayta tasdiqlanadi.

### 1.3. Daemon’ni himoyalash

**Muammo.** [`ShellTransport`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdk.java) (651, 766–771, 968–996-qatorlar) va daemon (123, 178–206-qatorlar) quyidagi sabablarga ko‘ra himoyasiz:

- portlar qat’iy belgilangan (19979–19981);
- token birinchi `hello` da ochiq matn sifatida yuboriladi;
- mijoz server haqiqiy daemon ekanini tekshirmaydi;
- daemon istalgan klass va metodni chaqiradi.

**Yechim.**

1. **O‘zaro autentifikatsiya.** Token tarmoqqa umuman chiqmaydi. Mijoz `nonceC` yuboradi. Daemon `nonceD` va `HMAC-SHA256(token, "srv"‖nonceC‖nonceD)` bilan javob beradi. Mijoz buni tekshirib, `HMAC(token, "cli"‖nonceD‖nonceC)` yuboradi. Natijada soxta server hech narsa olmaydi, haqiqiy server esa faqat token egasini qabul qiladi.
2. **Chaqiruvchi UID’ni tekshirish.**
   - Avval qurilmada spike: `untrusted_app` → `shell` `LocalSocket` (abstract namespace) ulanishiga SELinux ruxsat beradimi?
   - Ruxsat bersa: `LocalServerSocket` va `getPeerCredentials().getUid()` ilova UID’iga teng bo‘lishi kerak. UID launch argumentida beriladi.
   - Ruxsat bermasa: TCP qoladi, daemon `/proc/net/tcp` dan mijoz portining UID’ini tekshiradi.
3. **Allowlist.**
   - Faqat ma’lum BYD qurilma klasslari ruxsat etiladi.
   - O‘qishlar uchun `get*` / `is*` metodlari.
   - Yozuvlar uchun aniq ro‘yxat: argument turlari va diapazonlari bilan taxminan 12 ta setter.
   - Argument turi faqat primitivlar va `String` bo‘lishi mumkin; `BydSdkWire.decodeTypes` dagi erkin `Class.forName` olib tashlanadi.
   - Ro‘yxatda yo‘q chaqiruv → `DENIED`.
4. **Hayot sikli.** Ilova UID jarayoni yo‘q bo‘lsa, daemon 60 s ichida o‘zini yopadi. Hozir 600 s kutish bor.

**Testlar.**

- Unit: HMAC handshake, allowlist va `decodeTypes` ning noma’lum turni rad etishi.
- Qurilma (T-29): ikkinchi sinov ilovasi port yoki token bilan chaqiruv qila olmasligi tasdiqlanadi.

### 1.4. Park himoyasini olib tashlash va zaryad switch’ini tasdiqlash (Q-4)

**Muammo.** [`BydVehicleControl`](../../android/app/src/main/java/uz/bydauto/launcher/BydVehicleControl.java) (94–137-qatorlar) rekuperatsiya va zaryad chegarasini faqat P holatida yozadi. `setChargeStopSwitchState` natijasi e’tiborsiz qoldiriladi.

**Yechim.**

- `isSafelyParked()` tekshiruvi va `PARK_REQUIRED` natijasi olib tashlanadi. UI’dagi «P holatiga o‘ting» bloklari ham olib tashlanadi.
- Switch yozuvi `confirm` bilan tasdiqlanadi. Tasdiqlanmasa, sig‘im yozilmaydi va `UNCONFIRMED` qaytadi.

### 1.5. Tugmalar qotib qolmasligi

**Muammo.** [`VehicleTelemetry`](../../android/app/src/main/java/uz/bydauto/launcher/VehicleTelemetry.java) (128–160-qatorlar) da `command.apply` istisno tashlasa, `*CommandPending` tozalanmaydi. JS tomonda timeout yo‘q ([`launcher.js`](../../prototypes/launcher/launcher.js), 781–815-qatorlar).

**Yechim.**

- Java: worker ichida `try/catch(Throwable)` → `FAILED`, `main.post` esa `finally` da.
- JS: `sendClimateCommand` va `sendVehicleCommand` ga 20 s watchdog. Muddat o‘tsa, «Javob kelmadi», qulf ochiladi va `refresh*()` chaqiriladi.

### 1.6. JS ishga tushishining mustahkamligi

**Muammo.** [`launcher.js`](../../prototypes/launcher/launcher.js) dagi 2070/2090-qatorlardagi top-level `refresh*()` va `JSON.parse` xato bersa, qolgan init kodi umuman bajarilmaydi.

**Yechim.**

- Har bir modul initi `safeInit(name, fn)` ichiga olinadi: `try/catch`, xato konsolga va diagnostika paneliga chiqadi.
- Bridge’dan keladigan JSON `parseBridge()` orqali o‘qiladi. Noto‘g‘ri paket → oxirgi to‘g‘ri holat qoladi.

### 1.7. ADB diagnostikasi (Q-1: release imzo kerak emas)

**Muammo.** [`LoopbackAdb`](../../android/app/src/main/java/uz/bydauto/launcher/LoopbackAdb.java) (108-qator) autentifikatsiyasiz CNXN javobini ham `CONNECTED` deb oladi.

**Yechim.**

- `CONNECTED_NO_AUTH` holati qo‘shiladi. Diagnostikada «ADB 5555 autentifikatsiyasiz ochiq» ogohlantirishi chiqadi.
- O‘lik `AUTH_DISABLED` olib tashlanadi.
- Debug build va WebView debugging egasining qaroriga ko‘ra qoladi.

## 2-bosqich: ma’lumot to‘g‘riligi (`0.4.4`)

### 2.1. TripStore mantig‘i

**Muammo.** [`TripStore`](../../android/app/src/main/java/uz/bydauto/launcher/TripStore.java) da:

- `activeTrip*`, `lastSocPct` va `lastChargingActive` saqlanmaydi (260–277-qatorlar);
- ODO `0` qabul qilinadi (67-qator);
- ODO kamayishi yoki sakrashi tekshirilmaydi.

**Yechim.**

- Holat `state_v2` ga ko‘chiriladi: davom etayotgan safar, `lastSocPct`, `lastChargingActive` va `lastOdoKm` saqlanadi. `state_v1` dan migratsiya qilinadi.
- ODO filtri:
  - `> 0` bo‘lishi kerak;
  - oldingisidan 0,05 km dan ko‘p kamaymasligi kerak;
  - o‘sish `250 km/soat × Δt + 1 km` dan oshmasligi kerak.
  - Bu shartlarga mos kelmagan namuna e’tiborsiz qoldiriladi va diagnostika hisoblagichiga yoziladi.
- [`BydTelemetry`](../../android/app/src/main/java/uz/bydauto/launcher/BydTelemetry.java) da ODO uchun `allowZero` olib tashlanadi. [`TelemetryReading.put`](../../android/app/src/main/java/uz/bydauto/launcher/TelemetryReading.java) dagi 23-qator: ODO uchun 0 = ma’lumot yo‘q.
- 100% hodisasi: qayta ishga tushirishdan keyin ham dublikat chiqmasligi uchun `lastSocPct` saqlanadi.

**Testlar.** Unit testlar quyidagi ssenariylarni qamrashi kerak:

- oddiy safar;
- safar o‘rtasida jarayon o‘lishi;
- ODO `0`;
- ODO kamayishi;
- 100% da qayta ishga tushirish;
- Trip 1/2 reset;
- `v1` → `v2` migratsiyasi.

### 2.2. Fonda safar yozish

**Muammo.** Launcher yashirin bo‘lganda polling to‘xtaydi ([`VehicleTelemetry`](../../android/app/src/main/java/uz/bydauto/launcher/VehicleTelemetry.java), 92–98, 164-qatorlar). Yandex Navi yoki DiAuto ochiq paytdagi safarlar yo‘qoladi.

**Yechim.**

- `TripRecorderService` qo‘shiladi: foreground service, `FOREGROUND_SERVICE` ruxsati, past ustuvorlikli bildirishnoma.
- Service har 10 s da faqat ODO, SOC, energiya, gear, tezlik va zaryad holatini o‘qiydi.
- `TripStore` jarayon bo‘yicha yagona nusxaga (singleton) aylantiriladi. UI va service bir obyektdan foydalanadi.
- Service `MainActivity` dan va `BOOT_COMPLETED` da ishga tushadi (D-015, T-24 bilan bog‘liq).

**Testlar.** Qurilmada (T-31): Yandex Navigator oldinda turgan holatda kamida 2 km yurish. Safar jurnalga yoziladi va ODO bilan mos keladi.

### 2.3. Kichik to‘g‘rilik xatolari

- **Trip reset poygasi.** [`VehicleTelemetry`](../../android/app/src/main/java/uz/bydauto/launcher/VehicleTelemetry.java) (76–84, 174–180-qatorlar) da `tripsSnapshot` endi main thread’da `tripStore.snapshotJson()` dan olinadi, ushlab qolingan eski qiymatdan emas.
- **Trip reset tasdig‘i.** [`launcher.js`](../../prototypes/launcher/launcher.js) (2154–2171-qatorlar): «Nolga» ikki bosqichli bo‘ladi. Birinchi bosishda «Tasdiqlash (3 s)» chiqadi.
- **Sentinellar.** Yagona `BydValues` yordamchisi yaratiladi (`readInt`, `readDouble`, sentinellar `65535`, `1048575`, `104857.5`). `BydClimate`, `BydVehicleControl`, `BydVehicleStatus` va `BydTelemetry` shundan foydalanadi.
- **Probe manbasi.** [`BydSdkProbe`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdkProbe.java) (166-qator): `getChargeStopCapacityState` Charging qurilmasidan o‘qiladi.
- **ClassLoader.** `resolveAcFeatureId` va `resolveRegenCodes` `BydSdk.loadClass` orqali ishlaydi. Faqat SDK’dan topilgan kodlar keshlanadi, `1/2` zaxirasi keshlanmaydi.
- **LocationBridge.** [`LocationBridge`](../../android/app/src/main/java/uz/bydauto/launcher/LocationBridge.java) (47–58-qatorlar):
  - provayder keyin yoqilsa ham obuna bo‘linadi (`PROVIDERS_CHANGED_ACTION`);
  - 2 daqiqadan eski `lastKnown` qiymati `hasFix:false, stale:true` deb belgilanadi.

## 3-bosqich: barqarorlik va UX (`0.4.5`)

### 3.1. Daemon qayta ulanishi UI’ni to‘xtatmasligi

**Muammo.** [`ensureLocked()`](../../android/app/src/main/java/uz/bydauto/launcher/BydSdk.java) (759–795-qatorlar) transport va `devices` lock’larini ushlab turgan holda ADB va dex nusxalashni bajaradi (bir urinishga 3×20 ta ulanish).

**Yechim.**

- Ulanish alohida `connector` thread’ida bajariladi. Ulanmagan paytdagi chaqiruv darhol `null` qaytaradi (direct yo‘li ishlayveradi).
- `device()` ichidagi `synchronized (devices)` faqat kesh yozuvini qamraydi.
- `ShellTransport` alohida fayl bo‘ladi (4.2 ga qarang).

### 3.2. Media

- **Play/pause.** Listener bo‘lmaganda faqat bitta yo‘l ishlatiladi: Yandex’ga targetli `MEDIA_BUTTON`. `AudioManager` faqat broadcast muvaffaqiyatsiz bo‘lsa ([`MediaBridge`](../../android/app/src/main/java/uz/bydauto/launcher/MediaBridge.java), 319–380-qatorlar).
- **MediaBrowser.** Ijro boshlangach yoki timeout bo‘lgach uziladi (160–193-qatorlar).
- **Seek va muqova.**
  - Slayder surilayotganda poll uning qiymatini yangilamaydi ([`launcher.js`](../../prototypes/launcher/launcher.js), 1872–1882-qatorlar).
  - Muqova faqat trek o‘zgarganda `artId` bo‘yicha yuboriladi va alohida `mediaArt()` metodidan olinadi. Hozir har soniyada base64 uzatiladi.
- **Taymerlar.** Media tugmasi bosilganda qo‘yilgan 4 ta timeout bitta, bekor qilinadigan taymerga almashtiriladi (1087–1096-qatorlar).

### 3.3. Jonli xarita (`launcher.js` 833–941, 1173–1179, 1419, 1493–1498, 1942)

- **Plita xatosi.** `onerror` bo‘lsa, kechikish 2 → 4 → 8 → 30 s bilan qayta so‘raladi. Hammasi muvaffaqiyatsiz bo‘lsa, «Xarita oflayn» belgisi chiqadi.
- **Namunaviy xarita.** Native rejimda namunaviy atlas va soxta marshrut yashiriladi. Oflayn Toshkent zaxirasi faqat aniq «oflayn» belgi bilan ko‘rsatiladi.
- **Soxta marshrut.** Native rejimda burilish kartasi va «Ekopark» ovozli buyrug‘i namunaviy marshrut yozmaydi. Buning o‘rniga Yandex Navigator’ni manzil bilan ochadi.
- **Pan/zoom.**
  - Pan dunyo koordinatalarida saqlanadi va zoom’da qayta masshtablanadi.
  - `following=false` bo‘lsa, ko‘rinish mashinaga bog‘lanmaydi.
  - Bosish va surish 8 px chegara bilan ajratiladi.
- **Kenglik chegarasi.** EPSG:3395 uchun 85.0840° ishlatiladi. Toshkent uchun ta’siri yo‘q, lekin formula to‘g‘ri bo‘ladi.

### 3.4. WebView 74 CSS (`launcher.css`)

- `.vehicle-live-panel` flex `gap` zaxirasiga qo‘shiladi. 720 px dagi `.pm25-advisory` uchun vertikal oraliq qo‘yiladi (1619–1624, 1834, 1887–1905-qatorlar).
- `:focus-visible` qoidalari alohida yoziladi va `:focus` zaxirasi qo‘shiladi. Hozir Chrome 74 butun selektor ro‘yxatini tashlab yuboradi (108, 1107, 1202-qatorlar).
- `.installed-app-chip` dagi aniqlanmagan `--r-sm` va `--control-hover` tuzatiladi. `background: var(--control)` (uzunlik qiymati) rangga almashtiriladi (1679–1692-qatorlar).

### 3.5. Mac prototip serveri (`server.mjs`, `assistant.js`)

- `Content-Length` oldindan tekshiriladi. Limitdan oshsa, `req.destroy()` chaqiriladi va 413 qaytadi.
- Vosk va espeak uchun bir vaqtda bitta jarayonga ruxsat beriladi (navbat).
- Upstream 4xx xatosi «Model yoki so‘rov noto‘g‘ri: …» deb ko‘rsatiladi va 502 bilan aralashtirilmaydi.
- `deepseek-flash` va `deepseek-v4-pro` model ID’lari amaldagi DeepSeek hujjatlari bilan solishtiriladi.
- `Blob.arrayBuffer()` uchun `FileReader` zaxirasi qo‘shiladi. APK ichida `/api/assistant` chaqirilmaydi.

## 4-bosqich: texnik qarz (`0.5.0` bilan birga)

- **4.1. O‘lik kodni olib tashlash.**
  - `LoopbackAdb.Status.AUTH_DISABLED` (1.7 da almashtiriladi);
  - 3 va 4 argumentli `DeviceDiagnostics.withTelemetry` overload’lari;
  - `TripStore.lastFullChargeAt()` (2.1 da ishlatilmasa).
- **4.2. `BydSdk.java` ni bo‘lish** (hozir 1039 qator).
  - Alohida fayllarga: `ShellTransport`, `BydPermissionContext`, `DaemonDexStager` (dex ajratish va `/data/local/tmp` ga nusxalash).
  - `BydSdk` faqat facade va transport tanlovi bo‘lib qoladi.
- **4.3. Takrorlanishni yo‘qotish.**
  - `YANDEX_MUSIC` va `DIAUTO` paket nomlari faqat `AppCatalog` da qoladi;
  - `resolveAcFeatureId` `resolveFeatureId` ga birlashtiriladi;
  - `readInt` va `confirm` `BydValues` va yangi `BydWrite` yordamchisiga ko‘chiriladi.
- **4.4. Test qamrovi.**
  - Unit testlar:
    - `TripStore`;
    - `isParkState`;
    - `RegenCodes.decode`;
    - `resolveTemperatureUnit`;
    - `BydSdkWire` round-trip;
    - `buildLaunchCommand` va `buildCopyDexCommand` quoting;
    - yozish sanog‘i (1.1);
    - daemon allowlist (1.3).
  - JS uchun Node’dagi kichik testlar: EPSG:3395 proyeksiyasi va son formatlash.

## 5-bosqich: hujjatlar

- [android/README.md](../../android/README.md) haqiqiy holatga keltiriladi:
  - versiya;
  - jonli xarita va musiqa;
  - daemon xavfsizlik modeli.
- `0.4.2` uchun OKF yozuvlari:
  - [log.md](../knowledge/log.md);
  - [device-results.md](../knowledge/tests/device-results.md);
  - [launcher-telemetry.md](../knowledge/tests/launcher-telemetry.md) — CartoDB → Yandex;
  - [components/launcher.md](../knowledge/components/launcher.md).
- Yangi qarorlar:
  - D-029: yozuv ko‘pi bilan bir marta, zaxira yo‘l faqat «bajarilmagan» holatda;
  - D-030: daemon autentifikatsiyasi va allowlist;
  - D-031: fonda safar yozish.
- Yangi qabul sinovlari:
  - T-29: daemon’ga begona ilova kira olmasligi;
  - T-30: timeout’da yozuv qayta yuborilmasligi;
  - T-31: fonda safar yozish.

## Qurilmada tekshirish (har bir versiyadan keyin)

1. Ilova yiqilmaydi (`FATAL EXCEPTION: 0`) va JS xato chiqmaydi (`cdpExceptions: []`).
2. 5 ta tasdiqlangan setter readback bilan ishlaydi. Yozish jurnalida har bir bosishga bitta HAL chaqiruvi to‘g‘ri keladi.
3. Daemon:
   - ilova qayta ishga tushganda ham qayta ulanadi;
   - begona `nc 127.0.0.1 19979` urinishi rad etiladi;
   - ADB yo‘q holatda UI qotmaydi.
4. Safarlar:
   - Navigator oldinda turgan yurish yoziladi;
   - `am force-stop` dan keyin davom etayotgan safar tiklanadi;
   - 100% hodisasi dublikatsiz yoziladi.
5. Xarita:
   - internet yo‘q → «oflayn» belgisi chiqadi;
   - internet qaytadi → plitalar o‘zi yuklanadi.
   - Media: listener ruxsati bor va yo‘q holatlarda play/pause.

## Bosqichlar ketma-ketligi va hajmi

| Bosqich | Versiya | Bog‘liqlik | Taxminiy hajm |
| --- | --- | --- | --- |
| 0 | — | — | **Bajarildi:** `openjdk@17`, `android-commandlinetools`, platform 35, build-tools 35.0.0; `0.4.2` yig‘ildi va lint o‘tdi |
| 1 | `0.4.3` | 0 | Eng katta: `BydSdk`, daemon, `BydClimate`, `BydVehicleControl`, JS watchdog |
| 2 | `0.4.4` | 1 (yagona `BydValues`, test infratuzilmasi) | `TripStore` v2, foreground service |
| 3 | `0.4.5` | 1 | Media, xarita, CSS, server |
| 4 | `0.5.0` | 1–3 | Refaktor va testlar |
| 5 | har bosqichda | — | Hujjatlar |

1.1, 1.2 va 1.3 bitta fayl guruhini (`BydSdk`, `BydSdkDaemon`, `BydSdkWire`, `BydClimate`) o‘zgartiradi. Shu sabab ular ketma-ket bajariladi.

3-bosqichdagi JS/CSS (3.3–3.5) va media (3.2) qismlari Java yozish qatlamiga tegmaydi. Ular 1-bosqich bilan parallel qilinishi mumkin.

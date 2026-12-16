# byd-trip-stats manba kodi tahlili (dastur-two.zip)

Sana: 2026-12-06. Manba: `dastur-two.zip` → `com.byd.tripstats`, 343 Kotlin/Java fayl, ~75 ming qator.
Usul: 4 ta parallel, faqat o‘qishga ruxsat berilgan tahlil (hech narsa build qilinmagan va ishga tushirilmagan) + bizning kod bilan solishtirish.

> **Litsenziya: BUSL-1.1** (source-available, open source emas). Zip ichida `LICENSE` fayli yo‘q, ruxsat shartlari noma’lum.
> Bu hujjatda faqat mexanizmlar, konstantalar va saboqlar bor. Kod ko‘chirilmagan va muallif ruxsatisiz ko‘chirilmaydi.

> **Muhim bo‘shliq.** DiLink-3 uchun eng qimmatli qismlar shaxsiy, `.gitignore`dagi `com.byd.tripstats.runtime.RuntimeExtensionHooks` modulida va zip ichida **yo‘q**:
> - ko‘pchilik device klass nomlari va getter nomlari (`s02–s20`, `m01–m54` kalitlari);
> - feature ID’lar (`l01–l06`, `i01–i11`);
> - supervisor skripti, `app_process` buyrug‘i;
> - ACC whitelist, MCU keepalive.
> Ruxsat olinsa ham, bu qismlar uchun muallifdan alohida manba kerak bo‘ladi.

## 1. Fon xizmati, boot va watchdog (G-0 rejasi uchun)

### Ular nima qiladi

| Qism | Mexanizm | Fayl |
| --- | --- | --- |
| Service | `foregroundServiceType="dataSync\|location"` + **haqiqiy** `LocationManager` obunasi (GPS/NETWORK/PASSIVE, 30 s) → oom_adj 200 o‘rniga 125. `IMPORTANCE_LOW`, `START_STICKY`, `stopWithTask=false` | `service/VehicleTelemetryService.kt:66-74, 301-310, 458-474` |
| Interval | Yoniq 1 s · DC > 23 kW 1 s · AC 30 s · 60 s ichida SDK hodisasi 5 s · Always On 30 s · o‘chiq 5 daqiqa. Getter’lar tier bo‘yicha: har chaqiruv / har 5-chi / har 30-chi | `VTS:532-551`, `BydVehicleDataSource.kt:2468-2545` |
| Getter himoyasi | BYD getter’lari 4 s timeout’li bitta worker’da. Osilgan chaqiruv qayta yuborilmaydi (engine off→on’dan keyin getter abadiy bloklanishi mumkin) | `VTS:100-128, 165-178` |
| Uyquni aniqlash | Tick 2 × interval’dan kech kelsa log; 60 s’dan oshsa majburiy yangilash | `VTS:557-563` |
| Event kanali qotishi | GPS > 2 km/soat bo‘lsa-yu, 8 s SDK callback kelmasa, barcha listener’lar qayta ro‘yxatdan o‘tkaziladi (≤ 1 marta / 30 s). Startdan 12 s va 35 s keyin ham, o‘ldirilgan eski jarayonning listener’lari qotirib qo‘ymasligi uchun | `VTS:523-531`, `BVDS:2298-2304, 6291-6328` |
| Self-stop | (o‘chiq va zaryadsiz) yoki (SDK 10 daqiqa jim va zaryadsiz) 5 daqiqa davom etsa: Deep Sleep → idle bayrog‘i, barcha restarter’lar bekor, `stopSelf` | `VTS:646-720` |
| Boot | BOOT_COMPLETED, LOCKED_BOOT_COMPLETED, MY_PACKAGE_REPLACED, USER_UNLOCKED, `com.byd.action.ACC_ON/ACC_OFF/IGN_ON`, `com.byd.accmode.ACC_MODE_CHANGED`. USER_UNLOCKED’gacha kutiladi (CE xotira). Off-hodisalari service’ni ishga tushirmaydi | `receiver/BootReceiver.kt:47-202` |
| Restarter’lar | WorkManager 15 daqiqa + JobScheduler 15 daqiqa + `setExactAndAllowWhileIdle` alarm’lari (crash 5 s, onDestroy 8 s, boot 15/45/120 s). Hammasi idle bayrog‘i bilan cheklangan | `SWW`, `SRJ`, `SRR`, `APP:270-301` |
| Wake lock | Doimiy `PARTIAL_WAKE_LOCK` va `WifiLock` (timeout’siz). Doze whitelist ishlatilmaydi | `VTS:780-799` |

### Bizga eng muhim 4 ta topilma

1. **QuickBoot (DiLink-3).** Mashina o‘chiq paytda yuklanganda (jumladan BYD bulutining kunlik `reboot,bydcloud`i) `sys.quickboot.enable=1` bo‘ladi:
   - `BOOT_COMPLETED` faqat qattiq kodlangan ro‘yxatdagi ilovalarga yetadi;
   - **barcha app alarm’lari tashlanadi** («armed 5×, fired 0×»).
   Yechim: BYD broadcast va alarm’larni to‘sadi, lekin **service bind**’ni to‘smaydi. Android har boot’da ruxsat berilgan `NotificationListenerService`ni bind qiladi va jarayon ko‘tariladi (48 s, switch-off sweep’dan keyin ~11 s).
   Ruxsat: `cmd notification allow_listener <component>`.
   **Bizda `LauncherNotificationListener` allaqachon bor va ruxsatli**, demak bu yo‘l bizga deyarli tekin. Mashinada tasdiqlanishi kerak.
2. **BYD «Disable Autostart»** (`com.byd.appstartmanagement`):
   - aslida BOOT_COMPLETED receiver’ini `setComponentEnabledSetting` bilan o‘chiradi;
   - **har o‘rnatish va yangilanishda ilova qayta «bloklangan» holatga tushadi**, shuning uchun foydalanuvchiga eslatma kerak.
3. **`POWER_CONNECTED/DISCONNECTED` traksion zaryadni bildirmaydi**, faqat bosh blokning 12 V/USB quvvatini. Mashina o‘chiq paytdagi zaryad boshlanishi signal bermaydi.
4. **MCU Wi-Fi’ni ACC_OFF’dan ~15 daqiqa keyin uzadi.** Parkda LAN MQTT va Wi-Fi ADB o‘ladi. Ularning MCU keepalive’i shaxsiy modulda; faqat zaryad paytida yuboriladi.

### Biz takrorlamaydigan narsalar

- Daemon socket’i `127.0.0.1:28200` **autentifikatsiyasiz**. Bizda HMAC bor, o‘sha saqlanadi.
- Doimiy timeout’siz wake lock (T-24 qoidasiga zid; 12 V xavfi). Ularning FAQ’dagi «12 V ga ta’siri yo‘q» degan da’vosi kod izohlariga zid.
- `exported=true` service, ruxsatsiz.
- `/data/local/tmp` reboot’da tozalanadi. Bizning `TMP_DEX_DIR` ham shu yerda, shuning uchun daemon’ni har boot’dan keyin qayta joylash kerak.

## 2. BYD SDK inventari: bizda yo‘q o‘qishlar

Ular **hech qanday setter chaqirmaydi** (faqat `get`, `registerListener`). Yozish bo‘yicha biz ulardan oldindamiz.
Probe esa getter’lar orasiga aralashgan buyruqlarni ataylab chaqirmaydi: `setAllStatus`, `wakeUpMcu`, `dspReset`, `padReset`, `setBCMPowerOnLevel`, `StartOTA`, `syncMcuState`, `restoreCarDefaultValue`, `learningEPB`. Eski versiyada bular DiLink-5’ni boot-loop’ga tushirgan. Bizning `BydSdkProbe` va `BydSdkPolicy.isGetter` ham shunday himoyaga ega bo‘lishi kerak.

### Ochiq manbada aniq ko‘rsatilgan feature ID’lar (Statistic device)

| Nom | ID | Dekodlash | Bizda |
| --- | --- | --- | --- |
| Hujayra harorati min | `0x44700010` | **raw − 40 °C**. Yaroqli raw 0..120; rad: 0, 195, 65535, −60, −10011, Int.MIN | Yo‘q |
| Hujayra harorati max | `0x44700020` | Xuddi shunday (Seal Excellence’da «noto‘g‘ri belgilangan» deb qayd etilgan) | Yo‘q |
| Hujayra harorati o‘rtacha | `0x44700038` | Xuddi shunday | Yo‘q |
| Tortish quvvati (engine) | `0x14400020` | `intValue` kW, −300..600 | Yo‘q |
| Old motor RPM | `0x44100008` | `abs(intValue)`, 0..30000; sentinel 8191/16383/32767/65535 | Yo‘q |
| Orqa motor RPM | `0x25100008` | Faqat event orqali, HAL ~1/s | Yo‘q |

Engine/speed event’lari DiLink-3’da **oddiy ilovaga yetkazilmaydi**, faqat uid 2000 daemon’ga yetadi. Bizning daemon’imiz bu shartga mos keladi.

### Nomlari yashirin, lekin ma’nosi ma’lum o‘qishlar (BydSdkProbe bilan qidiriladi)

| Device | Ma’lumot | Dekodlash/gotcha |
| --- | --- | --- |
| Charging | Bir zumlik zaryad quvvati (izohda `getChargingPower()`), DC’ni ham ko‘radi | 0,1..500 kW, gear D/R’da emas. DM-i/DiLink-5’da ulagichsiz **359,4** |
| Charging | `getChargingCapacity` (sessiya kWh) + `onChargingCapacityChanged` | Sur’atdan quvvat: median + EMA 0,7/0,3 |
| Charging | `getChargingCapState()` → int[] | — |
| Battery/BMS | HV kuchlanish, 12 V, hujayra kuchlanishi min/max (V), batareya paketi harorati | Paket harorati sovitishda hujayralardan bir necha °C past; ko‘rsatishda ishlatilmaydi |
| Statistic | Hujayra kuchlanishlari | **mV / 1000**, raw 1000..8000 |
| Statistic | Batareya toki | **raw / 100 A** |
| Statistic | Mavjud quvvat (availPower) | **raw / 10 kW** |
| Statistic | BMS SOC | Butun yoki o‘ndan bir; panel SOC’ga yaqinrog‘i tanlanadi; > 1 punkt sakrash bir namuna ushlab turiladi |
| Power | Quvvat holati (0..2) | **Car-on uchun asosiy manba**. Tartib: power state → MCU status → bodywork powerLevel |
| Energy | `getEnergyState()` | 1 AWD, 2 FWD, 3 RWD, 4/5/6 + regen. Callback’dan tashqarida 0 qaytaradi |
| Speed | Gaz va tormoz pedali chuqurligi (`getAccelerateDeepness` / `getBrakeDeepness`) | Shkala noma’lum |
| Gearbox | Tormoz pedali holati, `getGearboxState` | P + tezlik > 5 km/soat → D deb hisoblanadi |
| Instrument | Oxirgi 50 km sarfi, o‘rtacha tezlik, joriy safar km/vaqt, xavfsizlik kamari | — |
| Tyre | Shina harorati; `onTyreBatteryValueChanged` **aslida harorat °C** | −1,0 = qo‘llab-quvvatlanmaydi |
| Tyre | Bosim holati 0 normal / 1 yuqori / 2 past | 0 qiymat → oxirgi o‘qish saqlanadi (TPMS ACC’da uxlaydi) |
| Bodywork | `batteryPowerValue` = **12 V × 10**, 90..180; qulf holati; VIN; yuvish suyuqligi | Eshik maydonlari 1..6, area 0 yo‘q |
| Sensor | Salon harorati (−30..80), HV V/I, aux 12 V | `batteryTemp` sovitish datchigidek ishlaydi, e’tiborsiz |
| AC | Kompressor rejimi, PTC isitish holati | HVAC yuklamasini 0–5 kW baholashga |
| Light | Burilish signallari | — |
| Location | BYD GPS: balandlik, sun’iy yo‘ldoshlar, yo‘nalish | 10 s’dan eski GPS tezligi tashlanadi |

### Umumiy sentinellar (BydValues yordamchisi uchun, tuzatish-rejasi 2.3)

- `BYDAutoEventValue` no-data ≤ −999 000 000;
- `INVALID_VALUE` −2147482645, `COMMAND_FAILED` −2147482648, BMS −10011;
- harorat 195 va −60;
- RPM 8191/16383/32767/65535;
- discharge `0xFFFFFF` (16 777 215) va uning ×0,1 shakli;
- yoqilg‘i/probeg `0xFFFFF`, yoqilg‘i 255/0x7FE;
- getter ichida `NullPointerException` = shu firmware’da ma’lumot yo‘q;
- foizlar butun, o‘ndan bir yoki yuzdan bir bo‘lishi mumkin; panel SOC’ga yaqinrog‘i tanlanadi.

**Haroratlar uchun saboq:** batareya haroratlari avval 3 ga yoki 10 ga bo‘lingan, bu xato edi. To‘g‘ri dekodlash **raw − 40**.

### CarConfig

Song Plus EV aynan yo‘q. Eng yaqini Sealion 6 EV Standard **71,8 kWh** va Extended 87,04 kWh (`CarConfig.kt:744, 759`). Bizning nominal sig‘im qiymatimiz qurilmadagi `getBatteryCapacity` (126 Ah) bilan solishtiriladi.

## 3. Safar va zaryad algoritmlari (TripStore v2 uchun)

Bizdagi `TripStore` bilan farqlar:

| Soha | Bizda | Ularda |
| --- | --- | --- |
| Saqlash | SharedPreferences, faqat yakuniy safarlar | Room: har bir nuqta (`trip_data_points`, ~30 ustun + `rawJson`), qayta ishga tushganda hamma akkumulyator tiklanadi |
| Energiya | total kWh end − start | Har tick’dagi **NET** discharge delta (regen manfiy); off→on’dagi reset sakrashi tashlanadi; tick’da ±50 kWh’dan katta = xato; `0xFFFFFF` rad; natija > 2 × paket bo‘lsa quvvat integrali |
| Masofa | 0,1 km ODO diff | ODO delta va tezlik integralining kattasi; **0 → haqiqiy ODO sakrashi harakat emas** (ghost safarlar) |
| Boshlanish | — | (car on yoki drivetrain alive) + D/R + (tezlik > 2 yoki ODO ≥ 0,01 km); qo‘lda to‘xtatgandan keyin 60 s avtostart yo‘q |
| Tugash | — | car-off timeout 3 daqiqa (standart); 8 daqiqa jimlik watchdog’i; uzoq uzilishda safar bo‘linadi; tugash vaqti = car-off + timeout |
| 100% zaryad | Bitta SOC namunasi | ≥ 90% da **4 daqiqalik settle**; panel SOC afzal; BMS dam olgandan keyin 1–2% ko‘tariladi. «Oxirgi to‘liq zaryad» maydoni yo‘q: `max(endTime where socEnd ≥ X)` |
| Uyquda zaryad | Yo‘q | Uyg‘onishda SOC delta bo‘yicha rekonstruksiya (pastdagi guard’lar bilan) |

**Zaryad sessiyasi konstantalari:**

| Konstanta | Qiymat |
| --- | --- |
| Pauza ushlab turish (DiLink-3) | 3 daqiqa. Yoqish yoki qulfni ochish AC zaryadini 10–30 s to‘xtatadi |
| «Flap» chegarasi | < 90 s **va** SOC o‘sishi < 0,05 **va** < 0,05 kWh. DC handshake 5–60 kW cho‘qqi berishi mumkin |
| `energyReceived` integrali | Faqat 1,01–1,5 × paket o‘sishi oralig‘ida saqlanadi; 2 daqiqadan uzun uzilishlar integrallanmaydi |
| Rekonstruksiya minimumi | ≥ 1 punkt va ≥ 0,3 kWh |
| BMS rest-rebound | < 3 punkt va panel o‘zgarmagan bo‘lsa — rad |
| Imkonsizlik guard’i | > 400 kW talab qilsa; BMS < 0,5 va panel ≥ 2 bo‘lsa; BMS–panel farqi > 20 bo‘lsa — rad |
| Dublikat guard’i | 5 daqiqa. Rebase’dan keyin ≥ 4 punkt o‘sish talab qilinadi |
| Baseline | Faqat mashina yoniq paytda `commit()` bilan yoziladi. Off-paketlar uni hech qachon qayta yozmaydi |

**Ularda ham bor xatolar:**
- `trip_data_points.tripId/timestamp` va `trips.isActive` ustunlarida indeks yo‘q;
- thinning testi kod bilan mos kelmaydi.

## 4. Eksport (MQTT/HA, ABRP, Telegram, veb-kompanyon)

**Olinadigan yaxshi g‘oyalar:**
- fingerprint asosidagi, retained HA discovery; HA birth xabarida va kuniga bir marta qayta yuboriladi;
- Last-Will `offline` + har 30 s `online`;
- payload’da faqat o‘qilgan qiymatlar, metrik birliklarda;
- hodisalar navbatdan faqat broker tasdiqlagach o‘chiriladi (≤ 20 ta, backoff 5→60 s, `commit()`);
- Telegram outbox: 1/5/20 daqiqada qayta urinish, 24 soatdan eskisi tashlanadi, oxirgi 10 kalit bo‘yicha dublikat tekshiruvi;
- **masofaviy buyruq qabul qilinmaydi** (faqat `homeassistant/status`).

**Takrorlanmaydigan zaif joylar:**
1. Barcha kalitlar oddiy SharedPreferences/DataStore’da. Keystore yo‘q.
2. Veb-server **standart holatda yoqiq**, `0.0.0.0:8888`, oddiy HTTP:
   - 4–6 xonali PIN `kotlin.random` bilan yaratiladi;
   - `X-Forwarded-For` orqali lockout chetlab o‘tiladi;
   - `CORS *`; CSRF himoyasi yo‘q; cookie’da `Secure` bayrog‘i yo‘q.
3. Sozlamalar zaxirasi parollar bilan birga `Download/`ga va Telegram’ga yuboriladi. Bu Q-1 bo‘yicha bizda baribir yo‘q.
4. MQTT’da TLS standart holatda o‘chiq. GPS 1 Hz retained yuboriladi; Wi-Fi SSID ham chiqariladi.
5. ABRP tokeni URL query’da. Telegram tokeni URL path’da va xato xabarlarida oqib chiqadi; chat_id «botga oxirgi yozgan odam»ga bog‘lanadi.
6. Tailscale kaliti shell buyrug‘i satrida (`ps`da ko‘rinadi).
7. Diagnostika `litterbox.catbox.moe` ommaviy hostiga yuklanadi.

## 5. Bizning rejaga ta’siri

| Reja bandi | O‘zgarish |
| --- | --- |
| G-0 (fon xizmati) | Alarm zanjiri o‘rniga **bildirishnoma tinglovchisi bind**’i asosiy boot yo‘li bo‘ladi. `location` turi haqiqiy GPS obunasi bilan. Getter’lar uchun 4 s timeout. Listener’larni qayta ro‘yxatdan o‘tkazish. 10 daqiqalik SDK-jimlik tripwire’i. Deep Sleep self-stop. Har o‘rnatishdan keyin `appstartmanagement` eslatmasi. `/data/local/tmp`dagi daemon dex’i reboot’dan keyin qayta joylanadi |
| Tuzatish-rejasi 2.2 (`TripRecorderService`) | G-0 bilan birlashtiriladi |
| Tuzatish-rejasi 2.3 (`BydValues`) | Yuqoridagi sentinel ro‘yxati qo‘shiladi |
| TripStore v2 | SQLite + nuqtalar jurnali; NET delta; ghost-ODO guard’i; settle va rekonstruksiya; indekslar |
| G-5/C (yangi telemetriya) | Birinchi navbatda: `0x44700010/20/38` (raw − 40), `0x14400020`, `0x44100008`, power state. Qolganlari `BydSdkProbe` bilan nom qidirib topiladi |
| G-1…G-3 (eksport) | Ularning arxitekturasi olinadi, lekin xavfsizlik 4-bo‘limdagi kabi tuzatiladi |

## 6. Mashinada tekshiriladigan savollar

1. `LauncherNotificationListener` QuickBoot’dan keyin jarayonni ko‘taradimi? Boot’dan keyin `pidof uz.bydauto.launcher` paydo bo‘lish vaqti o‘lchanadi.
2. `0x44700010/20/38` bizning firmware’da raw − 40 bo‘yicha mantiqiy harorat beradimi?
3. Power state feature va bodywork `powerLevel` car-on uchun mos keladimi?
4. Song Plus EV’da QuickBoot (`getprop sys.quickboot.enable`) va `com.byd.appstartmanagement` bormi?
5. MCU Wi-Fi’ni ACC_OFF’dan ~15 daqiqa keyin uzadimi?

# BYD Launcher APK

2023-yilgi Champion’dan oldingi Song Plus EV, DiLink 3.0 / Android 10 uchun. Paket `uz.bydauto.launcher`, versiya `0.4.5` (`versionCode 19`), minimal API 29. Bosh ekran amaldagi HTML, CSS va assetlarni APK ichidan yuklaydi. Android Auto va BYD bosh ekrani tugmalari Android ilovalarini ochadi. Telemetriya, iqlim, rekuperatsiya va zaryad chegarasi BYD SDK orqali ulanadi. Chap panelda `LocationManager` GPS va Yandex plitalari bilan jonli xarita, o‘ngda Yandex Music `MediaSession` kartasi bor.

## Qurish va o‘rnatish

JDK 17, Android SDK Platform 35, Build Tools 35.0.0 va Platform Tools kerak. `JAVA_HOME` JDK’ga, `ANDROID_HOME` SDK’ga yo‘naltiriladi. macOS’da Homebrew bilan:

```sh
brew install openjdk@17
brew install --cask android-commandlinetools
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$ANDROID_HOME" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$ANDROID_HOME" "platforms;android-35" "build-tools;35.0.0" "platform-tools"
```

Repo ildizidan yig‘ish, lint va JVM unit testlari:

```sh
./android/gradlew -p android :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

APK’ni BYD fayl menejeri orqali ham o‘rnatish mumkin. Ilovalar ro‘yxatidan **BYD Launcher**’ni oching. Sinov versiyasi debug kaliti bilan imzolangan va odatiy ilova sifatida ochiladi. Android Home roli 7-bosqichga tegishli. [Launcher yo‘l xaritasi](../docs/knowledge/integrations/product.md#launcher-yaratish-bosqichlari)

Gradle prototip CSS’dagi `clamp()` chegaralaridan WebView 74 uchun media qoidalarini hosil qiladi. Tugmalar oralig‘i, musiqa muqovasi va xarita qatlamlari uchun moslik umumiy HTML va CSS’da saqlanadi.

## Offline xarita

Internet uzilganda bosh ekran xaritasi OpenStreetMap plitalariga o‘tadi, internet qaytganda Yandex’ga qaytadi. Rejim **Sozlamalar → Bosh ekran xaritasi** da tanlanadi: Avto, Offline yoki Yandex. Yandex plitalari saqlanmaydi.

Xarita butun O‘zbekistonni qamraydi: zoom 11–14 hamma joyda, aholi yashaydigan joylarda 15–16, zich shaharlarda 17 gacha. Chuqurroq zoom’da oxirgi plita kattalashtiriladi.

### Yangilanish

- [GitHub Actions ishi](../.github/workflows/offline-map.yml) har oy yangi OSM ma’lumotidan xarita yasaydi va `offline-map` relizini yangilaydi. Uni Actions sahifasidan qo‘lda ham ishga tushirish mumkin.
- Launcher ochiq turganda kuniga bir marta yangi versiyani tekshiradi va faqat **limitsiz (unmetered) Wi-Fi** da o‘zi yuklaydi. Telefon hotspot’i odatda limitli hisoblanadi, unda **Sozlamalar → Offline xaritani yangilash** tugmasi ishlatiladi. Mobil internetda yuklanmaydi.
- Uzilgan yuklash keyingi safar o‘sha joydan davom etadi. SHA-256 va xarita tekshiruvidan o‘tmagan fayl o‘chiriladi, eski xarita qoladi.
- Birinchi o‘rnatish ham shu yo‘l bilan bo‘ladi, ADB shart emas.

### Tirbandlik

Internet bor paytda Yandex xaritasi ustida tirbandlik chiziqlari ko‘rinadi. Ular [Yandex Maps JavaScript API 2.1](https://yandex.com/dev/jsapi-v2-1/doc/en/v2-1/examples/cases/traffic_provider) vidjetidan olinadi (3-versiyada tirbandlik faqat pullik tarifda): vidjet Launcher’ning o‘z plitalari ustiga bo‘sh asos qatlami bilan qo‘yiladi, Yandex logotipi va mualliflik yozuvi ko‘rinib turadi. Offline xaritada tirbandlik yo‘q.

API kaliti kerak. U [Yandex developer kabinetida](https://developer.tech.yandex.ru/) “JavaScript API va HTTP Geocoder” uchun olinadi va repoga yozilmaydi, yig‘ishda beriladi:

```sh
./android/gradlew -p android :app:assembleDebug -PyandexMapsKey=<kalit>
```

Kalitda HTTP Referer cheklovi qo‘yilsa, `appassets.androidplatform.net` ruxsat etilgan bo‘lishi kerak. Kalitsiz yig‘ilgan APK’da tirbandlik sozlamasi chiqmaydi. **Sozlamalar → Bosh ekran xaritasi** da uni o‘chirish mumkin. [Bepul foydalanish shartlari](https://yandex.ru/dev/commercial/doc/en/) ma’lumotni saqlashni, Yandex belgilarini yashirishni va transportni kuzatish uchun ishlatishni taqiqlaydi hamda kunlik so‘rovlar chegarasini qo‘yadi.

### Xaritani APK ichiga joylash

Mashinada fayl ko‘chirish yoki Wi-Fi bilan yuklash noqulay bo‘lsa, reliz fayllarini APK ichiga qo‘shib yig‘ish mumkin:

```sh
mkdir -p tools/offline-map/.work/release && gh release download offline-map -D tools/offline-map/.work/release --clobber
./android/gradlew -p android :app:assembleDebug -Dorg.gradle.jvmargs=-Xmx6g -PbundledMaps="$PWD/tools/offline-map/.work/release"
```

APK taxminan 850 MB bo‘ladi (xossasiz oddiy build 1 MB bo‘lib qoladi). Launcher birinchi ochilganda ichidagi xaritani `files/maps` ga ko‘chiradi, SHA-256 ni tekshiradi va faqat o‘rnatilganidan yangi bo‘lsa almashtiradi; jarayon **Sozlamalar** dagi xarita satrida foiz bilan ko‘rinadi. SQLite APK ichidagi faylni ocha olmagani uchun xarita mashinada ikki nusxada turadi (jami ≈ 1,7 GB). Keyin xaritasiz oddiy APK o‘rnatilsa, ko‘chirilgan xarita qoladi va joy bo‘shaydi.

### Fleshkadan import qilish

**Sozlamalar → Bosh ekran xaritasi → Xaritani fleshkadan import qilish.** Launcher ulangan USB disklarning
yuqori papkasi hamda `maps`, `byd-maps`, `Download`, `release` papkalaridan
`offline-light[-YYYY-MM-DD].mbtiles` va `offline-dark[-YYYY-MM-DD].mbtiles` fayllarini qidiradi, har mavzu
uchun eng yangisini ko‘rsatadi va tasdiq so‘raydi.

- Ilova faylni o‘zi o‘qiy olsa, to‘g‘ridan-to‘g‘ri ko‘chiradi; aks holda UID 2000 shell fon rejimida
  `cp` qiladi va launcher `.part` fayl hajmidan foizni ko‘rsatadi.
- Ko‘chirilgan fayl hajmi manbaga teng bo‘lishi va xarita bazasi sifatida ochilishi shart. Yonida
  `map.json` bo‘lib, unda shu fayl nomi bo‘lsa, sha256 ham solishtiriladi.
- Tekshiruvdan o‘tgach `.part` eski xarita o‘rniga qo‘yiladi; xato bo‘lsa eski xarita qoladi.
- Tanlangan fayl o‘rnatilganidan eski bo‘lsa ham o‘rnatiladi.

Har bir fayl uchun ichki xotirada o‘z hajmi + 100 MB bo‘sh joy kerak. Mashinada sinalmagan.

### Qo‘lda yasash va ko‘chirish

Docker kerak. Avval mashinadagi bo‘sh joyni tekshiring va Launcher’ni kamida bir marta oching:

```sh
adb shell df -h /sdcard
cd tools/offline-map && ./build.sh uzbekistan country 11-14 both
D=/sdcard/Android/data/uz.bydauto.launcher/files/maps
for t in light dark; do
  adb push .work/uzbekistan-$t.mbtiles $D/offline-$t.part &&
  [ "$(adb shell stat -c %s $D/offline-$t.part | tr -d '\r')" = "$(wc -c < .work/uzbekistan-$t.mbtiles | tr -d ' ')" ] &&
  adb shell mv $D/offline-$t.part $D/offline-$t.mbtiles
done
```

Relizni Mac’dan yangilash: `./publish.sh uzbekistan` (`--dry-run` faqat fayllarni tayyorlaydi). Fayl yo‘q yoki buzuq bo‘lsa, xarita faqat Yandex bilan ishlaydi.

## DiAuto’dan qaytish

1. Bosh ekrandagi **Android Auto** tugmasi o‘rnatilgan DiAuto’ni ochadi.
2. DiAuto asosiy ekranidagi **Car Home** tugmasi Launcher’ga qaytaradi. Faol proyeksiyadan chiqish uchun DiAuto’ning o‘z Orqaga va chiqish oynasi ishlatiladi.
3. Bildirishnomalar ochiq bo‘lsa, Android bildirishnomalar panelidagi **Bosh ekranga qaytish** Launcher’ni bevosita oldinga olib chiqadi. Launcher ochilganda bildirishnoma yo‘qoladi.

DiAuto o‘chirilgan yoki o‘rnatilmagan bo‘lsa, sabab Bosh ekrandagi oynada ko‘rsatiladi. **BYD bosh ekrani** tugmasi zavod Home ilovasini ochadi. [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/releases/tag/v0.3.12)

Android 10 emulyatoridagi natijalar va fizik DiLink’da qolgan testlar [APK sinov yozuvida](../docs/knowledge/tests/launcher-android.md) keltirilgan.

## BYD telemetriyasi

Bosh ekranda SOC, qolgan masofa, taxminiy to‘liq sig‘im, ODO va Trip 1/2 chiqadi. **Batafsil** oynasi qo‘shimcha ravishda BYD bildirgan SOH, qolgan energiya va manba holatini ko‘rsatadi. Sig‘im uchun bir vaqtda o‘qilgan kWh va SOC talab qilinadi. Yetarli ma’lumot bo‘lsa, taxmin `qolgan energiya / (SOC / 100)` bo‘yicha hisoblanadi.

Launcher avtomobil signalini oldingi planda guruhlab o‘qiydi: tezlik va uzatma taxminan har 1 soniyada, iqlim, eshik va oynalar 3, batareya va zaryad 5, trip va SOH 20, shina va boshqa sekin qiymatlar 30 soniyada. **Diagnostika** oynasi shu qiymatlardan batareya, 12 V, shina, servis, kuzov va aloqa holatini baholaydi hamda kunlik o‘rtachalarni 180 kun saqlaydi; DTC kodlari o‘qilmaydi. Avtomobil sekin javob bersa, oraliqlar uzayadi; haqiqiy vaqtlar har daqiqada logga (`poll …`, `slow read …`) yoziladi. `—` qiymat yetishmasligini, yulduzcha so‘nggi qiymat eskirganini bildiradi. Bu APK mahalliy BYD SDK ruxsatlariga tayanadi. BYD’ning imzo darajasidagi ruxsatlari oddiy debug imzo bilan berilmaydi; `BydSdk` SDK’ning Context darajasidagi tekshiruvini chetlab o‘tadi, lekin OS darajasidagi ruxsatni bermaydi. **Ruxsat yo‘q** yoki **Ulanmagan** holati ko‘rinsa, **Batafsil** oynasi sababni ko‘rsatadi. [Telemetriya sinovlari](../docs/knowledge/tests/launcher-telemetry.md)

ADB tekshiruvi hisobotida Song Plus diagnostika maydonlari ham bor: yacheyka kuchlanishi va harorati, batareya kuchlanishi, izolyatsiya, old motor va invertor harorati, nosozlik ro‘yxati hamda BYD `car_status`. Raqam avval SDK’dagi nomi bo‘yicha topiladi, bo‘lmasa DiLink 3.0 Song Plus raqami olinadi. O‘lchov birliklari boshqa modellardan olingan, shuning uchun xom qiymat ham yoziladi. **Diagnostika** oynasi shu qiymatlarni har 30 soniyada o‘qiydi; qiymat kelmasa qator chiqmaydi. Yacheyka kuchlanishi va batareya harorati mashinadan olingan ikki hisobot bilan solishtirilgan va baholanadi: yacheykalar farqi 150 mV dan oshsa yoki batareya 50 °C dan issiq bo‘lsa ogohlantirish chiqadi (chegaralar BYD’niki emas, shu loyihada tanlangan). Umumiy kuchlanish, izolyatsiya, motor va invertor harorati hamda nosozlik signallari (izolyatsiya oqishi, yacheykalar nomutanosibligi, sovutish suyuqligi harorati va boshqalar) “Tasdiqlanmagan” belgisi bilan, baho bermasdan ko‘rsatiladi. “Tekshirish” avval SDK daemon ulanishini kutadi; ulanmasa hisobot boshida ogohlantirish yoziladi.

**Sozlamalar → Mikrofon sinovi** mikrofonni 5 soniya yozadi (16 kHz, avval `VOICE_RECOGNITION`, jim bo‘lsa `MIC` manbasi), eng baland va o‘rtacha darajani ko‘rsatadi va yozuvni qayta eshittiradi. Yozuv saqlanmaydi va hech qayerga yuborilmaydi. Bu ovozli boshqaruvdan oldingi tekshiruv: DiLink begona ilovaga mikrofon berishi hali tasdiqlanmagan.

**Sozlamalar → Rul tugmalari sinovi** oynasi ochiq turganda Launcherga yetib kelgan tugma kodlarini, bosish davomiyligini va boshqa oyna ochilganini ko‘rsatadi. Bosishlar ushlab qolinmaydi, shuning uchun tizimning o‘z amali ham bajariladi.

### SDK ulanishi

Barcha BYD SDK qurilmalari `BydSdk.get(context).device(klass, ruxsat)` orqali olinadi. `Device.call(...)` o‘qish uchun, `Device.write(...)` boshqaruv buyruqlari uchun ishlatiladi. Muvaffaqiyatli `void` metod `OK`, SDK’dan `null` qaytargan getter `NO_DATA` holatini beradi.

`BydSdk` SDK’ga beriladigan `Context`ni o‘raydi va faqat `android.permission.BYD*` tekshiruvlarini `GRANTED` deb ko‘rsatadi. Boshqa Android ruxsatlari odatdagidek tekshiriladi. Bu SDK’ning Java qatlamidagi tekshiruvga ta’sir qiladi; Android UID/Binder darajasidagi tekshiruvni o‘zgartirmaydi. Shu sababli ba’zi signature-protected yozuvlar baribir rad etilishi mumkin.

Har bir chaqiruv ilova jarayonida boshlanadi. SDK qurilmasi yoki metodi bu jarayonda mavjud bo‘lmasa yoki ruxsat rad etilsa, `BydSdk` loopback ADB orqali `UID 2000` dagi `BydSdkDaemon`ni sinaydi. O‘qish xato bersa, boshqa transport orqali qayta o‘qilishi mumkin. Daemon jurnali `/data/local/tmp/byd_sdk_daemon.log` manzilida.

### Yozish buyruqlari (D-029)

Yozuv HAL’ga **ko‘pi bilan bir marta** yetadi. Boshqa transportga faqat birinchi transport buyruqni aniq bajarmagan holatda o‘tiladi: `SDK_MISSING`, `METHOD_MISSING`, `DENIED` yoki `NOT_SENT` (daemon navbati band edi yoki so‘rov socket’ga yozilmadi). Boshqa har qanday xato, javobi yo‘qolgan so‘rov yoki 4 soniyalik HAL timeout `OUTCOME_UNKNOWN` bo‘ladi va qayta yuborilmaydi. Iqlimdagi umumiy `set(1000, featureId, qiymat)` yo‘li faqat asosiy setter shu firmware’da umuman bo‘lmaganda (`METHOD_MISSING`) ishlatiladi. Natija 3 soniya davomida qayta o‘qib tasdiqlanadi.

### Daemon xavfsizligi (D-030)

- **Autentifikatsiya.** Daemon va ilova bir-birini HMAC-SHA256 challenge-response orqali tasdiqlaydi (`BydSdkWire.proof`). Har bir ilova jarayoni uchun tasodifiy token yaratiladi va u socket orqali hech qachon yuborilmaydi. Portni Launcher’dan oldin egallagan jarayon na tokenni oladi, na soxta javob bera oladi.
- **UID tekshiruvi.** Daemon ulanayotgan TCP uchining egasini `/proc/net/tcp` dan aniqlaydi. Egasi Launcher UID’i bo‘lmasa, ulanish rad etiladi. Jadvalni o‘qib bo‘lmasa, faqat HMAC tekshiruviga tayaniladi.
- **Allowlist (`BydSdkPolicy`).** Daemon faqat `android.hardware.bydauto.*Device` klasslaridagi getterlarni bajaradi. Setterlardan faqat Launcher ishlatadigan 14 tasi ruxsat etilgan, aniq parametr turlari va diapazonlari bilan. Argument turi faqat primitiv, `String` yoki primitiv massiv bo‘lishi mumkin. Ilova ham yozuvni yuborishdan oldin shu siyosatni tekshiradi.

```java
BydSdk.Device statistic = BydSdk.get(context).device(
        BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
double soc = statistic.call("getElecPercentageValue").asDouble();
```

## Jurnal: to‘xtash sarfi, zaryadlash, safarlar

**Batareya va zaryad** oynasining pastida uchta ro‘yxat bor.

- **To‘xtab turganda**: mashina kamida 20 daqiqa o‘chiq turgach, oxirgi va keyingi o‘qish orasidagi
  farq yoziladi: zaryad (%), qolgan energiya (kWh), masofa, 12 V kuchlanish, o‘rtacha quvvat (Vt) va
  sutkalik foiz. Turgan vaqt bosh qurilmaning uyqusidan olinadi (`elapsedRealtime − uptimeMillis` yoki
  qayta yuklanish), shuning uchun boshqa ilova ochiq turgan vaqt yo‘qotish hisoblanmaydi.
- **Zaryadlash**: zaryadlash belgisi yoki qolgan energiyaning 1 kWh dan ko‘p o‘sishi seans ochadi.
  Launcher ekranda turgan bo‘lsa davomiylik va o‘rtacha quvvat chiqadi; yopiq bo‘lgan bo‘lsa faqat
  qo‘shilgan kWh va foiz.
- **Safarlar**: `TripStore` yozgan oxirgi safarlar. Ular 20 km dan oshgach, **O‘z sarfingiz bo‘yicha
  masofa** qatori qolgan energiyani shu safarlarning o‘rtacha sarfiga bo‘lib ko‘rsatadi.

Launcher mashinani faqat ekranda turganida o‘qiydi, shuning uchun yozuv boshlanishi oxirgi o‘qish
vaqtidir, o‘chirilgan soniya emas. Mashinada sinalmagan.

## Internetdan olinadigan qo‘shimchalar

**Sozlamalar**da alohida o‘chiriladi.

- **Qo‘shiq matni**: qo‘shiq nomi va ijrochisi `lrclib.net`ga yuboriladi; vaqt belgili matn topilsa,
  joriy satr musiqa kartochkasida chiqadi. Javob qurilmada saqlanadi (150 ta qo‘shiq).
- **Ob-havo**: 1 km gacha yaxlitlangan joylashuv `open-meteo.com`ga yuboriladi; bugungi harorat
  oralig‘i, yog‘in ehtimoli va shamol **Avtomobil** oynasida chiqadi. Kalit kerak emas.

**Tezlik ogohlantirishi** (70/100/120 km/soat, standart holatda o‘chiq) internetsiz ishlaydi: chegara
oshganda ekranda yozuv chiqadi va qisqa signal beriladi.

## Iqlim va avtomobil sozlamalari

Egasining 2026-12-05 dagi qaroriga ko‘ra iqlim, rekuperatsiya va zaryad chegarasi har qanday vites va tezlikda ishlaydi, park himoyasi yo‘q. Xavfsizlik yozuvni ko‘pi bilan bir marta yuborishga, allowlist’ga va qayta o‘qib tasdiqlashga tayanadi. Zaryad chegarasi o‘zgarganda avval master switch tasdiqlanadi, sig‘im faqat shundan keyin yoziladi. Java javobi 20 soniyada kelmasa, UI tugmalarni ochadi va «Javob kelmadi» deb ko‘rsatadi.

APK’dagi **Iqlim** paneli konditsionerni yoqib-o‘chiradi, haydovchi zonasining haroratini joriy °C yoki °F birligida bir darajaga o‘zgartiradi va old o‘rindiqlarning isitish hamda shamollatish darajalarini boshqaradi. Launcher joriy holatni SDK orqali o‘qiydi va buyruqdan keyin natijani qayta tekshiradi. Tasdiqlanmagan buyruq uchun **Tasdiqlanmadi** holati ko‘rinadi. O‘qib bo‘lmaydigan funksiya `—` bilan ko‘rsatiladi va tugmasi bosilmaydi. Brauzer prototipi namuna holatida ishlaydi. [BYD OpenAPI SDK, 6.6-bo‘lim](https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf) · [DiLink qabul sinovi](../docs/knowledge/tests/acceptance.md)

## Launcher ichidan ADB diagnostikasi

**Sozlamalar → ADB diagnostikasi → Tekshirish** bo‘limi DiLink’da avvaldan yoqilgan mahalliy `127.0.0.1:5555` ADB xizmatiga ulanadi. Launcher Android KeyStore’dagi o‘z kalitidan foydalanadi. Android kalit tasdiqlash oynasini chiqarsa, BYD ekranida ruxsat bering. Hisobotda ADB holati, firmware, `autoservice`, SDK klasslari hamda Launcher va ADB shell paketining o‘qish ruxsatlari ko‘rinadi. Shundan keyin ayni sessiyada BYD SDK’dan yangi namuna o‘qiladi. Hisobot ekrandagi qiymatlar, SDK qaytargan asl sonlar va har bir metod holatini ko‘rsatadi. [DiLink sinovi](../docs/knowledge/tests/launcher-telemetry.md#launcher-022-dilink-30-da-birinchi-oqish)

Fizik DiLink WebView 74.0.3729.186 da 0.2.2 veb menyusini JavaScript sintaksis xatosi to‘xtatgan. 0.2.3 eski WebView uchun sintaksis va asosiy joylashuvga moslashtirildi. Fizik qurilmada Launcher ADB kaliti tasdiqlandi. BYD SDK zaryad va qolgan masofa uchun ilovaga o‘qish ruxsatini rad etdi. [Fizik sinov va WebView tuzatishi](../docs/knowledge/tests/launcher-telemetry.md#fizik-dilink-adb-tasdigi-va-webview-74)


### To‘liq hisobot va faylga saqlash

**Tekshirish** bitta matnga yig‘adi: ADB va SDK ruxsatlari, barcha SDK o‘qishlari (1- va 2-bosqich),
tizim xususiyatlari, o‘rnatilgan BYD/ovoz/xarita ilovalari, disklar, hamda launcherning o‘z holati
(telemetriya, iqlim, diagnostika xulosasi, safarlar, jurnal, offline xarita). Joylashuv koordinatalari
va VIN hisobotga kirmaydi.

**Faylga saqlash…** tugmasi qayerga yozishni so‘raydi:

- **USB disk**: fayl diskning yuqori papkasiga UID 2000 shell orqali ko‘chiriladi. Bu rad etilsa, fayl
  o‘sha diskdagi `Android/data/uz.bydauto.launcher/files/` papkasida qoladi va manzili ko‘rsatiladi.
- **Ichki xotira · Download**: MediaStore orqali.
- **Boshqa joy**: Androidning o‘z “saqlash” oynasi, agar bosh qurilmada bo‘lsa.
- **Buferga nusxalash**.

Fayl nomi: `byd-launcher-hisobot-YYYYMMDD-HHmm.txt`. Mashinada sinalmagan.

# BYD Launcher APK

2023-yilgi Champion’dan oldingi Song Plus EV, DiLink 3.0 / Android 10 uchun. Paket `uz.bydauto.launcher`, versiya `0.2.4`, minimal API 29. Bosh ekran amaldagi HTML, CSS va assetlarni APK ichidan yuklaydi. Android Auto va BYD bosh ekrani tugmalari Android ilovalarini ochadi. Telemetriya va iqlim BYD SDK orqali ulanadi. Xarita va musiqa ko‘rinishlari namunaviy.

## Qurish va o‘rnatish

JDK 17, Android SDK Platform 35, Build Tools 35.0.0 va Platform Tools kerak. `JAVA_HOME` JDK’ga, `ANDROID_HOME` SDK’ga yo‘naltiriladi. Repo ildizidan ishga tushiring:

```sh
./android/gradlew -p android :app:assembleDebug :app:lintDebug
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

APK’ni BYD fayl menejeri orqali ham o‘rnatish mumkin. Ilovalar ro‘yxatidan **BYD Launcher**’ni oching. Sinov versiyasi debug kaliti bilan imzolangan va odatiy ilova sifatida ochiladi. Android Home roli 7-bosqichga tegishli. [Launcher yo‘l xaritasi](../docs/knowledge/integrations/product.md#launcher-yaratish-bosqichlari)

Gradle prototip CSS’dagi `clamp()` chegaralaridan WebView 74 uchun media qoidalarini hosil qiladi. Tugmalar oralig‘i, musiqa muqovasi va xarita qatlamlari uchun moslik umumiy HTML va CSS’da saqlanadi.

## DiAuto’dan qaytish

1. Bosh ekrandagi **Android Auto** tugmasi o‘rnatilgan DiAuto’ni ochadi.
2. DiAuto asosiy ekranidagi **Car Home** tugmasi Launcher’ga qaytaradi. Faol proyeksiyadan chiqish uchun DiAuto’ning o‘z Orqaga va chiqish oynasi ishlatiladi.
3. Bildirishnomalar ochiq bo‘lsa, Android bildirishnomalar panelidagi **Bosh ekranga qaytish** Launcher’ni bevosita oldinga olib chiqadi. Launcher ochilganda bildirishnoma yo‘qoladi.

DiAuto o‘chirilgan yoki o‘rnatilmagan bo‘lsa, sabab Bosh ekrandagi oynada ko‘rsatiladi. **BYD bosh ekrani** tugmasi zavod Home ilovasini ochadi. [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/releases/tag/v0.3.12)

Android 10 emulyatoridagi natijalar va fizik DiLink’da qolgan testlar [APK sinov yozuvida](../docs/knowledge/tests/launcher-android.md) keltirilgan.

## BYD telemetriyasi

Bosh ekranda SOC, qolgan masofa, taxminiy to‘liq sig‘im, ODO va Trip 1/2 chiqadi. **Batafsil** oynasi qo‘shimcha ravishda BYD bildirgan SOH, qolgan energiya va manba holatini ko‘rsatadi. Sig‘im uchun bir vaqtda o‘qilgan kWh va SOC talab qilinadi. Yetarli ma’lumot bo‘lsa, taxmin `qolgan energiya / (SOC / 100)` bo‘yicha hisoblanadi.

Launcher avtomobil signalini oldingi planda har 5 soniyada o‘qiydi. `—` qiymat yetishmasligini, yulduzcha so‘nggi qiymat eskirganini bildiradi. Bu APK mahalliy BYD SDK ruxsatlariga tayanadi. BYD’ning imzo darajasidagi ruxsatlari oddiy debug imzo bilan berilmaydi; `BydSdk` SDK’ning Context darajasidagi tekshiruvini chetlab o‘tadi, lekin OS darajasidagi ruxsatni bermaydi. **Ruxsat yo‘q** yoki **Ulanmagan** holati ko‘rinsa, **Batafsil** oynasi sababni ko‘rsatadi. [Telemetriya sinovlari](../docs/knowledge/tests/launcher-telemetry.md)

### SDK ulanishi

Barcha BYD SDK qurilmalari `BydSdk.get(context).device(klass, ruxsat)` orqali olinadi. `Device.call(...)` o‘qish uchun, `Device.write(...)` boshqaruv buyruqlari uchun ishlatiladi. Muvaffaqiyatli `void` metod `OK`, SDK’dan `null` qaytargan getter `NO_DATA` holatini beradi.

`BydSdk` SDK’ga beriladigan `Context`ni o‘raydi va faqat `android.permission.BYD*` tekshiruvlarini `GRANTED` deb ko‘rsatadi. Boshqa Android ruxsatlari odatdagidek tekshiriladi. Bu SDK’ning Java qatlamidagi tekshiruvga ta’sir qiladi; Android UID/Binder darajasidagi tekshiruvni o‘zgartirmaydi. Shu sababli ba’zi signature-protected yozuvlar baribir rad etilishi mumkin.

Har bir chaqiruv ilova jarayonida boshlanadi. SDK qurilmasi yoki metodi bu jarayonda mavjud bo‘lmasa yoki ruxsat rad etilsa, `BydSdk` loopback ADB orqali `UID 2000` dagi `BydSdkDaemon`ni sinaydi. Aloqa yo‘qolsa, o‘qish bir marta takrorlanishi mumkin. Yuborilgan yozish buyrug‘ining javobi yo‘qolsa, natija `OUTCOME_UNKNOWN` bo‘ladi. Daemon jurnali `/data/local/tmp/byd_sdk_daemon.log` manzilida.

```java
BydSdk.Device statistic = BydSdk.get(context).device(
        BydTelemetry.STATISTIC, BydTelemetry.STATISTIC_GET);
double soc = statistic.call("getElecPercentageValue").asDouble();
```

## Iqlim boshqaruvi

APK’dagi **Iqlim** paneli konditsionerni yoqib-o‘chiradi, haydovchi zonasining haroratini joriy °C yoki °F birligida bir darajaga o‘zgartiradi va old o‘rindiqlarning isitish hamda shamollatish darajalarini boshqaradi. Launcher joriy holatni SDK orqali o‘qiydi va buyruqdan keyin natijani qayta tekshiradi. Tasdiqlanmagan buyruq uchun **Tasdiqlanmadi** holati ko‘rinadi. O‘qib bo‘lmaydigan funksiya `—` bilan ko‘rsatiladi va tugmasi bosilmaydi. Brauzer prototipi namuna holatida ishlaydi. [BYD OpenAPI SDK, 6.6-bo‘lim](https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf) · [DiLink qabul sinovi](../docs/knowledge/tests/acceptance.md)

## Launcher ichidan ADB diagnostikasi

**Sozlamalar → ADB diagnostikasi → Tekshirish** bo‘limi DiLink’da avvaldan yoqilgan mahalliy `127.0.0.1:5555` ADB xizmatiga ulanadi. Launcher Android KeyStore’dagi o‘z kalitidan foydalanadi. Android kalit tasdiqlash oynasini chiqarsa, BYD ekranida ruxsat bering. Hisobotda ADB holati, firmware, `autoservice`, SDK klasslari hamda Launcher va ADB shell paketining o‘qish ruxsatlari ko‘rinadi. Shundan keyin ayni sessiyada BYD SDK’dan yangi namuna o‘qiladi. Hisobot ekrandagi qiymatlar, SDK qaytargan asl sonlar va har bir metod holatini ko‘rsatadi. [DiLink sinovi](../docs/knowledge/tests/launcher-telemetry.md#launcher-022-dilink-30-da-birinchi-oqish)

Fizik DiLink WebView 74.0.3729.186 da 0.2.2 veb menyusini JavaScript sintaksis xatosi to‘xtatgan. 0.2.3 eski WebView uchun sintaksis va asosiy joylashuvga moslashtirildi. Fizik qurilmada Launcher ADB kaliti tasdiqlandi. BYD SDK zaryad va qolgan masofa uchun ilovaga o‘qish ruxsatini rad etdi. [Fizik sinov va WebView tuzatishi](../docs/knowledge/tests/launcher-telemetry.md#fizik-dilink-adb-tasdigi-va-webview-74)

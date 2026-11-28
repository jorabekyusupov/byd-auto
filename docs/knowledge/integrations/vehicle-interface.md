---
type: "Integration"
title: "Avtomobil telemetriyasi, salon boshqaruvi va diagnostika"
description: "Panoptes daemoni, BYD SDK, imzo ruxsatlari, SOH va DTC manbalarini ajratadi."
tags: ["byd-sdk","vehicle-data","climate","soh","dtc","signature"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:32:26+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: pan18
    resource: "https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f"
    title: "Panoptes tekshirilgan 0.1.43.18 kod nusxasi"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: permissions
    resource: "https://developer.android.com/guide/topics/manifest/permission-element"
    title: "Android permission protectionLevel"
  - id: openplatform
    resource: "https://openplatform.byd.com/"
    title: "BYD ochiq ekotizim platformasi"
  - id: odo22
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/server/VehicleControlApiHandler.java#L808"
    title: "Panoptes 0.1.43.22 odometr maydonlari"
  - id: trip22
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/byd/BydDataCollector.java#L11308"
    title: "Panoptes 0.1.43.22 joriy safar masofasini o‘qish"
  - id: charge22
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/monitor/SocHistoryDatabase.java#L10352"
    title: "Panoptes 0.1.43.22 zaryad sessiyasi ma’lumotlari"
  - id: oemsdk
    resource: "https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf"
    title: "BYD avtomobil SDK API qo‘llanmasi v1.0.5"
  - id: oemd3
    resource: "https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Framework_Methods.md"
    title: "Android 10 DiLink 3.0 framework metodlari, 13.1.32.2602030.1"
  - id: oemprivacy
    resource: "https://profilesys.bydauto.com.cn/dilinkapp/dilink/pad/privacys/2023-5-18.html"
    title: "BYD DiLink ma’lumot yig‘ish siyosati, 2023-05-18"
  - id: energydatabase
    resource: "https://github.com/AndyShaman/BYDMate/blob/bd6f8eb/app/src/main/kotlin/com/bydmate/app/data/local/EnergyDataReader.kt"
    title: "OEM energydata bazasini o‘qish kodi"
  - id: oemapps
    resource: "https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_apps.md"
    title: "DiLink 3.0 zavod ilovalari va HistoricalEnergyConsumption moduli"
  - id: oemsignals
    resource: "https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Vehicle_Signals.md"
    title: "DiLink 3.0 transport signallari inventari"
  - id: androidpower
    resource: "https://source.android.com/docs/core/power/platform_mgmt"
    title: "Android fon jarayonlari va Doze"
  - id: magiskboot
    resource: "https://topjohnwu.github.io/Magisk/guides.html#boot-scripts"
    title: "Magisk late_start xizmat skriptlari"
  - id: androidclock
    resource: "https://developer.android.com/reference/android/os/SystemClock"
    title: "Android ish va chuqur uyqu soatlari"
  - id: parkedcharge
    resource: "https://github.com/3freet/Trip-Recorder-NG#charging"
    title: "BYD multimedia uyqusi va qayd etilmagan zaryad oralig‘i"
  - id: dl3parked
    resource: "https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/daemon/AccSentryDaemon.java#L6663"
    title: "DiLink 3.0 Android uyqusi va parkda uyg‘oq saqlash kuzatuvi"
  - id: oemmcu
    resource: "https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_DiLink_Architecture.md"
    title: "DiLink 3.0 avtomobil MCU va Android interfeysi"
  - id: kernelirq
    resource: "https://www.kernel.org/doc/html/latest/power/suspend-and-interrupts.html"
    title: "Linux yadrosida suspend va uyg‘otuvchi IRQ"
  - id: kernelpolicy
    resource: "https://docs.kernel.org/driver-api/pm/devices.html"
    title: "Linux qurilma drayverida power/wakeup siyosati"
  - id: androidwakelog
    resource: "https://android.googlesource.com/kernel/msm/+/android-7.1.2_r0.4/Documentation/ABI/testing/sysfs-kernel-wakeup_reasons"
    title: "Android kernel oxirgi uyg‘onish sababini ko‘rsatish interfeysi"
---

# Integratsiya yo‘li

B-078 da Panoptes 0.1.43.18 kodi tahlil qilingan. `DaemonLauncher` avtomobilning o‘zida ADB orqali fon jarayonini `shell` sifatida ishga tushiradi. `CameraDaemon` va boshqaruv marshruti iqlim amallarini qabul qiladi. BYD SDK’dagi `BYDAutoAcDevice` yoqish va o‘chirish uchun `start()` va `stop()`, harorat va fan uchun tegishli metodlardan foydalanadi. Kodda harorat va fan `SDK_ONLY` sifatida belgilangan. `Climate: action=...` natijasi va `SUCCESS path=SDK` aynan shu amal uchun dalil bo‘ladi. Egasi iqlim ishlaganini tasdiqlagan, ushbu navbatda shu markerli real log yuborilmagan.[^b][^pan18]

[DaemonLauncher](https://github.com/samuelvoltarius/panoptes/blob/480345f4339df86b1b2ac5959b5223e3ca51da9f/app/src/main/java/at/greenchili/surfmate/launcher/DaemonLauncher.kt#L1058) · [VehicleCommandRouter](https://github.com/samuelvoltarius/panoptes/blob/480345f4339df86b1b2ac5959b5223e3ca51da9f/app/src/main/java/at/greenchili/surfmate/byd/routing/VehicleCommandRouter.java#L1063) · [Natija logi](https://github.com/samuelvoltarius/panoptes/blob/480345f4339df86b1b2ac5959b5223e3ca51da9f/app/src/main/java/at/greenchili/surfmate/server/VehicleControlApiHandler.java#L1670)

# Ruxsatlar va dastlabki natijalar

- Termux root tasdiqlangan. Mahalliy Android shell va BYD xizmatlari o‘z ruxsatlariga ega. `com.byd.auto.permission` Android paket nomi. Qurilma hisobotida AC va DTC uchun `GET` va `SET` `signature` darajasi qayd qilingan. Turli kuzov/chiroq/qulf ruxsatlari, OEM TTS va `thirdapp` uchun ham maxsus darajalar topilgan. Ayrim `COMMON` kabi ruxsatlar oddiy ilova darajasida bo‘lishi mumkin. Ilova APK’ning shaxsiy reliz imzosi, OEM xizmatining imzo talabi va bulut API kaliti uchta mustaqil mexanizm.[^lab][^permissions]
- `dumpsys airconditioning` muvaffaqiyat kodi bergan, chiqish bo‘sh. Harorat va fan ma’lumoti shu yo‘l bilan olinmagan. `com.android.shell` uchun `BYDAUTO_AC_GET` tekshiruvi **−1** qaytargan. Bu natija aynan o‘sha ruxsat so‘roviga taalluqli. B-056–B-059.[^b]
- Ochiq manbalarda aynan shu DiLink 3.0 uchun OEM yopiq imzolash kaliti yoki ishlab chiquvchiga APK qayta imzolash tartibi berilgani tasdiqlanmagan. B-047–B-049 da BYD ochiq platformasiga firmware, SDK, dastur paketi va kerakli ruxsat darajalari bilan murojaat taklif qilingan. BYD javobi bo‘lmagan. Sertifikat izi moslik identifikatori bo‘la oladi.[^b][^openplatform]
- Mustaqil APK uchun alohida tasdiqlangan interfeys kerak. Panoptes’ning ichki ovoz marshruti chaqiruvchi ilovani tekshiradi. O‘qish va yozish qobiliyati versiya, ruxsat va qurilma holatiga qarab alohida uzatiladi.[^space]

# Telemetriya, SOH va sig‘im

## Launcher 0.2 uchun BYD telemetriyasi

D-023 bo‘yicha Launcher zavod SDK’siga mahalliy murojaat qiladi. Panoptes’ning ishlashi bu o‘qishlar uchun shart emas. Android’ning `BYDAUTO_STATISTIC_GET`, `BYDAUTO_INSTRUMENT_GET` va `BYDAUTO_POWER_GET` ruxsatlari tekshiriladi. SDK yoki ruxsat bo‘lmasa, tegishli qiymat ochiq qoladi. [D-023](../decisions/project.md) · [APK sinovi](../tests/launcher-telemetry.md).

| Ko‘rsatkich | Launcher usuli |
| --- | --- |
| SOC va qolgan EV masofa | `BYDAutoStatisticDevice.getElecPercentageValue()` va `getElecDrivingRangeValue()`. Birinchi SOC getteri yaroqli qiymat bermasa, ruxsat doirasida `getSOCBatteryPercentage()` tekshiriladi. |
| ODO va ikkita Trip | `getTotalMileageValue()`, `getMileageNumber(0)` va `getMileageNumber(1)`. `getMileageUnit()` yaroqli javob berganda mil km ga aylantiriladi. Trip o‘lchov qadami tablo bilan tekshiriladi. |
| BYD SOH | `getStatisticBatteryHealthyIndex()` va ruxsatli StatisticDevice o‘qishida `STATISTIC_BATTERY_HEALTHY_INDEX`. Yaroqli diapazon 0 dan yuqori va 100 gacha. |
| Qolgan energiya va to‘liq sig‘im | `BYDAutoPowerDevice.getBatteryRemainPowerEV()` kWh. Muqobil `getRemainingBatteryPower()` 0,1 kWh birligida. Qolgan energiya va SOC mos bo‘lsa, taxmin `qolgan energiya × 100 / SOC`. SOC 20% dan past bo‘lsa yoki raqamlar mos kelmasa, sig‘im ko‘rsatilmaydi. |

Launcher 0.2.2 diagnostikasi ADB orqali `trinket` va `15.1.22.2304160.1` profilini tekshiradi. Launcher o‘z Android jarayonida zavod SDK’sidan yangi namuna oladi. Har bir getter uchun asl son yoki xato holati va kartada ishlatiladigan qiymat yoziladi. Ruxsat rad etilgan getterga muqobil chaqiriq yuborilmaydi. Fizik DiLink’da o‘lchov va SDK ruxsati tekshiriladi. Quyida avvalgi Panoptes kuzatuvlari va hisob usullari tadqiqot dalili sifatida saqlangan.[^oemd3]

| Tushuncha | Manba / chegarasi |
| --- | --- |
| SOC va masofa | Panoptes Cockpit’da 97% va 465/464 km amaliy kuzatilgan. Qolgan masofa hisobiy ko‘rsatkich. |
| BYD bergan SOH | `oemSoh`. Panoptes `According to the car (BYD)` yoki Cockpit’da `Car` deb ko‘rsatadi. A-023 da 91% qayd etilgan. `-1` mavjud bo‘lmagan qiymat. |
| Panoptes hisoblagan SOH | `estimatedSoh`. Panoptes `Our estimate` yoki Cockpit’da `estimate` deb ko‘rsatadi. A-023 da 95%. Ilova bu foizni zaryad darajasi va qolgan energiyaga oid ma’lumotdan hisoblaydi. |
| Nominal sig‘im | `nominalCapacityKwh`. Interfeysda `Battery size` yoki `Rated`. Panoptes ishlatayotgan nominal/reference qiymat kWh da. U modeldan aniqlanishi yoki sozlamada kiritilishi mumkin. |
| Taxminiy joriy sig‘im | `estimatedCapacityKwh`, interfeysda `Est. size`. Panoptes nominal sig‘imni asosiy SOH foiziga ko‘paytirib, 100 ga bo‘ladi. Natija batareyaning to‘liq zaryaddagi taxminiy joriy sig‘imi, kWh. |

`/sys/class/power_supply` bo‘sh chiqqan, `total 0` direktoriy ro‘yxatiga tegishli. Proshivkada `STATISTIC_BATTERY_HEALTHY_INDEX` topilgan. Oldingi tajribada `getStatisticBatteryHealthyIndex()` metod nomi izlangan. Skriptlarning BMS’dan amaldagi qiymat olishi qayd etilmagan. 0.1.43.22 kodida asosiy SOH uchun yaroqli BYD qiymati birinchi tanlanadi. A-023 dagi 91% va 95% ko‘rinishida kWh taxminiga asos bo‘ladigan SOH BYD bildirgan **91%**. Buning uchun nominal kWh ham mavjud bo‘lishi kerak. A-023 ekran qaydi nominal yoki taxminiy kWh qiymatini ko‘rsatmagan. [Qurilma dalillari](../references/device-evidence.md).[^a][^b][^pan18]

[0.1.43.22 SOH endpointi](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/server/PerformanceApiHandler.java#L647) · [SOH manbasini tanlash](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/abrp/SohEstimator.java#L2728) · [kWh hisobi](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/monitor/SocHistoryDatabase.java#L12638) · [Batareya ekrani](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/assets/web/local/performance.html#L901)

# Zaryad tarixi va yurgan masofa

Egasi Launcher uchun avtomobilning zavod ma’lumotini so‘radi. Shu avtomobilning **15.1.22.2304160.1** diagnostikasida `autoservice: [android.gui.BYDAutoServer]` va BYD’ning `CHARGING_GET`, `STATISTIC_GET`, `INSTRUMENT_GET` imzo darajasidagi ruxsatlari qayd etilgan. Qurilmada quyidagi o‘qishlar hali sinovdan o‘tmagan. Boshqa DiLink 3.0 inventari 13.1.32.2602030.1 Android 10 qurilmasiga tegishli.[^lab][^oemd3]

| Ko‘rsatkich | Zavod interfeysi va dalil |
| --- | --- |
| Umumiy probeg (ODO) | `BYDAutoStatisticDevice.getTotalMileageValue()` BYD SDK 6.2.13 bo‘yicha umumiy kilometrni qaytaradi. DiLink 3.0 inventarida `STATISTIC_TOTAL_MILEAGE` (`0x4a502010`).[^oemsdk][^oemd3] |
| Tablo safar masofasi | DiLink 3.0 inventarida `BYDAutoStatisticDevice.getMileageNumber(int)` ikkita zavod hisoblagichini o‘qiydi. `MILEAGE_ONE=0` → `STATISTIC_DD_MILEAGE1` (`0x4a503010`), `MILEAGE_TWO=1` → `STATISTIC_DD_MILEAGE2` (`0x4a503024`). Ushbu firmware’dagi qo‘llab-quvvatlash, tablo qiymatlariga moslik va birlik ochiq. `INSTRUMENT_2IN1_CURRENT_JOURNEY_DRIVE_MILEAGE` joriy safar uchun alohida zavod maydoni.[^oemd3] |
| Tablo safar davomiyligi | Boshqa DiLink 3.0 inventarida `BYDAutoStatisticDevice.getTravelTime(int)` umumiy haydash vaqti va `STATISTIC_MILEAGE1_DRIVE_TIME` (`0x3d95a018`), `STATISTIC_MILEAGE2_DRIVE_TIME` (`0x3d95a02c`) maydonlarini o‘qiydi. Joriy safar taymeri uchun alohida `getCurrentJourneyDriveTime()` (`0x4a50b012`) bor. Shu firmware’da qiymatlar, vaqt birligi va qaysi taymer OEM reset bilan nolga qaytishi tekshiriladi.[^oemd3] |
| Tablo reset qilingan sana-soat | Tekshirilgan interfeyslarda oxirgi qo‘lda reset sanasi topilmadi. `SETTING_TRIP_START_TIME_*`, safar boshidagi umumiy masofa va SOC nomzod signallari inventarda bor. Ularning mavjudligi va avtomobil ishga tushishi yoki OEM reset bilan aloqasi ushbu firmware’da tekshirilmagan.[^oemsignals] |
| Oxirgi zaryad tugagan sana-soat | Rasmiy SDK 6.14 va tekshirilgan DiLink 3.0 inventarida o‘tgan sessiyaning sana-soatini qaytaradigan usul aniqlanmadi. `getChargerWorkState()` yakunlangan holatni ham qaytarishi mumkin, `getChargingRestTime()` joriy zaryad uchun qolgan vaqt, `getChargingScheduleTime()` rejalashtirilgan zaryadgacha qolgan vaqt. BYD’ning 2023-yilgi DiLink siyosati boshlanish va tugash vaqtlarini yig‘ishini yozadi. Lokal o‘qish interfeysi yoki ushbu firmware’da saqlangan ma’lumot bu siyosatda ko‘rsatilmagan.[^oemsdk][^oemd3][^oemprivacy] |

`/storage/emulated/0/energydata/EC_database.db` ayrim BYD modellari uchun tekshiriladigan OEM fayl nomzodi. Boshqa DiLink 3.0 qurilmasida OEM `com.byd.appserver` ichida `HistoricalEnergyConsumption` moduli qayd etilgan. Ochiq o‘quvchi `EnergyConsumption` jadvalidan boshlanish va tugash vaqti, davomiylik, km va energiya sarfi kWh ni oladi. O‘quvchidagi ma’lum schema boshlanish/tugash SOC yoki 100% zaryad sessiyasi vaqtini ko‘rsatmaydi. 2026-11-21 dagi ikki asl qurilma hisobotida bu yo‘l tekshirilmagan. Aynan shu avtomobilda fayl mavjudligi, yangilanishi va boshqa jadval yoki ustunlar ochiq.[^oemapps][^energydatabase][^lab]

[T-22](../tests/acceptance.md) da aniq firmware bilan tasdiqlanadi. Panoptes 0.1.43.22 avtomobil odometrini `odometer.totalKm` sifatida beradi va joriy safar qiymatini `extendedTrip.currentTripMileageKm` da uzatishi mumkin. Uning `/api/charging` dagi `endTime` qiymati ilovaning mahalliy zaryad jurnaliga tegishli. C-018 da egasi zaryad tarixi uchun BYD zavod manbasini so‘radi. «Batafsil» oynasi OEM manba holatini, batareya kartasi esa prototipdagi namunaviy 100% zaryad sanasini ko‘rsatadi. [C-017–C-019 va C-026](../references/chat-c.md) · [Prototip sinovi](../tests/launcher-prototype.md).[^odo22][^trip22][^charge22]

# Avtomatik safar va 100% zaryad tarixi

Egasi oxirgi marta 100% ga to‘lgan sana-soat, tablo safar hisoblagichining vaqti va safar tarixini so‘radi. Zavoddagi avvalgi tarixni o‘qish uchun avval ruxsat berilgan Termux root sessiyasida OEM fayl va xizmatlar tekshiriladi. `energydata` topilsa, manba bazani o‘zgartirmasdan jadval va ustunlar inventari olinadi. Yangi safardan oldingi va keyingi holat qiyoslanadi. Root faylni ko‘rishga yordam beradi, BYD xizmatidagi getter mavjudligi va javobi alohida dalil bilan tekshiriladi. Zaryad kuzatuvi uchun `BYDAutoStatisticDevice.getElecPercentageValue()` va `BYDAutoChargingDevice.getChargerWorkState()` yoki BMS holati nomzodlari tablo bilan solishtiriladi.[^oemsdk]

| Avtomatik yozuv | Saqlanadigan holat |
| --- | --- |
| 100% zaryad | Faol zaryad sessiyasida BYD tablo SOC ilk bor 100% bo‘lgan kuzatuv va zaryad yakunlangani ko‘rilgan kuzatuv alohida saqlanadi. «Oxirgi 100% zaryad» uchun 100% ga yetgan va tugagani tasdiqlangan sessiya olinadi. Uyg‘onganda 100% ko‘ringan vaziyatda, agar avvalgi ma’lumotlar o‘tishni isbotlasa, faqat mumkin bo‘lgan vaqt oralig‘i saqlanadi. Birinchi 100% namuna yoki ulagichning o‘zi tarixiy vaqt bermaydi. |
| Tablo taymeri va reset | Ikkala OEM hisoblagichning masofa va vaqt qiymati o‘qiladi. Oldingi noldan katta holat va yangi namunalarda barqaror nol kuzatilsa, reset nomzodi saqlanadi. OEM reset hodisasi va vaqti mavjud bo‘lmasa, so‘nggi noldan katta namuna bilan birinchi nol orasidagi interval saqlanadi. Birinchi yuklanishdagi 0, xizmat javobsiz qolishi va vaqtinchalik 0 uchun reset yozuvi ochilmaydi. |
| Har bir safar | Boshlanish/tugash sana-soati, davomiylik, km, boshlanish/tugash SOC va o‘zgarish foiz punktlarida. kWh yaroqli OEM sarf hisoblagichi yoki OEM safar jadvali orqali olinadi. SOC farqining o‘zi kWh uchun dalil bo‘lmaydi. Safar starti harakat dalili bilan, tugashi barqaror park holati yoki avtomobil o‘chgani bilan aniqlanadi. Masofa bir xil ishonchli ODO manbasining ikki qiymatidan chiqariladi yoki tegishli OEM safar qiymatidan olinadi. Bir necha daqiqalik to‘xtash va signal uzilishi sinovda tekshiriladi. |

Yangi tarix uchun BYD qiymatlarini o‘qiydigan mahalliy Android fon xizmati va ilovaning SQLite bazasi taklif qilinadi. Xizmat qayta ishga tushganda ochiq safar yoki zaryad sessiyasi tiklanadi. OEM safarni keyinroq import qilish dublikat hosil qilmasligi uchun mavjud yozuv bilan bog‘lanadi. Vaqtlar UTC’da saqlanadi, interfeys mahalliy vaqtni chiqaradi. Namuna, zavod tarixi va kuzatilgan yoki interval bilan chegaralangan vaqtlarning manbasi saqlanadi. Android to‘liq o‘chgan paytda recorder ishlay olmaydi, fon jarayonlari uyquda ham cheklanishi mumkin. Qurilmada ekrani o‘chiq, chuqur uyqu va qayta yuklanish alohida tekshiriladi.[^androidpower]

Mac prototipi o‘qish uchun mahalliy eksportni qabul qiladi. `lastFullChargeAt` ga tasdiqlangan hodisa vaqti beriladi. Eksportda vaqt topilmasa yoki faqat interval ma’lum bo‘lsa, aniq sana maydoni bo‘sh qoladi. BYD recorder’i, tarix bazasi va eksportga jonli ulanish loyihaning keyingi bosqichi. [Avto analitikasi](../components/ai.md) · [T-27](../tests/acceptance.md).

## Mashina o‘chiq paytdagi zaryad va Android

Ishchi farazga ko‘ra kabel ulanganda DiLink uyg‘onadi, fon xizmati avtomatik boshlanadi va BYD signallari 100% ga yetish hamda zaryad tugashini yozishga yetadi. Yozuv hosil bo‘lmasa, dastur diagnostikasida uyg‘onish yoki boot, xizmat starti, BYD xizmatiga ulanish, kabel holati, SOC va zaryad yakuni bosqichlari tekshiriladi. [D-015](../decisions/project.md)

**Song Plus EV, DiLink 3.0, 15.1.22.2304160.1** uchun zaryadga ulash Android’ni uyg‘otishi yoki 100% gacha ishlatib turishi tasdiqlanmagan. Oldingi A-028 sinovi avtomobil qayta yoqilganda Launcher 17 soniya atrofida ochilishini ko‘rsatgan. Zaryad kabeli hodisasi bu sinovga kirmagan. Boshqa BYD qurilmalarida ilova muallifi multimedia butun zaryad davomida uxlab qolishi holatini hujjatlashtirgan. DiLink 3.0 uchun parkdagi sozlamalar Android uyqusiga ham ta’sir qilishi ochiq kodda qayd etilgan.[^a][^parkedcharge][^dl3parked]

- **Android ishlayapti, ekran qorong‘i.** Fon xizmati jonli BYD zaryad holati va SOC’ni olsa, ma’lumot mahalliy saqlanadi. Panelning yoqilishi va zaryad belgisi testda alohida kuzatuv sifatida qayd etiladi.
- **Android yangidan yuklandi.** Qurilmadagi tasdiqlangan [Magisk](../vehicle/firmware.md#joriy-holat) orqali avtostart uchun modulning `service.sh` bosqichi nomzod. Xizmat bitta nusxada ishga tushadi, `autoservice` ma’lumotiga ulanishni tekshiradi va joriy OEM zaryad holatini o‘qiydi. `service.sh` yangi boot bosqichiga bog‘langan.[^magiskboot]
- **Android shu boot doirasida uyqudan qaytdi.** Ishlab turgan xizmat yozuvni davom ettiradi va BYD ma’lumotini qayta tekshiradi. Uyquda 100% ga yetilgan bo‘lsa, keyingi 100% namuna avvalgi yaroqli kuzatuv bilan vaqt oralig‘ini chegaralashi mumkin. Zavoddan o‘tgan voqeaning sana-soati tasdiqlanmagan.[^androidclock]

[T-24](../tests/acceptance.md) zavoddagi tabiiy holatni o‘lchaydi. O‘qish jurnali Android ishlaganda mahalliy vaqt, `boot_id`, `SystemClock.elapsedRealtime()`, `uptimeMillis()`, xizmat ishga tushgan belgi, BYD SOC va zaryad holatini qayd etadi. `boot_id` yangilansa yangi boot, shu boot doirasida ikki soatning farqi ortsa tizim suspend holatidan qaytgan. Faqat yozuv uzilib qolsa, jarayon to‘xtashi yoki sensor uzilishi ham tekshiriladi. Sinovda maxsus uyg‘otish yoki doimiy wakelock ishlatilmaydi. Plug, eshik/qulf hodisalari va zaryad bosqichlari alohida vaqtlanadi. Parkda Android’ni uyg‘oq saqlaydigan mavjud ilova sozlamalari qayd etiladi, chunki ular natijaga ta’sir qilishi mumkin.[^androidclock][^dl3parked]

## Linux yadrosida zaryad kabeli bilan uyg‘onish

Qurilma hisoboti **trinket**, `15.1.22.2304160.1`, `Di3.0_USER_SIGN_SM099_202304162337_Q2700` va `autoservice` xizmatini tasdiqlaydi. B-064 da `/sys/class/power_supply` bo‘sh chiqqan. Oldingi asl diagnostika fayllarida kernel uyg‘onish sababi va IRQ o‘zgarishi qayd etilmagan. Shu qurilma uchun kabelga bog‘langan IRQ, uning drayveri yoki MCU quvvat siyosati hozircha aniqlanmagan.[^b][^lab]

Boshqa DiLink 3.0 inventarida avtomobil signali MCU va BYD HAL orqali Android’ga yetadi. `BYDAutoChargingDevice.getChargingGunState()` `CHARGING_GUN_CONNECT_STATE` (`0x34400032`) maydonini o‘qiydi. Bu zavod signalining Android tarafidagi manbasi. Suspend holatidagi protsessor uchun tegishli apparat uzilishi (IRQ), ishlaydigan wake yo‘li va drayver yordami kerak. Muayyan drayver `power/wakeup` maydonini chiqarsa, Linux bu mavjud mexanizm siyosatini boshqara oladi. Root jarayoni suspend payti bajarmaydi. Multimedia bloki quvvatsiz bo‘lsa, uni ishga tushirish uchun tashqi quvvat boshqaruvchisi kerak.[^oemmcu][^oemd3][^kernelirq][^kernelpolicy]

[T-25](../tests/acceptance.md) uchun root bilan o‘qiladigan asosiy diagnostika. `last_resume_reason` oxirgi resume hodisasini bildiradi. Shu sabab natijani boshqa eshik, qulf yoki tarmoq hodisasi almashtirib yuborishidan oldin mahalliy yozuvda tutish va kabel ulanmagan nazorat sikli bilan solishtirish kerak. `wakeup_sources` hisoblagichlari va IRQ birgalikda kontekst beradi. Fayllarning mavjudligi va ruxsatlari vendor kerneliga bog‘liq.[^androidwakelog][^kernelirq]

~~~sh
date -u '+%Y-%m-%dT%H:%M:%SZ'
for path in /proc/sys/kernel/random/boot_id \
            /sys/kernel/wakeup_reasons/last_resume_reason \
            /sys/kernel/wakeup_reasons/last_suspend_time \
            /sys/power/pm_wakeup_irq \
            /sys/kernel/debug/wakeup_sources; do
    printf '\n[%s]\n' "$path"
    if [ -r "$path" ]; then
        cat "$path"
    else
        printf '%s\n' 'Mavjud emas yoki o‘qish ruxsati yo‘q'
    fi
done
~~~

Kabel hodisasi uyg‘otishi tasdiqlansa, xizmat resume yoki boot ortidan BYD’dan zaryad holati va SOC’ni qayta o‘qiydi. Kabeldagi boshlanish hodisasi va **100%** yoki **zaryad tugashi** hodisasini olish imkoniyati mustaqil tekshiriladi. Birinchi uyg‘onishdan so‘ng blok yana uxlab qolsa, 100% ning aniq vaqti faqat yakun hodisasi ham kelganda yoki zavod qaydi topilganda mavjud bo‘ladi. Birinchi joriy 100% qiymat kuzatuv sifatida saqlanadi va o‘tgan hodisa uchun vaqt chegarasi bo‘lishi mumkin.

# DTC va ECU holati

Hisobotda `diagnosticsrv`, `autoservice` va `airconditioning` bor. Termux inventari IVI xizmatlarini ko‘rsatadi. BMS, ABS/ESC, quvvat, 12 V, zaryadlash, kuzov, iqlim, shina, ADAS va boshqa ECU’lardan haqiqiy DTC o‘qish uchun ruxsatli interfeys va mazkur avtomobilning servis hisobotiga solishtirish kerak. B-039–B-046 va B-055. Ayrim kuzatuvda paket so‘rovlari `Failed transaction`, `dexdump` xatosi bilan qaytgan. Qo‘shimcha hisobot ruxsat qatlamini aniqlagan. Barcha blok skani yoki kodlar ro‘yxati mavjud emas.[^lab][^b]

# Tavsiya etilgan ma’lumot shartnomasi

Har bir o‘qish qiymat, birlik, manba, qurilmadan kelgan vaqt va holatni beradi. `unavailable`, `stale`, `permission_denied` va tasdiqlanmagan ijroni ochiq ifodalash kerak. Birinchi vertikal sinov SOC va qolgan masofaga tayanadi. Iqlimda park sinovi, amal parametri, foydalanuvchi tasdig‘i va imkon bo‘lsa qayta o‘qish. OEM haydovchi xavfsizligi hamda tashqi ogohlantirishlar uchun o‘z qatlamidan foydalaniladi. [Qabul sinovlari](../tests/acceptance.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^pan18]: [Panoptes tekshirilgan 0.1.43.18 kod nusxasi](https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^permissions]: [Android permission protectionLevel](https://developer.android.com/guide/topics/manifest/permission-element)
[^openplatform]: [BYD ochiq ekotizim platformasi](https://openplatform.byd.com/)
[^odo22]: [Panoptes odometr maydonlari](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/server/VehicleControlApiHandler.java#L808)
[^trip22]: [Panoptes joriy safar masofasini o‘qish](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/byd/BydDataCollector.java#L11308)
[^charge22]: [Panoptes zaryad sessiyasi ma’lumotlari](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/monitor/SocHistoryDatabase.java#L10352)
[^oemsdk]: [BYD SDK API v1.0.5, 6.2 va 6.14](https://oip.byd.com/uploads/20210824/46cd2d7c2e878b0a1c6b066967e7f6fd.pdf)
[^oemd3]: [DiLink 3.0 framework metodlari](https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Framework_Methods.md)
[^oemprivacy]: [BYD DiLink ma’lumot yig‘ish siyosati](https://profilesys.bydauto.com.cn/dilinkapp/dilink/pad/privacys/2023-5-18.html)
[^energydatabase]: [OEM energydata bazasini o‘qish kodi](https://github.com/AndyShaman/BYDMate/blob/bd6f8eb/app/src/main/kotlin/com/bydmate/app/data/local/EnergyDataReader.kt)
[^oemapps]: [DiLink 3.0 zavod ilovalari inventari](https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_apps.md)
[^oemsignals]: [DiLink 3.0 transport signallari inventari](https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_Vehicle_Signals.md)
[^androidpower]: [Android fon jarayonlari va Doze](https://source.android.com/docs/core/power/platform_mgmt)
[^magiskboot]: [Magisk late_start xizmat skriptlari](https://topjohnwu.github.io/Magisk/guides.html#boot-scripts)
[^androidclock]: [Android SystemClock](https://developer.android.com/reference/android/os/SystemClock)
[^parkedcharge]: [Trip Recorder NG zaryad kuzatuvi](https://github.com/3freet/Trip-Recorder-NG#charging)
[^dl3parked]: [DiLink 3.0 parkdagi Android holati, Panoptes 0.1.43.22](https://github.com/samuelvoltarius/panoptes/blob/13a63afb6f102eea5633c9c6ac5397a43da25a47/app/src/main/java/at/greenchili/surfmate/daemon/AccSentryDaemon.java#L6663)
[^oemmcu]: [DiLink 3.0 avtomobil MCU va Android interfeysi](https://github.com/adricl/byd-tablet-decompiled/blob/63e2044/BYD_DiLink_Architecture.md)
[^kernelirq]: [Linux suspend va qurilma IRQ’lari](https://www.kernel.org/doc/html/latest/power/suspend-and-interrupts.html)
[^kernelpolicy]: [Linux qurilma drayverida power/wakeup](https://docs.kernel.org/driver-api/pm/devices.html)
[^androidwakelog]: [Android kernel wakeup_reasons interfeysi](https://android.googlesource.com/kernel/msm/+/android-7.1.2_r0.4/Documentation/ABI/testing/sysfs-kernel-wakeup_reasons)

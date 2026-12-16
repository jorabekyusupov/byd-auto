---
type: "Test Plan"
title: "Ochiq savollar va qabul sinovlari"
description: "Qurilma mosligi, integratsiya va o‘zbekcha ovoz uchun tekshiriladigan natijalar."
tags: ["acceptance","open-questions","hardware","voice"]
status: "draft"
generated: { by: "codex/documentation", at: "2026-11-28T17:42:56+05:00" }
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
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
---

Bu jadval keyingi qurilma va jonli integratsiya sinovlarini belgilaydi. Avvalgi dalillar [qurilma jurnali](device-results.md) va [Mac prototipi natijalari](launcher-prototype.md) da. Har bir yangi testda firmware va APK versiyalari, shartlar, kuzatilgan natija, vaqt va qolgan cheklov qayd etiladi.[^a][^b][^c][^space]

| ID | Ochiq savol | Qabul mezoni |
| --- | --- | --- |
| T-01 | Push-to-talk APK Android 10’da salon ovozini oladimi? | So‘rov ruxsati, mono PCM, haqiqiy energiya, bo‘sh yoki jim oqim, timeout, Cancel, WAV playback va fokus tekshiriladi. IVI 1920×1080 va ARM64 qayd etiladi. |
| T-02 | Vosk Uzbek yetarli tez va aniq ishlaydimi? | Space’dagi taklif bo‘yicha ruxsatli 20+ kishilik korpus va asosiy buyruq oilasiga 15+ ibora. Tinch/shovqin, ruscha aralash, sheva, son, joy, ism va qarama-qarshi iboralar. WER, to‘g‘ri intent/slot, p50/p95, RAM/CPU, qizish. Tinch salonda taklif maqsad 95% intent/slot. Noto‘g‘ri yozuvchi amal uchun qabul mezoni 0. |
| T-03 | SOC va masofa UI hamda ovozda bir xilmi? | BYD SDK qiymatlari fizik tablo bilan solishtiriladi. Uzilish, eskirgan, mavjud bo‘lmagan, 0 va normal qiymatlar ajratiladi. Matn va TTS javobi bir xil modelga tayanadi. |
| T-04 | APK qisqa/uzun rul bosishini ajrata oladimi? | OEM fokus, Launcher Bosh ekrani, Android Auto, Bluetooth qo‘ng‘irog‘i va fondagi holatda event marshruti. XiaoDi yoki telefon bilan takroriy ishga tushishni tekshirish. |
| T-05 | Launcher konditsioner va old o‘rindiqlarni boshqara oladimi? | P va 0 km/soat sharoitida konditsioner yoniq/o‘chiq, harorat birligi va qadami hamda fan tekshiriladi. Haydovchi va old yo‘lovchi o‘rindiqlarida isitish va shamollatish alohida tekshiriladi, mavjud darajalar hamda boshqa zona o‘zgarishi qayd etiladi. Qurilmadan qayta o‘qilgan holat interfeysga, adapter va natija jurnalga tushadi. Eski, noma’lum, mavjud bo‘lmagan holat va javob muddati tugashi sinovdan o‘tadi. |
| T-06 | Launcher Yandex Music’ni ochadimi va media sessiyasini boshqara oladimi? | Kartadan va ovoz bilan ochish, trek nomi, ijrochi, pauza/davom, oldingi/keyingi va bosh ekranga qaytish. Ruxsat bo‘lmaganda ilovani ochish. Yandex Navigator, radio, telefon, Android Auto, OEM XiaoDi, Panoptes yozuvi va xavfsizlik ovozi bilan audio fokus, ducking va mikrofonni tekshirish. |
| T-07 | Launch, uyqu va Home qaytishi barqarormi? | P/0 holatidagi quvvat qoidasi bir necha siklda. Sovuq boot, qisqa/chuqur uyqu, lock/screen va ruxsat bekor bo‘lishi. BYD Home va tizim panellari qaytadi, ishlatilmagan mikrofon bo‘shatiladi. |
| T-08 | Ishlayotgan USB va simsiz DiAuto keyingi versiyada ham saqlanadimi? | Xiaomi 17 bilan USB va simsiz Android Auto ishlagan. Integratsiyadan keyin ikki rejim va quvvat siklidan so‘ng avtomatik ulanish alohida tekshiriladi. Xiaomi versiyasi, Wi‑Fi rejimi va qo‘l aralashuvi kerak bo‘lgan holat yoziladi. |
| T-09 | Launcher tanlangan Yandex ilovasini ochadimi va manzil yubora oladimi? | Yandex Navigator va Yandex Maps uchun Xarita tugmasi, ovozli ochish, saqlangan manzil, marshrut ko‘rinishi, ilova mavjud bo‘lmagan holat va Launcher’ga qaytish. Yonma-yon rejimda Yandex va Bosh ekran bir vaqtning o‘zida ko‘rinishi, marshrut va audio, to‘liq ekranga o‘tish, uyqudan turish va Bosh ekranga qaytish ham tekshiriladi. Android Auto sessiyasi va o‘zbekcha burilish ovozi alohida tekshiriladi. |
| T-10 | Oflayn va tarmoq qaytishi qanday? | Vosk/mahalliy audio internetsiz ishlaydi. OEM oflayn katalogi haqiqiy sinov bilan farqlanadi. Bulut faqat tanlanganda. Tarmoq qaytganda yozuvchi amal o‘zicha takrorlanmaydi. |
| T-11 | Mustaqil o‘zbekcha wake word foydalimi? | Fon musiqa, podkast, o‘xshash so‘zlar, o‘rindiq zonalari, OEM raqobati, ekran o‘chiq, uyqu, sezgirlik, quvvat va indikator. Yolg‘on uyg‘onish bir soatga nisbatan o‘lchanadi. |
| T-12 | OEM ogohlantirish audio egasi qaysi? | Har hodisaga source/kanal/model/til/ustuvorlik. Zavod audio, cluster, buzzer, navigatsiya, ADAS, park va AVAS alohida. OEM tovushi uchun hujjat, servis yoki tabiiy hodisa dalili. |
| T-13 | Launcher kWh sig‘imi va OEM SOH’ni aniq ko‘rsatadimi? | BYD SOH registri va qolgan energiyaning birligi fizik qurilmada tekshiriladi. Bir xil vaqtdagi kWh va SOC asosidagi to‘liq sig‘im taxmini tekshiriladi. BMS energiyasi, taxminiy to‘liq sig‘im, SOC va OEM SOH o‘z yorlig‘i bilan chiqadi. |
| T-14 | Ruxsatli DTC skani qaysi ECU’larni qamraydi? | Mazkur mashina servis hisoboti va ruxsatli diagnostika natijasi blok bo‘yicha solishtiriladi. BMS, ABS/ESC, zaryad, kuzov, iqlim va boshqalarda javob/xato/mavjud emas holati. |
| T-15 | Cluster/HUD’da aynan qaysi chiqish mavjud? | Concise, Classic/Fashion, HUD metadata, cluster’dagi burilish, to‘liq nav video va custom UI mustaqil dalillar. Android display va OEM xizmat aniq versiya bilan. |
| T-16 | O‘zbek OEM til paketi va BYD Account mumkinmi? | BYD yoki importyor aynan VIN/firmware bo‘yicha til, SDK va Cloud/egasi bog‘lanishini tasdiqlaydi. USB modem, telematik SIM, wake masofadan har biri o‘z natijasiga ega. |
| T-17 | Paketlash va o‘rnatish yo‘li qay biri barqaror? | Fork yoki ruxsatli adapter, bitta/ko‘p APK, Home roliga o‘tish va OEM qaytishi, imzo/yangilanish, litsenziyalar, offline model checksum, oldingi versiyaga qaytish. |
| T-18 | AI taklifidan mashina amali qanday himoyalanadi? | Registrda bo‘lmagan tool, yaroqsiz slot, noto‘g‘ri zona, eski telemetriya, tasdiqsiz write, qayta urinish va internet uzilishi orqali kutilgan rad holatlari. Imkon bo‘lsa ijro readback va aniq audit. |
| T-19 | OEM firmware yangilanishi foyda beradimi? | Firmware mosligi va imzosi tasdiqlanadi. Ruslashtirish, Magisk, A/B va tiklash yo‘li. Bitta aniq tuzatiladigan holat va yangilanishdan keyin Launcher/DiAuto/Panoptes/Voice qayta sinovi. |
| T-20 | Kinex Mizu yoki Kim fallback varianti bormi? | Kinex’da ishga tushish xatosini yozadigan reliz va OEM log bilan sabab aniqlanadi. Kim/Dashline/Open Car Launcher sinovida Home, Android 10 moslik, jonli kartalar va qaytish alohida. |
| T-21 | MacBook USB ADB yoki Wi-Fi fallback barqarormi? | MacBook USB inventari va adb status alohida. Termux SSH va egasi tasdiqlagan Wi‑Fi ADB qayta ulanishi, port/rol, uyqu va ruxsatni bekor qilish holatlari. |
| T-22 | Zavoddan oxirgi 100% zaryad vaqti, ODO va tablo safar hisoblagichlari o‘qiladimi? | ODO, ikkita OEM masofa va vaqt hisoblagichi tablo bilan solishtiriladi. P holatida egasi reset qilsa, start vaqtiga oid OEM signallar, oldingi va keyingi qiymatlar, birlik hamda haqiqiy 0 qayd etiladi. Shu firmware’dagi zavod xizmatlari va mavjud bo‘lsa `energydata` jadvallari o‘qish rejimida ko‘riladi. Nomzod 100% vaqti kuzatilgan zaryad va qurilma qayta yoqilgandan keyingi qiymat bilan solishtiriladi. |
| T-23 | Yangi safarlar, tablo resetlari va 100% zaryad avtomatik saqlanadimi? | Qisqa to‘xtashli va uzilishdan keyin tiklangan safarda boshlanish/tugash, davomiylik, km va SOC tekshiriladi. Qayta yoqish yoki OEM safar importi dublikat bermaydi. Haqiqiy reset, birinchi yuklanishdagi 0 va xizmat uzilishi ajratiladi. 100% da tugagan, 100% dan oldin uzilgan, 100% ko‘rinib hali faol bo‘lgan va chuqur uyquda o‘tgan zaryad alohida tekshiriladi. Kuzatilmagan vaqt aniqligi ochiq ko‘rsatiladi. |
| T-24 | Avtomobil OFF holatida kabel ulanganida Android va fon xizmati ishga tushadimi? | Odatdagi AC sessiyasida o‘chirgandan keyin darhol va chuqur uyqu kuzatilganidan keyin ulash alohida tekshiriladi. Plug, eshik/qulf, zaryad boshlanishi, Android boot yoki resume, fon xizmati ishga tushishi va BYD signallari vaqti solishtiriladi. `boot_id`, Android soatlari va xizmat belgisi orqali ekran, suspend va boot farqlanadi. Kamida bir to‘liq siklda 100% hamda BYD tugash hodisasi yetib kelishi tekshiriladi. |
| T-25 | Zaryad kabeli DiLink yadrosidagi uyg‘onish manbasiga bog‘langanmi? | Root orqali mavjud `last_resume_reason`, `last_suspend_time`, `pm_wakeup_irq` va `wakeup_sources` o‘qiladi. Suspendga kirgani va boot identifikatori qayd etiladi. Kabel ulangan sikldagi sabab, vaqt va hisoblagichlar kabel ulanmagan hamda eshik/qulf hodisasi bo‘lgan sikllar bilan solishtiriladi. Ishonchli apparat mosligi aniqlansa, 100% va zaryad tugashida hodisa kelishi ham tekshiriladi. Sinov kernel quvvat siyosatiga yozuv kiritmasdan boshlanadi. |
| T-26 | DeepSeek jonli kalit bilan ovozli yordamchi va analitikada ishlaydimi? | Flash va V4 Pro’da bir ovozli o‘qish savoli va bir avto tahlili bajariladi. Tanilgan gap, model javobi va TTS mosligi, kechikish, kalit yoki tarmoq xatosi, bekor qilish va ovoz yozuvi uzatilmasligi tekshiriladi. |
| T-27 | Jonli telemetriya eksporti Bosh ekran, ovoz va analitikada bir xil raqam beradimi? | OEM ODO va Trip miqdorlari tablo bilan, 100% va safarlar recorder dalili bilan solishtiriladi. BYD SOH, yozuv vaqti, nol, noma’lum maydonlar va kWh/100 km qamrovi tekshiriladi. Namuna va jonli eksport ekranda manba bo‘yicha farqlanadi. |
| T-29 | Daemon’ga begona jarayon kira oladimi? | `0.4.3` da Launcher ishlayotganda va to‘xtagandan keyin `nc 127.0.0.1 19979` va ikkinchi sinov ilovasi bilan `hello`/`call` yuboriladi. Kutilgan natija: `auth` xatosi yoki ulanishning UID bo‘yicha rad etilishi, daemon jurnalida `rejected connection from uid` yoki `authentication failed`. Launcher’ning o‘zi qayta ulanadi va telemetriya davom etadi. `BydSdkPolicy` dan tashqaridagi setter (`setChildLockState`) `DENIED` qaytaradi. |
| T-30 | Javobi yo‘qolgan yozuv qayta yuboriladimi? | Har bir iqlim va rekuperatsiya bosishida daemon jurnalida bitta `call` bo‘lishi kerak. Daemon buyruq o‘rtasida to‘xtatilsa, UI `Tasdiqlanmadi` ko‘rsatadi va ikkinchi yozuv chiqmaydi. `0.3.0` dagi 5 setter (`wind 1→2→1`, `foot→face→foot`, `internal→external→internal`, `defrost false→true→false`, `regen 2→1→2`) qayta tasdiqlanadi. Rekuperatsiya D holatida ham ishlaydi (D-026). |
| T-31 | Launcher yashirin bo‘lganda safarlar yoziladimi? | Yandex Navigator yoki DiAuto oldinda turgan holatda kamida 2 km yuriladi. Safar jurnali va Trip 1/2 ODO bilan mos keladi. `am force-stop` dan keyin davom etayotgan safar tiklanadi va 100% zaryad dublikat bermaydi (tuzatish rejasining 2-bosqichi). |
| T-28 | Launcher o‘z kaliti bilan DiLink’dagi mahalliy ADB diagnostikasini ishlata oladimi? | BYD ekranida Launcher kalitini tasdiqlash va qayta ulanish, `autoservice` mavjudligi, ADB UID, Statistic, Instrument va Power SDK klasslari hamda Launcher va shell ruxsatlari qayd qilinadi. Diagnostika shu sessiyada yangi SDK o‘qishini ko‘rsatadi. O‘qish ruxsati bo‘lsa, jonli qiymatlar T-03, T-13 va T-22 bo‘yicha tekshiriladi. |

[^lab][^space] · [Qarorlar](../decisions/project.md) · [Modullar](../integrations/product.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

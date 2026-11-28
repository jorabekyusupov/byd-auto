# Launcher HTML ko‘rigi

[HTML prototip](../../prototypes/launcher/index.html) faylini brauzerda ochish mumkin. Bosh ekran uchun asosiy o‘lcham 1920×1080. Navbatdagi maket tanlovi uchun keng xarita chapda, batareya va Yandex Music o‘ngda joylashtirildi.

## Vizual ko‘rik

- [1672×941 dizayn namunasi](target.png) va [shu o‘lchamdagi brauzer ko‘rinishi](home-1672.png) yonma-yon solishtirildi. Joylashuv, o‘qish tartibi, tugma o‘lchamlari va ranglar tayanch bo‘ldi. HTML o‘zining namuna xaritasi, Material Symbols piktogrammalari va soddalashtirilgan muqovasidan foydalandi.
- [1920×1080 tungi rejim](home-1920.png), [kunduzgi rejim](day-1920.png), [batareya va masofa tafsilotlari](battery-details.png), [ovozli yordamchi](voice-preview.png), [avto analitikasi](analytics-preview.png) va [375 px ko‘rinish](small-375.png).
- Pastki iqlim paneli qo‘shilgach, xarita va yon kartalar [avvalgi ko‘rinish](baseline-before-climate.png) bilan solishtirildi. [Faol iqlim namunasi](climate-active.png) konditsioner 23 °C, haydovchi isitishi 2 va old yo‘lovchi shamollatishi 1 holatini ko‘rsatadi.
- Built-in ImageGen orqali tayyorlangan [promptlar](image-prompts.txt). Xarita grafikasi tasviriy. Marshrut va joy nomlari UI holatlarini ko‘rsatish uchun kiritilgan.

## Tekshiruv

Google Chrome’da lokal HTML ochilishi, manzil tanlash, xaritani yaqinlashtirish, klaviaturadan surish, katta ko‘rinishni yopish, batareya oynasi, musiqa tugmalari, yordamchining mahalliy namunalari, kun/tun va xarita ilovasi sozlamasi sinovdan o‘tdi. 1920×1080, 1672×941, 1366×768, 844×390 va 375×812 o‘lchamlarda gorizontal siljish aniqlanmadi. Ekran va dialoglar uchun axe-core’ning qo‘llangan qoidalarida muammo chiqmadi. [Tekshiruv dalili](visual-evidence.json)

Konditsioner holati, AC o‘chiq paytdagi harorat tugmalari, namuna harorat chegaralari, o‘rindiqlar sikli va boshqaruvlarning klaviaturadan ishlashi tekshirildi. To‘liq xarita ochilganda yashirin boshqaruvlar fokusdan chiqarildi. Panoptes telemetriyasi, iqlim, mahalliy yordamchi javoblari, Yandex va DiAuto ilovalari bilan bog‘lanish holatlari namunaviy. Haqiqiy BYD displeyi va Android ilovalari bilan ishlash keyingi integratsiya sinoviga tegishli. [Qurilma sinov rejasi](../knowledge/tests/acceptance.md)

Chrome’ning sinov mikrofoniga o‘zbekcha audio berildi. Mahalliy Vosk tanigan ibora sinovdagi DeepSeek Flash so‘roviga qo‘shildi. eSpeak NG tayyorlagan javob brauzerda ijro etildi. Tanilgan iboralar sinov yozuvi bilan qisman mos tushdi. DeepSeek V4 Pro bilan analitika namuna va mahalliy eksport orqali sinovdan o‘tdi. Sarf faqat energiyasi bor safarlardan hisoblandi. Eksportdagi joylashuv va VIN maydonlari servisga yuborilmadi. DeepSeek uchun sinov javoblari ishlatildi. Jonli DeepSeek, salon mikrofoni va avtomobil ma’lumotlari bilan sinov ochiq. [DeepSeek’ni ishga tushirish](../../prototypes/launcher/README.md)

ODO, Trip 1 va Trip 2 yuqori panelda va «Batafsil» oynasida bir xil namuna qiymatlarini ko‘rsatadi. Kichik ekranda uchalasi yuqori panelning ikkinchi qatorida joylashadi. «Batafsil» oynasida oxirgi zaryad sanasining zavod manbasi tasdiqlanmagani ko‘rsatilgan. Escape tugmasi fokusni «Batafsil» tugmasiga qaytaradi. [BYD zavod interfeyslari](../knowledge/integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa)

Batareya kartasida oxirgi 100% zaryadning namunaviy sana-soati «Batafsil» tugmasi yonida tekshirildi. [1920×1080 ko‘rinish](home-1920.png) · [375 px ko‘rinish](small-375.png)

## Manbalar

Uizze’ning ochiq ish jarayoni va vizual ko‘rik qo‘llanmalari qo‘llandi. Alohida Uizze MCP materiallari uchun sessiya mavjud bo‘lmagan. Katta boshqaruv elementlari va qisqa matn yo‘nalishi Android for Cars tavsiyalari bilan tekshirildi. [Uizze kutubxonasi](https://uizze.com/?platform=Web&library=design-packs#explore) · [Android dizayn tamoyillari](https://developer.android.com/design/ui/cars/guides/foundations/design-principles)

Plus Jakarta Sans va Material Symbols litsenziyalari prototipning asset papkasida saqlangan. [Material Symbols](https://developers.google.com/fonts/docs/material_symbols)

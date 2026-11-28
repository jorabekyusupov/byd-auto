---
type: "Architecture"
title: "BYD Auto — bitta mahsulot, beshta texnik qatlam"
description: "Launcher, DiAuto, BYD SDK, Voice Assistant va AI chegaralari va integratsiya shartlari."
tags: ["architecture","launcher","diauto","byd-sdk","voice-assistant","ai"]
status: "draft"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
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
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
---

# Mahsulot

Egasi 2023-yilgi, Champion’dan oldingi Song Plus EV’da Launcher, DiAuto va Voice Assistant + AI imkoniyatlarini **bitta loyiha** sifatida ulashni belgilagan. BYD telemetriyasi uchun bevosita zavod SDK usullari tanlangan. Panoptes avvalgi tadqiqot manbasi hisoblanadi. [D-023](../decisions/project.md).

| Qatlam | Javobgarlik | Bog‘lanish |
| --- | --- | --- |
| [Launcher](../components/launcher.md) | Bosh ekran, xarita, batareya va media kartalari, iqlim hamda ilova yorliqlari | Proyeksiyani ochadi va holatini ko‘rsatadi. Jonli qiymatlar avtomobil adapteridan. |
| [DiAuto](../components/diauto.md) | Android Auto sessiyasi, USB va Bluetooth/Wi-Fi yo‘li, proyeksiya audio va video | Telefon bilan proyeksiya. Launcher ochishi yoki qaytishi, mikrofon va audio ustuvorligi kelishiladi. |
| [BYD SDK](vehicle-interface.md#launcher-02-uchun-byd-telemetriyasi) | SOC, masofa, energiya, SOH, ODO va Trip 1/2 | Launcher’dan ruxsatli o‘qish. Iqlim boshqaruvining yozish qobiliyati alohida tekshiriladi. |
| [Voice Assistant](../components/voice-assistant.md) | Muloqot sessiyasi, mikrofon, o‘zbekcha ASR, qat’iy lug‘at va TTS | O‘qish va validatsiya qilinadigan buyruq. Telefon, OEM assistent va proyeksiya bilan audio fokus. |
| [AI](../components/ai.md) | DeepSeek orqali ovozli yordamchi javobi va avto analitikasi | Tanilgan gap va tegishli telemetriya asosida javob. Tiplangan amal taklifi va mahalliy ijro qurilma integratsiyasining keyingi bosqichida. |

Avvalgi kod va qurilma dalillari A-022–A-030 va B-077–B-079 da. HTML prototipida Bosh ekran, mikrofon oqimi va fayldan avto analitikasi sinovdan o‘tgan. DiLink’da modullarning birga ishlashi ochiq. Boshlang‘ich paketlash taklifi Launcher va Voice’ni bitta APK’da, DiAuto’ni alohida APK’da boshlash. Launcher avval odatiy APK sifatida ishga tushadi. Home roli keyingi qurilma sinovida. Yakuniy paketlash qarori D-005 va D-006 da.[^a][^b][^c][^space]

# Shartnomalar

- **Ilova ochish.** Launcher proyeksiyani ishga tushiradi, tasdiqlangan sessiya holatini kutadi, DiAuto yo‘q/ulanmagan/ajralgan holatlarini ko‘rsatadi va Home’ga qaytishni saqlaydi. Broadcast, Android intent yoki boshqa ruxsatli ABI mosligi tekshiriladi.
- **Avtomobil ma’lumoti.** Qobiliyat, versiya, maydon, birlik, namuna vaqti, manba, xato holati. Avtomobil ishlayotgan paytda UI va Voice bir xil ma’lumot semantikasidan foydalanadi. [Avtomobil interfeysi](vehicle-interface.md)
- **Media holati.** IVI sessiyasi, Android Auto, musiqa, telefon qo‘ng‘irog‘i va OEM ogohlantirish faoliyatini hisobga oladi. Mikrofon yoki audio egasi band bo‘lsa foydalanuvchiga aytiladi. [Audio va navigatsiya](audio-and-navigation.md)
- **Buyruq.** `intent_id`, tiplangan parametrlar, imkoniyat va holat, ruxsat, qisqa muddatli tasdiq, ijro ID, vaqt va readback. Misol `telemetry.range.get`, `media.pause`, `nav.route.preview` yoki `climate.temperature.set`. Son, birlik va zona alohida. Tasdiqdan so‘ng shartlar ijro vaqtida qayta baholanadi. Natija `ok`, `unsupported`, `ambiguous`, `denied`, `stale`, `timeout` yoki `not_confirmed`. Bir amal tasdiqlanmasdan yana yuborilmaydi.[^space]
- **Versiya va hayot sikli.** Qurilma imkoniyatlar xaritasi firmware bilan saqlanadi. Ruxsat bekor bo‘lsa UI holatni ko‘rsatadi. Qayta ulanishda o‘qish yangilanadi. Audio yozuvi, butun transkript, VIN, token, kontakt va aniq lokatsiya odatiy ops auditga yozilmaydi. UI va modul bor bo‘lsa wake/reconnect sinovlari bog‘lanadi.

# Launcher yaratish bosqichlari

Yo‘l xaritasi 2023-yilgi Champion’dan oldingi Song Plus EV, DiLink 3.0 va Android 10 uchun. HTML prototipi Mac’da ko‘rilgan. Launcher APK Android 10 emulyatorida DiAuto’ni ochdi va undan qaytdi. Launcher 0.2.0 ichiga bevosita BYD SDK telemetriyasi qo‘shildi. Fizik DiLink’da OEM ruxsati va zavod qiymatlari bilan moslik tekshiruvi ochiq. Paketlash bo‘yicha tavsiya Launcher ichida ovozli yordamchini rivojlantirish va mavjud DiAuto’ni alohida APK sifatida ochish. Yakuniy paketlash D-005 va D-006 bo‘yicha ochiq. [HTML sinovlari](../tests/launcher-prototype.md) · [APK sinovlari](../tests/launcher-android.md) · [Telemetriya sinovlari](../tests/launcher-telemetry.md) · [Qurilma profili](../vehicle/profile.md) · [Qarorlar](../decisions/project.md).

| Bosqich | Ish va natija | Qabul mezoni |
| --- | --- | --- |
| **0. HTML prototipi** | Mavjud 1920×1080 Bosh ekran maketi. Keng xarita, batareya, Yandex Music, ODO va Trip 1/2, iqlim, ovoz va analitika oynalari APK uchun namuna. | Chrome’da joylashuv va asosiy amallar sinovdan o‘tgan. Ma’lumotlar va avtomobil amallari brauzerda namunaviy. [Prototip dalili](../tests/launcher-prototype.md). |
| **1. Android APK va DiAuto** | Bosh ekranni Android 10 uchun odatiy APK qilib qurish. 1920×1080 ko‘rinish, kun/tun, Android Auto va BYD bosh ekraniga qaytish tugmalari. DiAuto’ni Android Auto tugmasidan ochish. | APK DiLink’da o‘rnatiladi va ochiladi. Xiaomi 17 bilan USB hamda simsiz DiAuto’dan Bosh ekranga qaytiladi. Telefon ulanmagan va DiAuto o‘rnatilmagan holatlar ko‘rinadi. [T-07, T-08, T-17](../tests/acceptance.md). |
| **2. Jonli avtomobil ma’lumoti** | SOC, qolgan masofa, kWh sig‘imi, BYD SOH, zavod ODO va Trip 1/2 uchun BYD SDK o‘quvchi qo‘shildi. Bosh ekran va batafsil oyna umumiy telemetriya modelidan foydalanadi. | Fizik DiLink’da SDK ruxsati va tablo solishtirishi ochiq. Nol, eskirgan va mavjud bo‘lmagan holatlar sintetik sinov bilan tekshirildi. [APK sinovi](../tests/launcher-telemetry.md) · [T-03, T-13, T-22](../tests/acceptance.md). |
| **3. Yandex xaritasi va musiqa** | O‘rnatilgan Yandex Navigator yoki Yandex Maps’ni Launcher’dan ochish. Bosh ekran va faol marshrut uchun avval yonma-yon rejimni sinash. Zarur bo‘lsa Launcher ichidagi MapKit va marshrut uchun NaviKit variantini baholash. Yandex Music’da trek ma’lumoti va ijro tugmalarini ulash. | Xarita Bosh ekran ochiq paytda ko‘rinadi. To‘liq Yandex yoki DiAuto oynasidan qaytilganda Bosh ekran tiklanadi. Media sessiyasiga kirish va audio fokus sinovdan o‘tadi. [T-06, T-09](../tests/acceptance.md). |
| **4. Safarlar va 100% zaryad tarixi** | BYD signallaridan safar boshlanishi/tugashi, davomiylik, km, SOC va mavjud kWh ni mahalliy bazaga avtomatik yozish. Tablo resetini kuzatish. 100% ga yetish va zaryad tugashini alohida qayd etish. | Faol Android’da yangi safar va zaryad saqlanadi. Qayta yuklash dublikat chiqarmaydi. Kabel OFF holati va chuqur uyquda alohida sinovdan o‘tadi. Hodisa uxlab turganda o‘tsa, dalilga qarab interval yoki «ma’lumot yo‘q» chiqadi. [T-22–T-25](../tests/acceptance.md). |
| **5. Ovozli yordamchi va DeepSeek analitikasi** | «Ovoz → Gapirish» orqali salon mikrofoni, mahalliy o‘zbekcha ASR/TTS, jonli SOC va qolgan masofa. «Ilovalar → Avto analitikasi» orqali batareya, masofa va mavjud tarix tahlili. DeepSeek Platform kaliti serverda saqlanadi. | «Zaryad necha foiz?» va «Qancha yo‘l qoldi?» javoblari Bosh ekran qiymatiga mos. Salon shovqini, DiAuto bilan mikrofon, tarmoq uzilishi, ovozli javob va ikkala model haqiqiy kalit bilan sinovdan o‘tadi. Tarix mavjud bo‘lganda safar ko‘rsatkichlari mahalliy yozuv bilan solishtiriladi. [T-01–T-03, T-10, T-26–T-27](../tests/acceptance.md). |
| **6. Iqlim va o‘rindiqlar** | Avval AC, harorat va old o‘rindiqlarning holatini chiqarish. Keyin tasdiqlangan adapter orqali AC, harorat hamda haydovchi va old yo‘lovchi isitishi va shamollatishini boshqarish. Ovozli boshqaruvga tiplangan, ruxsatli amallarni ulash. | Mashina park holatida tugma, zona, amal natijasi va haqiqiy qiymatni qayta o‘qish tekshiriladi. Tasdiqsiz yoki eskirgan holatdagi amallar rad etiladi. [T-05, T-18](../tests/acceptance.md). |
| **7. Asosiy Launcher va reliz** | Odatiy APK barqaror ishlagach Android Home roli, avtomatik ochilish, yangilash va BYD bosh ekraniga qaytishni sinash. | Sovuq ishga tushish, qisqa va chuqur uyqu, DiAuto/Yandex’dan qaytish, oldingi versiyaga qaytish va zavod bosh ekranini tiklash bir necha marta tekshiriladi. [T-07, T-17](../tests/acceptance.md). |

**Birinchi avtomobilda ishlatiladigan versiya uchun taklif.** 1–3-bosqichlar Bosh ekran, DiAuto, jonli batareya va masofa, xarita hamda musiqani beradi. 100% zaryad sanasi uchun 4-bosqichdagi tasdiqlangan hodisa ishlatiladi. Iqlim tugmalaridan jonli boshqarish 6-bosqichda ulanadi.

APK ochilgach Yandex va telemetriya ishlarini parallel olib borish mumkin. Salon mikrofoni va o‘zbekcha ovoz ham erta tekshiriladi. Jonli ovoz javobi 2-bosqichga, safar va zaryad tarixi tahlili 4-bosqichga tayanadi. Rul tugmasi, uyg‘otish iborasi, OEM ovozini o‘zgartirish va tablo/HUD uchun alohida qurilma sinovlari saqlanadi. [T-04, T-11–T-12, T-15](../tests/acceptance.md).

[Texnik qarorlar](../decisions/project.md) · [Qabul mezonlari](../tests/acceptance.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

---
type: "Test Record"
title: "Launcher HTML prototipi sinovlari"
description: "Bosh ekran, o‘zbekcha ovoz va avto analitika uchun Mac va Chrome’da kuzatilgan natijalar."
tags: ["launcher","prototype","browser-test","voice","analytics"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T19:44:02+05:00" }
sources:
  - id: c
    resource: "/references/chat-c.md"
    title: "Loyiha chati, C-015, C-016 va C-025–C-028"
  - id: review
    resource: "../../launcher-preview/review.md"
    title: "Launcher HTML ko‘rigi"
  - id: evidence
    resource: "../../launcher-preview/visual-evidence.json"
    title: "Brauzer ko‘rigi dalili va fayl SHA-256 qiymatlari"
  - id: setup
    resource: "../../../prototypes/launcher/README.md"
    title: "Prototipni ishga tushirish va telemetriya formati"
---

# Muhit

2026-11-28, MacBook, Node.js 22, Chrome 158.0.8127.88. Bosh o‘lcham 1920×1080. 1672×941, 1366×768, 844×390 va 375×812 o‘lchamlar ham tekshirildi. Foydalanilgan real qurilma dalillari [qurilma sinovlari jurnalida](device-results.md) saqlanadi.[^c][^review][^evidence]

| Navbat | Sinov | Kuzatilgan natija |
| --- | --- | --- |
| C-015 | Bosh ekran, xarita, navigatsiya va media namunalari | Mahalliy HTML ochildi. Xaritani yaqinlashtirish, surish, namuna manzilini almashtirish, to‘liq xaritadan qaytish, trek tugmalari va kun/tun ishladi. Beshta o‘lchamda gorizontal siljish aniqlanmadi. |
| C-016 | Konditsioner va old o‘rindiqlar | AC holati, AC o‘chiq paytdagi bloklangan harorat tugmalari, 16–30 °C namuna chegarasi va 0–2 darajalar tekshirildi. Haydovchi tugmasi yo‘lovchi zonasini o‘zgartirmadi. |
| C-025–C-026 | ODO, Trip 1/2 va 100% zaryad sana-soati | 1920×1080 va 375 px da joylashuv ko‘rildi. Yuqori panel va tafsilotda uch masofa bir xil namuna qiymatida. Batareya kartasida `27.11.2026 · 22:40` namuna sanasi, tafsilotda zavod manbasi holati chiqdi. |
| C-027–C-028 | Ovozli yordamchi va DeepSeek Flash | Chrome’ning sinov mikrofonidan o‘zbekcha audio yuborildi. Mac’da Vosk ayrim so‘zlarni to‘g‘ri tanidi, ayrimlarini xato chiqardi. eSpeak NG WAV javobi pleyerda ijro etildi. Rejim almashganda yozuv bekor qilindi. Ko‘rikdagi tayyor tanilgan ibora va DeepSeek javobi namunaviy. |
| C-028 | Avto analitikasi va DeepSeek V4 Pro | Namuna va mahalliy JSON eksporti tekshirildi. Nol qiymat chiqdi, vaqt bo‘lmasa maydon tushirildi. Sarf faqat energiyasi mavjud safarlardan hisoblandi. VIN va joylashuv kabi qo‘shimcha maydonlar uzatilmadi. Yo‘q yoki yaroqsiz eksportda xato chiqdi. Tahlil 1920×1080 oynaga sig‘di, 375 px da gorizontal siljish kuzatilmadi. |
| C-028 | API va kirish imkoniyati | API kaliti yo‘qligi, provider xatosi, yaroqsiz va katta WAV, begona origin, registrdan tashqari model hamda umumiy matn endpointiga POST rad etilishi tekshirildi. Ovozni ijro qilish va analitika oynalarida va mavjud ekranda qo‘llangan axe-core qoidalari buzilmadi. |

DeepSeek Flash va V4 Pro uchun javoblar sinov servisidan olingan. Salon mikrofoni, haqiqiy DeepSeek API kaliti, jonli DiLink eksporti, Yandex oynalarini ochish, Android Auto’dan qaytish va fizik iqlim amallari uchun [qabul sinovlari](acceptance.md) ochiq.[^setup]

[Bosh ekran 1920×1080](../../launcher-preview/home-1920.png) · [Batareya](../../launcher-preview/battery-details.png) · [Iqlim](../../launcher-preview/climate-active.png) · [Ovozli yordamchi](../../launcher-preview/voice-preview.png) · [Avto analitikasi](../../launcher-preview/analytics-preview.png).

[^c]: [BYD Song Plus uchun dastur yaratish](../references/chat-c.md)
[^review]: [Launcher HTML ko‘rigi](../../launcher-preview/review.md)
[^evidence]: [Brauzer ko‘rigi dalili](../../launcher-preview/visual-evidence.json)
[^setup]: [Ishga tushirish va telemetriya formati](../../../prototypes/launcher/README.md)

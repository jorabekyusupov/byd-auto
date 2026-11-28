---
type: "Reference"
title: "Panoptes Rules — imkoniyatlar inventari"
description: "Qurilma sxemasidan qaytgan 66 signal va 129 amal turining qamrovi."
tags: ["panoptes","automation","signals","actions"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: pan22
    resource: "https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22"
    title: "Panoptes 0.1.43.22 relizi"
---

28-noyabr Space hujjatida ushbu qurilmadagi Panoptes Rules sxemasi **66 signal turi va 129 amal turi** qaytargani qayd qilingan. Quyida katalog oilalari keltirilgan. Bir xil ECU, komplektatsiya, firmware, ruxsat va holatda har bir signal yoki amal alohida tekshiriladi. Qoidalar katalogi ovoz yordamchisining ijro ro‘yxatiga to‘liq ko‘chirilmaydi.[^a][^space][^pan22]

# Signallar

| Oila | Katalog qamrovi |
| --- | --- |
| Tizim | Quvvat, vaqt, kun/tun, oy va hafta kuni, Wi‑Fi va tarmoq nomi, Bluetooth va qurilma, joy, tizim startup, MQTT. |
| Haydash | Uzatma, haydash holati, regeneratsiya, tezlik, gaz, tormoz, rul burchagi, yo‘l qiyaligi. |
| Kuzov | Oyna foizi va holati, eshik/qopqoq, qulf, ochilish usuli va oson kirish. |
| Sensor va energiya | SOC, maqsad foiz, qolgan masofa, yomg‘ir, qo‘ng‘iroq, zaryad va ulagich, SOH, kalit batareyasi, 12 V va kuchlanish, umumiy katalogdagi bak darajasi, PM2.5 va artgich. |
| Yoritish | Chiroq, ambient, burilish signali va avtomatik faralar. |
| Xavfsizlik | Tezlik, salonda bola, ko‘r zona, orqa kesishuvchi transport, eshik ochish ogohlantirishi, shina bosimi/sizishi, to‘siq, kamar va o‘rindiq bandligi. |
| Iqlim | O‘rindiq isitish/sovitish, rul isitish, konditsioner daraja/holat, ichki va tashqi harorat. |
| Kuzatuv va qoida | Guardian uyg‘onishi, xavf darajasi, obyekt aniqlash va o‘zgaruvchi. |

# Amallar

| Oila | Katalog qamrovi |
| --- | --- |
| Tizim/ekran | Bildirishnoma, xabar, dialog, ilova, split screen, tizim tugmasi, skrinshot, IVI reboot, displey yo‘naltirish, Wi‑Fi/Bluetooth/data, MQTT, tizim buyrug‘i, yorqinlik, ekran quvvati, burilish. |
| Media | Kanal yoki media ovozi, playback, balandroq/pastroq, audio/video fayl, ovozni to‘xtatish, TTS, Panoptes xulosasi. |
| Kuzov | Oynalar, ko‘zgu avtomatik yoki qo‘lda yig‘ish, shamollatish, bagaj, tom parda, lyuk, o‘rindiq/ko‘zgu xotirasi, bolalar qulfi, simsiz quvvatlagich, qulf, avtomobilni topish. |
| Yoritish | DRL, fara rejimi/balandligi, avariya, salomlashish chirog‘i, salon chirog‘i, musiqa bilan yorug‘lik, ambient rang/yorqinlik/holat. |
| Iqlim | AUTO/SYNC, taymer, faqat fan, rul isitish, old/orqa defrost, aylanish, AC quvvat, jadval, harorat/fan daraja yoki qadam, o‘rindiq isitish/sovitish, Camping. |
| Zaryad va haydash | Zaryad reja/jadval/hozir, wallbox va tok, zaryad rejimi, AC tok chegarasi, tormoz rejimi, haydash rejimi, regeneratsiya, rul hissi. |
| Kamera | Guardian, ish va yozuv rejimi, lahzani saqlash, kamera oynasi, ko‘rinish, ko‘r zona oynasi va fisheye. |
| ADAS | Tezlik, ESP, iTAC, bola, ko‘r zona, belgi/svetofor, old/orqa kesishuvchi transport va tormoz, eshik, to‘qnashuv, favqulodda qator/tormoz, qator yordami. Bu oila tegishli xavfsizlik qatlamining moslik inventari. |
| Qoida oqimi | Pauza, kutish, o‘zgaruvchi, qo‘shish, hisoblash, qiymat, takrorlash, If/Otherwise, amallar guruhi va qoida boshqaruvi. |

[Signal kodi](https://github.com/samuelvoltarius/panoptes/blob/v0.1.43.22/app/src/main/java/at/greenchili/surfmate/automation/condition/Conditions.java) · [Amal kodi](https://github.com/samuelvoltarius/panoptes/blob/v0.1.43.22/app/src/main/java/at/greenchili/surfmate/automation/action/Actions.java) · [Panoptes](panoptes.md) · [Ruxsatlar](../integrations/vehicle-interface.md)

Qurilmadagi amaliy avtomatlashtirish A-028 dagi quvvat hodisasi, 15 soniya kutish, **P** va **0 km/soat** sharti. [Launcher sinovi](launcher.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^pan22]: [Panoptes 0.1.43.22 relizi](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22)

---
type: "Research Method"
title: "Chatlar qamrovi va dalil qoidalari"
description: "Qamrov birliklari, tarixiy sinovlar va kelgusi tekshiruvlar o‘rtasidagi farq."
tags: ["coverage","provenance","okf"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: chatA
    resource: "codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: chatB
    resource: "codex://threads/01a1fd35-014f-7af1-b2ec-c8d648d47c47"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: chatC
    resource: "codex://threads/01a221f2-02da-7850-8385-405b8b0292b3"
    title: "BYD Song Plus uchun dastur yaratish"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: okf
    resource: "https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md"
    title: "Open Knowledge Format v0.3"
---

# Qamrov

| Chat | Navbatlar | Span | Qamrov sahifasi |
| --- | ---: | --- | --- |
| BYD Song Plus ulanishini tekshirish | 33 | A-001–A-033 | [A chat](chat-a.md) |
| DiAuto loyihasini to‘liq o‘rganish | 79 | B-001–B-079 | [B chat](chat-b.md) |
| Dastlabki tadqiqot jami | **112** | A-001–A-033 va B-001–B-079 | Qamrov 112/112 |
| BYD Song Plus uchun dastur yaratish | 29 | C-001–C-029 | [Loyiha chati](chat-c.md) |

Codex navbatlarining barcha sahifalari ochildi. Asosiy sahifada qisqargan 21 navbat uchun eski elementlar ham olindi. Qatorlar vaqt bo‘yicha tartiblangan va bitta qator bitta Codex turn’ga mos. Bitta turn ichida ruxsat dialogi yoki bir nechta foydalanuvchi javobi bo‘lishi mumkin. Telegram’ga uzatish bo‘yicha to‘xtagan B-045 va yangi texnik dalilsiz yordam navbatlari ham hisobga kiradi.[^chatA][^chatB]

Loyiha chatining uch sahifasi o‘qildi, qisqargan navbatlarning dastlabki xabarlari ochildi. 29 navbat, shu jumladan hujjatlashtirish so‘rovi, C jadvaliga asl turn ID bilan tartibda qo‘shildi. A va B tadqiqot chatlarining 112 qatori o‘z qamrov jadvallarida saqlangan.[^chatC]

Chatlardagi mavzular, Space sahifasidagi inventar, mahalliy diagnostika fayllari, kerakli Wi‑Fi ADB jurnal parchalari va pinlangan kod manbalari alohida turdagi dalillardir. `status` hujjatning hayot sikli uchun ishlatiladi. Sinovning tasdiqlangan yoki ochiq holati matnda ko‘rsatiladi. Yangi qurilma sinovini anglatadigan `verified` belgisi avtomatik qo‘yilmadi.[^space][^okf]

# Xulosalarning dalil darajasi

- **Qurilma hisoboti yoki jurnal.** Bevosita birlamchi artefakt. Qurilma, firmware, sana va shart saqlanadi.
- **Egasi kuzatuvi.** Masalan, konditsioner ilova orqali ishlagani. Qaysi aniq amal va yo‘l ishlagani uchun tegishli log alohida kerak bo‘lishi mumkin.
- **Kodda yoki APK resursida topilgan.** Mavjud imkoniyatni ko‘rsatadi. Boshqa komplektatsiya, firmware va rolga aynan ko‘chishi ochiq.
- **Mahalliy prototip sinovi.** Brauzer UI, Mac nutq motorlari, JSON telemetriya va simulyatsiya qilingan servis javobi o‘z muhiti bilan qayd etiladi. [Brauzer natijalari](../tests/launcher-prototype.md).
- **Tashqi hisobot.** Boshqa BYD modeli yoki build. Moslik dalili hujjatlangan kombinatsiya uchun.
- **Ochiq savol yoki taklif.** Yangi qurilma testi yoki hali tanlanmagan arxitektura.

Chatlarning asl nusxalari va original ilovalar manba havolalarida qoladi. Repo’da VIN, IMEI, shaxsiy ism, hujjat rasmlari, aniq IP, SSH/ADB kalitlari va maxfiy rekvizitlar o‘rniga tanlangan dalil parchalari bor. [Dalillar](device-evidence.md) · [Manbalar](sources.md)

[^chatA]: [BYD Song Plus ulanishini tekshirish](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020)
[^chatB]: [DiAuto loyihasini to‘liq o‘rganish](codex://threads/01a1fd35-014f-7af1-b2ec-c8d648d47c47)
[^chatC]: [BYD Song Plus uchun dastur yaratish](codex://threads/01a221f2-02da-7850-8385-405b8b0292b3)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^okf]: [Open Knowledge Format v0.3](https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md)

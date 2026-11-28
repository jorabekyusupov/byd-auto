---
type: "Compatibility"
title: "SIM, USB modem, Wi-Fi va Master Account"
description: "Multimedia interneti, zavod telematikasi va egasi akkauntining alohida dalillari."
tags: ["wifi","sim","byd-cloud","master-account"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: cloud
    resource: "https://profilesys.bydauto.com.cn/dilinkapp/dilink/agreement.html"
    title: "BYD DiLink akkaunt qoidalari"
  - id: diaconnect
    resource: "https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/CONNECTION_SETUP.md"
    title: "DiAuto ulanish rejimlari"
---

# Kuzatilgan tarmoq holati

Birinchi SIM uchun `LOADED`, ikkinchi joy uchun `ABSENT` ko‘ringan. Operator qiymati bo‘sh, radio turi noma’lum. `dumpsys connectivity` ichidagi faol tarmoq raqami Android’ning ichki identifikatori. Keyingi sinovda asosiy transport **`WIFI`** deb chiqqan. Egasi USB modem va Wi-Fi ishlatayotganini aytgan. SIM tanilgani mobil data rostdan ishlayotganiga dalil bo‘lmagan. B-022–B-026.[^b]

USB modem multimedia internetini ta’minlashi mumkin. OEM telematikasi, mashina uyquda turgandagi aloqa va BYD Cloud boshqaruvi BYD’ning zavod aloqa xizmati hamda akkaunt bog‘lanishiga bog‘liq. Bularning 24/7 ishlashi ushbu blok uchun tasdiqlanmagan. Simsiz Android Auto modemning Wi-Fi yo‘li bilan to‘qnashsa, oldin ishlagan USB proyeksiyasi bilan parallel rejim alohida tekshiriladi.[^b][^cloud][^diaconnect]

# Egasi akkaunti va mintaqa

- Mahalliy IMEI, VIN, SIM holati va Android profili Master Account kimga bog‘langanini ishonchli ko‘rsatmaydi. Bog‘lanish BYD ilovasi yoki servis orqali aniqlanadi.
- Xitoy bozori ilovasida egani tasdiqlash menyusi ko‘rilgan yo‘l. Mahalliy importyor yoki BYD xizmatidan VIN bo‘yicha moslik, avvalgi egadan o‘tkazish, mintaqaviy akkaunt va zavod SIM’i xizmatini so‘rash muhokama qilingan. Ochiq, rasmiy VIN lookup orqali Master Account tekshiruvi topilmagan.
- B-028–B-037 da mahalliy servis va BYD Xitoyga murojaat, xitoycha va o‘zbekcha xat, yuborilgan xatga hujjat rasmlarini qo‘shish ko‘rib chiqilgan. BYD’dan kelgan qaror, egasi akkauntining o‘tishi yoki OEM remote access ishlashi qayd etilmagan. VIN, IMEI, ism va hujjat tasvirlarining qiymatlari manba chatlarida qoladi.[^b][^cloud]
- Lokal Launcher, USB proyeksiya, Panoptes telemetriyasi va oflayn yordamchi uchun Cloud akkaunti shart sifatida belgilanmagan. Masofadan xizmat uchun alohida moslik sinovi kerak.

[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^cloud]: [BYD DiLink akkaunt qoidalari](https://profilesys.bydauto.com.cn/dilinkapp/dilink/agreement.html)
[^diaconnect]: [DiAuto ulanish rejimlari](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/CONNECTION_SETUP.md)

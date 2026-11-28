---
type: "Component"
title: "XiaoDi va BYD zavod ovozlari"
description: "Faol OEM ovoz paketi, triggerlar, Skills katalogi va ogohlantirish qatlamlari."
tags: ["xiaodi","oem","voice","warnings"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:05:56+05:00" }
sources:
  - id: a
    resource: "/references/chat-a.md"
    title: "BYD Song Plus ulanishini tekshirish"
  - id: b
    resource: "/references/chat-b.md"
    title: "DiAuto loyihasini to‘liq o‘rganish"
  - id: space
    resource: "https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901"
    title: "BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv"
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: oemmanual
    resource: "https://www.byd.com/material/byd-site/eu/support/service/manual/20250812/BYD%20SEAL%20U%20EV%20Owner%27s%20Manual-Left-hand%20Drive-EN.pdf"
    title: "BYD SEAL U EV eksport qo‘llanmasi"
---

# Paketlar va audio xizmatlari

| Qatlam | Qurilma dalili |
| --- | --- |
| Faol zavod assistenti | `com.byd.autovoice` 7.10.147.230329, versionCode 202, `VoiceService` va `BackgroundService` faol. iFlytek Mandarin tanish va uyg‘otish resurslari bor. |
| Muqobil OEM paketi | `com.byd.autovoice.aispeech` 8.8.29.230411, versionCode 30, user 0 uchun `enabled=2` qayd etilgan. ASR, TTS, uyg‘otish va echo resurslari paketda bor. |
| Navi TTS | `NaviTTSService` va maxsus ruxsatli receiver manifestda bor. Rasmiy OEM yoki xarita integratsiyasi, umumiy Android TTS alohida. |
| Eslatmalar | `com.android.voicereminder` 1.0, faol `ReminderService`, Xiaokun CN/EN ma’lumotlari va `DingDing.wav`. |
| Android audio | `voiceinteraction`, `soundtrigger`, `media.sound_trigger_hw`, `vendor.audio.vrservice` bor. Faol generic RecognitionService va TTS xizmati joriy user uchun topilmagan. |

Ikkala APK’dagi `uz` resurslari orasida 78 matn va 2 plural kutubxona resurslariga (AppCompat, ExoPlayer, Android UI) tegishli. Tekshirilgan OEM audio resurslarida o‘zbekcha ASR yoki TTS modeli aniqlanmagan. B-031 da paketlarning mavjudligi, B-046 va A-029–A-030 da ruxsat hamda faol variant aniqlangan.[^a][^b][^lab][^space]

# Uyg‘otish va sozlamalar

- **Rul qisqa bosish tasdiqlangan.** 28-noyabr 14:02:20, `simulate-keys` qurilmasi, `BTN_THUMB2 DOWN/UP`, Linux scan kodi **290** (0x122). Keylayout: `AUTO_MEDIA_VOICE`. BYD Android framework konstantasi **304**. XiaoDi oynasi ochilgan. `event4` ushbu sinovdagi manzil, keyingi bootda qayta aniqlanadi.
- **Mandarin wake word tasdiqlangan.** **你好小迪**, pinyin *Nǐ hǎo, Xiǎodí*, taxminan «Ni xao, syao di». 14:02:54 da `onMVWWakeup`, `onWakeUpSuccess` va `WakeupWindow.show` kuzatilgan. Ushbu vaqt oynasida rul hodisasi bo‘lmagan.
- **Uzun bosish** keylayout va `KEYCODE_AUTO_MEDIA_VOICE_LP=312` konstantasi bo‘yicha dalilga ega. O‘z APK’mizda amaldagi event va DiAuto marshruti ochiq. Android standart `KEYCODE_VOICE_ASSIST=231` boshqa konstanta.
- **Ekran belgisi** OEM yo‘riqnomasida va paket yordamida bor. `com.byd.autovoice/.MainActivity` ochilganda sozlamalar va qobiliyatlar oynasi chiqqan. «Hi, BYD» eksport qo‘llanmasi misoli, shu qurilmada Mandarin iborasi tekshirilgan.[^a][^lab][^space][^oemmanual]

`语音唤醒` yoqilgan. `自定义唤醒词` bo‘sh, resurs qoidasi 2–4 xitoy ieroglifi. `免唤醒` da uchta kontekst guruhi o‘chiq ko‘ringan. Home’da bosh sahifaga qaytish va ekran burilishi, musiqada pauza/davom va oldingi/keyingi, navigatsiyada butun marshrut va zoom. `语音播报` da onlayn va oflayn ovozlar, tanlov `小桃` va slayder 11. Onlayn `小桃`, `小月`, `小云`. Oflayn standart, yumshoq/quvnoq, erkak, bola va regional xitoycha ovozlar. `音区锁定` o‘chiq, o‘rindiq zonasi sinovdan o‘tmagan. `小迪实验室` da navigatsiya vaqtida musiqa uchun split screen yoqilgan, kamera ko‘rinishida ovoz qabul qilish va ishga tushganda audio chalish o‘chiq. Kalendar, taymer va media xotiradan davom etish opsiyalari ko‘ringan.[^space]

# Istaklar va menyudagi yettita guruh

| Guruh | Katalogda ko‘ringan buyruqlar |
| --- | --- |
| Yangi qobiliyatlar | Assistent nomi, shahar va kun bo‘yicha ob-havo, aksiya va indeks kabi tarmoq ma’lumoti. |
| Xarita | Uy, ish, joy, oraliq nuqta, butun marshrut, ETA, qolgan masofa, avtomagistral/tirbandlik, yaqin parkovka, zaryad, do‘kon va hojatxona. |
| Avtomobil | Konditsioner, harorat, ichki-tashqi aylanish, fan, defrost, oqim yo‘nalishi, o‘rindiq isitish yoki ventilyatsiyasi, oynalar, lyuk/parda, surat/video menyusi. Andozalarda yoritish, artgich, bagaj va ko‘zgu ham bor. |
| Bluetooth telefon | Kontakt yoki xizmat raqami, qidiruv, tarix va o‘tkazib yuborilgan qo‘ng‘iroqlar. |
| Media | Trek, ijrochi, ijro/pauza, oldingi/keyingi, shuffle, yangilik, dastur, internet audio va radio. |
| Tizim | Ovoz balandligi, mute, burilish, ekran, ilova, yorqinlik, Bluetooth/Wi‑Fi/data, sozlamalar va bosh sahifa. Ilova yuklash OEM do‘koniga bog‘liq. |
| Oflayn | Menyuda iqlim, oyna, ovoz balandligi, Bluetooth telefoni, ekran va ulanish sozlamalari. Internet uzilganda alohida sinash kerak. |

iFlytek `sw4.0` katalogida **1 298 andoza kaliti**. Taqsimot 518 kuzov/avtomobil, 465 iqlim, 247 umumiy, 44 ijro, 17 musiqa, 5 ilova, 1 internet radio, 1 video. Andozalar bir buyruqning bir nechta ifodasini qamrashi mumkin. Oflayn grammatika album, trek, pleylist, radio, video, ilova, kontakt va call handlingni ham ko‘rsatgan. Ikki uyg‘otish usuli tasdiqlangan bo‘lsa ham, har bir katalog amali uchun ushbu komplektatsiyada alohida dalil kerak.[^a][^space]

# Zavod ogohlantirishlari inventari

`ReminderService` resurslarida **63 ta STR kaliti**. Xiaokun CN/EN audio ma’lumoti APK va tizimdagi voicereminder ma’lumot papkasida bor. Servis kodidagi receiver guruhlari orasida ADAS, AC, kuzov, zaryad, uzatma, cluster, panorama, quvvat, umumiy eslatma, kamar, tezlik va statistika mavjud.[^space]

| Identifikator | Soni | Mazmuni |
| --- | ---: | --- |
| STR02–STR10 | 9 | Start, selektor, P, kalit aniqlash, park tormozi, eshik, kalit batareyasi. |
| STR36–38, STR41–49 | 12 | Kamar, fara, masofaviy va cloud aloqa, tashqi quvvat, haydovchi tizimidan chiqish, tezlanish cheklovi. Umumiy katalogda yoqilg‘i ham bor. |
| STR50–63, STR200–203 | 18 | Avtomatik parkovka, joy, tezlik, yo‘nalish, to‘siq, pauza, eshik, ko‘zgu, kapot, bagaj. |
| STR64–66, STR68–72, STR97 | 9 | Orqa iqlim/defrost, orqa kesishuvchi transport, quvvat yo‘qolishi, kam batareya, DC xato va masofadan kamera so‘rovi. |
| STR81–95 | 15 | Ruldan o‘yin kontrolleri sifatida foydalanish holatlari, mos komplektatsiyaga bog‘liq. |

Ovoz egasi alohida qayd etiladi. Assistentning WAV/MP3/OGG aktivlari, tizim tovushlari (23 alarm, 75 bildirishnoma, 103 rington, 24 UI fayli), navigatsiya/telefon, panel buzzeri, park radari, ADAS, tashqi AVAS, karnay, start va burilish signallari turli qatlamlar. ADB’da XiaoDi uyg‘onganda media pasaygan. `volume_btts_speaker`, `volume_navi_speaker`, `volume_voice` va `volume_voice_speaker` maydonlari bor. Aniq kanal mappingi amaliy tekshiruvda. Qo‘llanmadagi SEAL U EV ogohlantirishlari ushbu eski EV uchun yetarli dalil bo‘lmaydi. [Audio integratsiyasi](../integrations/audio-and-navigation.md) · [Qabul sinovlari](../tests/acceptance.md)[^space][^oemmanual]

[O‘zavtosanoat hisoboti](https://uzavtosanoat.uz/storage/2026/%E2%80%9CO%E2%80%98zavtosanoat%E2%80%9D%20AJ%202025-yilda%20amalga%20oshirilgan%20ishlar%20yuzasidan%20MA%E2%80%99LUMOT.pdf) Song Plus UzPride gibridida o‘zbekcha ovoz boshqaruvi borligini qayd etgan. Bu EV uchun rasmiy OEM Uzbek ovoz paketining mosligi ochiq.[^space]

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](../references/device-evidence.md)
[^oemmanual]: [BYD SEAL U EV eksport qo‘llanmasi](https://www.byd.com/material/byd-site/eu/support/service/manual/20250812/BYD%20SEAL%20U%20EV%20Owner%27s%20Manual-Left-hand%20Drive-EN.pdf)

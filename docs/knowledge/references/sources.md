---
type: "Research Reference"
title: "Manbalar va kod versiyalari"
description: "Har bir asosiy kuzatuv uchun asl chat, artefakt, texnik spetsifikatsiya yoki kod pointeri."
tags: ["sources","reproducibility","versioning"]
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
  - id: lab
    resource: "/references/device-evidence.md"
    title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
  - id: diauto
    resource: "https://github.com/shihabal3amri/DiAuto/tree/v0.3.12"
    title: "DiAuto v0.3.12"
  - id: pan18
    resource: "https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f"
    title: "Panoptes tekshirilgan 0.1.43.18 kod nusxasi"
  - id: pan22
    resource: "https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22"
    title: "Panoptes 0.1.43.22 relizi"
  - id: ng
    resource: "https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/architecture.md"
    title: "BYD Assistant NG arxitekturasi, cc15a5f"
  - id: okf
    resource: "https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md"
    title: "Open Knowledge Format v0.3"
---

# Birlamchi kontekst

| Manba | Qamrov |
| --- | --- |
| [MacBook chatining 33 navbati](chat-a.md)[^chatA] | USB/ADB/SSH, Kinex, Panoptes, Cockpit, XiaoDi va cluster. |
| [DiAuto chatining 79 navbati](chat-b.md)[^chatB] | DiAuto kod tahlili, firmware, SIM/Cloud, diagnostika, imzolar, Panoptes va o‘zbekcha yordamchi. |
| [Loyiha chatining 29 navbati](chat-c.md)[^chatC] | Launcher va Bosh ekran, Xiaomi 17, Yandex, OEM tarix, 100% zaryad ishchi farazi, DeepSeek va prototip. |
| [Space spetsifikatsiyasi](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)[^space] | OEM voice, buyruqlar, ogohlantirishlar, ASR/TTS, UX, Panoptes qoidalari va qabul sinovlari. |
| [Qurilma dalillari](device-evidence.md)[^lab] | 21-noyabr qurilma hisobotlari va skript identifikatorlari, 28-noyabr MacBook kuzatuvlari. |

# Kod va relizlar

| Loyiha | Tahlilda ishlatilgan snapshot | Bog‘langan mavzu |
| --- | --- | --- |
| [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/releases/tag/v0.3.12)[^diauto] | `d53dad7` teg, `f304672` bilan solishtirilgan | Android Auto, build, litsenziya, BYD proyeksiyasi |
| [Panoptes 0.1.43.18](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.18)[^pan18] | `480345f4339df86b1b2ac5959b5223e3ca51da9f` pinlangan tahlil checkout’i | AC router, daemon, SDK, SOH, ovoz |
| [Panoptes 0.1.43.22](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22)[^pan22] | 28-noyabrda shu qurilmada, Launcher APK 0.1.43.12 | Amaliy telemetry, UI, qoidalar/ovoz manbalari |
| [BYD Assistant NG](https://github.com/3freet/BYD-Assistant-NG/tree/cc15a5f)[^ng] | `cc15a5f` | Rul, Gemini Live, buyruq validator, imzolash, boshqa firmware logi |
| [Vosk model katalogi](https://alphacephei.com/vosk/models) | `vosk-model-small-uz-0.22`, 49 MB, katalogda Apache 2.0 | Mac prototipida ishlatilgan mahalliy ASR |
| [eSpeak NG tillari](https://github.com/espeak-ng/espeak-ng/blob/master/docs/languages.md) | `uz`, Mac sinovida 1.52.0 | O‘zbekcha WAV javobi |
| [DeepSeek API modellari](https://api-docs.deepseek.com/quick_start/pricing/) | `deepseek-flash` va `deepseek-v4-pro` | Ovozli javob va avto analitikasi |

Pinlangan snapshot bilan reliz nomi bir xil maqsadga xizmat qilmaydi. Snapshot kod tahlilini qayta ko‘rishga, APK versiyasi qurilma tajribasini aniqlashga xizmat qiladi. Ayrim upstream havolalar vaqt o‘tishi bilan ko‘chishi mumkin. Tarixiy versiya, pinlangan commit va chat navbati saqlangan.

# Mahsulot hujjatlari

- [Android ADB](https://developer.android.com/tools/adb), [Android permissions](https://developer.android.com/guide/topics/manifest/permission-element), [audio input](https://developer.android.com/media/platform/sharing-audio-input), [audio focus](https://developer.android.com/media/optimize/audio-focus) va [A/B yangilanish](https://source.android.com/docs/core/ota/ab).
- [DiAuto ulanish](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/CONNECTION_SETUP.md) va [BYD navigation](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md). [Android Auto talablari](https://support.google.com/androidauto/answer/6348019).
- [BYD Open Platform](https://openplatform.byd.com/), [Xitoy bozoridagi DiLink akkaunt qoidalari](https://profilesys.bydauto.com.cn/dilinkapp/dilink/agreement.html), [SEAL U EV eksport qo‘llanmasi](https://www.byd.com/material/byd-site/eu/support/service/manual/20250812/BYD%20SEAL%20U%20EV%20Owner%27s%20Manual-Left-hand%20Drive-EN.pdf). Eksport qo‘llanmasini shu qurilmadagi sinov sifatida ishlatib bo‘lmaydi.
- [Magisk modul hujjati](https://topjohnwu.github.io/Magisk/guides.html#magisk-modules) va [OKF v0.3](https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md).[^okf]
- [Launcher HTML va DeepSeek sozlamasi](../../../prototypes/launcher/README.md) · [Brauzer sinovi yozuvi](../tests/launcher-prototype.md) · [Vizual dalillar va xeshlar](../../launcher-preview/visual-evidence.json).

[Tashqi havolalar indeksi](link-index.md) · [Qamrov usuli](coverage-method.md) · [Qurilmadagi sinovlar](../tests/device-results.md)

[^chatA]: [BYD Song Plus ulanishini tekshirish](codex://threads/01a22107-c619-7a80-8de2-16efea4a5b79?hostId=remote-control%3Aenv_e_6a227f02950c8331b8081afe7291d020)
[^chatB]: [DiAuto loyihasini to‘liq o‘rganish](codex://threads/01a1fd35-014f-7af1-b2ec-c8d648d47c47)
[^chatC]: [BYD Song Plus uchun dastur yaratish](codex://threads/01a221f2-02da-7850-8385-405b8b0292b3)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^lab]: [Qurilma diagnostikasi va tanlangan jurnal dalillari](device-evidence.md)
[^diauto]: [DiAuto v0.3.12](https://github.com/shihabal3amri/DiAuto/tree/v0.3.12)
[^pan18]: [Panoptes tekshirilgan 0.1.43.18 kod nusxasi](https://github.com/samuelvoltarius/panoptes/tree/480345f4339df86b1b2ac5959b5223e3ca51da9f)
[^pan22]: [Panoptes 0.1.43.22 relizi](https://github.com/samuelvoltarius/panoptes/releases/tag/v0.1.43.22)
[^ng]: [BYD Assistant NG arxitekturasi, cc15a5f](https://github.com/3freet/BYD-Assistant-NG/blob/cc15a5f/docs/architecture.md)
[^okf]: [Open Knowledge Format v0.3](https://github.com/open-knowledge-format/open-knowledge-format/blob/main/SPEC.md)

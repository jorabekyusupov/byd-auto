---
type: "Evidence"
title: "Qurilma diagnostikasi va tanlangan jurnal dalillari"
description: "Mahalliy hisobotlar, MacBook ADB kuzatuvlari va tayyorlangan diagnostika artefaktlari."
tags: ["evidence","diagnostics","logs","device"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T17:37:09+05:00" }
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
---

# Birlamchi hisobot, 2026-11-21

B-044 dagi `BYD-yagona-diagnostika-20261121-171421-7455.txt`. Quyida qurilma profilining tanlangan satrlari keltirilgan. Fayl to‘laligicha chat ilovasida saqlangan.[^b]

~~~text
ro.vehicle.type = [Di3.0_3.5UI]
apps.setting.product.outswver = [15.1.22.2304160.1]
apps.setting.product.inswver = [Di3.0_USER_SIGN_SM099_202304162337_Q2700]
ro.build.version.sdk = [29]
ro.product.device = [trinket]
ro.board.platform = [trinket]
ro.product.cpu.abilist = [arm64-v8a,armeabi-v7a,armeabi]
~~~

- Rul tajribasida `EV_KEY BTN_THUMB2 DOWN` so‘ng `UP`.
- Audio inventarida bir nechta `AUDIO_DEVICE_IN_BUILTIN_MIC` qatori.
- Xizmatlar orasida `airconditioning: [android.os.IAirConditioningService]`, `diagnosticsrv: [android.gui.IBYDDiagnosticService]`, `autoservice: [android.gui.BYDAutoServer]` va `mqttserv: [android.os.IBYDCloudMqttServer]`.
- Birinchi package/settings so‘rovida `Failed transaction (2147483646)`. Ayrim `dexdump` so‘rovi xato qaytargan. Qo‘shimcha hisobot muqobil diagnostika yo‘li bilan tuzilgan.

# Qo‘shimcha hisobot, 2026-11-21

B-046 dagi `BYD-qoshimcha-20261121-172209.txt`. Ovoz xizmatlari bo‘yicha tanlangan satrlar.[^b]

~~~text
assistant = []
voice_interaction_service = []
voice_recognition_service = []
tts_default_synth = [null]
No services found
/system/usr/keylayout/simulate-keys.kl:key 290   AUTO_MEDIA_VOICE
~~~

| Ruxsat yoki paket | Hisobotdagi qiymat |
| --- | --- |
| BYDAUTO_AC_GET, BYDAUTO_AC_SET | E’lon qiluvchi `com.byd.auto.permission`, `prot=signature`. |
| BYDAUTO_DTC_GET, BYDAUTO_DTC_SET | E’lon qiluvchi `com.byd.auto.permission`, `prot=signature`. |
| BYDAUTO_CHARGING_GET, BYDAUTO_STATISTIC_GET, BYDAUTO_INSTRUMENT_GET | E’lon qiluvchi `com.byd.auto.permission`, `prot=signature`. |
| com.byd.autovoice.permission.tts, com.byd.autovoice.permission.thirdapp | E’lon qiluvchi `com.byd.autovoice.aispeech`, `prot=signature\|privileged`. |
| Ovoz paketlari | `com.byd.autovoice` versionCode 202 va `com.byd.autovoice.aispeech` versionCode 30. |

# MacBook Wi‑Fi ADB, 2026-11-28

| Navbat | Dalil yoki kuzatuv |
| --- | --- |
| A-013 | Termux ichida USB hub `1a40:0101` va USB xotira `05e3:0761`, `sdg/sdg1`. MacBook USB ADB aniqlanmagan. |
| A-022–A-024 | `Template 'Cockpit' applied`. Asosiy APK bilan 97% va 465/464 km. `Battery health` matni ostida `Car 91% · estimate 95%`. Birinchisi BYD bildirgan SOH, ikkinchisi Panoptes hisoblagan SOH. Shu ekran qaydida aniq sig‘im kWh qiymati yo‘q. |
| A-027–A-028 | Birinchi siklda `Cockpit` ustidan BYD Home chiqqan. Keyingi ishda `Cockpit on startup` power trigger, 15 soniya kechikish va P/0 sharti. Oxirgi kuzatuv taxminan 17 soniya. |
| A-030 | 14:02:20 qisqa bosishda BTN_THUMB2. Framework `KEYCODE_AUTO_MEDIA_VOICE=304`, `KEYCODE_AUTO_MEDIA_VOICE_LP=312`. 14:02:54 da `onWakeUpSuccess() called with: wakeupWord = [你好小迪]` va uyg‘otish oyna hodisasi. |
| A-031 | `PhysicalDisplayInfo{1920 x 1080, 60.000004 fps, …}`, ichki `displayId=0`. Panoptes tekshiruvida tablo proyeksiya xizmati topilmagan. |

Jadvalda aniq identifikatorlar va konfiguratsiya qiymatlarining faqat tahlilga kerakli qismi bor. Jurnal vaqtini va fizik qurilmani A-030 hamda Space qaydi bog‘laydi.[^a][^space]

# Egasi simsiz Android Auto ishlaganini tasdiqladi

2026-11-28 kuni egasi «simsiz ham ishladi» deb aniqlik kiritdi va keyin «barchasi ishlamoqda» dedi. Asl B-003–B-013 navbatlarida dastlabki USB muvaffaqiyati, simsiz urinish va hotspot muammosi yozilgan. Muvaffaqiyatli Wi‑Fi rejimi va qayta yoqilgandan keyingi avtomatik ulanish uchun alohida o‘lchov qaydi yo‘q. [C-005–C-007](chat-c.md) · [DiAuto sinovlari](../components/diauto.md)

# BYD’da o‘rnatilgan Yandex ilovalari

Loyiha chatida egasi Yandex Music BYD multimedia ekranida ishlayotganini va Yandex musiqa hamda xarita ilovalari o‘rnatilganini tasdiqladi. Launcher orqali trek ma’lumoti va boshqaruvga kirish, manzil yuborish va Android Auto bilan audio almashinuvi alohida sinovlar. [C-012](chat-c.md)

# Original fayllarni ajratish

Quyidagi SHA‑256 qiymatlari mahalliy asl fayllardan olingan. Buradagi qisqa parchalar asl faylning ayni bayt nusxasi emas.

| Artefakt | Manba | SHA‑256 |
| --- | --- | --- |
| BYD-yagona-diagnostika-20261121-171421-7455.txt | B-044 ilovasi | `c2327e672c22733c852621ceb722133b20f367ddb238ca31097aa55c55ee6432` |
| BYD-qoshimcha-20261121-172209.txt | B-046 ilovasi | `913b77380b6898a24f541e11cb5a5f99eacbdcd1e1dc64f4314287d3ed6ac81b` |
| BYD-yagona-diagnostika.sh | B-043, oldingi chatning outputs artefakti | `9d4fb2316bdd85ba9e1a30604ab8913783adfa27185e47dabacc7584ec7fd1b7` |
| BYD-SOH.sh | B-068, oldingi chatning outputs artefakti | `4dca63be700385909ae7b7689d853b67dac7099b9bec3b31fd06175abb95041f` |
| BYD-SOH-avto.txt | B-069, oldingi chatning outputs artefakti | `2357e590f4272372a072a5ac90fdbdb3f0e6f03225cc39ae276c63ff9eae4ee5` |

Diag skriptining USB/Download’dan avtomatik topish, ruxsat va audio inventari qismlari chatda muhokama qilingan. SOH skript va avtomatik qidiruv jarayoni kompyuterda namunaviy dalil bilan tekshirilgan. Mashinadagi BMS chiqishi qayd qilinmagan. [Qurilma natijalari](../tests/device-results.md) · [SOH va DTC](../integrations/vehicle-interface.md)

[^a]: [BYD Song Plus ulanishini tekshirish](chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](chat-b.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)

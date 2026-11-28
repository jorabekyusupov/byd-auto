---
type: "Integration"
title: "Ovoz, media, mikrofon va navigatsiya integratsiyasi"
description: "BYD, DiAuto, Android va o‘zbekcha yordamchi o‘rtasidagi audio hamda fokus chegaralari."
tags: ["audio-focus","microphone","navigation","android-auto","oem"]
status: "draft"
generated: { by: "codex/documentation", at: "2026-11-28T17:42:56+05:00" }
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
  - id: audioin
    resource: "https://developer.android.com/media/platform/sharing-audio-input"
    title: "Android mikrofon almashinuvi"
  - id: audiofocus
    resource: "https://developer.android.com/media/optimize/audio-focus"
    title: "Android audio focus"
  - id: dianav
    resource: "https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md"
    title: "DiAuto navigatsiya va panel chiqishlari"
  - id: yandex-navigator
    resource: "https://yandex.com/dev/yandex-apps-launch/navigator"
    title: "Yandex Navigator’ni boshqa ilovadan ochish"
  - id: yandex-maps
    resource: "https://yandex.com/dev/yandex-apps-launch/maps/"
    title: "Yandex Maps’ni boshqa ilovadan ochish"
  - id: media-session
    resource: "https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName)"
    title: "Android faol media sessiyalari"
---

# Mikrofon va rul tugmasi

- Bosh ekrandagi Ovoz tugmasi dastlabki bosib gapirish yo‘li. Mikrofon faqat faol sessiyada. Android 10 audio raqobatida API muvaffaqiyatli ko‘rinsa ham nol oqim bo‘lishi mumkin. Ovoz energiyasi, PCM namuna, input selection, seans va playback alohida tekshiriladi.[^space][^audioin]
- OEM XiaoDi qisqa bosish va Mandarin wake-word bilan ochilgani tasdiqlangan. Rul hodisasining uchinchi tomon APK yoki Android Auto’ga yetishi, uzun bosish, mikrofon zona, OEM assistent oldingi planda bo‘lganda va telefoni ulanmaganda marshrut ochiq. [XiaoDi dalili](../components/oem-voice.md)[^a]
- DiAuto mikrofonni telefon proyeksiyasiga uzata oladi. Mavjud telefon agenti bilan salondagi o‘zbekcha yordamchi bir vaqtda tinglashga da’vo qilganda qo‘llanadigan oqim haqiqiy qurilmada tanlanadi. Bluetooth qo‘ng‘irog‘i, yozuv va OEM assistent bilan ham alohida qabul mezoni.[^b][^space]

# Yandex Music

Egasi Yandex Music DiLink’da o‘rnatilgani va ishlayotganini, Yandex xarita ilovasi ham o‘rnatilganini tasdiqladi. [Qurilma dalili](../references/device-evidence.md). Launcher mahalliy Yandex Music APK’sini Musiqa kartasidan ochadi. Bu yo‘l BYD’dagi ilovaga tegishli. Android Auto ochilgandagi Xiaomi media sessiyasi alohida.

Trek metadata va boshqaruv uchun Android 10’dagi MediaSessionManager va MediaController yo‘lini sinash mumkin. Android boshqa ilovaning faol sessiyasiga kirish uchun tegishli media nazorati ruxsatini yoki foydalanuvchi yoqqan notification listener’ni talab qiladi. Yandex Music’dan trek nomi, ijrochi va qo‘llanadigan amallarni o‘qish aynan shu qurilmada tekshiriladi. Pauza yoki trek almashtirish faqat tegishli sessiyaga yuboriladi.[^media-session]

# Audio fokus

- Ilova audio fokusni sessiya vaqtida so‘raydi va chiqishda qaytaradi. Qisqa audio xabarda media ovozi vaqtincha pasayishi, navigatsiya gapini uzmaslik yoki ovozlarni navbatlash sinov obyekti.
- Bluetooth qo‘ng‘irog‘i, OEM ovozli xavfsizlik signali, nav ovozi, media, radio, Panoptes yozuvi va yordamchi TTS uchun prioritetlar alohida kuzatiladi. TTS qayta uyg‘otishni kamaytirishi uchun ijro vaqtida tinglash pauzalanadi yoki echo boshqaruvi tekshiriladi.[^space][^audiofocus]
- OEM eslatmalar, panel buzzeri, park radari, ADAS va tashqi AVAS original audio yo‘lida saqlanadi. Ilovaning o‘zbekcha qo‘shimcha eslatmalari tegishli dalili va audio egasiga bog‘lanadi. Inventarda hodisa ID, manba, til, kanal, ustuvorlik, shart, model va dalil yoziladi. [OEM qatlamlar](../components/oem-voice.md)

# Navigatsiya

Launcher uchun tanlov **Yandex Navigator yoki Yandex Maps**. Taklifdagi standart Navigator. **Xarita** tugmasi va «Xaritani och» ovozli buyrug‘i tanlangan, o‘rnatilgan ilovani markaziy DiLink ekranida ochadi. Yandex Maps joy qidirish va uning o‘z Navigator rejimida yo‘nalish uchun muqobil.

Marshrut uzatish uchun Navigator `yandexnavi` sxemasini, Maps esa o‘zining rasmiy havola sxemasini taklif qiladi. Navigator’ga koordinata yoki qidiruv ma’lumoti yuborish uchun Yandex access key talabini hujjatlashtirgan. «Uyga yo‘l ko‘rsat» saqlangan manzilni tanlangan Yandex ilovasiga uzatadi. Ilova ochilishi, manzilni qabul qilishi va marshrut ko‘rinishi DiLink’da alohida tekshiriladi. Telefonning Android Auto sessiyasida marshrut ochish ham alohida qabul sinovi.[^yandex-navigator][^yandex-maps]

| Imkoniyat | Dalil va ochiq qism |
| --- | --- |
| Android Auto | Xiaomi 17 bilan USB proyeksiya markaziy displeyda ishlagan, egasi simsiz Android Auto ham ishlaganini tasdiqlagan. Android Auto audiolari, Voice va Home o‘rtasida o‘tish alohida sinov. |
| Mahalliy xarita | Qurilmada Amap, Yandex Navigator va Google Maps paketlari ko‘rilgan. Ilova orqali manzil ochish, qidirish, marshrut preview, uy/ish va bekat alohida qobiliyat. |
| Yandex | Qo‘llanma o‘zbekcha UI ko‘rsatgan. Ovozli bildirishnoma, navigatsiya ovoz paketi va ovozda manzil qidirish alohida sozlamalar. Oldingi yo‘riqnomada ovozli qidiruv RU/TR sifatida ko‘rsatilgan. |
| Google Maps | Ilova turi va Android intent bilan navigatsiyani ochish mumkin bo‘lgan yo‘l hujjatlashtirilgan. O‘rnatilgan versiyada o‘zbekcha burilish ovozi sinovdan o‘tmagan. |
| Panoptes | Ichki navigatsiya Android TTS tili borligini tekshiradi. Mos TTS yoki mahalliy audio adapter kerak. |
| OEM panel/HUD | Ushbu firmware uchun proyeksiya xizmati topilmadi. Markaziy ekran, metadata ko‘rsatmasi va panelga video alohida. |

## Bosh ekran ochiq turganda doimiy xarita

Bosh ekran prototipida xarita doim ko‘rinadi. Brauzer namuna tasviridan foydalanadi. Android Auto yoki Yandex to‘liq ekrani yopilganda xaritali Bosh ekranga qaytish qurilma sinoviga kiradi. [C-013–C-015](../references/chat-c.md) · [T-09](../tests/acceptance.md).

- **Yonma-yon ekran.** Panoptes’ning [qoidalar kodida](https://github.com/samuelvoltarius/panoptes/blob/480345f4339df86b1b2ac5959b5223e3ca51da9f/app/src/main/java/at/greenchili/surfmate/automation/action/Actions.java#L1035) bitta va ikkita ilovani split-screen’da ochish amallari bor. Yandex Navigator yoki Yandex Maps’ni Launcher bilan yonma-yon chiqarish, faol marshrutni ko‘rish va qaytishni aynan shu DiLink 3.0 / Android 10 firmware’da sinash kerak. Katalogdan amal mavjudligi ma’lum. [Android multi-window hujjati](https://developer.android.com/develop/ui/views/layout/support-multi-window-mode).
- **Launcher ichidagi xarita.** Yandex MapKit Android `MapView` orqali xarita, joylashuv va trafik qatlamini Launcher ichida ko‘rsatishga imkon beradi. MapKit o‘z API kalitini talab qiladi. Launcher’dagi MapView o‘z xarita holatiga ega. Yandex Navigator’dagi tayyor burilish yo‘riqnomasi uchun Navigator oynasi yoki Launcher’ga alohida NaviKit integratsiyasi ko‘rib chiqiladi. [MapKit](https://yandex.com/maps-api/docs/mapkit/android/generated/getting_started.html) · [NaviKit](https://yandex.com/maps-api/docs/mapkit/android/generated/navigation/getting_started.html).

Manzilni tanish va burilish ovozini o‘zbekcha chiqarish ikki alohida vazifa. Masalan, boshlash, qator, burilish, aylanma yo‘l, chiqish, reroute va yetib kelish qamrovi marshrutda eshitib tekshiriladi.[^space][^dianav]

[Yandex interfeys](https://yandex.com/support/navigator/en/configure-app) · [Yandex ovoz sozlamalari](https://www.yandex.com/support/navigator/en/settings-app) · [Google Maps ovoz sozlamalari](https://support.google.com/maps/answer/3273406) · [Google Maps Android intents](https://developer.android.com/guide/components/google-maps-intents) · [Displey sinovi](../vehicle/displays.md)

[^a]: [BYD Song Plus ulanishini tekshirish](../references/chat-a.md)
[^b]: [DiAuto loyihasini to‘liq o‘rganish](../references/chat-b.md)
[^space]: [BYD Song Plus EV uchun o‘zbekcha ovozli boshqaruv](https://chatgpt.com/space/page_5ab53b68458481918d01bd4158f8e901)
[^audioin]: [Android mikrofon almashinuvi](https://developer.android.com/media/platform/sharing-audio-input)
[^audiofocus]: [Android audio focus](https://developer.android.com/media/optimize/audio-focus)
[^dianav]: [DiAuto navigatsiya va panel chiqishlari](https://github.com/shihabal3amri/DiAuto/blob/v0.3.12/docs/BYD_NAVIGATION.md)
[^yandex-navigator]: [Yandex Navigator’ni boshqa ilovadan ochish](https://yandex.com/dev/yandex-apps-launch/navigator)
[^yandex-maps]: [Yandex Maps’ni boshqa ilovadan ochish](https://yandex.com/dev/yandex-apps-launch/maps/)
[^media-session]: [Android faol media sessiyalari](https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName))

# BYD Launcher prototipi

HTML faylini brauzerda bevosita ochganda mahalliy namuna tugmalari ishlaydi. Ovozli yordamchi va avto analitikasi uchun Node.js 22 va API kaliti kerak. Ikkala oynada **DeepSeek Flash** yoki **DeepSeek V4 Pro** modelini tanlash mumkin. [DeepSeek API kalitlari](https://platform.deepseek.com/api_keys)

Repo ildizida zsh terminalidan ishga tushiring. Kalit kiritilganda ekranda ko‘rinmaydi.

```zsh
read -rs 'DEEPSEEK_API_KEY?DeepSeek API kaliti: '
printf '\n'
export DEEPSEEK_API_KEY
node prototypes/launcher/server.mjs
```

[Mahalliy Launcher](http://127.0.0.1:8787/) faqat shu kompyuterda ochiladi. API kaliti serverdagi `DEEPSEEK_API_KEY` muhit o‘zgaruvchisidan o‘qiladi.

## Ovozli yordamchi

Mac’da bir martalik sozlash uchun Python 3.9+ va Homebrew kerak:

```zsh
brew install espeak-ng
launcher_speech="$HOME/.cache/byd-launcher"
mkdir -p "$launcher_speech"
python3 -m venv "$launcher_speech/vosk-env"
"$launcher_speech/vosk-env/bin/python" -m pip install 'vosk==0.3.42'
curl -fL https://alphacephei.com/vosk/models/vosk-model-small-uz-0.22.zip -o "$launcher_speech/vosk-uz.zip"
unzip "$launcher_speech/vosk-uz.zip" -d "$launcher_speech"
```

Muqobil joylashuv uchun `LAUNCHER_VOSK_PYTHON` ga virtual muhitdagi Python faylini, `LAUNCHER_VOSK_MODEL` ga model papkasini ko‘rsating. `espeak-ng` terminalning `PATH` ro‘yxatida bo‘lsin.

**Ovoz → Gapirish** tugmasini bosing, mikrofonga ruxsat bering va o‘zbekcha gapiring. **To‘xtatish** tugmasini bosing yoki 12 soniyagacha kuting. Vosk mikrofon yozuvidan so‘zlarni taniydi. DeepSeek tanilgan gap va mavjud avtomobil raqamlari asosida javob beradi. eSpeak NG javobni o‘zbekcha o‘qiydi. Brauzer ovozni avtomatik boshlashga ruxsat bermasa, pleyerdagi ijro tugmasini bosing. Vaqtinchalik audio fayllar ishlovdan so‘ng o‘chiriladi. [Vosk modellari](https://alphacephei.com/vosk/models) · [eSpeak NG tillari](https://github.com/espeak-ng/espeak-ng/blob/master/docs/languages.md)

## Avto analitikasi

**Ilovalar → Avto analitikasi** oynasida ma’lumot manbasi va mavjud raqamlar ko‘rinadi. `LAUNCHER_TELEMETRY_FILE` sozlanmaganida namuna ma’lumotlari ishlatiladi. O‘qish uchun mahalliy eksport tayyor bo‘lsa, serverni ishga tushirishdan oldin `LAUNCHER_TELEMETRY_FILE` ga uning to‘liq yo‘lini bering. Yozuvchi xizmat faylni tayyor holatga kelgach bir amalda almashtirishi mumkin. Fayl topilmasa yoki formati xato bo‘lsa, analitika oynasida xato chiqadi.

```json
{
  "capturedAt": "2026-11-28T08:10:00+05:00",
  "socPct": 97,
  "estimatedRangeKm": 465,
  "estimatedCapacityKwh": 65.5,
  "oemSohPct": 91,
  "estimatedSohPct": 95,
  "odometerKm": 48260,
  "trip1Km": 124.6,
  "trip2Km": 872.3,
  "lastFullChargeAt": "2026-11-27T22:40:00+05:00",
  "recentTrips": [
    { "distanceKm": 16.8, "durationMinutes": 31, "energyKwh": 2.6 }
  ]
}
```

Mavjud bo‘lmagan qiymatlarni tashlab keting. Sana-vaqt qiymatlari ISO 8601 formatida vaqt zonasi bilan beriladi. `lastFullChargeAt` ga tasdiqlangan 100% zaryad hodisasi yoziladi. `recentTrips` yangidan eskiga tartiblanadi va birinchi 20 safar jamlanadi. Sarf energiyasi qayd etilgan safarlarning jami kWh qiymatini shu safarlarning jami masofasiga bo‘lib hisoblanadi. Tahlil boshlanganda DeepSeek’ga faqat tekshirilgan raqamlar, tegishli vaqtlar va safarlar jami uzatiladi. [DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/)

Bu Mac brauzeri va Launcher serveri uchun prototip. DiLink 3.0 mikrofoni, BYD telemetriya eksportchisi va avtomobil amallari uchun qurilma integratsiyasi kerak.

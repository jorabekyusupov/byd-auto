# Offline xarita va qo‘shimcha funksiyalar rejasi

Sana: 2026-12-22. Asos: `33619c8` (`0.4.4`, `versionCode 18`).
Holat: **reja, kod yozilmagan.**

## Maqsad

1. Launcher xaritasi internetsiz ham ishlaydi.
2. Xaritada kamera va radarlar ko‘rinadi, yaqinlashganda ogohlantiradi.
3. Safarlar boshqa ilova ochiq paytda ham yoziladi.
4. Shu poydevor ustiga ogohlantirishlar, zaryad xarajati va real masofa qo‘shiladi.

## Bosqichlar

| # | Versiya | Natija | Bog‘liqlik | Hajm |
| --- | --- | --- | --- | --- |
| 1 | `0.4.5` | Offline xarita: Toshkent sinovi, keyin O‘zbekiston | — | Katta |
| 2 | `0.4.6` | Kameralar, «Uy» va «Ish» tugmalari | — (xarita kodi uchun 1 dan keyin) | O‘rta |
| 3 | `0.4.7` | Safar mantig‘i v2 va fon xizmati | — | Katta |
| 4 | `0.4.8` | Aqlli ogohlantirishlar, kameralar fonda | 2, 3 | O‘rta |
| 5 | `0.4.9` | Zaryad tarixi va xarajati, SOH grafigi, real masofa | 3 | O‘rta |

Har bosqich alohida commit va APK bo‘ladi. Keyingisi oldingisi mashinada sinalgandan keyin boshlanadi.

## Oldingi rejalar bilan bog‘liqlik

- [Tuzatish rejasi](2026-12-05-tuzatish-rejasi.md): 2.1 va 2.2 shu yerda 3-bosqich bo‘ladi, 3.3 ning xarita qismi 1-bosqichga kiradi. Undagi versiya raqamlari eskirgan: `0.4.4` boshqa ishlar bilan chiqqan. Qolgan bandlar (2.3, 3.1, 3.2, 3.4, 3.5) o‘sha rejada qoladi.
- [Ko‘chirish rejasi](2026-12-06-kochirish-rejasi.md): `0.4.3` topilmadi degan bloki eskirgan, u `42a91b7` da bor. Bu reja byd-trip-stats yoki OverDrive kodini **ko‘chirmaydi**, shuning uchun BUSL ruxsatiga bog‘liq emas.
- Q-2 (Yandex plitalari qoladi) buzilmaydi: internet borida Yandex, yo‘g‘ida OSM.

---

## 1-bosqich. Offline xarita (`0.4.5`)

### Yechim

- **Ma’lumot:** Geofabrik’dagi O‘zbekiston OSM fayli (`uzbekistan-latest.osm.pbf`, 2026-12-22 da 127 MB).
- **Format:** raster `.mbtiles` (SQLite). Hozirgi xarita `<img>` plitalarida ishlaydi, shuning uchun WebView 74 da WebGL kutubxonasi kerak bo‘lmaydi.
- **Joyi:** `getExternalFilesDir("maps")`. APK ichiga kirmaydi.
- **Yandex plitalari saqlanmaydi** va offline bazaga qo‘shilmaydi.

### Hajm hisobi

To‘rtburchak chegaralar bo‘yicha hisoblangan yuqori chegara:

| Hudud | Zoom | Plitalar |
| --- | --- | --- |
| O‘zbekiston | 6–14 | 535 645 (75 foizi z14 da) |
| Toshkent | 11–17 | 21 845 |

Mamlakat chegarasi bo‘yicha kesilganda va bo‘sh plitalar bir marta saqlanganda kamayadi. MB dagi hajm Toshkent sinovida o‘lchanadi.

### Ishlar

1. **1.1. Xarita yasash skripti** — `tools/offline-map/`
   - OSM faylni yuklaydi, kesadi va uslub bilan raster plitaga aylantiradi. Asbob Docker’da ishlaydi (Mac’da Docker o‘rnatilgan, lekin ishga tushirish kerak).
   - Avval faqat Toshkent. Chiqishda plita soni, MB va vaqt yoziladi.
   - Umumiy OSM serverlaridan plita yuklab olinmaydi, hammasi lokal chiziladi.
   - Yozuvlar uchun `name:uz`, bo‘lmasa `name`; kirillcha nom lotinga o‘giriladi (`uz-names.lua`).
2. **1.2. `OfflineTiles.java`**
   - `.mbtiles` ni faqat o‘qish rejimida ochadi. MBTiles’da `y` teskari (TMS), shu hisobga olinadi.
   - Fayl yo‘q yoki buzilgan bo‘lsa, ilova yiqilmaydi va «Offline xarita yo‘q» holati qaytadi.
3. **1.3. `LauncherAssets`**
   - `/launcher/tiles/{light|dark}/{z}/{x}/{y}` manzilini `OfflineTiles` dan beradi.
   - `z`, `x`, `y` faqat butun son va ruxsat etilgan oraliqda. Yo‘ldan fayl nomi yasalmaydi.
4. **1.4. `launcher.js`: ikki manba**
   - Yandex EPSG:3395, OSM EPSG:3857. `latLonToWorldPx` manbaga qarab hisoblaydi.
   - Ikki manba plitalari bir ekranda **aralashmaydi**, aks holda ko‘chalar siljiydi.
   - Mavjud plita chuqurligidan katta zoom’da (masalan, qishloqda z15–18) oxirgi plita kattalashtiriladi.
   - Kalitga manba nomi qo‘shiladi: `osm/dark/14/...`.
5. **1.5. Avtomatik almashish**
   - Kamida uchta plita (yoki hammasi) yuklanmay turib, 4 s davomida yangi plita kelmasa, OSM’ga o‘tadi. Bitta buzuq plita almashtirmaydi.
   - Har 30 s da bitta Yandex plitasi sinaladi. Ketma-ket ikki marta yuklansa, qaytadi (miltillashning oldini oladi).
   - Mashina yoki surilgan joy offline fayl qamrovidan tashqarida bo‘lsa, Yandex qoladi.
   - Sozlama: **Avto / Offline / Yandex**.
6. **1.6. Ko‘rinish**
   - «Offline» belgisi va manba yozuvi: `© OpenStreetMap` yoki `© Yandex`.
   - Tungi ko‘rinish alohida fayl: `offline-dark.mbtiles`. Biri yo‘q bo‘lsa, ikkinchisi ishlatiladi.
   - Pan va zoom xatolari (tuzatish rejasi, 3.3) shu yerda tuzatiladi.
7. **1.7. O‘rnatish**
   - Birinchi bosqichda `adb push`. Fayl avval vaqtinchalik nom bilan ko‘chiriladi, hajmi tekshirilgach nomi almashtiriladi.
   - Mashinadagi bo‘sh joy oldindan o‘lchanadi.

8. **1.8. Avtomatik yangilanish**
   - Har oy GitHub Actions yangi OSM’dan xaritani yasaydi va `offline-map` relizini yangilaydi (`publish.sh`, `map.json`).
   - `MapUpdater` kuniga bir marta tekshiradi, limitsiz Wi-Fi’da yuklaydi. Tugma istalgan Wi-Fi’da ishlaydi.

### Qabul mezonlari

- [ ] Wi-Fi o‘chiq holatda ilova qayta ochilganda Toshkent xaritasi va mashina belgisi chiqadi.
- [ ] Internet uzilganda 5 s ichida OSM’ga, qaytganda 90 s ichida Yandex’ga o‘tadi.
- [ ] Ma’lum bir chorrahada mashina belgisi ikkala xaritada ham to‘g‘ri joyda.
- [ ] Fayl yo‘q yoki buzilgan bo‘lsa, `FATAL EXCEPTION: 0` va aniq xabar.
- [x] Unit testlar: TMS `y`, noto‘g‘ri yo‘llar, chegaradan tashqari zoom.
- [x] Butun O‘zbekiston yasaladi (egasi 2026-12-22 da Toshkent bilan cheklanmaslikni so‘radi).
- [ ] Yangilanish: Wi-Fi’da yangi versiya yuklanadi, uzilsa davom etadi, buzuq faylda eski xarita qoladi.

### Bu bosqichda yo‘q

Offline marshrut, qidiruv, tirbandlik va svetofor vaqti. Ular uchun Yandex Navigator ochiladi.

---

## 2-bosqich. Kameralar va tez manzillar (`0.4.6`)

### Kameralar bazasi

| Manba | Yozuv | Bor | Yo‘q |
| --- | --- | --- | --- |
| [YHXX ro‘yxati](https://api-portal.gov.uz/uploads/11/2025/07/15/5d27a667-c508-c1a7-04ad-cf53a8e1c4e7_media_.pdf), 2025-07-15 | 1 831 | Koordinata, manzil, turi, qoidabuzarlik turi | Tezlik chegarasi, yo‘nalish |
| OSM `highway=speed_camera`, 2026-12-22 | 497 | 468 tasida chegara, 236 tasida yo‘nalish | To‘liq qamrov |

Sinov natijasi: PDF’dan 1 826 koordinata avtomatik o‘qildi (1 381 kamera, 445 radar), 5 tasi qo‘lda tekshiriladi. OSM nuqtalarining 108 tasi rasmiy nuqtaga 100 m dan yaqin. Demak, birlashgan baza taxminan **2 100–2 200 nuqta** bo‘ladi.

**Cheklov:** YHXX 2026-yil dekabrda 3 335 ta kamera borligini aytgan. Baza to‘liq emas, ko‘chma radarlar umuman yo‘q. Interfeys «kamera yo‘q» deb hech qachon va’da bermaydi.

### Ishlar

1. **2.1. `tools/cameras/`** — PDF va OSM’ni `cameras.json` ga aylantiradi. Har yozuvda: koordinata, tur, chegara (yoki `null`), yo‘nalish (yoki `null`), manba, sana. Chegarasi noma’lum nuqtaga raqam **o‘ylab topilmaydi**.
2. **2.2. Birlashtirish** — 100 m ichidagi bir xil turdagi nuqtalar nomzod bo‘ladi. Yo‘nalishi qarama-qarshi bo‘lsa, birlashtirilmaydi.
3. **2.3. Xarita belgilari** — kamera va radar alohida belgi, z13 dan boshlab. Ikkala proyeksiyada ham to‘g‘ri joyda.
4. **2.4. `CameraAlerts.java`** — `android.*` ga bog‘liq bo‘lmagan sof mantiq, 4-bosqichda fon xizmati ham undan foydalanadi:
   - masofa: `max(300 m, tezlik × 20 s)`, ko‘pi bilan 800 m;
   - kamera harakat yo‘nalishidan ±30° ichida bo‘lishi kerak;
   - tezlik 15 km/soatdan past bo‘lsa, jim;
   - bitta o‘tishda bir marta;
   - GPS nuqtasi 5 s dan eski yoki aniqligi 50 m dan yomon bo‘lsa, jim.
5. **2.5. Ovoz** — oldindan yozilgan qisqa o‘zbekcha audio va signal. Musiqa vaqtincha pasayadi. Tizimda o‘zbekcha TTS borligi taxmin qilinmaydi.
6. **2.6. Tuzatish tugmalari** — «Kamera bor» va «Kamera yo‘q». O‘zgarish qurilmada alohida saqlanadi va baza yangilanganda yo‘qolmaydi.
7. **2.7. «Uy» va «Ish»** — manzil sozlamada xaritadan tanlanadi, bosilganda mavjud `openMap` orqali Yandex Navigator ochiladi. Navigator koordinatani kalitsiz qabul qilishi mashinada tekshiriladi (T-09).

### Qabul mezonlari

- [ ] Yozib olingan GPS yo‘lida yaqinlashish, orqada qolish, parallel ko‘cha va qayta o‘tish testlari o‘tadi.
- [ ] Mashinada 10 ta ma’lum kameradan nechtasi ogohlantirilgani va nechta soxta signal bo‘lgani yoziladi.
- [ ] Yandex Music pasayadi va o‘zi qaytadi.
- [ ] Internetsiz ishlaydi.

### Litsenziya

- OSM qismi ODbL: `© OpenStreetMap` yozuvi kerak. Birlashgan baza tarqatilsa, share-alike sharti ko‘rib chiqiladi.
- PDF’dan qayta foydalanish shartlari aniqlanmagan. Ilova tarqatilishidan oldin YHXX’dan so‘raladi.
- Neoline, ContraCam va MapCam bazalari yozma ruxsatsiz olinmaydi.

---

## 3-bosqich. Safar v2 va fon xizmati (`0.4.7`)

[Tuzatish rejasi](2026-12-05-tuzatish-rejasi.md), 2.1 va 2.2 bandlari to‘liq bajariladi. Hozir kodda `TripStore` hali `state_v1`, manifestda esa fon xizmati yo‘q.

1. **3.1.** `TripStore` `state_v2`: davom etayotgan safar qayta ishga tushganda saqlanadi, ODO `0`, kamayish va sakrash rad etiladi, `v1` dan migratsiya.
2. **3.2.** `TripRecorderService`: foreground service, jim bildirishnoma, har 10 s da faqat kerakli qiymatlar.
3. **3.3.** Safar va telemetriya jarayonda yagona nusxa bo‘ladi, UI va xizmat ikki marta yozmaydi.
4. **3.4.** Mashina o‘chiq bo‘lsa, xizmat o‘qishni to‘xtatadi. Doimiy `WakeLock` yo‘q.

### Qabul mezonlari

- [ ] T-31: Yandex Navigator oldinda turganda 2 km dan ortiq safar yoziladi va ODO bilan mos keladi.
- [ ] `am force-stop` va ilova qayta ochilgandan keyin safar tiklanadi.
- [ ] Bir kecha turgandan keyin 12V kuchlanishi xizmatsiz tunga nisbatan sezilarli tushmaydi (ikkala qiymat ham yoziladi).

---

## 4-bosqich. Aqlli ogohlantirishlar (`0.4.8`)

| Ogohlantirish | Shart | Eslatma |
| --- | --- | --- |
| Shina asta tushyapti | Bir necha kunlik pasayish | Harorat ta’siri hisobga olinadi |
| Shina bosimi past yoki farqi katta | Mashina yorlig‘idagi qiymatdan | Me’yor mashinadan olinadi, taxmin qilinmaydi |
| 12V zaif | Bir necha marta ketma-ket past | Bitta o‘qish yetarli emas |
| Eshik, oyna yoki lyuk ochiq | P holati va mashina o‘chayotganda | |
| Texnik xizmat yaqin | 1 000 km va 300 km qolganda | |
| Kamera (fonda) | `CameraAlerts` xizmat ichida | Navigator ustida ham eshitiladi |

- Har birini sozlamada o‘chirish mumkin. Bir xil ogohlantirish kuniga bir marta chiqadi, kameradan tashqari.
- Ma’lumot yo‘q yoki eskirgan bo‘lsa, ogohlantirish chiqmaydi.

**Qabul:** har shart uchun unit test; mashinada kamida eshik va kamera ogohlantirishi tekshirilgan.

---

## 5-bosqich. Zaryad va masofa tahlili (`0.4.9`)

1. **5.1. Zaryad tarixi:** boshlanish va tugash, SOC, kWh, davomiylik. Mashina uxlagan paytdagi zaryad SOC farqidan hisoblanadi va «taxminiy» deb belgilanadi.
2. **5.2. Xarajat:** uy va tezkor zaryad tarifini egasi so‘mda kiritadi. Har zaryad narxi va 1 km tannarxi. Tarif o‘zgarsa, eski yozuvlar narxi o‘zgarmaydi.
3. **5.3. SOH grafigi:** BYD bergan SOH va hisoblangan sig‘im alohida chiziqlar, kuniga bitta nuqta.
4. **5.4. Real masofa:** oxirgi 50–100 km sarfi va qolgan energiyadan. Kamida 50 km ma’lumot bo‘lmaguncha faqat BYD qiymati ko‘rsatiladi.

Safarlar hozir ko‘pi bilan 20 ta saqlanadi. Shu bosqichda tarix SQLite’ga ko‘chadi.

**Qabul:** bitta zaryad stansiya hisobi bilan solishtiriladi; real masofa kamida 3 safarda haqiqiy sarf bilan tekshiriladi.

---

## Keyinga qoldirilgan

| Funksiya | Nima kerak |
| --- | --- |
| Launcher ichida tirbandlik | MapKit to‘liq versiyasi narxi yoki Google Maps SDK sinovi |
| Svetofor vaqti | Yo‘l harakatini tashkil etish markazi yoki Yandex bilan kelishuv, ochiq API topilmadi |
| Zaryad stansiyalari | OSM’dan joylashuv mumkin, bandlik uchun operator API’si |
| Telegram xabarlari | 3 va 4-bosqichdan keyin, kalitni himoyalab saqlash |
| Avtomatik iqlim rejimlari | Yozish buyruqlarining mashinadagi sinovi (T-29, T-30) |
| Masofadan boshqarish, dashcam | Alohida xavfsizlik tahlili |

## Xavflar

| Xavf | Chora |
| --- | --- |
| Mashinada joy yetmasligi | 1.1 da o‘lchash, kerak bo‘lsa z14 ni faqat yo‘llar atrofida qoldirish |
| Fayl tizimi yoki launcher yangilanishida xarita o‘chishi | Fayl Mac’da saqlanadi, qayta ko‘chirish skripti bor |
| Yandex plitalari yopilishi | OSM zaxirasi asosiy manbaga aylanadi |
| DiLink fon xizmatini o‘ldirishi | T-24 sinovi, tiklanish hisobi diagnostikada |
| Eskirgan kamera bazasi | Sana ko‘rsatiladi, tuzatish tugmalari, skript bilan qayta yasash |

## Har bosqichda tekshirish

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
./android/gradlew -p android :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

Keyin mashinada: `FATAL EXCEPTION: 0`, JS xato yo‘q, bosqichning qabul mezonlari. Natija `docs/knowledge/tests/` ga yoziladi.

## Egasidan kerak bo‘ladigan narsalar

1. Toshkentdan tashqari z17 gacha kerakli shaharlar. Aytilmasa, viloyat markazlari olinadi.
2. 2-bosqich uchun «Uy» va «Ish» manzillari. Ular faqat mashinada saqlanadi, repoga yozilmaydi.
3. 5-bosqich uchun zaryad tariflari.
4. Mashinadagi bo‘sh joyni o‘lchash uchun ADB ulanishi.

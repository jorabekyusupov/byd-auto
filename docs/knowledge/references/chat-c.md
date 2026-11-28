---
type: "Research Source"
title: "BYD Song Plus uchun dastur yaratish"
description: "Loyiha suhbatining 29 navbati, qarorlar, HTML prototipi va sinovlar uchun manba xaritasi."
tags: ["chat","coverage","launcher","decisions","deepseek"]
status: "stable"
generated: { by: "codex/documentation", at: "2026-11-28T19:44:02+05:00" }
sources:
  - id: chatC
    resource: "codex://threads/01a221f2-02da-7850-8385-405b8b0292b3"
    title: "BYD Song Plus uchun dastur yaratish"
---

# Asl manba

2026-11-28 kuni, Asia/Tashkent vaqti bilan. Jadval eng eski navbatdan boshlanadi va hujjatlashtirish so‘rovi bilan tugaydi. Oxirgi ustunda asl Codex turn ID keltirilgan. Egasi tasdiqlagan holat, kodda topilgan interfeys, brauzer natijasi va qurilmada tekshiriladigan faraz shu jadval bog‘lagan sahifalarda dalili bilan yozilgan.[^chatC]

# Qamrov jadvali

| ID | Mavzu va natija | OKF sahifalari | Asl navbat identifikatori |
| --- | --- | --- | --- |
| C-001 | Nishon 2023-yilgi Champion’dan oldingi Song Plus EV. MacBook ulanish va DiAuto tadqiqot chatlari o‘rganildi. | [Profil](../vehicle/profile.md) · [Asl chatlar](coverage-method.md) | `01a221f2-042d-7960-85a8-9e5910e87b1e` |
| C-002 | Launcher, DiAuto, Panoptes va Voice Assistant + AI bitta mahsulot. APK soni alohida texnik tanlov. OKF kontekstni saqlash uchun tavsiya qilindi. | [Mahsulot](../integrations/product.md) · [Qarorlar](../decisions/project.md) | `01a221f9-0e68-7871-a3fe-a21ed974824a` |
| C-003 | Egasi `docs/knowledge/` da OKF v0.3 va dastlabki 112 navbatning to‘liq qamrovini so‘radi. Sinov, manba va ochiq savollar saqlandi. | [Qamrov](coverage-method.md) | `01a221fb-54fa-77e2-9738-f2f5708b083d` |
| C-004 | Boshlang‘ich tavsiya: mustaqil Launcher APK ichida o‘zbekcha Voice Assistant, DiAuto alohida APK, Panoptes telemetriya va iqlim uchun keyin ulanadi. Odatiy APK’dan Home roliga o‘tish sinovga bog‘liq. | [Mahsulot](../integrations/product.md) · [Paketlash](../decisions/project.md) | `01a22210-3c46-78f0-8494-f89ad72171f0` |
| C-005 | Tarixiy USB muvaffaqiyati va dastlabki simsiz muvaffaqiyatsizlik ajratildi. Bluetooth juftlashuvi boshlanish bosqichi, proyeksiya oqimi Wi‑Fi yo‘lidan. | [DiAuto](../components/diauto.md) · [Qurilma jurnali](../tests/device-results.md) | `01a22214-27b0-7702-b22f-072b60daf973` |
| C-006 | Egasi Xiaomi 17 bilan simsiz Android Auto ham ishlaganini aniq tasdiqladi. | [DiAuto](../components/diauto.md) · [Qurilma jurnali](../tests/device-results.md) | `01a22218-ecdd-7160-be94-675c29e83068` |
| C-007 | Egasi «barchasi ishlamoqda» deb umumiy holatni tasdiqladi. Oldingi xulosa qayta ulanishni ham shunga kiritgan. Quvvat sikli va Wi‑Fi rejimi uchun alohida log olinmagan. | [Qurilma jurnali](../tests/device-results.md) · [T-08](../tests/acceptance.md) | `01a2221a-b9bf-72b3-8549-a2c1323f5af8` |
| C-008 | 1920×1080 markaziy ekran uchun batareya, Android Auto, musiqa, ovoz, xarita, iqlim, ilovalar va BYD bosh ekraniga qaytish muhokama qilindi. Yakuniy prototip joylashuvi C-015 da. | [Launcher](../components/launcher.md) | `01a2221d-3441-7520-a433-415825ed8c16` |
| C-009 | Batareya kartasiga kWh sig‘imi talabi qo‘shildi. Taxminiy qiymat ≈ va manba bilan ko‘rsatiladi. | [Batareya kartasi](../components/launcher.md) · [T-13](../tests/acceptance.md) | `01a2221f-fefe-7ef3-ad60-536e1684626d` |
| C-010 | Panoptes yozuvlari aniqlashtirildi: Battery health `Car 91% · estimate 95%`, Battery size / Rated, Est. size. Nominal sig‘im va joriy taxmin ajratildi. | [Avtomobil ma’lumoti](../integrations/vehicle-interface.md) · [Ekran dalili](device-evidence.md) | `01a22221-c65d-7861-b92b-bf2a10778b43` |
| C-011 | Egasi Panoptes batareya qiymatlari hamda Yandex Navigator yoki Yandex Maps’ni tanladi. Navigator prototip standarti bo‘ldi. | [D-012 va D-013](../decisions/project.md) · [Navigatsiya](../integrations/audio-and-navigation.md) | `01a22226-3984-7aa1-834d-048a46cb2bfc` |
| C-012 | Egasi BYD’da Yandex Music ishlashi va Yandex xarita ilovasi o‘rnatilganini aytdi. Yandex Music kartaning asosiy ilovasi bo‘ldi. | [Launcher](../components/launcher.md) · [Media](../integrations/audio-and-navigation.md) | `01a22227-fc4e-77d0-85bf-db40124671f5` |
| C-013 | Bosh ekran ochiq payt keng xaritani ko‘rinadigan saqlash muhokama qilindi. Avval Yandex yonma-yon sinovi, ichki MapKit/NaviKit muqobili, to‘liq proyeksiyadan qaytish bor. | [Navigatsiya](../integrations/audio-and-navigation.md) · [T-09](../tests/acceptance.md) | `01a2222c-fadf-7d72-b0de-a18857e927c5` |
| C-014 | O‘z ilovamiz Launcher, uning asosiy sahifasi Bosh ekran deb nomlandi. Cockpit Panoptes shablonining tarixiy nomi. | [D-016](../decisions/project.md) · [Launcher](../components/launcher.md) | `01a2222f-0dd0-7302-a5fc-3989bf3eb023` |
| C-015 | Kelishish uchun HTML prototipi yaratildi. Keng xarita, o‘ngda batareya va Yandex Music, tezkor tugmalar, kun/tun va batafsil oyna Chrome’da ko‘rildi. | [Launcher](../components/launcher.md) · [Brauzer sinovlari](../tests/launcher-prototype.md) | `01a2222f-e9d9-74c1-a021-e818a9f906b1` |
| C-016 | Pastki iqlim sohasi AC holati va harorati, old ikki o‘rindiqning isitish va shamollatishini namunalaydi. Jonli o‘qish va boshqaruv T-05 da. | [Iqlim paneli](../components/launcher.md#iqlim-paneli) · [T-05](../tests/acceptance.md) | `01a22243-c6bb-70a3-a39d-ba23bfd25f63` |
| C-017 | ODO, reset qilinadigan Trip va oxirgi zaryad uchun Panoptes maydonlari ko‘rib chiqildi. Panoptes sessiya vaqti va joriy Trip taklifi C-018 dagi OEM talabi bilan aniqlashtirildi. | [Avtomobil interfeysi](../integrations/vehicle-interface.md) | `01a2224d-f33a-75c1-9cb3-0d93dba289bb` |
| C-018 | Egasi BYD zavod manbasini so‘radi. Zavod ODO va ikki Trip nomzodi topildi. Lokal OEM zaryad tarixi tasdiqlanmadi. «Batafsil»da zavod manbasi holati ko‘rsatildi. | [OEM ma’lumotlari](../integrations/vehicle-interface.md#zaryad-tarixi-va-yurgan-masofa) · [T-22](../tests/acceptance.md) | `01a22252-bbdb-7c82-ac37-9acac09837e8` |
| C-019 | 100% ga yetish, zaryad yakuni, Trip taymeri/reseti hamda safar davomiyligi, km, SOC va kWh tarixini avtomatik saqlash talabi. OEM bazasi nomzod, mahalliy recorder taklif. | [Tarix yozuvi](../integrations/vehicle-interface.md#avtomatik-safar-va-100-zaryad-tarixi) · [T-22–T-23](../tests/acceptance.md) | `01a2225a-0959-71d2-8a20-5bc48451ce00` |
| C-020 | Android va fon xizmati faol bo‘lsa, Launcher ekranda bo‘lmasa ham 100% va yakun hodisalari BYD’dan olinishi mumkin. Ekran qorong‘iligi va suspend ajratildi. | [Zaryad va Android](../integrations/vehicle-interface.md#mashina-ochiq-paytdagi-zaryad-va-android) | `01a2225e-7527-7191-bdfa-00437b2f8733` |
| C-021 | OFF holatida kabel ulash DiLink’ni uyg‘otishi tekshirilmagan. Magisk orqali boot starti va bitta to‘liq zaryad sikli uchun tekshiruv belgilandi. | [Zaryad va Android](../integrations/vehicle-interface.md#mashina-ochiq-paytdagi-zaryad-va-android) · [T-24](../tests/acceptance.md) | `01a2225f-603f-7de2-a56c-bcccbf852a7f` |
| C-022 | DiLink 3.0 multimediasi Android 10 va Linux kernel’da. Zaryadni boshqaradigan avtomobil bloklari va multimedia quvvat holati alohida. | [Avtomobil interfeysi](../integrations/vehicle-interface.md) · [Firmware](../vehicle/firmware.md) | `01a22264-86ca-7aa0-9f45-fa022fa1b3a3` |
| C-023 | Linux uyg‘onishi uchun apparat wake yo‘li va IRQ shartlari o‘rganildi. `power_supply` avval bo‘sh chiqqan. Kernel sababi, kabel va SOC uchun faqat o‘qish diagnostikasi yozildi. | [Kernel diagnostikasi](../integrations/vehicle-interface.md#linux-yadrosida-zaryad-kabeli-bilan-uygonish) · [T-25](../tests/acceptance.md) | `01a22266-646d-7a00-bc67-47c03e7491a4` |
| C-024 | Egasi kabel DiLink’ni uyg‘otadi degan ishchi faraz bilan loyihalashni tanladi. Yozuv chiqmasa, uyg‘onish, xizmat starti va BYD signali alohida aniqlanadi. | [D-015](../decisions/project.md) · [T-24–T-25](../tests/acceptance.md) | `01a2226b-c07d-7710-8e87-87af446b0987` |
| C-025 | Yuqori panelga ODO, Trip 1 va Trip 2 qo‘shildi. OEM maydonlari bilan moslash va «Batafsil»dagi bir xil namuna qiymatlari tekshirildi. | [Launcher](../components/launcher.md) · [Brauzer sinovlari](../tests/launcher-prototype.md) | `01a2226f-143b-7b40-8867-43b8bf336b05` |
| C-026 | Batareya kartasiga «Oxirgi 100% zaryad» mahalliy sana-soati qo‘shildi. `27.11.2026 · 22:40` namuna. | [Batareya kartasi](../components/launcher.md) · [Brauzer sinovlari](../tests/launcher-prototype.md) | `01a22273-46e6-7381-86f1-abd52ce51f60` |
| C-027 | Egasi DeepSeek Platform kalitini so‘radi. Flash va V4 Pro Node.js serveridan sinov javobi bilan ulandi. Dastlabki matn maydoni C-028 da olib tashlandi. | [AI](../components/ai.md) · [D-021](../decisions/project.md) | `01a22284-09ff-7a83-9dc5-b2ce11361026` |
| C-028 | Egasi DeepSeek ko‘lamini Ovozli yordamchi va Avto analitikasi deb aniqlashtirdi. Mikrofon, mahalliy Vosk/eSpeak NG, telemetriya fayli va sinovdagi tahlil amalga oshirildi. | [AI](../components/ai.md) · [Brauzer sinovlari](../tests/launcher-prototype.md) | `01a2228d-1183-7ea3-abb8-325242def911` |
| C-029 | Egasi shu chatdagi suhbat va qarorlarni OKF’ga qo‘shishni so‘radi. | [Qamrov](coverage-method.md) · [O‘zgarishlar](../log.md) | `01a2229c-44a0-7e21-949a-e9e216c38062` |

[^chatC]: [BYD Song Plus uchun dastur yaratish](codex://threads/01a221f2-02da-7850-8385-405b8b0292b3)

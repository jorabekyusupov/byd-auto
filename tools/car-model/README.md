# Launcher’dagi 3D avtomobil

Bosh ekrandagi Song Plus EV modeli va uni chizadigan kod shu yerda yig‘iladi. Natijalar repoda saqlanadi, shuning
uchun APK yig‘ish uchun bu yerda hech narsa ishga tushirish shart emas.

| Fayl | Vazifasi |
| --- | --- |
| `build.mjs` | Sketchfab manbasidan eshik, kapot va bagajni ajratadi, salonni soddalashtiradi, GLB yig‘adi |
| `powertrain.py` | Manbada yo‘q qismlarni Blender’da chizadi: batareya, yuritma bloki, invertor, 12 V |
| `powertrain.glb` | `powertrain.py` natijasi |
| `viewer/car3d.js` | Sahifadagi 3D ko‘rsatkich (three.js) |
| `LICENSE-model.txt` | Model muallifi va litsenziyasi |

Natijalar: `prototypes/launcher/assets/song-plus.glb`, `prototypes/launcher/assets/car.webp` (3D ishlamaganda
ko‘rsatiladigan rasm) va `prototypes/launcher/car3d.js`.

## Qayta yig‘ish

Node.js 22 va Blender 4 yoki 5 kerak.

```zsh
cd tools/car-model
npm install
blender --background --factory-startup --python powertrain.py -- powertrain.glb
npm run model
npm run viewer
```

`npm run model` uchun [Sketchfab’dagi model](https://sketchfab.com/3d-models/2022-byd-song-plus-ev-dbc8a20d557042c5be32dd60bf470ae1)ning
glTF arxivi `source/` papkasiga ochilgan bo‘lishi kerak (`source/scene.gltf`). Arxiv repoga qo‘shilmaydi.

## Cheklovlar

- Model **CC BY-NC-SA 4.0**: muallif ko‘rsatiladi, tijoriy foydalanish mumkin emas. Ilova sotiladigan bo‘lsa, boshqa
  model kerak.
- Bosh qurilma WebView’i Chrome 74. Shu sababli `car3d.js` ES2019 ga tushiriladi (`--target=chrome74`), three.js
  0.152 ishlatiladi (WebGL 1 da ham ishlaydi), GLB esa meshopt yoki Draco’siz saqlanadi.
- Batareya, yuritma bloki, invertor va 12 V akkumulyator bunday qismlar odatda qanday tuzilishiga qarab chizilgan.
  Ular BYD chizmalaridan o‘lchanmagan.

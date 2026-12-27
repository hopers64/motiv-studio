# Источники и лицензии медиа

## Фотографии

Все фотографии взяты из **StockSnap.io** под лицензией **CC0 1.0 Universal** (общественное достояние): можно использовать в коммерческих и личных целях, изменять и распространять без указания авторства. Мы всё равно храним ссылки на исходные страницы и указываем авторов, поскольку считаем это правильным.

Файлы в `public/media/*.webp` — преобразованные копии исходных JPEG (960 px по длинной стороне, WebP quality 82), полученные через StockSnap CDN. Никакие фото не генерировались ИИ и не копировались с сайтов-конкурентов.

| Файл в проекте | Исходник StockSnap | Страница источника |
| --- | --- | --- |
| `hero-autumn.webp` | `hiker-photo_Z9PC4ER5NO.jpg` | https://stocksnap.io/photo/hiker-photo-Z9PC4ER5NO |
| `portrait-gold.webp` | `woman-model_B5K7IFBRYK.jpg` | https://stocksnap.io/photo/woman-model-B5K7IFBRYK |
| `beauty-close.webp` | `woman-model_K77TK1OCMG.jpg` | https://stocksnap.io/photo/woman-model-K77TK1OCMG |
| `floral-crown.webp` | `woman-model_QAXWFS0W4P.jpg` | https://stocksnap.io/photo/woman-model-QAXWFS0W4P |
| `friends-view.webp` | `urban-woman_I3FSQOKNOB.jpg` | https://stocksnap.io/photo/urban-woman-I3FSQOKNOB |
| `pink-hair.webp` | `girl-outdoor_XILJACKELC.jpg` | https://stocksnap.io/photo/girl-outdoor-XILJACKELC |
| `hiker-smile.webp` | `autumn-hiker_QAETAENDAA.jpg` | https://stocksnap.io/photo/autumn-hiker-QAETAENDAA |
| `mountain-blue.webp` | `nature-landscape_H2FQ4PR7IA.jpg` | https://stocksnap.io/photo/nature-landscape-H2FQ4PR7IA |
| `mountain-clouds.webp` | `nature-landscape_T68J4HBJAF.jpg` | https://stocksnap.io/photo/nature-landscape-T68J4HBJAF |
| `coffee-latte.webp` | `barista-latte_V7HJ1MBGUP.jpg` | https://stocksnap.io/photo/barista-latte-V7HJ1MBGUP |
| `coffee-flatlay.webp` | `coffee-table_HYR95R5IVZ.jpg` | https://stocksnap.io/photo/coffee-table-HYR95R5IVZ |
| `waffles-orange.webp` | `breakfast-fruit_UHZV3F1OZH.jpg` | https://stocksnap.io/photo/breakfast-fruit-UHZV3F1OZH |
| `citrus.webp` | `sliced-fruit_BT8WAUNOSF.jpg` | https://stocksnap.io/photo/sliced-fruit-BT8WAUNOSF |
| `curved-house.webp` | `curved-building_KK3UEPZQKV.jpg` | https://stocksnap.io/photo/curved-building-KK3UEPZQKV |
| `daisies.webp` | `daisies-flower_M5XV7XMR6W.jpg` | https://stocksnap.io/photo/daisies-flower-M5XV7XMR6W |
| `blue-bouquet.webp` | `flowers-bouquet_SHXKTYF3C9.jpg` | https://stocksnap.io/photo/flowers-bouquet-SHXKTYF3C9 |
| `sail-sunset.webp` | `yacht-sail_UU2G0PTZRU.jpg` | https://stocksnap.io/photo/yacht-sail-UU2G0PTZRU |
| `turquoise-bay.webp` | `aerial-land_PU4RMD67KZ.jpg` | https://stocksnap.io/photo/aerial-land-PU4RMD67KZ |

Автор каждой фотографии указан на её странице StockSnap. Лицензия StockSnap: https://stocksnap.io/license (CC0). Часть изображений использовалась только для исследования композиции и не вошла в сборку.

## Видео

- `public/media/flower-demo.mp4` — демонстрационный ролик `flower.mp4` из MDN Interactive Examples, распространяется как **CC0**: https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4. Это единственное видео в прототипе; загруженные пользователем ролики никуда не отправляются.

## Шрифты

- **Unbounded Variable** — SIL Open Font License 1.1, пакет `@fontsource-variable/unbounded`, https://fontsource.org/fonts/unbounded.
- **Onest Variable** — SIL Open Font License 1.1, пакет `@fontsource-variable/onest`, https://fontsource.org/fonts/onest.

Шрифты self-hosted: браузер загружает WOFF2 из сборки, внешние CDN не используются.

## Иконки

- **Solar Icon Set** через `@iconify-json/solar` (лицензия MIT), https://icon-sets.iconify.design/solar/. В сборку попадает только используемый subset из 60 иконок; генерация — `scripts/build-icon-subset.mjs`.
- Собственный знак «искра» и глифы редактора нарисованы авторами проекта как оригинальная графика; они не копируют логотипы Avatan Plus, PicsArt или иных компаний.

## Портретная ретушь и модели

- **MediaPipe Face Landmarker** — модель `public/models/face_landmarker.task` и runtime `@mediapipe/tasks-vision` 1.5.0 (WASM-файлы скопированы в `public/mediapipe/wasm`), Google MediaPipe, лицензия **Apache License 2.0**. Исходники: https://github.com/google-ai-edge/mediapipe, модель: https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task. Файл NOTICE пакета лежит в `node_modules/@mediapipe/tasks-vision` и попадает в lock-файл зависимостей; модель и runtime используются без изменений.
- **ML Kit Face Detection** (`com.google.mlkit:face-detection:16.1.7`) — proprietary SDK Google, распространяется по условиям Google APIs/ML Kit; модель входит в APK и работает на устройстве. Мы не извлекали и не модифицировали модель.
- Никакие изображения или данные лиц не отправляются в Google или иным третьим лицам: и MediaPipe, и ML Kit выполняют вывод локально.

## Изображения в документации

- `docs/screenshots/*.png` — скриншоты собственного прототипа, снятые Playwright Chromium. Значок стороннего веб-ассистента, который установлен на сборочной машине, в кадр не включён (нижние 84 px обрезаны).
- `docs/screenshots/09-android-concept.png` — HTML-мокап телефона на странице `/android`; это концепт интерфейса, а не скриншот APK.

## Тестовые данные

- `e2e/fixtures/sample.png` — синтетическое изображение, созданное `scripts/make-fixture.mjs` специально для теста загрузки.
- Демо-фото в Android-ресурсе `demo_frame.webp` — копия `portrait-gold.webp` (CC0, см. таблицу), выбранная как портрет для демонстрации ретуши.

## Лицензия кода

Исходный код и оригинальная айдентика — MIT, см. [LICENSE](../LICENSE).

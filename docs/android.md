# МОТИВ для Android

## 1. Что это

Нативное приложение-спутник веб-версии: **Kotlin 2.0.21 + Jetpack Compose (BOM 2024.12.01) + Material 3**, один модуль `app`, пакет `ru.motiv.studio`.

APK: [`public/downloads/motiv-android.apk`](../public/downloads/motiv-android.apk) · [скачать с сайта](https://hopers64.github.io/motiv-studio/downloads/motiv-android.apk)

| Параметр | Значение |
| --- | --- |
| Версия | 0.1.0 (versionCode 1), debug |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 (Android 8.0+) |
| Размер APK | ~9,2 МБ |
| Подпись | debug-ключ, APK Signature Scheme v2 — проверено `apksigner verify` |
| Разрешения | `WRITE_EXTERNAL_STORAGE` только для Android 8–9 (maxSdkVersion 28); на Android 10+ — 0 разрешений |
| Интернет | не требуется |

> **Статус проверки.** `assembleDebug` завершается успешно, APK подписан и распакован `aapt2`/`apksigner`. Запуск на физическом устройстве или эмуляторе в рамках этой итерации **не проводился** (на машине не было AVD/system image). Поэтому Android-версия — честный «debug-first» прототип, а не заявление о готовности к Google Play. Изображение телефона на странице `/android` — HTML-концепт, а не скриншот APK.

## 2. Что уже реализовано

- **Главный экран:** фирменный знак, приветствие, выбор фото через системный `PickVisualMedia`, кнопка «Попробовать на демо-кадре», демо-карточка и три преимущества.
- **Загрузка:** `BitmapFactory` с `inSampleSize` (сэмплинг для больших изображений), ограничение длинной стороны 2400 px, декодирование в `Dispatchers.IO`.
- **Редактор:** предпросмотр, 9 пресетов, ручные ползунки «Экспозиция», «Контраст», «Насыщенность», «Теплота», переключатель подписи «твой момент», 5 пропорций кадра (исходный, 1:1, 4:5, 3:2, 9:16).
- **Экспорт:** полноразмерный рендер в `Dispatchers.Default`, сохранение PNG в `Pictures/MOTIV` через `MediaStore` (Android 10+ — без разрешений; Android 8–9 — запрос `WRITE_EXTERNAL_STORAGE`). На Android 8–9 используется `MediaStore.Images.Media.insertImage`.
- **UX:** edge-to-edge (`enableEdgeToEdge`), системный предиктивный back (`BackHandler` + `enableOnBackInvokedCallback`), snackbar-подтверждения, состояния загрузки/ошибки, большие тач-цели, пружинные анимации выбора инструмента и переключения экранов.

### Чего пока нет

Слои и стикеры, рамки, зерно/виньетка (в Android-рендере есть только тепло/дымка/насыщенность/яркость/контраст), произвольный текст (подпись фиксированная), видеоредактор, проекты/история, облачная синхронизация, тёмная тема, английская локализация. Всё это — направления развития, а не скрытые функции.

## 3. Архитектура

```mermaid
flowchart LR
  A[MainActivity\nCompose + edge-to-edge] --> B[MotivApp\nAnimatedContent Home/Editor]
  B --> C[EditorViewModel\nStateFlow&lt;EditorUiState&gt;]
  C --> D[PhotoRenderer\npure object: Look, ColorMatrix, Canvas]
  C --> E[decodeFromUri / saveBitmapToGallery\nUI boundary, IO dispatcher]
```

**Поток данных:** UI-события → методы `EditorViewModel` → `_uiState.update {}` → `StateFlow` → `collectAsStateWithLifecycle()` → рекомпозиция. ViewModel не знает `Context`, не управляет навигацией и не сохраняет ссылки на Activity.

**Превью:** при любом изменении отменяется предыдущая задача (`Job`), через 45 мс запускается рендер в `Dispatchers.Default` с `maxDimension = 1080`. `PhotoRenderer` возвращает новый `Bitmap`; результат кладётся в состояние вместе с флагом `rendering` (маленький индикатор в углу). На главном потоке нет тяжёлой обработки.

**Экспорт:** `renderExport()` рендерит исходник в полном размере без `maxDimension`; UI-слой сохраняет файл в `Dispatchers.IO` и освобождает (`recycle`) экспортированный Bitmap. Исходник и превью не освобождаются, пока экран открыт.

**Модели:**

- `EditorPreset` — 9 значений; `Look` — вычисленные параметры; `lookFor(preset, adjustments)` — чистая функция, зеркалит веб-пресеты.
- `Adjustments` — неизменяемая data class с ограничивающими `with*`-методами.
- `EditorUiState` — единое состояние: `original`, `preview`, `rendering`, `exporting`, `preset`, `adjustments`, `tool`, `captionEnabled`, `aspect`, `message`.
- `EditorTool` — `FILTERS`, `LIGHT`, `TEXT`, `FRAME`.

**Рендерер (`PhotoRenderer`):**

1. Вычисляет центрированный кроп под выбранную пропорцию.
2. Масштабирует результат под `maxDimension` для превью.
3. Рисует исходник через `Canvas.drawBitmap(source, srcRect, dstRect, paint)` с `ColorMatrixColorFilter`: насыщенность → контраст/яркость.
4. Накладывает тёплый/холодный veil, дымку и радиальную виньетку.
5. Рисует подпись: плашка `#F7E77A`, тёмный текст, авто-уменьшение размера, чтобы строка помещалась в 82% ширины.

Цветовая матрица и параметры пресетов — в [`PhotoRenderer.kt`](../android/app/src/main/java/ru/motiv/studio/domain/PhotoRenderer.kt); UI — в [`MotivApp.kt`](../android/app/src/main/java/ru/motiv/studio/ui/MotivApp.kt); тема — в [`Theme.kt`](../android/app/src/main/java/ru/motiv/studio/ui/theme/Theme.kt).

## 4. Дизайн

- Палитра и токены совпадают с вебом: `Paper #F3F4EE`, `Ink #111A16`, `MotivBlue #2F49F5`, `Tangerine #FF6A3D`, `Butter #F7E77A`.
- Типографика: системный sans-serif с тяжёлыми весами для заголовков (Unbounded не бандлится в APK, чтобы не раздувать размер и не возиться с лицензией шрифта в мобильном ресурсе). В продакшене можно добавить Unbounded TTF.
- Формы: большие скругления 28–32dp у карточек и превью, пилюли у кнопок, скруглённые квадраты 16dp у инструментов; нижняя панель — sheet сверху 28dp.
- Иконки — собственный `MotivGlyph` на Canvas: искра, солнце, «T», кадр, экспорт, назад, плюс, галочка, щит. Единая толщина штриха, без сторонних icon-библиотек в UI.
- Движение: `MotivMotion.spatial` (damping 0.72–0.78, stiffness medium) для масштаба, `effects` (damping 1.0) для цвета; `AnimatedContent` с пружинным fade между Home и Editor, `animateColorAsState` для выбранного инструмента. При системном «Удалить анимации» пружины становятся мгновенными.
- Доступность: контент-описания у изображений, крупные кнопки, `IconButton` 48dp, статус-бар учитывается `statusBarsPadding()`, низ — `navigationBarsPadding()`.

## 5. Сборка

Требования: JDK 17+ (проверено на JBR 21 из Android Studio), Android SDK Platform 36, Build-Tools 36.1+. Gradle wrapper 8.9, AGP 8.7.3.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd android
.\gradlew.bat assembleDebug --console=plain
```

APK появится в `android/app/build/outputs/apk/debug/app-debug.apk`. Проверка:

```powershell
aapt2 dump badging app-debug.apk
apksigner verify --verbose app-debug.apk
```

Результат: package `ru.motiv.studio`, versionName `0.1.0`, minSdk 26, targetSdk 36, APK Signature Scheme v2: true.

> Для запуска на устройстве включите «Установка из неизвестных источников» для файлового менеджера/браузера. APK подписан debug-ключом и не предназначен для публикации в Google Play.

## 6. Путь к продакшену

1. **Стабилизировать v0.1:** UI-тесты Compose (`createAndroidComposeRule`), unit-тесты `lookFor`/кропа (JVM), ручной smoke на 2–3 устройствах и эмуляторе API 26/34/36, скриншот-тесты ключевых экранов.
2. **Паритет фото:** произвольный текст с редактированием, слои/стикеры/рамки, grain/vignette, сохранение исходника и истории.
3. **Видео:** Media3 ExoPlayer для превью, `MediaCodec`/`MediaMuxer` или Media3 Transformer для экспорта MP4; таймлайн на Compose Canvas.
4. **Проекты и синхронизация:** Room как локальный источник истины, WorkManager для фоновой синхронизации, API из [architecture.md](architecture.md).
5. **Play:** release-подпись через Play App Signing, AAB, R8, baseline profile, Data Safety, политика конфиденциальности, staged rollout 5→20→100%, Crashlytics/Vitals.

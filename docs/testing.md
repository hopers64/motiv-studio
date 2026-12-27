# Тестирование МОТИВ 1.0

## 1. Сводка

| Уровень | Инструмент | Команда | Результат |
| --- | --- | --- | --- |
| Типы | TypeScript 7 | `pnpm typecheck` | 0 ошибок |
| Unit | Vitest 5 + jsdom | `pnpm test` | **23 / 23 passed**, 4 файла |
| E2E | Playwright + Chromium | `pnpm test:e2e` | **8 / 8 passed** (~50 с) |
| Production build | Vite 8 + vite-plugin-pwa | `pnpm build` | успешно; precache 53 файла (~3,7 МБ) |
| Android compile | Gradle 8.9 + AGP 8.7.3 + Kotlin 2.0.21 | `compileDebugKotlin` | BUILD SUCCESSFUL |
| Android APK | Gradle + aapt2 + apksigner | `assembleDebug` | BUILD SUCCESSFUL; 49 222 912 байт; versionCode 2 / versionName 1.0.0; minSdk 26 / targetSdk 36; v2 signature verified |
| Android JVM tests | JUnit 4 | `testDebugUnitTest` | **5 / 5 passed в CI (Ubuntu)**; локально на Windows worker Gradle не стартовал (`GradleWorkerMain` ClassNotFound) — см. ниже |
| Обновления Android | — | ручной сценарий | не проверено на устройстве; манифест и SHA-256 проверены статически |

Последний полный e2e-прогон выполнен после production-сборки на локальном `vite preview`. CI workflow запускает typecheck, unit, build, e2e и Android-сборку на Ubuntu; результат — во вкладке Actions репозитория.

## 2. Unit-тесты (23)

- `src/features/editor/filters.test.ts` (4) — нейтральность «Оригинала», сложение пресета с ручными ползунками, ограничения каналов, 9 уникальных пресетов, CSS-фильтр.
- `src/features/editor/photo/types.test.ts` (7) — центрированный кроп для широкого/узкого источника, совпадающая пропорция, `null`; смена ориентации после поворота 90°; размеры экспорта; 11 шаблонов, категории, стабильные id слоёв, слои внутри видимой части кропа.
- `src/lib/utils.test.ts` (4) — время, десятые, имена файлов, байты, clamp.
- `src/features/editor/retouch/types.test.ts` (6) — нормализация старых проектов, нейтральность пустой ретуши, оттенок без силы не считается изменением, уникальность 22+ инструментов, категории и палитры в допустимых границах, автопортрет активен и ограничен; эффекты нормализуются, «только тон» не активен; все 4 рецепта в диапазоне 0–100.

## 3. E2E-сценарии (8)

### `landing.spec.ts` (3)

1. Главная: заголовок, отсутствие горизонтального переполнения, ползунок «до/после» с клавиатуры, переключение на Ч/Б, видимость видео-блока, 4 принципа, финальный CTA.
2. Шаблоны: 11 карточек, фильтр «Еда» → 2, поиск «кофе» → 1, открытие `coffee-club` в редакторе.
3. Мобильные 390×844: отсутствие горизонтального скролла, меню-диалог (открытие, переход, Escape), в `/photo` 5 режимов помещаются в нижний рейл без прокрутки, по умолчанию активна «Ретушь».

### `photo-editor.spec.ts` (2)

1. Классический фото-путь: режим «Фильтры» → «Золотой час» меняет пиксели; «Исходник»; «Основы → Кадр» 4:5 даёт 512×640; «Основы → Текст» → добавить → undo/redo → выбор слоя из «Основы → Слои» → текст, Onest, подложка → сдвиг стрелками; сохранение → `?project=…` → перезагрузка сохраняет слой; экспорт PNG проверяется по сигнатуре; «Мои работы» → открытие проекта.
2. Загрузка локального PNG 320×240, смена заголовка, экспорт JPG с сигнатурой `FF D8 FF`.

### `retouch.spec.ts` (2)

1. **Полный портретный путь 1.0:** открыть `/photo` (по умолчанию новый портрет и режим «Ретушь») → локальная модель находит лицо (`Лицо найдено`) → «Улучшить» меняет реальные пиксели canvas → выбор «Губы → Цвет губ → Красная» автоматически поднимает силу и меняет canvas → «Взгляд → Цвет глаз → Голубой» → «Форма → Глаза» ползунок 75 (геометрия warp) → «Эффекты → Киноплёнка»: 3 активных эффекта, canvas меняется → «Ретушь → Пластика»: перетаскивание мышью по canvas добавляет ≥1 штрих, canvas меняется → «Отменить штрих» → сохранение проекта, перезагрузка: лицо уже ready, эффекты активны, штрихи сохранились → экспорт PNG > 20 КБ с корректной сигнатурой. Ошибок страницы нет.
2. Непортретное изображение: после загрузки PNG 320×240 и поиска лица панель показывает «Лицо не найдено» и объяснение; эффекты при этом применяются.

Сравнение canvas в тестах идёт по 32-битной сигнатуре PNG, а не по многомегабайтным строкам data URL — так diff остаётся читаемым.

### `video-editor.spec.ts` (1)

Загрузка демо, метаданные, миниатюры, play/pause, пресет, шаблон титров, второй титр, обрезка 0,5–2,4 с → 1,9 с, экспорт WebM с сигнатурой EBML, закрытие прогресса, сохранение, «Мои работы» → открытие проекта.

## 4. Android: что именно проверено

**Успешно:**

- `assembleDebug` после интеграции ML Kit, Compose-переписывания UI, `PortraitPipeline`, `FaceAnalyzer`, `UpdateRepository`, `ApkUpdater`, FileProvider.
- `aapt2 dump badging`: package `ru.motiv.studio`, versionCode 2, versionName 1.0.0, minSdk 26, targetSdk 36; `WRITE_EXTERNAL_STORAGE` maxSdk 28; INTERNET/REQUEST_INSTALL_PACKAGES объявлены.
- `apksigner verify --verbose`: Verifies, v2 scheme true.
- SHA-256 и размер APK совпадают с `public/downloads/updates.json` (пересчитаны после сборки; ниже — хеш в манифесте).
- `compileDebugUnitTestKotlin` — тестовый набор компилируется.

**JVM-тесты (5):**

- `versionComparisonIsStrictlyNewer` — новая версия строго больше установленной.
- `emptyRetouchIsNeutralAndAutoPortraitIsActive` — пустая ретушь нейтральна, автопортрет активен.
- `amountsClampToSafeRanges` — границы силы инструментов.
- `everyTonePaletteIsNonEmptyAndToolsCoverAllGroups` — палитры только у тональных инструментов и непусты, у каждой группы есть инструменты.
- `effectRecipesAndAmountsAreBounded` — рецепты эффектов активны и ограничены 0–100.

В CI (Ubuntu) задача `android` прошла: **5 JVM-тестов + сборка APK**. На локальной Windows-машине тот же `testDebugUnitTest` падает до выполнения тестов с `ClassNotFoundException: worker.org.gradle.process.internal.worker.GradleWorkerMain` (инфраструктура Gradle worker, не логические ошибки); поэтому локальный результат не заявляется, а проверенным источником служит зелёный CI.

**Не проверено или заблокировано:**

- **Запуск на устройстве/эмуляторе не выполнялся** — нет подключённого устройства/AVD. Следовательно, не проверены: фактическая работа ML Kit на реальных портретах, качество масок, скорость `PortraitPipeline` на средних устройствах, жесты ручной пластики, запрос разрешения и установка APK поверх старой версии.
- **`testDebugUnitTest` локально не запустился** из-за инфраструктуры Gradle worker на Windows (см. выше); в CI на Ubuntu все 5 тестов прошли.
- **Сценарий «доступно обновление»** нельзя увидеть на текущей сборке: манифест сообщает versionCode 2, равный установленному. Он появится после публикации следующей версии с versionCode ≥ 3. UI-состояния и код проверены компилятором, но не живым обновлением.
- **Big APK:** 49 МБ из-за встроенной ML Kit модели; оптимизация размера (Play Services variant / App Bundle / R8) — задача перед публикацией.

## 5. Веб: ручные проверки и ограничения

- Проверены визуально 1440×950 и 390×844 для главной, фоторедактора (ретушь, эффекты), видео, шаблонов, тарифов, Android, возможностей; отсутствие горизонтального переполнения на 390/1440 подтверждено e2e.
- Клавиатура: Tab до skip-link, Escape в диалогах/выделении, стрелки на холсте, Ctrl/⌘+Z/Y/S, Delete; `prefers-reduced-motion` отключает reveal/анимации, GSAP и Lenis не инициализируются.
- Модель ретуши (WASM + `face_landmarker.task`) self-hosted. В Playwright первый запуск на CPU занимает единицы секунд; затем результат кэшируется service worker’ом в runtime-cache `motiv-portrait-ai`. В production на GitHub Pages размеры и кэш заголовки контролируются хостингом.
- **Не проверялись:** Safari/iOS/Firefox; звуковая дорожка WebM (демо без звука); очень большие 4K-портреты и слабые устройства; точность ретуши на разных типах кожи, очках, бороде, профильных ракурсах, групповых фото (модель берёт только самое крупное лицо); axe/Lighthouse/скринридер. Требуется отдельный UX-аудит естественности результата с реальными пользователями.
- Ретушь — не магия: при высоких значениях возможны артефакты, особенно на волосах, макияже и зубах. Интерфейс предупреждает об этом и предлагает начинать с малых значений.

## 6. Воспроизведение

```powershell
$env:PATH = "<node>;<node>\.."
pnpm install --frozen-lockfile
pnpm typecheck
pnpm test
pnpm build
pnpm exec playwright install chromium
pnpm test:e2e
```

Скриншоты: `pnpm preview` в отдельном процессе и `pnpm screenshots`. Скрипт добавляет 84 px к высоте окна и обрезает нижнюю полосу, чтобы не попадал сторонний веб-ассистент сборочной машины; итоговый размер соответствует 1440×950 или 390×844.

Android:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd android
.\gradlew.bat assembleDebug --console=plain
.\gradlew.bat testDebugUnitTest --console=plain
```

Актуальный SHA-256 APK 1.0.0: `d61312ba893b716ec59ae66812795485d0fbc1bf13397362920c236c2e780efa`.


## 7. Android 2.0 — фактический статус на 28.12.2026

**Проверено сборкой:**
- `compileDebugKotlin` — BUILD SUCCESSFUL после интеграции всех экранов 2.0.
- `assembleDebug` — BUILD SUCCESSFUL (универсальный debug, 186 077 194 байт; не публикуется как основной APK).
- `assembleRelease` — BUILD SUCCESSFUL с R8 (`isMinifyEnabled`, `isShrinkResources`) и `abiFilters = arm64-v8a`, debug-ключ. Итог: **55 622 962 байта (~53,05 МБ)**, SHA-256 `9662defd81f7afd24c4c856302448198b393aee4980b6365603e2d8b415da967`.
- `aapt2 dump badging`: `ru.motiv.studio`, versionCode **3**, versionName **2.0.0**, minSdk 26, targetSdk 36, native-code `arm64-v8a`.
- `apksigner verify --verbose`: Verifies; APK Signature Scheme v2: true.
- `updates.json` синхронизирован: versionCode 3, versionName 2.0.0, sha256/размер совпадают с APK.
- **JVM-тесты: 5 старых + 5 новых = 10** (`ModelSanityTest` + `V2SanityTest`): сравнение версий, ретушь/палитры/эффекты, CropTransform, 5 режимов/15 пресетов, 24 стикера/5 паков, 10 шаблонов и их слои, границы Smart Enhance-дельт. Компилируются через `compileDebugUnitTestKotlin` в составе сборки; локально worker Gradle на Windows не стартует, поэтому результат должен подтвердить CI (`testDebugUnitTest`).

**Не проверено (обязательный ручной smoke перед распространением):**
- Установка и запуск APK 2.0.0 на реальном arm64-устройстве/эмуляторе: тестового устройства/AVD в окружении нет.
- Фактическая работа ML Kit Selfie Segmentation, ML Kit Face Detection после R8, Tesseract rus/eng, TFLite Real-ESRGAN (память, скорость, качество, швы), жестов zoom/crop/liquify, автосохранения Room-less ProjectStore, экспорта в галерею и шаринга.
- Обновление 1.0.0→2.0.0 через встроенный установщик (манифест уже сообщает 2.0.0; APK 1.0.0 выложен как артефакт прежнего релиза).
- Инструментальные/Compose UI-тесты не написаны; скриншоты новых Android-экранов не снимались (в окружении нет устройства).

**Известные ограничения релиза:** RU-only интерфейс (EN не реализован), HEIF скрыт, ручные healing/clone кисти не сделаны, AI Upscale без overlap-тайлинга и ограничен входом 1280 px, APK только arm64-v8a, подпись debug-ключом. Полный список — в [android-2.0.md](android-2.0.md).

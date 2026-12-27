# МОТИВ — фото и видео, которое хочется показать

**МОТИВ** — оригинальный концепт фото- и видеоредактора: спокойный интерфейс, настоящие инструменты обработки, экспорт без водяных знаков, веб-приложение (PWA) и нативное Android-приложение.

[Открыть сайт](https://hopers64.github.io/motiv-studio/) · [Скачать Android APK](https://hopers64.github.io/motiv-studio/downloads/motiv-android.apk) · [GitHub](https://github.com/hopers64/motiv-studio) · [Исходники Android](android/)

![Главная страница МОТИВа](docs/screenshots/01-home.png)

## Что уже работает

Это не макет на картинках: прототип можно открыть, загрузить свой файл, обработать его и забрать результат.

| Область | Веб-приложение | Android v0.1 |
| --- | --- | --- |
| Фото: загрузка | Файл, drag & drop, до 25 МБ; большие фото до 4096 px | Системный выбор фото, до 2400 px |
| Цвет | 9 пресетов, 7 ручных настроек света | 9 пресетов, 4 ползунка света |
| Текст | Неограниченные слои, 3 шрифта, цвет, подложка, поворот, прозрачность | Подпись-плашка «твой момент» вкл/выкл |
| Кадр | 7 пропорций, поворот, отражение, цвет фона | 5 пропорций с центрированным кропом |
| Стикеры и рамки | 6 форм, 4 рамки | — |
| Слои и история | Слои, порядок, видимость, дубликаты, undo/redo до 60 шагов | — |
| Видео | Один клип: обрезка, цвет, титры, звук, экспорт WebM в реальном времени | В роадмапе |
| Проекты | Локальное сохранение в IndexedDB, открытие, удаление | — |
| Экспорт | PNG / JPG / WebP до 4096 px, без водяных знаков | PNG в галерею через MediaStore |
| Офлайн | PWA: оболочка, шрифты, иконки и медиа кэшируются | Да, интернет не нужен |

> **Честно о границах.** Это концепт и рабочий прототип, а не production-сервис с аккаунтами и оплатой. Нет серверной синхронизации, регистрации, AI-ретуши и многодорожечного видеомонтажа — они описаны в архитектуре и роадмапе. В Android-версии пока реализован фоторедактор; сборка проверена компилятором и подписью, но не протестирована на физическом устройстве.

## Скриншоты

| Фоторедактор | Видеоредактор |
| --- | --- |
| ![Фоторедактор](docs/screenshots/04-photo-editor.png) | ![Видеоредактор](docs/screenshots/05-video-editor.png) |

| Шаблоны | Тарифы |
| --- | --- |
| ![Шаблоны](docs/screenshots/06-templates.png) | ![Тарифы](docs/screenshots/07-pricing.png) |

Мобильные экраны: [главная](docs/screenshots/11-home-mobile.png), [фоторедактор](docs/screenshots/12-photo-editor-mobile.png), [шаблоны](docs/screenshots/13-templates-mobile.png). Android: [страница приложения](docs/screenshots/08-android.png) и [концепт экрана](docs/screenshots/09-android-concept.png) (это HTML-мокап для сайта, не скриншот APK).

## Быстрый старт

Нужны Node.js 20+ (проверено на 24), pnpm 11 и современный Chromium/Firefox.

```bash
pnpm install
pnpm dev            # http://127.0.0.1:4173
pnpm build          # production + PWA + route shells
pnpm preview        # проверить production-сборку
pnpm test           # 17 unit-тестов
pnpm test:e2e       # 6 браузерных сценариев (нужен Chromium)
pnpm screenshots    # обновить docs/screenshots (нужен preview)
```

Первый запуск e2e: `pnpm exec playwright install chromium`.

### Android

```bash
cd android
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
```

Нужны JDK 21 и Android SDK с платформой 36. Готовый APK лежит в [`public/downloads/motiv-android.apk`](public/downloads/motiv-android.apk) и в [артефактах CI](https://github.com/hopers64/motiv-studio/actions). Это debug-сборка `ru.motiv.studio` 0.1.0 для Android 8.0+.

## Как это устроено

- **Веб:** React 19, TypeScript, Vite 8, React Router 7, собственная CSS-дизайн-система без UI-китов. Редакторы вынесены в ленивые чанки.
- **Графика:** Canvas 2D. Один и тот же `renderPhotoToCanvas` рисует превью, миниатюру проекта и экспорт; видео — `drawVideoFrame` + `MediaRecorder`/`captureStream`.
- **Анимация:** GSAP для вступительной сцены, Lenis для плавного скролла только на лендинге, CSS-переходы и View-независимые токены движения. Всё уважает `prefers-reduced-motion`.
- **Данные:** IndexedDB для проектов; никаких сетевых запросов с пользовательскими файлами. В прототипе нет аналитики и трекеров.
- **PWA:** Workbox precache оболочки, runtime-кэш для фото; `vite-plugin-pwa`.
- **Android:** Kotlin 2.0, Jetpack Compose, Material 3, однонаправленный поток `UI → ViewModel (StateFlow) → Processor`. См. [docs/android.md](docs/android.md).
- **Иконки:** Solar Iconify, в сборку попадает только используемый subset (60 иконок, ~76 КБ JSON). Шрифты Unbounded и Onest self-hosted через Fontsource.

## Документация

| Документ | О чём |
| --- | --- |
| [Концепция продукта](docs/product-concept.md) | Позиционирование, конкуренты, аудитория, все страницы, сценарии, монетизация, метрики, роадмап |
| [Дизайн-система](docs/design-system.md) | Арт-направление, токены, типографика, движение, компоненты, доступность, адаптивность |
| [Архитектура](docs/architecture.md) | As-is и целевая архитектура, данные, API, очереди, безопасность, SLO, CI/CD, GitHub-процесс |
| [Android](docs/android.md) | Что внутри APK, слои, сборка, ограничения и путь к Play |
| [Тестирование](docs/testing.md) | Команды, результаты, матрица проверок и что осталось непроверенным |
| [Источники медиа](docs/assets.md) | Лицензии CC0 и OFL, авторы/страницы исходников |

## Структура

```text
src/
  components/          оболочка сайта, модалки, тосты, Reveal, превью
  features/editor/     фильтры, фоторедактор (рендер, шаблоны), видеоредактор
  hooks/               история, загрузка изображений, SEO
  lib/                 IndexedDB, иконки, утилиты
  pages/               Home, Features, Templates, Pricing, Projects, Android, Help, Legal, 404
  styles/              токены и стили: global, pages, editor
  test/                setup для Vitest
e2e/                   Playwright-сценарии и fixture
android/               нативный проект Kotlin/Compose
docs/                  документация и скриншоты
public/                медиа (CC0), APK, иконки PWA
scripts/               сборка иконок, маршрутов, скриншотов, fixture
```

## Ветвление и релизы

- `main` защищена процессом: изменения — через короткие ветки и PR, CI обязателен.
- Коммиты в стиле Conventional Commits, один смысловой шаг на коммит.
- CI: typecheck, unit, production build, 6 e2e-сценариев и сборка APK. Деплой сайта — отдельный workflow на GitHub Pages.
- Секреты не хранятся в репозитории; переменные окружения — только публичный `VITE_BASE` при сборке.

## Лицензии

Код — [MIT](LICENSE). Медиа — CC0 (StockSnap, MDN demo), шрифты — SIL OFL 1.1, иконки Solar — MIT. Полный реестр — в [docs/assets.md](docs/assets.md). «МОТИВ» — оригинальное рабочее название концепта; товарный знак не зарегистрирован.

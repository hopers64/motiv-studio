# МОТИВ — архитектура

Документ описывает два состояния: **as-is** (то, что реально работает в репозитории) и **to-be** (как превратить прототип в продукт с аккаунтами, облаком и AI, не переписывая всё заново).

## 1. Инварианты

1. **Пользовательский файл принадлежит пользователю.** В прототипе медиа не покидает устройство. В облачной версии передача — только по явному действию и с понятным сроком хранения.
2. **Экспорт без водяных знаков** на бесплатном тарифе. Это продуктовый инвариант, а не настройка.
3. **Один документ — один детерминированный рендер.** Превью, миниатюра и экспорт используют один и тот же код (`renderPhotoToCanvas` / `drawVideoFrame`), поэтому «на экране одно, в файле другое» невозможно по построению.
4. **Отмена всегда возможна** для изменения документа (история ≤ 60 шагов) и для сохранения (проект не перезаписывается, пока не завершена запись).
5. **API-контракт — единственная граница между вебом, Android и сервером.** Клиенты не знают внутренностей хранилища.
6. **Цена и лимиты честные:** лимиты выражены в UI и проверяются и на клиенте, и на сервере.

## 2. As-is: прототип

```mermaid
flowchart LR
  subgraph Browser["Браузер / PWA"]
    UI[React 19 + Router]
    PE[PhotoEditor]
    VE[VideoEditor]
    CAN[Canvas 2D\nrenderPhotoToCanvas / drawVideoFrame]
    IDB[(IndexedDB\nprojects)]
    SW[Service Worker\nWorkbox precache]
    UI --> PE --> CAN
    UI --> VE --> CAN
    PE --> IDB
    VE --> IDB
    UI --> SW
  end
  Assets[public/\nCC0 фото, demo MP4, шрифты, APK] --> SW
  subgraph Android["Android APK, Kotlin + Compose"]
    VM[EditorViewModel\nStateFlow]
    PR[PhotoRenderer\nColorMatrix + Canvas]
    MS[(MediaStore\nPictures/MOTIV)]
    VM --> PR --> MS
  end
```

### Модули веба

| Модуль | Ответственность | Ключевые файлы |
| --- | --- | --- |
| App shell | Роутинг, ленивые чанки редакторов, шапка/футер, skip-link, скролл наверх | `src/App.tsx`, `src/components/SiteHeader.tsx`, `SiteFooter.tsx` |
| Контент | Лендинг и внутренние страницы, SEO-мета | `src/pages/*`, `src/hooks/useSeo.ts` |
| Дизайн-система | Токены, кнопки, формы, адаптив | `src/styles/*.css` |
| Фото-движок | Типы документа, пресеты, чистый Canvas-рендер, геометрия кропа, шаблоны | `src/features/editor/filters.ts`, `photo/render.ts`, `photo/types.ts`, `photo/templates.ts` |
| Фото-редактор | Состояние-история, инструменты, панели, события, экспорт, сохранение | `photo/PhotoEditor.tsx`, `useHistory.ts` |
| Видео-движок | Документ, кадровый рендер, таймлайн-математика | `video/render.ts`, `video/VideoEditor.tsx` |
| Хранилище | IndexedDB `motiv-studio/projects`, CRUD, blob для видео | `src/lib/db.ts` |
| Медиа-ассеты | CC0 фото 960px WebP, демо-видео, шрифты, иконки | `public/media`, `src/lib/solar-subset.json` |
| PWA | precache, runtime cache фото, manifest, SW | `vite.config.ts`, `public/icons` |

### Почему так

- **Canvas 2D, не WebGL.** Для 2D-фильтров, текста и слоёв Canvas быстрее в разработке и предсказуемее по качеству; ограничение DPR 2 и рендер в canvas-буфере нужного размера достаточны для 4K-фото.
- **Один документ — сериализуемый JSON.** `PhotoDocument` / `VideoDocument` не содержат функций и React-объектов; базовое изображение хранится как URL/dataURL, видео — как URL + Blob в IndexedDB. Это позволяет позже синхронизировать документ через API без изменения редактора.
- **История через reducer с коалесценцией.** Серия движений ползунка или перетаскивания в пределах 900 мс с одинаковым ключом образует один шаг отмены. Снимки ограничены 60.
- **Координаты слоёв нормализованы** (0…1 по ориентированному изображению), размер — доля от `min(W,H)`. Поэтому один документ одинаково рендерится в превью, миниатюре, экспорте и на Android (с поправкой на упрощённый Android-рендер).
- **Текст измеряется тем же контекстом**, которым рисуется; перенос строк и подложка считаются детерминированно. Шрифты обязательно догружаются (`document.fonts.load`) перед финальным рендером.
- **Видео:** скрытый `<video>` — источник кадров и звука; canvas — композитор; `MediaRecorder` пишет `captureStream(30)` в WebM. Экспорт идёт в реальном времени, потому что это единственный переносимый способ в браузере без WebCodecs/ffmpeg.wasm.
- **Никакого бэкенда в прототипе.** Это осознанный выбор: пользователь получает работающий сайт без развёртывания серверов; 100% функций доступны статически.

### Ограничения as-is

- Экспорт видео — один клип, без склейки; Real-time запись; MP4 не поддерживается.
- Звук в WebM зависит от наличия дорожки в исходнике и поддержки `captureStream` браузером; в e2e проверен ролик без звука.
- Android 1.0 — фоторедактор с портретной ретушью, эффектами, стикерами, подписью, кадром и фильтрами; видео, слои и облако — следующие этапы.
- SEO: мета обновляется на клиенте, контент рендерится JS; в продакшене нужен SSR/SSG.
- Нет аккаунтов, облака, оплаты, модерации и AI.

## 3. To-be: продакшен

### 3.1. Границы и развёртывание

Начинать с **модульного монолита** (один деплой, одна БД), а воркеры обработки медиа вынести сразу, потому что у них другой профиль нагрузки (CPU/GPU, память, время). Микросервисы для identity/projects/billing не нужны, пока команда меньше 20 человек.

```mermaid
flowchart TB
  subgraph Clients
    Web[Web PWA / SSR]
    And[Android Compose]
    Ext[Публичное API / партнёры]
  end
  CDN[CDN + WAF] --> Web
  Web --> BFF[Edge/BFF\ncookie session for web]
  And --> API
  Ext --> API
  BFF --> API[Core API\nмодульный монолит]
  API --> PG[(PostgreSQL\nprimary + replica)]
  API --> Redis[(Redis\nsessions, rate limits, queues)]
  API --> S3[(S3-compatible object storage)]
  API --> Q[[Очередь задач\nmedia, billing, email]]
  Q --> MW[Media Workers\nlibvips, ffmpeg, ONNX]
  Q --> AIW[GPU Workers\nremove-bg, upscale]
  Q --> BW[Billing & Webhooks]
  MW --> S3
  AIW --> S3
  S3 --> CDN
  API --> Obs[OpenTelemetry\nmetrics / logs / traces]
  API --> Pay[Billing provider]
  API --> IdP[OIDC: email, VK ID, Яндекс, Telegram]
```

### 3.2. Модули ядра

| Модуль | Ответственность | Данные |
| --- | --- | --- |
| Identity | Пользователи, сессии, OIDC, устройства, 2FA | `users`, `identities`, `sessions`, `devices` |
| Projects | Документы редактирования, версии, доступ, синхронизация | `projects`, `project_versions`, `project_members` |
| Media | Загрузки, метаданные, варианты, подписанные URL, вирусы/форматы | `media_assets`, `media_variants` |
| Render | Очередь и статусы экспорта, лимиты, временные ссылки | `render_jobs`, `render_outputs` |
| Templates | Каталог шаблонов, категории, авторские, лицензии | `templates`, `template_categories` |
| Billing | Планы, подписки, лимиты, вебхуки, возвраты | `plans`, `subscriptions`, `invoices`, `usage_counters` |
| Community | Публикации, лайки, жалобы, модерация (позже) | `posts`, `reports`, `moderation_queue` |
| Notifications | Email/push о готовности экспорта, лимитах, оплате | `notifications`, `outbox` |

### 3.3. Модель данных (основное)

```mermaid
erDiagram
  USERS ||--o{ PROJECTS : owns
  USERS ||--o{ SUBSCRIPTIONS : has
  USERS ||--o{ MEDIA_ASSETS : uploads
  PROJECTS ||--o{ PROJECT_VERSIONS : revisions
  PROJECTS ||--o{ RENDER_JOBS : requests
  PROJECTS }o--o{ PROJECT_MEMBERS : shared
  MEDIA_ASSETS ||--o{ PROJECT_VERSIONS : referenced_by
  RENDER_JOBS ||--o{ RENDER_OUTPUTS : produces
  RENDER_OUTPUTS }o--|| MEDIA_ASSETS : stored_as
```

- `projects(id uuid, owner_id, kind photo|video, title, current_version int, visibility, created_at, updated_at, deleted_at)`.
- `project_versions(id, project_id, version, document jsonb, created_by, created_at, size_bytes)` — документ версионируется целиком, оптимистичная блокировка по `current_version` (`If-Match`). Для синхронизации позже можно перейти на операции/CRDT, но для одиночного редактирования JSON-снимков достаточно.
- `media_assets(id, owner_id, kind, original_key, mime, bytes, width, height, duration_ms, sha256, status, created_at)` — статус `uploading|scanning|ready|failed|deleted`.
- `render_jobs(id, project_id, version, kind, spec jsonb, status queued|running|succeeded|failed|canceled, attempts, error_code, worker_id, started_at, finished_at, output_asset_id)`. Идемпотентность по `(project_id, version, kind, spec_hash)`.
- `subscriptions(id, user_id, plan, status, period_start, period_end, provider, provider_ref, cancel_at_period_end)`.
- `usage_counters(user_id, period, metric, value)` — минуты рендера, ГБ хранения, число AI-операций; проверяются транзакционно при постановке задачи.
- Все таблицы с `user_id` имеют индексы под запросы «мои проекты по updated_at desc», «медиа по owner», «задачи по status, created_at».
- Инварианты на уровне БД: `CHECK (period_end > period_start)`, `UNIQUE(project_id, version)`, внешние ключи с `ON DELETE` по политике, частичные индексы `WHERE deleted_at IS NULL`.

### 3.4. API (v1, набросок контракта)

Аутентификация: OAuth2/OIDC; для веба — httpOnly SameSite=Lax cookie сессии + CSRF-токен; для Android — короткоживущий access JWT (10 мин) + rotating refresh token в EncryptedSharedPreferences/Keystore. Ошибки в формате RFC 9457 (`type`, `title`, `status`, `detail`, `code`).

| Метод и путь | Назначение |
| --- | --- |
| `POST /v1/auth/oauth/:provider/start`, `GET /v1/auth/callback` | Вход / привязка аккаунта |
| `GET /v1/me`, `PATCH /v1/me`, `DELETE /v1/me` | Профиль и удаление аккаунта (асинхронно, с экспортом) |
| `GET /v1/projects?kind=&cursor=&limit=` | Курсорная пагинация, только свои проекты |
| `POST /v1/projects` | Создать проект (kind, title, document) |
| `GET /v1/projects/:id`, `PATCH /v1/projects/:id` (If-Match), `DELETE` | Чтение/версия/мягкое удаление |
| `GET /v1/projects/:id/versions/:n` | История версий (лимит тарифа) |
| `POST /v1/uploads` → `PUT` presigned URL → `POST /v1/uploads/:id/complete` | Загрузка медиа напрямую в S3, без проксирования через API |
| `POST /v1/projects/:id/renders` | Поставить экспорт (spec: формат, качество, разрешение); идемпотентный ключ |
| `GET /v1/renders/:id` | Статус, прогресс, ссылка на результат с TTL |
| `POST /v1/renders/:id/cancel` | Отмена |
| `GET /v1/templates?category=&cursor=` | Каталог шаблонов (публичный, кэшируется) |
| `GET/POST/PATCH /v1/subscriptions/...` | Тарифы и управление подпиской |
| `POST /v1/webhooks/billing/:provider` | Вебхук с проверкой подписи и идемпотентностью |
| `GET /v1/health`, `/metrics` (внутренние) | Liveness/readiness, RED-метрики |

Версионирование: `/v1`; новые поля добавляются, смысл существующих не меняется; удаление — только после deprecation-окна и телеметрии использования. OpenAPI-схема — источник истины; клиенты генерируются/проверяются в CI. Полная спецификация появится на этапе M2.

### 3.5. Обработка медиа

**Фото (облачный экспорт, если нужен 4K+):** загрузка оригинала → проверка MIME/размера/декодирования в изолированном воркере → превью-варианты (AVIF/WebP 320/640/1280) → задача рендера: libvips/Sharp применяет документ (слои/фильтры) → результат в S3 → подписанная ссылка на 15 минут. Для бесплатного тарифа экспорт может оставаться полностью локальным, как сейчас.

**Видео:** ffmpeg-воркер собирает `filter_complex` из документа: обрезка, скорость, цвет, наложения, переходы, звук; выход H.264/AAC MP4 и/или AV1/Opus WebM; HLS-превью для длинных роликов. Задача идемпотентна по `spec_hash`, ретраи с экспоненциальной задержкой, max attempts 3, «тяжёлые» задачи — в отдельной очереди с ограничением параллельности на пользователя.

**AI:** remove-bg (ONNX/rembg), upscale, inpaint — GPU-воркер, только по явному действию, с отображением стоимости в кредитах и политикой хранения (исходник и результат удаляются по TTL, если не сохранены).

**Безопасность загрузок:** максимальный размер до 500 МБ, проверка магических байтов, декодирование в sandbox без сети, ClamAV, отказ от SVG с активными элементами, лимит пикселей (decompression bomb), ffprobe-валидация. Воркеры не имеют доступа к пользовательской БД, только к очереди и S3-префиксу задачи.

### 3.6. Безопасность и приватность

- **Аутентификация:** OIDC, PKCE для мобильных, refresh rotation с обнаружением повторного использования, отзыв сессий при смене пароля/выходе.
- **Авторизация:** проверка владельца/члена на каждом объекте (IDOR — главный риск), централизованная политика, тесты «чужой id → 404».
- **Секреты:** только в secret manager/CI OIDC; в репозитории нет ключей. Мобильный APK не содержит серверных секретов.
- **Веб:** строгий CSP (без `unsafe-inline`; стили и скрипты с nonce/hash), Trusted Types, COOP/CORP, HSTS, X-Content-Type-Options. Загруженные имена и текст слоёв экранируются React по умолчанию; при экспорте HTML-шаблонов — санитайзер.
- **Файлы:** presigned upload только с конкретным key/типом/размером; скачивание — через CDN с коротким TTL; отдельный домен для пользовательского контента.
- **Приватность:** минимум PII (email/ID провайдера), удаление аккаунта и экспорт данных, политика хранения медиа (например, 30 дней для временных файлов), логи без содержимого файлов и токенов.
- **Платежи:** провайдер (Stripe/ЮKassa) hosted checkout; вебхуки с подписью; никакие карточные данные не проходят через наши сервисы.
- **Наблюдаемость:** OpenTelemetry traces с `trace_id`/`request_id`, RED-метрики по эндпоинтам, USE по воркерам, бизнес-метрики (очередь, ошибки экспорта), алерты по SLO и burn-rate, а не по CPU.

### 3.7. SLO и масштабирование

| SLO | Цель |
| --- | --- |
| Доступность Core API | 99,9% в месяц |
| p95 latency чтения проекта | ≤ 300 мс |
| p95 постановки рендера | ≤ 500 мс |
| Время до результата: фото | p95 ≤ 8 с |
| Время до результата: 30-секундное видео | p95 ≤ 90 с |
| Доля успешных задач с первой попытки | ≥ 98% |
| RPO / RTO | 15 мин / 1 ч |

Статические ассеты и шаблоны — на CDN; API stateless, горизонтально масштабируется; БД — primary + реплика для чтения; очереди — Redis/Postgres SKIP LOCKED на старте, затем выделенный брокер; воркеры масштабируются по длине очереди. Бэкапы БД ежедневно + WAL, ежеквартальная проверка restore на пустую среду.

## 4. Android: контракт с экосистемой

Текущая архитектура и ограничения — в [android.md](android.md). Направление развития:

- `domain` и `model` переиспользуют те же правила `Look`, что и веб; документ сериализуется в тот же JSON.
- Офлайн-первый режим: локальная БД (Room) как источник истины, синхронизация с API через WorkManager и `updated_at/version`; конфликты — по версии документа, с ручным выбором при расхождении.
- Медиа: Photo Picker, Media3 для воспроизведения, аппаратный экспорт H.264 через MediaCodec/Muxer или серверный рендер как fallback.
- Публикация: targetSdk актуальный, AAB + Play App Signing, data safety, минимальные разрешения, baseline profile и macrobenchmark.

## 5. CI/CD и GitHub-процесс

**Сейчас:** `main` + короткие ветки; CI проверяет typecheck, 17 unit-тестов, production build, 6 Playwright-сценариев и `assembleDebug`. Отдельный workflow собирает сайт с `VITE_BASE=/motiv-studio/` и деплоит на GitHub Pages через OIDC. Артефакт APK загружается в CI.

**Целевой процесс:**

1. Trunk-based, feature flags для незавершённых функций.
2. PR: обязательный CI, ревью, проверка changelog; запрет прямого push в `main` через branch protection.
3. Сборка образа/бандла один раз, продвижение по средам (dev → staging → prod), неизменяемые артефакты, подпись.
4. Миграции БД по схеме expand → migrate → contract; обратная совместимость API.
5. Canary/постепенный rollout, автоматический откат по SLO-алертам, проверенный runbook.
6. Секреты — через OIDC и vault; dependabot/SCA, lockfile, SBOM.

**Git-дисциплина:** Conventional Commits, один логический шаг на коммит, тело объясняет «зачем». В этом репозитории история показывает путь: веб-прототип → Android/CI/CD → прямой деплой маршрутов → документация.

## 6. Архитектурные решения (ADR-коротко)

| ADR | Решение | Причина | Компромисс |
| --- | --- | --- | --- |
| 001 | Локальный first прототип без бэкенда | Пользователь получает работающий продукт и приватность сразу; меньше стоимости | Нет синхронизации и аккаунтов |
| 002 | Canvas 2D + DOM-обвязка, без тяжёлого WebGL | Простота, точность, широкая поддержка | 4K-фото на слабых устройствах требуют осторожности |
| 003 | JSON-снимки документа + история на клиенте | Сериализуемость, простой undo/redo, будущая синхронизация | Размер снимков растёт с числом слоёв; для больших документов — операционный лог |
| 004 | Видео-экспорт в реальном времени | Работает без сервера и нативного кодека | Медленно для длинных роликов; ограничение честно показано |
| 005 | Один рендерер для превью/экспорта | Исключает расхождение WYSIWYG | Экспорт блокирует UI-поток на больших размерах — вынесен в отдельный canvas, для продакшена — Worker/OffscreenCanvas |
| 006 | Android-фоторедактор в одном модуле `app` | Скорость итераций | Перед видео/синхронизацией — выделить `:core:model`, `:core:render`, `:feature:editor`, `:feature:projects` |
| 007 | GitHub Pages для сайта | Бесплатный HTTPS и CI-деплой | SPA-шеллы вместо SSR; для SEO в продакшене — Vercel/Cloudflare/Next.js |

## 7. Что нужно сделать до продакшена

- [ ] SSR/SSG публичных страниц, sitemap, robots, hreflang при локализации.
- [ ] Аутентификация, проекты в Postgres, загрузка в S3, рендер-воркеры, лимиты.
- [ ] Платёжный провайдер, вебхуки, лимиты тарифов, тестовые сценарии оплаты/отмены.
- [ ] Threat model, пентест, CSP, rate limiting, антивирус загрузок.
- [ ] Наблюдаемость, алерты, runbook, бэкапы и проверка восстановления.
- [ ] Android: тесты на устройствах, видео, синхронизация, Play-подпись, store listing.
- [ ] Локализация RU/EN, юридические документы с реквизитами оператора.

## 8. Обновление 1.0: локальный портретный пайплайн и Android-обновления

### 8.1. Веб: путь пикселя

```mermaid
flowchart LR
  IMG[HTMLImageElement / dataURL] --> FACE[MediaPipe FaceLandmarker\n478 точек, WASM CPU, локально]
  FACE --> DOC[PhotoDocument.landmarks\nнормализовано к исходнику]
  DOC --> PIPE[processPhotoPipeline\nCanvas 2D: маски → пиксели → макияж → warp → эффекты]
  PIPE --> CACHE[processedCanvas\nрабочее разрешение ≤ 1280]
  CACHE --> RENDER[renderPhotoToCanvas\nfilm look, text, shapes, frames]
  RENDER --> PREVIEW[экран]
  DOC --> EXPORT[экспортный вызов ≤ 4096 px]
  EXPORT --> PIPE2[processPhotoPipeline на полном разрешении] --> EXPORT2[renderPhotoToCanvas → PNG/JPG/WebP]
```

- Новые модули: `src/features/editor/retouch/types.ts` (модель, палитры, 22 плитки), `face.ts` (ленивая загрузка модели), `engine.ts` (пайплайн), `RetouchPanel.tsx`, `EffectsPanel.tsx`. `PhotoDocument` версии 1 расширен полями `retouch`, `effects`, `landmarks`; старые проекты нормализуются `normalizePhotoDocument`.
- Ретушь и эффекты считаются на рабочих 1280 px с debounce 50 мс и отменой предыдущего расчёта; при экспорте и сохранении пайплайн повторяется на полном разрешении. Превью остаётся отзывчивым, файл — точным.
- Маски строятся Canvas-путями с размытием; пиксельные операции идут по `ImageData`; warp — обратное отображение с билинейной интерполяцией; ручные штрихи хранятся нормализованными к исходному (неповёрнутому) изображению, а на холст накладываются с учётом поворота, отражения и кропа.
- Модель и WASM лежат в `public/models/face_landmarker.task` (3 758 596 байт) и `public/mediapipe/wasm/*`. Они не входят в precache первого визита; Workbox runtime-cache `motiv-portrait-ai` кэширует их после первого открытия ретуши. Модель не загружается, пока пользователь не открыл ретушь или эффекты.
- Приватность: вывод MediaPipe идёт локально в браузере, сетевых запросов с файлами нет. Точки лица — биометрические по своей природе координаты, поэтому остаются только в локальном IndexedDB пользователя и не передаются на сервер; проект можно удалить в «Моих работах».
- **Границы качества:** это эвристические локальные алгоритмы, а не нейросетевая ретушь. Слои/маски приблизительны на сложных фонах, очках, густой бороде, профилях и групповых фото; цвет волос может окрашивать фон. В UI заложены предупреждения, «Исходник», сбросы и стартовые значения, но перед продакшеном нужен UX-аудит на реальных портретах.

### 8.2. Android: схема обновления

```mermaid
sequenceDiagram
  participant App as MotivApp / EditorViewModel
  participant Repo as UpdateRepository
  participant Site as GitHub Pages
  participant UI as UpdatesScreen
  participant Sys as Android installer
  App->>Repo: fetch(updates.json?t=…)
  Repo->>Site: HTTPS GET
  Site-->>Repo: versionCode, versionName, apkUrl, sha256, notes
  Repo-->>App: UpdateInfo
  App->>App: versionCode > BuildConfig.VERSION_CODE?
  App-->>UI: AVAILABLE / UP_TO_DATE / ERROR
  UI->>App: downloadStarted
  UI->>Site: GET apkUrl (HTTPS, progress)
  UI->>UI: stream → .part + SHA-256
  alt сумма совпала
    UI->>App: VERIFYING → READY
    UI->>Sys: FileProvider URI + ACTION_VIEW
    Sys-->>UI: системное подтверждение и замена APK
  else ошибка
    UI->>App: ERROR(message)
  end
```

- `UpdateRepository` — тонкий клиент без сторонних библиотек: `HttpURLConnection`, `org.json`, таймауты, проверка HTTPS и формата SHA-256. Идентификаторы не отправляются; запрос содержит только cache-busting timestamp.
- `ApkUpdater` — загрузка в приватную external-files директорию, `.part`-файл, SHA-256, `FileProvider`, запрос `REQUEST_INSTALL_PACKAGES`. Тихой установки нет; Android требует подтверждение пользователя.
- `EditorViewModel` владеет `UpdateStatus` и прогрессом; UI-слой владеет `Context`, `ActivityResultLauncher` и запуском установщика. Это разделяет ответственность и позволяет тестировать state holder.
- Манифест и APK — статические файлы на GitHub Pages: бесплатно и прозрачно для прототипа. Для продакшена рекомендуется подписанный манифест, CDN и Play In-App Updates или собственный сервер с мониторингом. В целевой архитектуре (раздел 3) предусмотреть сервис Releases: каналы stable/beta, phased rollout, подпись манифеста, проверка совместимости и отзыв релиза.
- **Риски:** SHA-256 защищает от частичной загрузки и подмены файла, но не заменяет подпись APK. Система проверяет подпись пакета при установке; для продакшена — release-ключ и Play App Signing. Манифест на GitHub Pages не подписан, поэтому при продакшене его целостность должна обеспечиваться подписью/CT.

### 8.3. Android: портретный пайплайн

`FaceAnalyzer` (ML Kit, bundled) → нормализованные контуры и ориентиры → `PortraitPipeline`:

- маски: кожа (область лица без глаз, бровей, губ), морщины, Т-зона, губы, зубы, волосы;
- пиксельные операции: box blur (горизонтальный + вертикальный проход), анализ локального контраста и красноты, тонирование и blend;
- макияж: Canvas-пути и штрихи по контурам;
- геометрия: backward warp с билинейной выборкой; ручные штрихи — последовательные warp-шаги;
- эффекты: боке (размытая копия, маскированная вне лица), призма (сдвиг R/B), свечение (screen), блик (radial gradient + screen).

`PhotoRenderer.render` уменьшает исходник для превью до ~1300 px, применяет пайплайн, затем цветовой look, кроп, подпись и стикер; промежуточные битмапы освобождаются в `finally`. На экспорте пайплайн работает в полном размере исходника (до 2400 px). Основные ограничения и чек-лист внедрения — в [android.md](android.md).

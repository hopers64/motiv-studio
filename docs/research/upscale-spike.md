# AI Upscale на устройстве: технический spike Real-ESRGAN ×4 / LiteRT

**Дата проверки:** 28.12.2026. **Область:** только исследование и загрузка артефактов в `artifacts/research/upscale/`; исходники, Gradle-файлы и ресурсы приложения не изменялись, сборка на Android не запускалась.

## 1. Короткий вывод

**Рекомендация: идти в ограниченный on-device пилот (условное GO), но не считать фичу готовой к релизу.**

Техническая возможность подтверждена:

- LiteRT — актуальный on-device runtime Google AI Edge (преемник TensorFlow Lite), лицензия runtime Apache-2.0.
- Нужная модель **Real-ESRGAN x4v3** реально существует, опубликована в `litert-community`, весит **3 549 456 байт** и **явно включена в официальный LiteRT Model Zoo** с закреплёнными размером и SHA-256. В официальном репозитории есть работающая обёртка именно под этот артефакт.
- Файл скачан как данные, его SHA-256 совпал и с LFS-метаданными Hugging Face, и с официальным каталогом. Flatbuffer разобран независимо: magic `TFL3`, версия схемы 3, один subgraph, 210 операторов, стандартные вход и выход.
- Модель **действительно загрузилась и выполнила инференс** в официальном Python-пакете `ai-edge-litert 2.5.0` (Windows x64, CPU/XNNPACK). Получен конечный выход нужной формы; все пять тестовых входов дали только конечные числа.

Чего ещё нет:

- не проверены сборка и запуск на Android-устройстве, реальные latency/память/нагрев и GPU-делегат;
- нет субъективной или метрической оценки качества на фотографиях МОТИВ 2.0 (лица, кожа, волосы, текст, ткань);
- обнаружены практические ограничения: вход жёстко 128×128 RGB, выход планарный NCHW, сырые значения могут выходить за [0,1], а полноразмерное изображение требует очень много памяти под выходной Bitmap.

Разумные ворота пилота: собрать отдельный прототип на 2–3 целевых устройствах, сначала ограничить вход как в официальном демо (длинная сторона ≤512 px), замерить latency/пиковую память и сравнить с bicubic на репрезентативных фото. Только после этого решать о полноразмерном сценарии.

## 2. Источник модели: важное уточнение к ссылке из задания

Указанный в задании путь `compiled_model_api/super_resolution/kotlin_cpu_gpu` **на текущем `main` не существует**: запрос к GitHub вернул HTTP 404, а в рекурсивном дереве `main` на коммите `a5f46457fc76935da821374f6aaedcc8cf579d97` (24.12.2026) каталога `compiled_model_api/` нет.

- [PR #170 «Add Real-ESRGAN super resolution sample (Compiled Model API, CPU/GPU)»](https://github.com/google-ai-edge/litert-samples/pull/170) имеет состояние **closed, merged=false**, `closed_at=2026-10-21T08:07:37Z`. Его head `3118333821…` принадлежит форку `john-rocky/litert-samples`, а не ветке `google-ai-edge`.
- Единственный комментарий автора PR от 21.10.2026: дерево `compiled_model_api/` было перемещено коммитом `32a331c3` (29.07.2026), поэтому PR закрыт без слияния. Отдельного `super_resolution` под `samples/litert/` в текущем дереве также нет.
- **Однако это не «потерянная» модель.** В актуальном официальном `main` есть [LiteRT Model Zoo](https://github.com/google-ai-edge/litert-samples/tree/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo), и в нём — [RealEsrganUpscaler.kt](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/java/com/google/ai/edge/examples/litert_model_zoo/models/realesrgan/RealEsrganUpscaler.kt) с копирайтом Google AI Edge Authors и Apache-2.0. Именно этот код загружает и запускает рассматриваемый артефакт.
- [Официальный `models.json`](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/assets/models.json) содержит запись `taskId="super-resolution-real-esrgan"`, `model="Real-ESRGAN x4v3"`, `backend="gpu"`, `license="BSD-3-Clause"`, URL на Hugging Face, `bytes=3549456` и `sha256=6d597b46…be9a4`.
- [README Model Zoo](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/README.md) перечисляет Real-ESRGAN x4v3 отдельной строкой Super Resolution и приводит для неё лицензию BSD-3-Clause и размер 3.5 MB.

**Итог по происхождению:** веса обучены не Google; это `realesr-general-x4v3` (SRVGGNetCompact, ~1.2 млн параметров по карточке) от авторов Real-ESRGAN. Участник сообщества пересобрал граф в GPU-совместимый LiteRT-файл и опубликовал в `litert-community`. Google AI Edge включает этот файл с проверочным SHA в официальный каталог и поддерживает обёртку в официальном sample. Это достаточное основание для технического пилота, но не независимая гарантия качества апскейла и не «модель Google».

## 3. Модель: URL, лицензия, размер, контрольная сумма

| Параметр | Значение |
|---|---|
| Репозиторий | `litert-community/real-esrgan-x4v3-litert` |
| URL, с которого скачано | `https://huggingface.co/litert-community/real-esrgan-x4v3-litert/resolve/main/realesr_general_x4v3.tflite` |
| Ревизия HF на момент скачивания | `f24ebc5ffa5c4b3320322415e8e2e145fea8d9db` (заголовок `X-Repo-Commit`); ветка `main` подвижна |
| Закреплённый URL в официальном каталоге | `https://huggingface.co/litert-community/real-esrgan-x4v3-litert/resolve/0a6fc35ba3e34e80b53f43089c1d2b612d33bea9/realesr_general_x4v3.tflite` |
| Локальный файл | [realesr_general_x4v3.tflite](../../artifacts/research/upscale/realesr_general_x4v3.tflite), `D:\clon-avatan\artifacts\research\upscale\realesr_general_x4v3.tflite` |
| Размер | **3 549 456 байт** = 3.549456 MB (десятичных) = **3.385 MiB** |
| SHA-256 (фактически посчитан) | `6d597b46d812ada42bdde641ec6e78c0ef0b78ff5a825fcfd74b9a1b3bcbe9a4` |
| LFS oid в HF API | `6d597b46d812ada42bdde641ec6e78c0ef0b78ff5a825fcfd74b9a1b3bcbe9a4` — совпал |
| `sha256` в официальном каталоге | `6d597b46d812ada42bdde641ec6e78c0ef0b78ff5a825fcfd74b9a1b3bcbe9a4`, `bytes=3549456` — совпали |
| Лицензия модели | **BSD-3-Clause** — в карточке HF (`license: bsd-3-clause`), в лицензионных полях официального каталога и в [LICENSE upstream Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN/blob/master/LICENSE) (начала файла проверены: BSD 3-Clause, Copyright 2021 Xintao Wang) |
| Лицензия кода образца | Apache-2.0 ([репозиторий](https://github.com/google-ai-edge/litert-samples), шапка `RealEsrganUpscaler.kt`) |
| Лицензия LiteRT | Apache-2.0 ([google-ai-edge/LiteRT](https://github.com/google-ai-edge/LiteRT), POM артефактов Google Maven) |

При поставке модели в приложение нужно сохранить текст BSD-3-Clause и уведомления о копирайте/дисклеймер; при копировании кода образца — соблюсти Apache-2.0. Наличие файла в Model Zoo не отменяет эти обязанности. Скачивание выполнялось только как данных; никакие `.exe`, `.bat`, `.gradle` или скрипты из сети не запускались.

Первые 8 байт файла: `20-00-00-00 54-46-4C-33` — little-endian смещение корня flatbuffer `32` и идентификатор `TFL3`. Это не PE/ELF и не архив. Более сильная проверка — успешная загрузка интерпретатором, см. раздел 6.

## 4. Подтверждённая спецификация входов и выходов

Полный машинно-читаемый результат разбора: [model-inspection.json](../../artifacts/research/upscale/model-inspection.json). Он получен скриптом [probe_model.py](../../artifacts/research/upscale/probe_model.py) через pure-Python схему `tflite==2.18.0` + `flatbuffers`; рантайм для разбора не требовался. Те же формы и dtype затем независимо подтвердил `ai_edge_litert.interpreter.Interpreter` в [runtime-probe.json](../../artifacts/research/upscale/runtime-probe.json).

| | Input | Output |
|---|---|---|
| Имя тензора | `serving_default_args_0` | `serving_default_output_0_output` |
| Индекс | 0 / subgraph input 0 | 286 / subgraph output 0 |
| Shape | **`[1, 128, 128, 3]`** | **`[1, 3, 512, 512]`** |
| Dtype | **FLOAT32** (`TensorType.FLOAT32 = 0`) | **FLOAT32** |
| Layout | **NHWC**, row-major | **NCHW**, planar |
| Каналы | RGB, 3 | RGB, 3 |
| Квантизация | отсутствует, scales/zero_points пусты | отсутствует |
| Рабочий диапазон | RGB, нормализованные в **[0,1]**, без mean/std | номинально [0,1], **перед упаковкой в байты обязательно clamp** |
| Байт на один вызов | 196 608 Б (192 KiB) | 3 145 728 Б (3 MiB) |

Сигнатура `serving_default`: вход `args_0`, выход `output_0`. В flatbuffer один subgraph `main`: **210 операторов, 322 тензора**; таблица операторов содержит только встроенные операции (фактически используются `CONV_2D` 35, `ADD` 36, `MUL` 67, `RELU` 33, `SUB` 33, `PAD` 1, `RESIZE_NEAREST_NEIGHBOR` 2, `SLICE` 2, `TRANSPOSE` 1). Типы всех тензоров графа: 281 FLOAT32, 35 FLOAT16, 6 INT32. То есть «FP16-модель» из карточки — это внутренние тензоры/веса; **граничные буферы всё равно FLOAT32**, и Android API пишет/читает `FloatArray` (`writeFloat` / `readFloat`), а не `Float16`.

### Масштаб и геометрия

- Масштаб фиксированный: **×4 по каждой оси**, то есть ×16 по числу пикселей. Вход 128×128 → выход 512×512. Произвольный коэффициент 2×/3× модель не принимает; это можно делать только последующим ресемплингом результата.
- Вход 128×128 **фиксирован сигнатурой и формой тензора**. Для изображения большего или меньшего размера нужен тайлинг/паддинг до 128×128 на уровне приложения. Это не модель «любого размера».
- Каналов ровно 3. Наш эксперимент с `[1,128,128,4]` не прошёл prepare XNNPACK; RGBA нужно конвертировать в RGB (альфа не обрабатывается).
- Для полноты: настольный `Interpreter.resize_tensor_input` экспериментально принял формы 64×64×3, 96×96×3 и 256×256×3, но **выход остался [1,3,512,512]**, то есть это не документированный variable-size контракт. Полагаться на это нельзя; официальная обёртка всегда подаёт 128×128.

### Как читать выход

Сырой `FloatArray` длины 786 432 — это три последовательных плоскости по 512×512, а не чередующиеся RGB-тройки. Для пикселя `(x,y)`:

```kotlin
val p = y * 512 + x
val r = raw[0 * 262144 + p]   // R: первая плоскость
val g = raw[1 * 262144 + p]   // G: вторая
val b = raw[2 * 262144 + p]   // B: третья
```

В официальном `RealEsrganUpscaler.kt` это делает `outputFromNchw(planar)`; комментарий KDoc класса ошибочно пишет выход `[1,512,512,3]`, но фактический адаптер и карточка модели используют NCHW `[1,3,512,512]`. Если читать `raw[i*3+c]`, получится цветовая «каша». Это главная ловушка интеграции.

### Диапазон значений: clamp обязателен

Карточка задаёт вход RGB 0–1 без mean/std и рекомендует clamp выхода к [0,1]. Наш прогон показывает, что **сырой float-выход не гарантированно лежит в [0,1]**:

| Вход 128×128×3 | min сырого выхода | max сырого выхода | Доля <0 | Доля >1 |
|---|---:|---:|---:|---:|
| все нули (чёрный) | −0.0096 | 0.0123 | 99.96% | 0% |
| все единицы (белый) | 0.9969 | 1.0212 | 0% | ≈100% (99.9996%) |
| однотонный 0.5 | 0.4939 | 0.5157 | 0% | 0% |
| равномерный шум [0,1] | −0.0245 | 0.9941 | 0.0005% | 0% |
| структурированный тест с градиентами, шумом и резкими прямоугольниками | **−0.2626** | **1.2929** | 1.81% | 1.32% |

Все значения конечные (NaN/Inf нет). Поэтому перед `UInt8`/ARGB нужно насыщение, как в официальном коде: `(value * 255f).toInt().coerceIn(0, 255)`. Без него отрицательные значения и >1 дадут переполнение/искажение цвета. Номинальный смысл выхода — RGB в [0,1].

## 5. Runtime, Gradle и совместимость с текущей сборкой

### Что использовать по официальному образцу

На закреплённом `main` [libs.versions.toml](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/gradle/libs.versions.toml) фиксирует:

```toml
litert = "2.3.0"
litert = { module = "com.google.ai.edge.litert:litert", version.ref = "litert" }
litert-gpu = { module = "com.google.ai.edge.litert:litert-gpu", version.ref = "litert" }
```

То есть для повторения официального пути:

```kotlin
implementation("com.google.ai.edge.litert:litert:2.3.0")
implementation("com.google.ai.edge.litert:litert-gpu:2.3.0") // нужен для Accelerator.GPU
```

Артефакты берутся из `google()` / Google Maven. Я проверил метаданные Google Maven: у обоих артефактов есть версия **2.3.0**; на 28.12.2026 последняя опубликованная — **2.5.0** (у `litert` и `litert-gpu`). POM `litert:2.3.0` — AAR «LiteRT Android Implementation in Kotlin», Apache-2.0; `litert-gpu:2.3.0` — AAR «LiteRT GPU Accelerator (OpenCL/OpenGL)», Apache-2.0 и compile-зависимость `litert:2.3.0`. Для воспроизводимого спайка разумно держать версию образца 2.3.0; 2.5.0 — более новый кандидат, но не проверялся на Android в этом исследовании. На PyPI для настольной проверки использован официальный пакет `ai-edge-litert==2.5.0` (не Gradle-зависимость приложения).

[build.gradle.kts образца](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/build.gradle.kts): AGP 8.13.2, Kotlin 2.3.0, compileSdk/targetSdk 36, minSdk 26, JVM 17, `abiFilters += "arm64-v8a"`. В каталоге зависимостей образца `litert` и `litert-gpu` подключены как `implementation(libs.litert)` и `implementation(libs.litert.gpu)`. [CompiledModelRunner.kt](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/java/com/google/ai/edge/examples/litert_model_zoo/common/CompiledModelRunner.kt) напоминает: GPU-компиляция требует поддержки **всех** операторов графа, автоматического отката на CPU нет; `run()` асинхронен, ждать результат нужно в `readOutput`; буферы и модель надо закрывать. Для ассета в APK нужен `noCompress += "tflite"` (mmap); для скачанного файла используется `CompiledModel.create(absolutePath, options, environment)`.

### Что сейчас в МОТИВ 2.0 (только чтение)

По [android/app/build.gradle.kts](../../android/app/build.gradle.kts) и [android/build.gradle.kts](../../android/build.gradle.kts) на момент чтения: AGP **8.7.3**, Kotlin **2.0.21**, compileSdk/targetSdk 36, minSdk 26, JVM 17; уже подключён старый `org.tensorflow:tensorflow-lite:2.16.1`. `litert`/`litert-gpu` в этих файлах отсутствовали.

Отсюда интеграционные риски, которые надо проверить до оценки сроков:

1. **Версия Kotlin ниже, чем у официального образца** (2.0.21 против 2.3.0). Образец Model Zoo вынужденно добавляет `-Xskip-metadata-version-check`; карточка модели для NPU прямо говорит о Kotlin 2.3+ для метаданных LiteRT 2.2.0. Подключение нового AAR к текущему Kotlin 2.0.21 может потребовать обновления Kotlin/AGP или других обходных мер. Это не проверено сборкой, так как исходники и Gradle трогать было нельзя.
2. **Сосуществование с уже подключённым `org.tensorflow:tensorflow-lite:2.16.1`.** Появление второго on-device runtime/нативных библиотек может увеличить APK и потребовать проверки дублирующихся `.so`/классов. Теоретически CPU-путь можно сначала пробовать на уже имеющемся legacy TFLite 2.16.1 через `Interpreter` (операторы модели старые, стандартные), но это **не проверено на Android**; официально рекомендованный и проверенный Google путь для этого артефакта — новый `CompiledModel` + `litert-gpu`. Смешивать их вслепую не стоит.
3. **GPU не универсален.** Карточка сообщает о полном размещении графа на GPU Pixel 8a и Snapdragon; официальный каталог помечает backend `gpu`. Но на другом GPU часть операторов может не скомпилироваться. Нужны матрица устройств и явная деградация (CPU-путь или отключение AI Upscale). NPU Hexagon из карточки требует отдельных Qualcomm-библиотек, которых нет в репозитории, и при ошибке молча уходит на CPU — для первой версии это не baseline.

## 6. Что реально проверено на компьютере

Запускался только официальный Python-рантайм из PyPI `ai-edge-litert==2.5.0` (Windows `win_amd64`, Python 3.12.14, NumPy 2.5.5), модель передана как путь к файлу. Скрипт — [runtime_probe.py](../../artifacts/research/upscale/runtime_probe.py), сырой результат — [runtime-probe.json](../../artifacts/research/upscale/runtime-probe.json).

- `Interpreter(model_path=..., num_threads=4)` создал CPU XNNPACK delegate, `allocate_tensors()` и `invoke()` прошли успешно.
- Входные/выходные детали интерпретатора совпали со схемой: `[1,128,128,3] float32` → `[1,3,512,512] float32`, по одному входу и выходу.
- Пять разных тензоров дали выход нужной формы; NaN/Inf не обнаружены. Результаты диапазона — в таблице выше.
- **Скорость на настольном CPU:** 3 прогрева, затем 9 замеров `invoke()` для одного тайла 128×128: медиана **235,5 мс**, минимум 224,9 мс, максимум 274,9 мс. Это Windows 11 x64, не Android и не GPU; цифра пригодна только как sanity-check, а не как прогноз для телефона.

Публичные цифры для сравнения (не наши измерения):

- Официальный README Model Zoo: Real-ESRGAN x4v3, GPU, **912 мс** на Galaxy S26; медиана 10 прогонов после прогрева, инструментированная сборка тех же обёрток на изображении 512×512, от входа до чтения результата. Это измерение обёртки целиком, а не одного тайла.
- Карточка HF (заявление сообщества, не независимый аудит): на Galaxy S26 Snapdragon 8 Elite Gen 5 один инференс тайла — **14,07 мс GPU (Adreno)** и 10,26 мс в кэшированном NPU; первый запуск NPU включает компиляцию ~2,9 с. Там же заявлены 211/211 узлов на GPU и корреляция 0,995 с эталоном. Эти цифры показывают лишь порядок величины на флагмане и не гарантируют поведение на средних устройствах; NPU-ветку мы не проверяли.

## 7. Минимальный пример и правила обработки изображения

Ниже — компактный поток для **одного тайла** по API официального образца (`CompiledModel`, Kotlin). Это иллюстрация для отчёта, а не добавленный в приложение код; я его не компилировал в Android-проекте. Полная официальная реализация с `Canvas`, масштабированием, тайлингом и освобождением ресурсов находится в [RealEsrganUpscaler.kt](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/java/com/google/ai/edge/examples/litert_model_zoo/models/realesrgan/RealEsrganUpscaler.kt), тонкая обёртка над буферами — в [CompiledModelRunner.kt](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/java/com/google/ai/edge/examples/litert_model_zoo/common/CompiledModelRunner.kt).

```kotlin
import android.graphics.Bitmap
import android.graphics.Color
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel

class RealEsrganTile(private val model: CompiledModel) : AutoCloseable {
    private val inputs = model.createInputBuffers()
    private val outputs = model.createOutputBuffers()

    /** src: ровно 128x128 ARGB_8888. Возвращает 512x512 ARGB_8888. */
    fun upscale(src: Bitmap): Bitmap {
        require(src.width == 128 && src.height == 128)
        val px = IntArray(128 * 128)
        src.getPixels(px, 0, 128, 0, 0, 128, 128)

        // RGB, NHWC, float32, диапазон [0,1]; альфа игнорируется.
        val nhwc = FloatArray(128 * 128 * 3)
        var j = 0
        for (p in px) {
            nhwc[j++] = Color.red(p) / 255f
            nhwc[j++] = Color.green(p) / 255f
            nhwc[j++] = Color.blue(p) / 255f
        }

        inputs[0].writeFloat(nhwc)
        model.run(inputs, outputs)            // GPU-работа асинхронна
        val planar = outputs[0].readFloat()   // ожидание; [1,3,512,512] NCHW
        check(planar.size == 3 * 512 * 512)

        val plane = 512 * 512
        val out = IntArray(plane)
        for (i in out.indices) {
            val r = (planar[i] * 255f).toInt().coerceIn(0, 255)
            val g = (planar[plane + i] * 255f).toInt().coerceIn(0, 255)
            val b = (planar[2 * plane + i] * 255f).toInt().coerceIn(0, 255)
            out[i] = Color.rgb(r, g, b)        // непрозрачный ARGB
        }
        return Bitmap.createBitmap(out, 512, 512, Bitmap.Config.ARGB_8888)
    }

    override fun close() {
        outputs.forEach { it.close() }
        inputs.forEach { it.close() }
        model.close()
    }
}

val model = CompiledModel.create(
    context.assets, "realesr_general_x4v3.tflite",
    CompiledModel.Options(Accelerator.GPU), null
)
val tileEngine = RealEsrganTile(model) // затем tileEngine.use { ... } / close()
```

Если модель лежит скачанным файлом, официальная обёртка создаёт её через `CompiledModel.create(absolutePath, options, environment)`; для CPU-варианта меняется акселератор. В примере выше важно: закрывать и буферы, и модель; не считать `run()` завершённой до `readFloat()`.

### Как масштабировать вход и тайлить

Официальный `RealEsrganUpscaler.upscale(input)` делает следующее:

1. Константы: `TILE_SIZE=128`, `OUTPUT_SCALE=4`, `OUTPUT_TILE=512`, `OVERLAP=16` исходных пикселей, шаг `STEP=128−16=112`.
2. `outW=w*4`, `outH=h*4`; создаёт выходной `Bitmap` ARGB_8888 и рисует в него через `Canvas`.
3. `tilesX=ceil(w/112)`, `tilesY=ceil(h/112)`. Для каждого тайла `srcX=min(tx*112, w−128)`, но не меньше 0 (аналогично `srcY`); для изображения меньше 128×128 координата 0, а недостающее место дополняется до 128×128.
4. Полный тайл вырезается как `Bitmap.createBitmap(input, srcX, srcY, 128, 128)`. Маленький/крайний тайл рисуется в новый 128×128 `Bitmap`; затем в `upscaleTile()` он масштабируется `Canvas`/`Matrix` с `Paint.FILTER_BITMAP_FLAG` к 128×128 (для полного тайла масштаб 1:1). То есть **сначала изображение приводится к 128×128 битмапу, затем каждый пиксель делится на 255**; отдельной цветокоррекции/mean/std нет.
5. Результат каждого тайла (512×512) рисуется в выход в координату `(srcX*4, srcY*4)`. Перекрытие 16 исходных px превращается в 64 выходных; по задумке оно должно маскировать швы.
6. Для входных данных больше 128 используется тайлинг, а не растягивание всего фото в один тайл. Для получения коэффициента меньше 4× после модели нужен отдельный ресемплинг.

Важные оговорки к официальной реализации, которые стоит учесть в пилоте:

- она рисует тайлы последовательно целиком, **без явного feather-blend/обрезки внутренней области**; следующий тайл перезаписывает перекрытие. Наличие `OVERLAP` само по себе не гарантирует отсутствие видимых стыков — нужна визуальная проверка на градиентах, текстурах и геометрии;
- паддинг маленьких изображений/краёв создаётся прозрачным `Bitmap`, а цветовые каналы прозрачных пикселей читаются как 0, то есть это чёрное заполнение, а не edge-replication. На границах возможны артефакты;
- для продакшна имеет смысл исключать краевую зону тайла из вставки и смешивать перекрытие, но это уже изменение алгоритма относительно образца;
- официальное демо Model Zoo перед Real-ESRGAN **уменьшает вход, если его длинная сторона >512** ([MainViewModel.kt](https://github.com/google-ai-edge/litert-samples/blob/a5f46457fc76935da821374f6aaedcc8cf579d97/samples/litert_model_zoo/android/app/src/main/java/com/google/ai/edge/examples/litert_model_zoo/MainViewModel.kt#L473-L484)). Значит, его красивые результаты — это сценарий «маленький вход → до 2048 px», а не доказательство обработки исходной 12-мегапиксельной фотографии.

## 8. Риски: память, время, качество и интеграция

### Память — главный ограничитель полноразмерного сценария

Сам файл модели всего 3.385 MiB, но доминирует выходной `Bitmap` ARGB_8888: `w*h*16 пикселей * 4 байта = 64*w*h байт`, то есть в 16 раз больше памяти, чем у исходного ARGB-битмапа. Число вызовов по официальной сетке `ceil(w/112)*ceil(h/112)`:

| Вход | Выход ×4 | Выходных пикселей | Только выходной ARGB Bitmap | Вызовов модели (тайлов) |
|---|---:|---:|---:|---:|
| 512×512 (как демо) | 2048×2048 | 4.19 млн | 16 MiB | 25 |
| 1920×1080 | 7680×4320 | 33.18 млн | **126.6 MiB** | 180 |
| 4032×3024 (12.2 МП) | 16128×12096 | 195.08 млн | **744.2 MiB** (780.3 MB) | 972 |

Это только один выходной Bitmap, без исходного Bitmap (~46.5 MiB для 12 МП), входных/выходных float-буферов, промежуточных буферов делегата/GPU, копий Canvas и Java/native overhead. Для 12 МП риск `OutOfMemoryError`/убийства процесса очень высок практически на любом телефоне; для 1080p только два Bitmap (вход и выход) требуют ≈134.5 MiB, а с нативными буферами и копиями пиковая память будет больше. Нужен явный лимит по пикселям выхода/входной стороне, обработка ошибок и, вероятно, иной продуктовый сценарий (ограниченный размер, область/кроп, не полный кадр).

### Время, батарея, нагрев

- Время линейно растёт с числом тайлов: 1080p — 180 инференсов, 12 МП — около 972, плюс сотни/тысячи выделений Bitmap и копирований пикселей. Даже при идеальных 14 мс на тайл это ~2.5 с чистого GPU-инференса для 1080p и ~13.7 с для 12 МП без накладных расходов; на среднем устройстве/CPU/при троттлинге — существенно дольше. Официальная строка README 912 мс для обёртки 512×512 не должна трактоваться как «почти мгновенно для фото».
- Первый запуск GPU включает компиляцию шейдеров/модели; долгий CPU-процесс на UI-потоке недопустим, нужен корутин/фоновый исполнитель с прогрессом и отменой.
- Нагрев и троттлинг на серии фото, расход батареи, повторные загрузки модели — всё требует измерения на устройствах.

### Качество и продуктовая применимость

- Real-ESRGAN — GAN-ориентированная restoration-модель: она может дорисовывать «правдоподобные» микротекстуры, а не только восстанавливать реальные. На лицах/глазах/коже, волосах, мелком тексте, украшениях и логотипах возможны избыточная резкость, пластика или артефакты, которых не было в исходнике. Для редактора портретов/товаров это риск доверия; обещанные карточкой корреляции 0.995/1.0 — только согласие реализаций, а не оценка эстетики или сохранения личности.
- Нет наших доказательств улучшения на реальных фото МОТИВ. Нужен слепой A/B: bicubic/Lanczos против AI на серии портретов, групповых фото, текста, тканей, архитектуры; отдельно 1×–4× исходное разрешение, светлые/тёмные сцены, лица крупным планом. Возможен отказ от AI для лиц или ограничение по контенту.
- Тайлинг может дать повторяемость/швы; чёрный паддинг меняет края. Нужны тесты на панорамах, неквадратных изображениях, маленьких картинках.
- Ручная обработка пикселей может обходить цветовые профили/wide-gamut/HDR и EXIF-ориентацию; альфа теряется. В продукте надо явно зафиксировать sRGB/8-bit, нормализовать ориентацию и проверить цветокожу на реальных фото.

### Лицензии, приватность, цепочка поставки

- BSD-3-Clause и Apache-2.0 — permissive, но требуют сохранения уведомлений; это не copyleft-блокер. Проверить также уведомления runtime/GPU-зависимостей в APK.
- Обработка локальная: после доставки модели сеть не нужна, фото могут не покидать устройство (в отличие от облачного апскейла). Это сильный плюс для приватности, но модель не детектирует лица/PII, а просто преобразует пиксели.
- HF `main` изменился (`f24ebc5…`), официальный каталог пинует другой коммит `0a6fc35…`; содержимое LFS-объекта одинаковое по SHA. Для сборки надо пинить URL+revision или, лучше, проверять SHA-256 скачанного файла; не доверять только плавающему `main`.

## 9. Альтернативы и следующий шаг

| Вариант | Плюсы | Минусы / статус |
|---|---|---|
| **Ограниченный пилот Real-ESRGAN x4v3** | Файл 3.385 MiB, официально каталогизирован, permissive-лицензии, GPU-clean граф, реально запускается | Только ×4; тяжело для полноразмера по памяти/времени; качество и Kotlin-совместимость требуют проверки |
| **EDSR-base x4** из того же официального каталога | В README Model Zoo: Apache-2.0, 7.7 MB, GPU 31 мс на том же Galaxy S26/обёртке; классический PSNR-ориентированный SR, вероятно менее склонен «фантазировать», чем GAN/Real-ESRGAN | В этом spike **не скачивался и не проверялся**; возможна большая гладкость/потеря текстуры; I/O и лимиты надо отдельно изучить. Кандидат для сравнительного A/B |
| **Bicubic / Lanczos / системный ресемплинг** | Бесплатно, детерминированно, мгновенно, не требует модели и памяти на тайлы; обязательный baseline качества | Не восстанавливает детали; не является AI-апскейлом |
| **Кроп/область интереса + ×4 AI** | Радикально снижает число тайлов и память, можно дать пользователю «улучшить фрагмент» | Не полный кадр; нужен UX выбора области; всё равно проверять артефакты на границах |
| **Облачный апскейл или NPU-специфичные SDK** | Потенциально мощнее/быстрее | Противоречит on-device/приватности либо тянет дополнительные Qualcomm-библиотеки и сложную поддержку; не рекомендуется для первой итерации |

**Практический план пилота (не выполнялся, только рекомендация):**

1. В отдельной ветке/модуле проверить совместимость сборки с LiteRT 2.3.0 и текущим Kotlin 2.0.21; при необходимости — обновление toolchain либо экспериментальный CPU-путь на существующем TFLite 2.16.1. Не смешивать runtime без анализа APK/зависимостей.
2. Начать с бюджета как в официальном демо: вход ≤512 px по длинной стороне (выход ≤2048×2048, ~16 MiB Bitmap, 25 тайлов). Замерить время, пиковую RSS/PSS, нагрев, успешность GPU на 2–3 устройствах; предусмотреть CPU/без-AI fallback.
3. Провести слепое сравнение качества с Lanczos/bicubic на 20–30 типичных фото МОТИВ. Отдельно исследовать швы и лица.
4. Только если лимиты проходят: проектировать полноразмерный сценарий с явным бюджетом пикселей/памяти и, при необходимости, кропом. Не обещать «улучшение любого 12 МП фото» до измерений.

## 10. Артефакты и воспроизводимость

Все созданные файлы находятся только в разрешённых областях:

- [realesr_general_x4v3.tflite](../../artifacts/research/upscale/realesr_general_x4v3.tflite) — скачанная как данные модель, SHA-256 выше.
- [model-inspection.json](../../artifacts/research/upscale/model-inspection.json) — результат независимого разбора flatbuffer: I/O, dtype, число операторов/тензоров, типы.
- [runtime-probe.json](../../artifacts/research/upscale/runtime-probe.json) — результат CPU smoke-инференса: версии, диапазоны, статистика, замеры времени, resize-пробы.
- [probe_model.py](../../artifacts/research/upscale/probe_model.py), [runtime_probe.py](../../artifacts/research/upscale/runtime_probe.py) — воспроизводимые скрипты проверки; они ничего не меняют в приложении.

Пакеты для проверки ставились только во временные скрытые каталоги внутри `artifacts/research/upscale/` (`.probe-deps`: `tflite==2.18.0`, `flatbuffers`, зависимости; `.litert-deps`: `ai-edge-litert==2.5.0` и зависимости) и после проверки удалены, чтобы не тащить ~170 МБ в артефакты. Команды из корня workspace:

```powershell
Get-FileHash -Algorithm SHA256 artifacts/research/upscale/realesr_general_x4v3.tflite

python -m pip install --target artifacts/research/upscale/.probe-deps tflite==2.18.0 flatbuffers
$env:PYTHONPATH=(Resolve-Path 'artifacts/research/upscale/.probe-deps').Path
python artifacts/research/upscale/probe_model.py artifacts/research/upscale/realesr_general_x4v3.tflite

python -m pip install --target artifacts/research/upscale/.litert-deps ai-edge-litert==2.5.0
$env:PYTHONPATH=(Resolve-Path 'artifacts/research/upscale/.litert-deps').Path
python artifacts/research/upscale/runtime_probe.py artifacts/research/upscale/realesr_general_x4v3.tflite --timings 9 --resize-probes
```

**Границы доказательств:** подтверждены существование/целостность/формат/лицензия/официальная каталогизация артефакта, его I/O и принципиальная исполняемость на CPU через официальный LiteRT. Не подтверждены Android-сборка, работа конкретного GPU-делегата на целевых устройствах, производительность и визуальное качество. Именно эти неизвестные и нужно закрыть пилотом до продуктового обещания AI Upscale.

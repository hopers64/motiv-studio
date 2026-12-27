# ML Kit для МОТИВ 2.0: Android API, зависимости и ограничения

> Проверено **2026-12-28** по официальной документации Google для Android, официальным примерам `googlesamples/mlkit` и живым метаданным Google Maven. Исходники приложения и Gradle не изменялись. Фрагменты кода ниже **не компилировались в проекте**: сигнатуры сверены с документацией и примером Google, но вспомогательный Kotlin-код и импорты требуют проверки компилятором.

## Коротко

| Задача | Maven-координаты | Последняя версия | Поставка и статус |
| --- | --- | --- | --- |
| Вырезать человека на фото | `com.google.mlkit:segmentation-selfie:16.0.0-beta6` | `16.0.0-beta6` | **Beta**, bundled on-device, `minSdk 23` |
| Распознать латинский печатный текст | `com.google.mlkit:text-recognition:16.0.1` | `16.0.1` | Stable, bundled on-device, `minSdk 23` |
| Распознать печатную кириллицу | **официального артефакта нет** | — | Не поддерживается Text Recognition v2; не добавлять выдуманную зависимость |
| Вырезать произвольный объект/питомца | `com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1` | `16.0.0-beta1` | **Beta**, unbundled: модель через Google Play services, `minSdk 24` |

Главные практические выводы:

1. **Selfie Segmentation** даёт одну карту уверенности «человек / фон», а не готовый bitmap. `SegmentationMask.getBuffer()` возвращает `java.nio.ByteBuffer` ёмкостью `width * height * 4`; внутри float32 в `ByteOrder.nativeOrder()`, построчно. Читать через `getFloat()` и строить `ARGB_8888` bitmap самостоятельно.
2. **Печатная кириллица в ML Kit Text Recognition v2 не поддерживается.** Официально есть только Latin, Chinese, Devanagari, Japanese и Korean. Артефактов `text-recognition-cyrillic` и `play-services-mlkit-text-recognition-cyrillic` нет в Google Maven. Русский OCR через ML Kit v2 закладывать нельзя.
3. **Selfie Segmentation подходит для людей**, включая несколько человек и полнофигурные портреты, но это не универсальная сегментация объектов. Для питомцев/предметов официальный кандидат — **Subject Segmentation (Beta)**, однако только unbundled через Play services и с `minSdk 24`.

Минимальные зависимости:

```kotlin
dependencies {
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    implementation("com.google.mlkit:text-recognition:16.0.1") // только Latin, не Cyrillic

    // Только если нужно вырезать не-людей; требует Google Play services и API 24+:
    // implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
}
```

---

## 1. ML Kit Selfie Segmentation на Android

### 1.1. Зависимость, версия, требования

Официальная страница Android:

```groovy
// Groovy (как в документации Google)
implementation 'com.google.mlkit:segmentation-selfie:16.0.0-beta6'
```

```kotlin
// Kotlin DSL
implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
```

- Maven: `com.google.mlkit:segmentation-selfie:16.0.0-beta6`.
- **Bundled / on-device**: модель и нативные библиотеки статически упаковываются в приложение; интернет для инференса не требуется. Google оценивает прирост загрузки примерно в **4.5 MB**.
- **`minSdkVersion` 23+**.
- Статус — **Beta**: API не подпадает под SLA или политику deprecation, возможны несовместимые изменения.
- Latency в документации: **25–65 ms** в зависимости от размера изображения, замер на Pixel 4.

**Есть ли stable или версия новее `16.0.0-beta6`?** Нет. Живой `maven-metadata.xml` Google Maven на 2026-12-28 отдаёт `latest=16.0.0-beta6`, `release=16.0.0-beta6`; в истории только `beta1`…`beta6`, `lastUpdated=20240807012204`. Актуальные official release notes (обновлялись 2026-12-08) также перечисляют `segmentation-selfie` как `16.0.0-beta6` с датой `08/07/2024`. Стабильной версии нет.

### 1.2. Классы и вызовы

Пакеты:

- `com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions`
- `com.google.mlkit.vision.segmentation.Segmentation`
- `com.google.mlkit.vision.segmentation.Segmenter`
- `com.google.mlkit.vision.segmentation.SegmentationMask`
- `com.google.mlkit.vision.common.InputImage`

Последовательность для независимых одиночных изображений:

1. Собрать `SelfieSegmenterOptions`:
   ```kotlin
   val options = SelfieSegmenterOptions.Builder()
       .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
       .build()
   ```
   **`SINGLE_IMAGE_MODE` нужно задать явно**, потому что по умолчанию используется `STREAM_MODE` с временным сглаживанием между кадрами. В `SINGLE_IMAGE_MODE` каждый кадр обрабатывается независимо, без сглаживания.
2. Получить клиент: `val segmenter: Segmenter = Segmentation.getClient(options)`.
3. Подготовить вход: `val image: InputImage = InputImage.fromBitmap(bitmap, 0)` (также есть `fromMediaImage(mediaImage, rotationDegrees)`, `fromByteBuffer`, `fromByteArray`, `fromFilePath`).
4. Запустить: `segmenter.process(image)` → `Task<SegmentationMask>`.
5. Закрыть клиент, когда он больше не нужен: `segmenter.close()`.

Опция `.enableRawSizeMask()` необязательна:

- **Без неё** (как в основном примере ниже) сегментатор сам масштабирует сырую маску до размера входного изображения. Для наложения bitmap-маски это самый простой путь.
- **С ней** возвращается маска исходного размера выхода модели, обычно меньше изображения (в документации пример `256x256`). Реальные размеры обязательно брать из `SegmentationMask.getWidth()` / `getHeight()`; для наложения на исходный bitmap её нужно отдельно увеличить. Опция может снизить latency, если внутреннее масштабирование не нужно.

### 1.3. Формат `SegmentationMask` — важно не перепутать с `FloatBuffer`

Официальный reference:

- `public ByteBuffer getBuffer()`
- `public int getWidth()`
- `public int getHeight()`

`SegmentationMask` — **не** bitmap и **не** массив цветов. Официальная документация прямо говорит:

- значение каждого пикселя — `float` в диапазоне `[0f, 1f]`;
- ёмкость `ByteBuffer` равна `maskWidth * maskHeight * 4`, где 4 — размер `float` в байтах;
- **порядок байтов буфера — `ByteOrder.nativeOrder()`** (на Android-устройствах на практике little-endian; не парсите байты вручную — используйте `getFloat()`, который учитывает порядок буфера);
- цикл чтения в документации идёт `for y ... for x ... mask.getFloat()`; официальный пример `SegmentationGraphic` читает буфер последовательно в `int[] colors[i]` и передаёт его в `Bitmap.createBitmap(colors, maskWidth, maskHeight, ARGB_8888)`. Это соответствует **row-major**: слева направо, затем следующая строка сверху вниз;
- буфер stateful: `getFloat()` сдвигает позицию. Перед повторным чтением/повторной отрисовкой нужен `rewind()` (официальный пример делает это после отрисовки). Не сохраняйте буфер дольше, чем нужно; копируйте значения в свой массив/bitmap.

**Семантика значения:** `1.0` — высокая уверенность, что пиксель принадлежит человеку (foreground / person), `0.0` — фон. Это не жёсткая бинарная маска: промежуточные значения — уверенность, пригодная для мягкой альфы. Selfie API возвращает **одну общую карту для всех людей** в кадре; отдельных идентификаторов/масок по персонам здесь нет. Официальный обзор относит к возможностям API несколько людей и портреты в полный рост/по пояс, но это по-прежнему модель для **людей**, а не для домашних животных или товаров.

### 1.4. Рабочий фрагмент Kotlin: фото → bitmap-маска людей

```kotlin
import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Вход: уже правильно ориентированный bitmap (поворот учтён в самом bitmap).
// Выход: ARGB_8888 bitmap размера маски; белый цвет + альфа = уверенность человека.
suspend fun segmentPersonToAlphaMask(uprightBitmap: Bitmap): Bitmap =
    withContext(Dispatchers.IO) {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build() // enableRawSizeMask() НЕ вызываем: маска будет размера входного bitmap

        val segmenter = Segmentation.getClient(options)
        try {
            val image = InputImage.fromBitmap(uprightBitmap, 0)
            val mask: SegmentationMask = Tasks.await(segmenter.process(image))
            // Потребляем buffer до segmenter.close() и до возможного повторного process().
            maskToAlphaBitmap(mask)
        } finally {
            segmenter.close()
        }
    }

private fun maskToAlphaBitmap(mask: SegmentationMask): Bitmap {
    val width = mask.getWidth()
    val height = mask.getHeight()
    val buffer = mask.getBuffer() // java.nio.ByteBuffer, capacity = width * height * 4
    buffer.rewind()               // getFloat() двигает position; читаем с начала

    val pixels = IntArray(width * height)
    for (i in pixels.indices) {
        val confidence = buffer.getFloat().coerceIn(0f, 1f)
        val alpha = (confidence * 255f + 0.5f).toInt()
        // RGB белый; alpha 255 — уверенный человек, alpha 0 — фон.
        pixels[i] = Color.argb(alpha, 255, 255, 255)
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}
```

Что здесь API Google, а что наш вспомогательный код:

- **API Google:** `SelfieSegmenterOptions.Builder`, `setDetectorMode`, `SINGLE_IMAGE_MODE`, `Segmentation.getClient`, `InputImage.fromBitmap`, `Segmenter.process`, `SegmentationMask.getWidth/getHeight/getBuffer`, `ByteBuffer.getFloat`, `Segmenter.close`.
- **Наш код, проверить компилятором:** `Tasks.await`-обёртка в `withContext(Dispatchers.IO)`, преобразование float → 8-битная альфа, округление и `coerceIn`, создание bitmap. Это не API ML Kit.
- `Tasks.await` блокирует поток до завершения `Task`; **не вызывайте его в main thread**, отсюда `Dispatchers.IO`. Отдельная зависимость для `Tasks` обычно не нужна: Play services Tasks приходит транзитивно с ML Kit; если компилятор не видит импорт, проверить resolution зависимостей.
- Для краткости клиент создаётся на вызов и закрывается. В приложении `Segmenter` лучше переиспользовать и закрывать при освобождении ресурсов; не читайте старый буфер после следующего `process()` или `close()`.

Варианты bitmap:

- **Мягкая альфа-маска для наложения** — код выше: `Color.argb(alpha, 255, 255, 255)`.
- **Непрозрачная grayscale-маска** (например, для просмотра/сохранения): вместо `argb` записать
  ```kotlin
  val gray = (confidence * 255f + 0.5f).toInt()
  pixels[i] = Color.rgb(gray, gray, gray)
  ```
- **Бинарная маска:** белый при `confidence >= 0.5f`, иначе чёрный; порог является выбором приложения и требует подбора, API его не навязывает.
- Если всё же включён `enableRawSizeMask()`, функция вернёт bitmap размером с маску (например, 256×256). Для наложения на исходное фото: `Bitmap.createScaledBitmap(maskBitmap, uprightBitmap.width, uprightBitmap.height, true)` либо собственный ресемплер. Для основного сценария проще не включать raw-режим.

**Ориентация:** пример намеренно принимает уже повёрнутый в правильную сторону `Bitmap` и передаёт `rotationDegrees = 0`. Для галерейных фото сначала примените EXIF-ориентацию к bitmap; для `media.Image` из камеры используйте `InputImage.fromMediaImage(mediaImage, rotationDegrees)`. Точное совмещение маски с preview/зеркалированием фронтальной камеры в этом исследовании не проверялось на устройстве — **требует runtime-проверки**.

### 1.5. Ограничения Selfie Segmentation

- Только **Beta**, без SLA; закладывать стабильность ABI/поведения нельзя.
- Только люди. Для фона не-человека (животное, еда, товар) качество не гарантировано; это не general-purpose foreground segmentation.
- Нет масок отдельных персон: одна карта уверенности для всех людей.
- `SINGLE_IMAGE_MODE` не сглаживает результаты между кадрами; для видео/камеры документация предлагает `STREAM_MODE` (режим по умолчанию), но он не подходит для независимых одиночных снимков.
- Входные данные и буфер: `getFloat()` продвигает position; без `rewind()` повторное чтение даст неверный результат/исключение. Учитывайте `ByteOrder.nativeOrder()`, не копируйте сырые байты как big-endian float без смены порядка.
- Размер маски при raw-режиме — размер выхода модели, а не исходного изображения; не индексируйте её координатами исходного bitmap без масштабирования.

Источники раздела: [Selfie segmentation — Android](https://developers.google.com/ml-kit/vision/selfie-segmentation/android), [Selfie segmentation — обзор](https://developers.google.com/ml-kit/vision/selfie-segmentation), [SegmentationMask reference](https://developers.google.com/android/reference/com/google/mlkit/vision/segmentation/SegmentationMask), [Segmenter reference](https://developers.google.com/android/reference/com/google/mlkit/vision/segmentation/Segmenter), официальный пример [SegmenterProcessor.java](https://github.com/googlesamples/mlkit/blob/master/android/vision-quickstart/app/src/main/java/com/google/mlkit/vision/demo/java/segmenter/SegmenterProcessor.java) и [SegmentationGraphic.java](https://github.com/googlesamples/mlkit/blob/master/android/vision-quickstart/app/src/main/java/com/google/mlkit/vision/demo/java/segmenter/SegmentationGraphic.java).

---

## 2. ML Kit Text Recognition v2: Latin есть, кириллицы нет

### 2.1. Точные bundled-зависимости

Официальная таблица Android для bundled-моделей и живые метаданные Google Maven дают на 2026-12-28:

| Скрипт | Координаты bundled | Версия | Статус |
| --- | --- | --- | --- |
| Latin | `com.google.mlkit:text-recognition` | **16.0.1** | Stable |
| Chinese | `com.google.mlkit:text-recognition-chinese` | 16.0.1 | Stable |
| Devanagari | `com.google.mlkit:text-recognition-devanagari` | 16.0.1 | Stable |
| Japanese | `com.google.mlkit:text-recognition-japanese` | 16.0.1 | Stable |
| Korean | `com.google.mlkit:text-recognition-korean` | 16.0.1 | Stable |
| Cyrillic | **не опубликован** | — | — |

Для латиницы:

```kotlin
implementation("com.google.mlkit:text-recognition:16.0.1")
```

`maven-metadata.xml` для `com.google.mlkit:text-recognition` отдаёт `latest=16.0.1`, `release=16.0.1`, `lastUpdated=20240807012204`. Официальные release notes в актуальной таблице также указывают `16.0.1` (bundled), дата обновления `08/07/2024`. Более новой стабильной или beta-версии для bundled Latin на проверенную дату нет.

Для сравнения: unbundled Latin через Google Play services — `com.google.android.gms:play-services-mlkit-text-recognition:19.0.2` (по release notes обновлён 2026-10-26, модель скачивается динамически). Это **не bundled** и не кириллица; для задачи с bundled-моделью используйте только `com.google.mlkit:text-recognition:16.0.1`.

### 2.2. Почему кириллицы нет: проверки и доказательства

1. **Официальный обзор Text Recognition v2** перечисляет только Latin, Chinese, Devanagari, Japanese и Korean.
2. **Официальная Android-страница**: таблица библиотек содержит только пять семейств `text-recognition*` выше; в разделе создания распознавателя перечислены только `TextRecognizerOptions.DEFAULT_OPTIONS` (Latin), `ChineseTextRecognizerOptions`, `DevanagariTextRecognizerOptions`, `JapaneseTextRecognizerOptions`, `KoreanTextRecognizerOptions`. Ни `CyrillicTextRecognizerOptions`, ни `text-recognition-cyrillic` в публичном Android API нет.
3. **Официальный список поддерживаемых языков**: русского, украинского, белорусского, болгарского, сербского (кириллица), казахского (кириллица) и т. п. нет среди Supported/Experimental. В разделе Mapped есть только экзотические исключения — например, осетинский (`os`) и туркменский (`tk`) с пометкой «Cyrillic script model». Эта пометка противоречит отсутствию публичного артефакта/опции в Android-документации и Google Maven; **практически на неё нельзя опираться**, тем более для русского языка.
4. **Живой `group-index.xml` Google Maven** для `com.google.mlkit` содержит `text-recognition`, `text-recognition-bundled-common`, `-chinese`, `-devanagari`, `-japanese`, `-korean`, но **не содержит** `text-recognition-cyrillic` или иного cyrillic-артефакта. Аналогично `group-index.xml` для `com.google.android.gms` не содержит `play-services-mlkit-text-recognition-cyrillic`.
5. Прямые запросы `maven-metadata.xml` для `com.google.mlkit:text-recognition-cyrillic` и `com.google.android.gms:play-services-mlkit-text-recognition-cyrillic` возвращают **HTTP 404**.

Открытый запрос на поддержку кириллицы в официальном репозитории примеров: [googlesamples/mlkit issue #801](https://github.com/googlesamples/mlkit/issues/801) (открыт в 2024 году; в комментариях вплоть до сентября 2026 просят обновления, публичного решения нет).

**Вывод:** `text-recognition-cyrillic` выдумывать нельзя; `TextRecognizerOptions.DEFAULT_OPTIONS` — это Latin-модель, не Cyrillic. Она может случайно «угадать» отдельные визуально похожие кириллические буквы, но Google не заявляет поддержку и качество русского текста; для МОТИВ 2.0 это нельзя считать работающим OCR. Для печатного русского текста нужен другой on-device движок (например, Tesseract с `rus` traineddata) либо облачный OCR; для распознавания латиницы/цифр можно использовать ML Kit v2 `16.0.1`. Не путать с ML Kit Digital Ink Recognition: он про рукописный ввод пером/пальцем, а не про OCR печатного текста с фотографии.

### 2.3. Классы и рабочий фрагмент для Latin

Пакеты:

- `com.google.mlkit.vision.text.TextRecognition`
- `com.google.mlkit.vision.text.TextRecognizer`
- `com.google.mlkit.vision.text.Text` — результат
- `com.google.mlkit.vision.text.latin.TextRecognizerOptions` — **именно `.latin` для bundled Latin**
- `com.google.mlkit.vision.common.InputImage`
- `com.google.android.gms.tasks.Tasks`

Структура результата: `Text.text` — весь распознанный текст; `Text.textBlocks` → блоки; `block.lines` → строки; `line.elements` → элементы (слова); у элементов есть `.text`, координаты и т. п. Также доступны `line.boundingBox`, `element.boundingBox`, `recognizedLanguage` — это может пригодиться для наложения областей, но для базового сценария достаточно текста.

```kotlin
import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Только ЛАТИНСКИЙ печатный текст; для русского/украинского этот движок не подходит.
suspend fun recognizeLatin(bitmap: Bitmap): com.google.mlkit.vision.text.Text =
    withContext(Dispatchers.IO) {
        val recognizer: TextRecognizer =
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result: com.google.mlkit.vision.text.Text =
                Tasks.await(recognizer.process(image))
            result
        } finally {
            recognizer.close()
        }
    }

fun formatRecognizedText(result: com.google.mlkit.vision.text.Text): String = buildString {
    appendLine("Весь текст: ${result.text}")
    for (block in result.textBlocks) {
        for (line in block.lines) {
            appendLine("line: ${line.text}")
            for (element in line.elements) {
                appendLine("  element: ${element.text}")
            }
        }
    }
}
```

Примечания:

- `TextRecognizerOptions.DEFAULT_OPTIONS` и `Builder().build()` из пакета `...text.latin` используются в официальных примерах Google; импорт `...text.latin.TextRecognizerOptions` подтверждён в [StillImageActivity.kt](https://github.com/googlesamples/mlkit/blob/master/android/vision-quickstart/app/src/main/java/com/google/mlkit/vision/demo/kotlin/StillImageActivity.kt).
- `Tasks.await` блокирующий, поэтому вызов в `Dispatchers.IO`; `recognizer.close()` освобождает ресурсы. Как и для сегментации, в приложении распознаватель лучше переиспользовать, а не создавать на каждый кадр.
- `result.textBlocks`, `line.text`, `line.elements`, `element.text` — публичные Kotlin-свойства над геттерами ML Kit; это обычный traversal из официальной документации/примеров. Вспомогательная функция форматирования и корутинная обёртка — наш код, не проверялись компилятором в проекте.
- Для кириллицы **валидного фрагмента с `TextRecognition` не существует**: нет соответствующей options-фабрики. Не подменяйте её Latin-опцией и не обещайте пользователю распознавание русского.

Источники раздела: [Text recognition v2 — обзор](https://developers.google.com/ml-kit/vision/text-recognition/v2), [Text recognition v2 — Android](https://developers.google.com/ml-kit/vision/text-recognition/v2/android), [Supported languages](https://developers.google.com/ml-kit/vision/text-recognition/v2/languages), [ML Kit release notes](https://developers.google.com/ml-kit/release-notes), официальный пример [TextRecognitionProcessor.kt](https://github.com/googlesamples/mlkit/blob/master/android/vision-quickstart/app/src/main/java/com/google/mlkit/vision/demo/kotlin/textdetector/TextRecognitionProcessor.kt), [google maven metadata Latin](https://dl.google.com/dl/android/maven2/com/google/mlkit/text-recognition/maven-metadata.xml), [google maven group-index для com.google.mlkit](https://dl.google.com/dl/android/maven2/com/google/mlkit/group-index.xml).

---

## 3. Subject Segmentation для людей, питомцев и объектов

### 3.1. Существует, но только Beta и только unbundled

Официальная Android-страница ML Kit «Subject segmentation» описывает отдельный API со следующими условиями:

- зависимость:
  ```kotlin
  implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
  ```
- **только unbundled**: библиотека и модель динамически скачиваются через Google Play services; в приложении — небольшой клиент, по документации прирост около 200 KB, но перед первым использованием возможна загрузка модели;
- **`minSdkVersion` 24+** (в отличие от Selfie — 23+);
- статус **Beta**, без SLA/deprecation-политики;
- метаданные Google Maven: единственная версия `16.0.0-beta1`, `lastUpdated=20231106183427`; актуальная таблица release notes также показывает `16.0.0-beta1` без обновлений. Более новой или stable-версии нет;
- официального bundled-артефакта `com.google.mlkit:subject-segmentation` в документации и `group-index` нет — не путать с Selfie.

По документации, модель можно попросить скачать заранее после установки приложения:

```xml
<meta-data
    android:name="com.google.mlkit.vision.DEPENDENCIES"
    android:value="subject_segment" />
```

Либо явно запросить загрузку через `ModuleInstallClient` из Google Play services. Без этого модель скачается при первом запуске сегментации; запросы до окончания загрузки не дают результата.

### 3.2. Что умеет и чем отличается от Selfie

- Выделяет **самые заметные субъекты переднего плана**: людей, питомцев и объекты; это заявлено официально, в отличие от Selfie, ориентированного на людей.
- Поддерживает **несколько субъектов**: можно получить общую маску переднего плана и отдельные маски/bitmap для каждого найденного субъекта. Если два субъекта тесно соприкасаются, они могут считаться одним.
- Каждое значение маски — float в `[0.0, 1.0]`, ближе к `1.0` — выше уверенность, что это субъект. Есть готовые `getForegroundConfidenceMask()`, `getForegroundBitmap()` и данные по отдельным субъектам (см. официальную страницу Android).
- Всё обрабатывается **на устройстве**; после загрузки модели интернет для инференса не нужен. Но доступность/загрузка модели зависит от Google Play services.
- Ориентир latency: в среднем около **200 ms на Pixel 7 Pro**. API поддерживает **только статические изображения**.
- В официальном примере [SubjectSegmenterProcessor.java](https://github.com/googlesamples/mlkit/blob/master/android/vision-quickstart/app/src/main/java/com/google/mlkit/vision/demo/java/subjectsegmenter/SubjectSegmenterProcessor.java) видны классы `com.google.mlkit.vision.segmentation.subject.SubjectSegmentation`, `SubjectSegmenter`, `SubjectSegmenterOptions`, `SubjectSegmentationResult`, `Subject`.

### 3.3. Что выбрать для фонов не-людей

- **Если МОТИВ 2.0 делает портретные фоны/замену фона только для людей** — берите Selfie Segmentation: bundled, `minSdk 23`, не зависит от Play services, проще в интеграции. Для не-людей его не позиционируйте.
- **Если нужен именно автоматический foreground для товаров, еды, животных, предметов** — Selfie Segmentation не подходящий инструмент. Официальный ML Kit-кандидат — Subject Segmentation Beta. Его стоит брать, если продукт готов к `minSdk 24`, Google Play services, динамической загрузке модели, Beta-статусу и только статическим изображениям. Для офлайн-сценария «модель доступна с первой секунды без Play services» официального bundled-варианта Subject Segmentation нет: тогда нужно либо ограничить сценарий людьми, либо использовать стороннюю локальную модель сегментации.
- Компромисс для MVP: Selfie — для портретов; для остальных категорий — либо явный выбор пользователем/ручная обрезка, либо Subject Segmentation как отдельный Beta-путь с проверкой доступности модели на устройстве.

Источники раздела: [Subject segmentation — обзор](https://developers.google.com/ml-kit/vision/subject-segmentation), [Subject segmentation — Android](https://developers.google.com/ml-kit/vision/subject-segmentation/android), [metadata GMS Subject Segmentation](https://dl.google.com/dl/android/maven2/com/google/android/gms/play-services-mlkit-subject-segmentation/maven-metadata.xml), [ML Kit release notes](https://developers.google.com/ml-kit/release-notes).

---

## 4. Проверка доступности версий в Google Maven (снимок на 2026-12-28)

| Артефакт | `latest` / `release` в metadata | Версии в metadata | `lastUpdated` | Вывод |
| --- | --- | --- | --- | --- |
| `com.google.mlkit:segmentation-selfie` | `16.0.0-beta6` | `16.0.0-beta1`…`beta6` | `20240807012204` | Только beta6, stable/newer нет |
| `com.google.mlkit:text-recognition` | `16.0.1` | beta1…beta6, `16.0.0`, `16.0.1` | `20240807012204` | Stable 16.0.1 доступен |
| `com.google.mlkit:text-recognition-cyrillic` | 404 | — | — | Не существует |
| `com.google.android.gms:play-services-mlkit-text-recognition-cyrillic` | 404 | — | — | Не существует |
| `com.google.android.gms:play-services-mlkit-subject-segmentation` | `16.0.0-beta1` | только `16.0.0-beta1` | `20231106183427` | Beta, других версий нет |

Дополнительно официальные release notes (страница обновлена в декабре 2026) в таблице последних Android-версий подтверждают: `segmentation-selfie 16.0.0-beta6`, `text-recognition 16.0.1`, `play-services-mlkit-subject-segmentation 16.0.0-beta1`; для unbundled OCR обновлён только GMS-артефакт Latin `19.0.2`, кириллических модулей там также нет. Это косвенно и прямо подтверждает доступность координат выше; сами артефакты в рамках этого исследования не скачивались и Gradle-сборка не запускалась.

## Итог для МОТИВ 2.0

1. **Selfie Segmentation:** фиксировать `com.google.mlkit:segmentation-selfie:16.0.0-beta6`; использовать `SINGLE_IMAGE_MODE`; результат читать из `ByteBuffer` через `getFloat()`; помнить про native byte order, row-major и `rewind()`. Маска — уверенность «человек», не готовый bitmap. Стабильной версии не ждать: её нет уже после августа 2024.
2. **OCR:** для Latin/цифр — `com.google.mlkit:text-recognition:16.0.1`. Для печатной кириллицы ML Kit Text Recognition v2 не решение; требование «распознавать русский печатный текст через ML Kit» невыполнимо на официальном API. Решение по альтернативному OCR-движку нужно принимать отдельно.
3. **Фон не-людей:** Selfie не подходит; официально есть Subject Segmentation Beta `com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1`, но только unbundled через Play services, API 24+, статические изображения. Для строго bundled/простого сценария — ограничиться портретами людей или сторонней моделью.

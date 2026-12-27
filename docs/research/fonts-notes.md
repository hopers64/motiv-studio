# Открытые шрифты с кириллицей для МОТИВ 2.0

> Проверено 2026-12-28. Источник — официальный репозиторий [`google/fonts`](https://github.com/google/fonts), ветка `main`, каталог `ofl/`. Пять TTF-файлов сохранены без изменений в `android/app/src/main/res/font/`; других файлов в этом каталоге нет. Суммарный объём — **1 795 800 байт** (1 753,7 КиБ ≈ 1,71 МиБ). Все пять шрифтов приняты, пропусков нет.

## Сводная таблица

| Семейство | Файл в `res/font` | Официальный raw URL | Размер | Лицензия | Подтверждение кириллицы |
|---|---|---|---|---|---|
| Unbounded (variable) | `unbounded.ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/unbounded/Unbounded%5Bwght%5D.ttf> | 778 272 Б (760,0 КиБ) | [SIL OFL 1.1](https://openfontlicense.org) | Да: русский 66/66, 98 знаков в U+0400–U+04FF, `subsets: cyrillic` |
| Onest (variable) | `onest.ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/onest/Onest%5Bwght%5D.ttf> | 193 056 Б (188,5 КиБ) | [SIL OFL 1.1](https://openfontlicense.org) | Да: русский 66/66, 162 знака в U+0400–U+04FF, `subsets: cyrillic` |
| Manrope (variable) | `manrope.ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/manrope/Manrope%5Bwght%5D.ttf> | 164 700 Б (160,8 КиБ) | [SIL OFL 1.1](https://openfontlicense.org) | Да: русский 66/66, 104 знака в U+0400–U+04FF, `subsets: cyrillic` |
| Playfair Display (variable, upright) | `playfair_display.ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/playfairdisplay/PlayfairDisplay%5Bwght%5D.ttf> | 300 724 Б (293,7 КиБ) | [SIL OFL 1.1](https://openfontlicense.org) | Да: русский 66/66, 122 знака в U+0400–U+04FF, `subsets: cyrillic` |
| PT Serif (static Regular; выбрана вместо Cormorant) | `pt_serif.ttf` | <https://raw.githubusercontent.com/google/fonts/main/ofl/ptserif/PT_Serif-Web-Regular.ttf> | 359 048 Б (350,6 КиБ) | [SIL OFL 1.1](https://openfontlicense.org) | Да: русский 66/66, 210 знаков в U+0400–U+04FF, `subsets: cyrillic` |

Квадратные скобки в именах исходных файлов (`Unbounded[wght].ttf` и т. п.) в URL закодированы как `%5B` и `%5D`. Локальные имена — только строчные латинские буквы и `_`, как требует Android.

## 1. Что и как проверено

- **Происхождение.** Список файлов, размеры, `download_url` и blob SHA получены через GitHub Contents API для каталогов `ofl/unbounded`, `ofl/onest`, `ofl/manrope`, `ofl/playfairdisplay`, `ofl/ptserif`. Скачивание — `curl.exe --fail --location` с `raw.githubusercontent.com`.
- **Настоящий TTF, а не HTML.** У всех пяти файлов первые четыре байта — `00 01 00 00` (TrueType sfnt). Размер каждого больше 20 КБ и точно совпадает с размером из GitHub API.
- **Байты не изменены.** Перед сохранением никакой конвертации не было. Git blob SHA-1 каждого локального файла совпал с `sha` из GitHub Contents API (см. контрольные суммы ниже).
- **Разбор fontTools 4.69.1** (официальный пакет с PyPI, установлен во временный каталог вне проекта): прочитаны таблицы `name`, `cmap`, `fvar`, `gvar`, `glyf`, `hmtx`, `OS/2`. У всех файлов `OS/2.fsType = 0` — ограничения на встраивание не заданы.
- **Кириллица подтверждена дважды.**
  1. В `METADATA.pb` каждого семейства есть `subsets: "cyrillic"`; у всех, кроме Playfair Display, также `cyrillic-ext`.
  2. В `cmap` каждого TTF найдены все 33 заглавные и 33 строчные буквы русского алфавита, включая `Ё` (U+0401) и `ё` (U+0451), — 66 из 66. У всех найденных кириллических глифов ненулевой advance width и непустой контур (проверено по `hmtx`/`glyf`).
- **Не только наличие, но и состав.** Число знаков в блоке U+0400–U+04FF и покрытие расширенного набора из 26 букв и символов приведены ниже. Наличие глифа в `cmap` не означает, что шрифт покрывает все языки на кириллице: у Unbounded и Manrope нет части казахских букв.

### Контрольные суммы

| Файл | Байт | SHA-256 | Git blob SHA-1 (= `sha` в GitHub API) |
|---|---:|---|---|
| `unbounded.ttf` | 778 272 | `323b511be380c8d474ef030686b71aedde501f8d9cd46da558b7c40454372c3f` | `e3c064ddfa3acdd3af2e0f06cd2f2288cc4fcae3` |
| `onest.ttf` | 193 056 | `966c5c29b4755da84b6854d5c21dd4eaa2420225d0e9874de602de176d4a9f31` | `477cb31027450d80e486a53119641bf87dde3d4c` |
| `manrope.ttf` | 164 700 | `3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6` | `75274da58537d6123b14f2cd0c355ad4681fc2b3` |
| `playfair_display.ttf` | 300 724 | `c40f2293766a503bc70cce9e512ef844a4ccb7cbcde792fe2ea31d191917d8d6` | `7a09eb71f10622fd083134ac9ed46f59b21bee18` |
| `pt_serif.ttf` | 359 048 | `a4951fade06ff8f09b7673aa81ffb65a8cd409e24d3289a6dc670bc4dda2557a` | `5310691a999658437d6db608b9447d606598753e` |

Ссылки ведут на ветку `main`, поэтому со временем файлы по ним могут обновиться. Для воспроизводимой сборки сверяйтесь с SHA-256 или blob SHA выше.

## 2. Формат, оси и начертания

| Файл | Формат | Ось `wght`: min / default / max | Именованные инстансы `wght` | Версия (name ID 5) |
|---|---|---|---|---|
| `unbounded.ttf` | вариативный TrueType (`fvar` + `gvar` + `glyf`) | 200 / 400 / 900 | ExtraLight 200, Light 300, Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800, Black 900 | 1.701 |
| `onest.ttf` | вариативный TrueType | 100 / 400 / 900 | Thin 100, ExtraLight 200, Light 300, Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800, Black 900 | 2.001 |
| `manrope.ttf` | вариативный TrueType | 200 / **200** / 800 | ExtraLight 200, Light 300, Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800 | 4.505 |
| `playfair_display.ttf` | вариативный TrueType, только upright | 400 / 400 / 900 | Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800, Black 900 | 1.203 |
| `pt_serif.ttf` | статический TrueType, `fvar` отсутствует | — (`usWeightClass = 400`) | только Regular 400 | 1.000W OFL |

Важно: **у Manrope экземпляр по умолчанию — ExtraLight (200)**, а не Regular. У Unbounded, Onest и Playfair Display по умолчанию 400. Ни у одного из четырёх вариативных файлов нет осей `ital`, `slnt`, `wdth` или `opsz` — только `wght`. Курсивного Playfair Display в комплекте нет: в google/fonts это отдельный файл `PlayfairDisplay-Italic[wght].ttf`, он не скачивался.

## 3. Покрытие кириллицы и символов

| Файл | Знаков в блоке U+0400–U+04FF | Русский алфавит (33 заглавные + 33 строчные) | Расширенная кириллица: 26 проверенных символов | Символы `« » „ “ ” – — … № ₽ ° © ® ™` |
|---|---:|---|---|---|
| `unbounded.ttf` | 98 | 66 / 66, включая Ё и ё | 10 / 26. Нет: `Ә ә Ғ ғ Қ қ Ң ң Ө ө Ұ ұ Ү ү Һ һ` | все 16 есть |
| `onest.ttf` | 162 | 66 / 66, включая Ё и ё | 26 / 26 | все 16 есть |
| `manrope.ttf` | 104 | 66 / 66, включая Ё и ё | 16 / 26. Нет: `Ә ә Ғ ғ Қ қ Ң ң Ұ ұ` | все 16 есть |
| `playfair_display.ttf` | 122 | 66 / 66, включая Ё и ё | 26 / 26 | все, кроме `₽` (U+20BD) |
| `pt_serif.ttf` | 210 | 66 / 66, включая Ё и ё | 26 / 26 | все 16 есть |

Расширенный набор из 26 символов: `Ә ә Ғ ғ Қ қ Ң ң Ө ө Ұ ұ Ү ү Һ һ І і Є є Ї ї Ј ј Ў ў`. Это не полный перечень всех языковых расширений, а контрольная выборка: казахские и поволжско-татарские буквы, украинские/белорусские/сербские/узбекские знаки. Практический вывод: **русский текст полностью поддерживают все пять шрифтов**; для казахских букв `Ә`, `Қ` и т. п. в Unbounded или Manrope будет системный fallback (или пропуск), лучше брать Onest, Playfair Display или PT Serif. В Playfair Display нет знака рубля — для цен в этом шрифте он также уйдёт в fallback.

## 4. Лицензии

Все пять файлов распространяются по **SIL Open Font License 1.1** (`license: "OFL"` в `METADATA.pb`; в таблице `name` каждого TTF есть уведомление о SIL OFL 1.1; рядом с исходниками в google/fonts лежит `OFL.txt`). Полный текст лицензии в эти заметки не копируется — ниже ссылки на оригинальные `OFL.txt` и уведомления об авторских правах из них.

| Семейство | Уведомление об авторских правах (из `OFL.txt`) | Оригинальный `OFL.txt` |
|---|---|---|
| Unbounded | Copyright 2022 The Unbounded Project Authors (https://github.com/googlefonts/unbounded) | <https://raw.githubusercontent.com/google/fonts/main/ofl/unbounded/OFL.txt> |
| Onest | Copyright 2021 The Onest Project Authors (https://github.com/googlefonts/onest) | <https://raw.githubusercontent.com/google/fonts/main/ofl/onest/OFL.txt> |
| Manrope | Copyright 2018 The Manrope Project Authors (https://github.com/googlefonts/manrope) | <https://raw.githubusercontent.com/google/fonts/main/ofl/manrope/OFL.txt> |
| Playfair Display | Copyright 2017 The Playfair Display Project Authors (https://github.com/clauseggers/Playfair-Display), with Reserved Font Name "Playfair Display" | <https://raw.githubusercontent.com/google/fonts/main/ofl/playfairdisplay/OFL.txt> |
| PT Serif | Copyright (c) 2010, ParaType Ltd. (http://www.paratype.com/public), with Reserved Font Names "PT Sans", "PT Serif" and "ParaType". | <https://raw.githubusercontent.com/google/fonts/main/ofl/ptserif/OFL.txt> |

Что это означает для приложения:

- Шрифты можно бесплатно использовать, встраивать в APK и распространять вместе с приложением, в том числе в коммерческом продукте.
- Продавать сами шрифты отдельно нельзя; при распространении нужно приложить уведомление об авторских правах и текст OFL 1.1. Полный текст лицензии стоит добавить в экран юридических документов/лицензий приложения (канонический текст: <https://openfontlicense.org>). В этих заметках — ссылки и copyright, а не полный текст.
- У Playfair Display и PT Serif есть Reserved Font Names. Исходные байты не менялись, поэтому ограничение для модифицированных версий сейчас не затрагивается; при подмножествовании, конвертации или иной модификации нельзя сохранять зарезервированные имена без разрешения правообладателя. Переименование файла ресурса Android само по себе шрифт не модифицирует и внутренние имена не меняет.
- Для производных версий и при распространении рекомендуется сохранять `OFL.txt` и не менять встроенные name-записи без необходимости.

## 5. Как подключать в Compose

В проекте Compose BOM `2024.12.01` (это `androidx.compose.ui:ui-text` 1.7.6), `minSdk = 26`, `compileSdk = 36`. Файлы лежат прямо в `android/app/src/main/res/font/`; имя ресурса — имя файла без расширения:

- `unbounded.ttf` → `R.font.unbounded`
- `onest.ttf` → `R.font.onest`
- `manrope.ttf` → `R.font.manrope`
- `playfair_display.ttf` → `R.font.playfair_display`
- `pt_serif.ttf` → `R.font.pt_serif`

### Вариативные шрифты: явно задаём ось `wght`

```kotlin
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

@OptIn(ExperimentalTextApi::class)
private fun variableFace(resId: Int, weight: Int): Font = Font(
    resId = resId,
    weight = FontWeight(weight), // вес, под которым грань регистрируется в FontFamily
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight), // реальное значение оси wght в TTF
    ),
)

val Onest = FontFamily(
    variableFace(R.font.onest, 400),
    variableFace(R.font.onest, 500),
    variableFace(R.font.onest, 600),
    variableFace(R.font.onest, 700),
)

val Unbounded = FontFamily(
    variableFace(R.font.unbounded, 500),
    variableFace(R.font.unbounded, 600),
    variableFace(R.font.unbounded, 700),
)

val Manrope = FontFamily(
    variableFace(R.font.manrope, 400),
    variableFace(R.font.manrope, 500),
    variableFace(R.font.manrope, 600),
    variableFace(R.font.manrope, 700),
    variableFace(R.font.manrope, 800),
)

val PlayfairDisplay = FontFamily(
    variableFace(R.font.playfair_display, 400),
    variableFace(R.font.playfair_display, 600),
    variableFace(R.font.playfair_display, 700),
    variableFace(R.font.playfair_display, 900),
)
```

Если нужна одна грань, а не семейство:

```kotlin
@OptIn(ExperimentalTextApi::class)
val OnestSemiBold = Font(
    resId = R.font.onest,
    weight = FontWeight.SemiBold,
    variationSettings = FontVariation.Settings(FontVariation.weight(600)),
)
```

Использование в `Text`/`TextStyle`/`Typography`:

```kotlin
Text(
    text = "МОТИВ 2.0",
    fontFamily = Unbounded,
    fontWeight = FontWeight.Bold, // выберет грань 700 с wght = 700
    fontSize = 32.sp,
)

Text(
    text = "Привет, мир!",
    fontFamily = Onest,
    fontWeight = FontWeight.Normal, // грань 400
)
```

`fontWeight` у `Text`/`TextStyle` выбирает подходящую грань из `FontFamily` по значению `weight`, указанному при создании `Font`. Поэтому в `variableFace` оба числа должны совпадать (или хотя бы находиться в пределах оси файла).

### Статический PT Serif

```kotlin
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

val PtSerif = FontFamily(
    Font(R.font.pt_serif, weight = FontWeight.Normal), // Regular 400, статический файл
)
```

Для статического файла `FontVariation` не нужен. В комплекте только Regular, поэтому `FontWeight.Bold`/`FontStyle.Italic` могут быть синтезированы платформой (fake bold/oblique), а не взяты из отдельного начертания.

## 6. Предупреждения о variable font weights на Android

1. **`weight` в `Font(...)` сам по себе не двигает ось `wght` в Compose 1.7.6.** В `androidx.compose.ui:ui-text-android:1.7.6` обычная (не experimental) перегрузка `Font(resId, weight, style, loadingStrategy = Blocking)` создаёт `ResourceFont` с пустым `FontVariation.Settings()`. Поэтому запись вида `Font(R.font.onest, weight = FontWeight.SemiBold)` без `variationSettings` не даст настоящий SemiBold из вариативного файла: будет использован экземпляр по умолчанию (у Onest — Regular 400; у Manrope — ExtraLight 200), а при несовпадении запрошенного веса платформа может добавить синтетическое утолщение. Рабочий способ — experimental-перегрузка с `variationSettings = FontVariation.Settings(FontVariation.weight(...))` и `@OptIn(ExperimentalTextApi::class)`, как в примере выше. Официальная документация Compose также показывает переменные шрифты именно через `FontVariation.Settings` («Use variable fonts»: <https://developer.android.com/develop/ui/compose/text/fonts#use-variable-fonts>). Поведение проверено по исходникам `Font.kt`/`AndroidFontLoader.android.kt` версии 1.7.6; в других версиях Compose его стоит перепроверить.
2. **Manrope по умолчанию тонкий.** Его экземпляр по умолчанию и `usWeightClass` — ExtraLight 200. Если не передать `FontVariation.weight(...)`, пользователь увидит очень тонкое начертание. Для обычного текста и текстовых слоёв задавайте 400–700 явно; диапазон файла — 200–800, значения вне диапазона не стоит использовать.
3. **Диапазоны `wght`:** Unbounded 200–900, Onest 100–900, Manrope 200–800, Playfair Display 400–900. Не запрашивайте вес вне диапазона (например, Unbounded 100 или Manrope 900): движок может ограничить значение или повести себя иначе; для гарантированного результата держитесь диапазона и согласуйте `FontWeight` с `variationSettings`.
4. **Только ось `wght`.** Ни у одного из четырёх вариативных файлов нет `ital`/`slnt`/`wdth`/`opsz`. Настоящего курсива в комплекте нет (в том числе для Playfair Display); `FontStyle.Italic` даст синтетический наклон. Если понадобится настоящий курсив, нужно отдельно добавить оригинальные italic-файлы и согласовать их Android-имена ресурсов.
5. **PT Serif в комплекте только Regular 400** — статический файл без `fvar`. Bold/Italic могут синтезироваться платформой. Для настоящего жирного нужен отдельный `PT_Serif-Web-Bold.ttf` (в текущем разрешённом списке имён его нет).
6. **Версия Android.** Переменные шрифты поддерживаются на Android 8.0 (API 26) и новее; официальная документация Compose предупреждает, что на более старых версиях они не работают. В проекте `minSdk = 26`, так что все устройства поддерживают оси. Если `minSdk` когда-либо снизят, понадобится статический fallback.
7. **`ExperimentalTextApi`.** Перегрузка `Font(..., variationSettings)` помечена `@ExperimentalTextApi` в 1.7.6; аннотация `@OptIn(ExperimentalTextApi::class)` нужна в месте её использования. При обновлении Compose BOM проверьте сигнатуры API.
8. **Покрытие не «всё сразу».** Русский алфавит полный у всех, но у Unbounded и Manrope отсутствует часть казахских букв, а у Playfair Display нет `₽`. Для строк с такими символами выбирайте Onest/PT Serif/Playfair Display либо учитывайте возможный fallback другим шрифтом.
9. **Объём.** Пять файлов занимают 1 795 800 байт исходно (≈1,71 МиБ); самый тяжёлый — Unbounded (760,0 КиБ). Один вариативный файл заменяет несколько статических начертаний, но вес APK всё равно вырастет — при необходимости можно позже сократить набор используемых осей/сабсетов, помня про OFL и Reserved Font Names.

## 7. Роли в интерфейсе и текстовых слоях

| Роль | Семейство | Рабочие веса |
|---|---|---|
| Заголовки, логотип, дисплейные надписи | Unbounded | 500–700 из диапазона 200–900 |
| Интерфейс, основной текст, подписи | Onest | 400–600 из диапазона 100–900 |
| Текстовые слои фото: современный гротеск | Manrope | 400–800, вес задавать явно (default 200) |
| Текстовые слои фото: контрастная антиква | Playfair Display | 400–900, только прямое начертание; нет `₽` |
| Текстовые слои фото: спокойная читаемая антиква | PT Serif | Regular 400; без настоящего bold/italic |

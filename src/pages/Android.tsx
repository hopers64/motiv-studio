import { Link } from 'react-router-dom';
import { Reveal } from '../components/Reveal';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';
import { assetUrl } from '../lib/utils';

const ANDROID_FEATURES = [
  { icon: 'smartphone-bold-duotone', title: 'Быстрый старт', text: 'Один экран для главного: выбрать фото, продолжить проект или открыть подсказку. Без бесконечных онбордингов.' },
  { icon: 'gallery-add-bold-duotone', title: 'Импорт из галереи', text: 'Системный выбор фото Android — приложению не нужен доступ ко всей галерее.' },
  { icon: 'magic-stick-3-bold-duotone', title: 'Редактор в кармане', text: 'Пресеты света, ручные ползунки, титры, кадрирование и сохранение результата в галерею.' },
  { icon: 'shield-check-bold-duotone', title: 'Приватность', text: 'Фото обрабатывается на устройстве. Разрешения запрашиваются только в момент сохранения.' },
  { icon: 'palette-bold-duotone', title: 'Material 3 Expressive', text: 'Spring-анимации, крупные акценты и спокойная светлая тема в характере веб-версии.' },
  { icon: 'programming-bold-duotone', title: 'Kotlin и Compose', text: 'Односторонний поток состояния, ViewModel, корутины. Готово к развитию до видео и облачной синхронизации.' }
];

export default function Android() {
  useSeo({
    title: 'Android-приложение',
    description: 'МОТИВ для Android: нативное приложение на Kotlin и Jetpack Compose. Редактор фото, импорт из галереи и сохранение результата. Скачайте тестовый APK.',
    path: '/android'
  });
  return (
    <div className="page android-page">
      <section className="container android-hero">
        <div className="android-hero__copy">
          <p className="eyebrow">Android-приложение</p>
          <h1 className="display page-hero__title">МОТИВ в кармане.</h1>
          <p className="lead">Тот же спокойный характер и те же инструменты — теперь нативно для Android. Kotlin, Jetpack Compose и Material 3 Expressive: быстро, отзывчиво и без лишнего шума.</p>
          <div className="android-hero__actions">
            <a href={assetUrl('downloads/motiv-android.apk')} className="btn btn--primary btn--lg" download>
              <Icon name="download-minimalistic-bold-duotone" size={22} />
              Скачать APK
            </a>
            <a href="https://github.com/hopers64/motiv-studio/tree/main/android" target="_blank" rel="noreferrer" className="btn btn--outline btn--lg">
              <Icon name="programming-bold-duotone" size={22} />
              Исходный код
            </a>
          </div>
          <p className="android-hero__note"><Icon name="info-circle-bold-duotone" size={18} /> Тестовая debug-сборка для Android 8.0+. Для установки разрешите установку из неизвестного источника. Это не публикация в Google Play.</p>
          <dl className="android-stats">
            <div><dt>Платформа</dt><dd>Android 8.0+</dd></div>
            <div><dt>Стек</dt><dd>Kotlin · Compose</dd></div>
            <div><dt>Сборка</dt><dd>v0.1 · debug APK</dd></div>
          </dl>
        </div>
        <Reveal className="android-hero__visual">
          <div className="phone-aura" aria-hidden="true" />
          <div className="phone" role="img" aria-label="Концепт экрана редактора Android-приложения МОТИВ: фото в тёплом пресете, панель инструментов и кнопка экспорта">
            <div className="phone__screen">
              <div className="phone__status"><span>9:41</span><span className="phone__status-icons"><i /><i /><i /></span></div>
              <div className="phone__top">
                <span className="phone__brand">
                  <svg width="24" height="24" viewBox="0 0 40 40" aria-hidden="true"><rect width="40" height="40" rx="12" fill="#2f49f5" /><path d="M20 5.5c1.9 8.2 4.6 11.5 14 14.5-9.4 3-12.1 6.3-14 14.5-1.9-8.2-4.6-11.5-14-14.5 9.4-3 12.1-6.3 14-14.5Z" fill="#f3f4ee" /><circle cx="31.2" cy="8.8" r="3.3" fill="#ff6a3d" /></svg>
                  мотив
                </span>
                <span className="phone__avatar" aria-hidden="true"><Icon name="folder-with-files-bold-duotone" size={19} /></span>
              </div>
              <div className="phone__title">
                <div><small>Добрый вечер</small><strong>Что создадим?</strong></div>
              </div>
              <div className="phone__modes">
                <div className="phone__mode phone__mode--active"><Icon name="camera-bold-duotone" size={21} /><span>Фото</span></div>
                <div className="phone__mode"><Icon name="videocamera-bold-duotone" size={21} /><span>Видео</span></div>
              </div>
              <div className="phone__canvas">
                <img src={assetUrl('media/portrait-gold.webp')} alt="" loading="lazy" />
                <span className="phone__canvas-veil" aria-hidden="true" />
                <span className="phone__canvas-chip">Золотой час</span>
                <span className="phone__canvas-title">твой свет</span>
              </div>
              <div className="phone__tools" aria-hidden="true">
                {[
                  { icon: 'magic-stick-3-bold-duotone', label: 'Фильтр', active: true },
                  { icon: 'sun-2-bold-duotone', label: 'Свет' },
                  { icon: 'text-bold-duotone', label: 'Текст' },
                  { icon: 'crop-bold-duotone', label: 'Кадр' },
                  { icon: 'download-minimalistic-bold-duotone', label: 'Экспорт' }
                ].map((item) => (
                  <span key={item.label} className={item.active ? 'is-active' : ''}><Icon name={item.icon} size={21} /><small>{item.label}</small></span>
                ))}
              </div>
              <div className="phone__presets" aria-hidden="true">
                <span className="phone__preset phone__preset--active"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'sepia(.2) saturate(1.25) brightness(1.05) contrast(1.05)' }} /><small>Золото</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'grayscale(1) contrast(1.1)' }} /><small>Ч/Б</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'saturate(1.4) hue-rotate(-8deg) contrast(1.1)' }} /><small>Неон</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'brightness(1.12) sepia(.15) contrast(.92)' }} /><small>Сон</small></span>
              </div>
              <div className="phone__cta" aria-hidden="true"><Icon name="download-minimalistic-bold-duotone" size={19} /> Сохранить в галерею</div>
              <div className="phone__nav" aria-hidden="true"><span className="is-active"><Icon name="home-2-bold-duotone" size={19} /></span><span><Icon name="gallery-wide-bold-duotone" size={19} /></span><span><Icon name="folder-with-files-bold-duotone" size={19} /></span></div>
            </div>
          </div>
          <span className="android-float android-float--one"><Icon name="check-circle-bold-duotone" size={19} /> Экспорт в галерею</span>
          <span className="android-float android-float--two"><Icon name="bolt-circle-bold-duotone" size={19} /> Работает офлайн</span>
        </Reveal>
      </section>

      <section className="section android-features" aria-labelledby="android-features-title">
        <div className="container">
          <Reveal className="section-heading section-heading--split">
            <div>
              <p className="eyebrow">Что внутри</p>
              <h2 id="android-features-title" className="display section-title">Нативная простота.</h2>
            </div>
            <p className="section-heading__aside">Приложение спроектировано как продолжение веба, а не его уменьшенная копия. Большие кнопки, короткие подписи, один главный акцент на экране.</p>
          </Reveal>
          <div className="android-feature-grid">
            {ANDROID_FEATURES.map((feature, index) => (
              <Reveal key={feature.title} className="android-feature" delay={(index % 3) * 60}>
                <span className="android-feature__icon"><Icon name={feature.icon} size={28} /></span>
                <h3>{feature.title}</h3>
                <p>{feature.text}</p>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="container android-architecture" aria-labelledby="android-arch-title">
        <Reveal className="android-architecture__card">
          <div>
            <p className="eyebrow eyebrow--light">Как устроено</p>
            <h2 id="android-arch-title" className="display">Чистая архитектура с первого экрана.</h2>
            <p>Compose UI → ViewModel со StateFlow → UseCase → Repository. Состояние экрана неизменяемо, события идут методами ViewModel, а тяжёлая обработка — в корутинах на Dispatchers.Default.</p>
            <Link to="/features" className="btn btn--light">Возможности веб-версии <Icon name="arrow-right-bold" size={18} /></Link>
          </div>
          <ol className="arch-stack">
            <li><span>UI</span><strong>Jetpack Compose · Material 3</strong><small>экраны, темы, доступность, анимации</small></li>
            <li><span>Состояние</span><strong>ViewModel · StateFlow&lt;UiState&gt;</strong><small>события → новое состояние</small></li>
            <li><span>Домен</span><strong>UseCase · EditorEngine</strong><small>фильтры, слои, экспорт</small></li>
            <li><span>Данные</span><strong>Repository · MediaStore</strong><small>Photo Picker, кэш, галерея</small></li>
          </ol>
        </Reveal>
      </section>

      <section className="container android-download">
        <Reveal className="inline-cta inline-cta--android">
          <div>
            <span className="inline-cta__icon"><Icon name="smartphone-bold-duotone" size={28} /></span>
            <h2 className="display">Попробуйте на своём Android.</h2>
            <p>APK для тестирования: фотографии не покидают телефон. Видеоредактор и синхронизация — в следующих итерациях приложения.</p>
          </div>
          <a href={assetUrl('downloads/motiv-android.apk')} className="btn btn--light btn--lg" download><Icon name="download-minimalistic-bold-duotone" size={21} /> Скачать APK</a>
        </Reveal>
      </section>
    </div>
  );
}

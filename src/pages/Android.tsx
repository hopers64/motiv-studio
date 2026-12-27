import { Link } from 'react-router-dom';
import { Reveal } from '../components/Reveal';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';
import { assetUrl } from '../lib/utils';

const ANDROID_FEATURES = [
  { icon: 'face-scan-circle-bold-duotone', title: 'Портретная ретушь 20+', text: 'Автопортрет, гладкость кожи, недостатки, морщины, матовость, загар и румянец. Форма лица, глаза, нос, улыбка и брови. Взгляд, губы, макияж, волосы и ручная пластика.' },
  { icon: 'layers-bold-duotone', title: 'Сменное нижнее меню', text: 'Пять режимов — «Основы», «Фильтры», «Ретушь», «Эффекты», «Стикеры». В каждом свой набор инструментов, а под ним понятные ползунки и оттенки.' },
  { icon: 'magic-wand-bold-duotone', title: 'Свет и оптика', text: 'Сияние, боке с размытием фона, тёплый, розовый или ледяной световой блик и призма. Четыре быстрых рецепта для настроения кадра.' },
  { icon: 'download-minimalistic-bold-duotone', title: 'Обновления из приложения', text: 'Центр обновлений проверяет новую версию, показывает список изменений, скачивает APK с прогрессом, сверяет SHA-256 и открывает системный установщик. Уведомление о версии видно на главной.' },
  { icon: 'shield-check-bold-duotone', title: 'Приватность по умолчанию', text: 'Поиск лица ML Kit и вся ретушь работают на устройстве. Интернет нужен только для проверки обновлений; фото, видео и проекты не отправляются в сеть.' },
  { icon: 'programming-bold-duotone', title: 'Kotlin · Compose · ML Kit', text: 'Односторонний поток состояния, StateFlow, корутины, собственный пиксельный пайплайн и Material 3 со spring-анимациями.' }
];

export default function Android() {
  useSeo({
    title: 'Android-приложение',
    description: 'МОТИВ 1.0 для Android: портретная ретушь 20+, макияж, эффекты света, сменное нижнее меню и встроенный центр обновлений. Debug APK для Android 8.0+.',
    path: '/android'
  });
  return (
    <div className="page android-page">
      <section className="container android-hero">
        <div className="android-hero__copy">
          <p className="eyebrow">Android-приложение</p>
          <h1 className="display page-hero__title">МОТИВ 1.0 в кармане.</h1>
          <p className="lead">Портретная ретушь, макияж, эффекты света и сменное нижнее меню — нативно для Android. Kotlin, Jetpack Compose и ML Kit: лицо находится локально, а результат виден сразу.</p>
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
          <p className="android-hero__note"><Icon name="info-circle-bold-duotone" size={18} /> Debug-сборка 1.0.0 для Android 8.0+, около 49 МБ. Интернет нужен только для проверки обновлений: фото и ретушь остаются на устройстве. Это не публикация в Google Play.</p>
          <dl className="android-stats">
            <div><dt>Платформа</dt><dd>Android 8.0+</dd></div>
            <div><dt>Стек</dt><dd>Kotlin · Compose</dd></div>
            <div><dt>Сборка</dt><dd>v1.0.0 · debug APK</dd></div>
          </dl>
        </div>
        <Reveal className="android-hero__visual">
          <div className="phone-aura" aria-hidden="true" />
          <div className="phone" role="img" aria-label="Концепт экрана Android-приложения МОТИВ 1.0: портрет в режиме ретуши, локальный поиск лица и сменное нижнее меню из пяти режимов">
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
                <div className="phone__mode"><Icon name="camera-bold-duotone" size={21} /><span>Фото</span></div>
                <div className="phone__mode phone__mode--active"><Icon name="face-scan-circle-bold-duotone" size={21} /><span>Ретушь</span></div>
                <div className="phone__mode"><Icon name="videocamera-bold-duotone" size={21} /><span>Видео</span></div>
              </div>
              <div className="phone__canvas">
                <img src={assetUrl('media/portrait-gold.webp')} alt="" loading="lazy" />
                <span className="phone__canvas-veil" aria-hidden="true" />
                <span className="phone__canvas-chip">Лицо найдено</span>
                <span className="phone__canvas-title">твой свет</span>
              </div>
              <div className="phone__tools" aria-hidden="true">
                {[
                  { icon: 'sun-2-bold-duotone', label: 'Основы' },
                  { icon: 'magic-stick-3-bold-duotone', label: 'Фильтры' },
                  { icon: 'face-scan-circle-bold-duotone', label: 'Ретушь', active: true },
                  { icon: 'magic-wand-bold-duotone', label: 'Эффекты' },
                  { icon: 'sticker-smile-circle-2-bold-duotone', label: 'Стикеры' }
                ].map((item) => (
                  <span key={item.label} className={item.active ? 'is-active' : ''}><Icon name={item.icon} size={21} /><small>{item.label}</small></span>
                ))}
              </div>
              <div className="phone__presets" aria-hidden="true">
                <span className="phone__preset phone__preset--active"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'sepia(.16) saturate(1.18) brightness(1.03) contrast(1.04)' }} /><small>Аэрограф</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'saturate(1.25) contrast(1.06)' }} /><small>Губы</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'brightness(1.05) saturate(1.1)' }} /><small>Глаза</small></span>
                <span className="phone__preset"><img src={assetUrl('media/portrait-gold.webp')} alt="" style={{ filter: 'sepia(.22) brightness(1.06) contrast(.96)' }} /><small>Тени</small></span>
              </div>
              <div className="phone__cta" aria-hidden="true"><Icon name="magic-stick-3-bold-duotone" size={19} /> Применить автопортрет</div>
              <div className="phone__nav" aria-hidden="true"><span className="is-active"><Icon name="home-2-bold-duotone" size={19} /></span><span><Icon name="gallery-wide-bold-duotone" size={19} /></span><span><Icon name="download-minimalistic-bold-duotone" size={19} /></span></div>
            </div>
          </div>
          <span className="android-float android-float--one"><Icon name="face-scan-circle-bold-duotone" size={19} /> Ретушь на устройстве</span>
          <span className="android-float android-float--two"><Icon name="download-minimalistic-bold-duotone" size={19} /> Обновления из приложения</span>
        </Reveal>
      </section>

      <section className="section android-features" aria-labelledby="android-features-title">
        <div className="container">
          <Reveal className="section-heading section-heading--split">
            <div>
              <p className="eyebrow">Что внутри</p>
              <h2 id="android-features-title" className="display section-title">Больше инструментов. Тот же спокойный ритм.</h2>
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
            <h2 id="android-arch-title" className="display">Лицо на устройстве. Обновления — по согласию.</h2>
            <p>Compose UI → EditorViewModel со StateFlow → FaceAnalyzer (ML Kit) + PortraitPipeline + PhotoRenderer. Ретушь и эффекты считаются в корутинах на Dispatchers.Default. ApkUpdater читает манифест версии, скачивает APK, сверяет SHA-256 и передаёт файл системному установщику через FileProvider.</p>
            <Link to="/features" className="btn btn--light">Возможности веб-версии <Icon name="arrow-right-bold" size={18} /></Link>
          </div>
          <ol className="arch-stack">
            <li><span>UI</span><strong>Jetpack Compose · Material 3</strong><small>экраны, темы, доступность, анимации</small></li>
            <li><span>Состояние</span><strong>ViewModel · StateFlow&lt;UiState&gt;</strong><small>события → новое состояние</small></li>
            <li><span>Домен</span><strong>PortraitPipeline · PhotoRenderer</strong><small>ретушь, эффекты, фильтры, экспорт</small></li>
            <li><span>Данные</span><strong>MediaStore · UpdateRepository</strong><small>Photo Picker, галерея, манифест обновлений</small></li>
          </ol>
        </Reveal>
      </section>

      <section className="container android-download">
        <Reveal className="inline-cta inline-cta--android">
          <div>
            <span className="inline-cta__icon"><Icon name="smartphone-bold-duotone" size={28} /></span>
            <h2 className="display">Попробуйте на своём Android.</h2>
            <p>APK 1.0.0 для тестирования: портретная ретушь, эффекты, пять режимов и обновления из приложения. Фото не покидают телефон; видеоредактор и синхронизация — в следующих итерациях.</p>
          </div>
          <a href={assetUrl('downloads/motiv-android.apk')} className="btn btn--light btn--lg" download><Icon name="download-minimalistic-bold-duotone" size={21} /> Скачать APK</a>
        </Reveal>
      </section>
    </div>
  );
}

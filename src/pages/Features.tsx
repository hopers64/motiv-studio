import { Link } from 'react-router-dom';
import { Reveal } from '../components/Reveal';
import { PhotoPreview } from '../components/PhotoPreview';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';
import { useMemo } from 'react';
import { buildTemplateDocument, TEMPLATES } from '../features/editor/photo/templates';

const PHOTO_FEATURES = [
  { icon: 'magic-stick-3-bold-duotone', title: 'Настроения света', text: 'Девять пресетов: от чистой классики и мягкого утра до плёнки, неона и молочного сна. Каждый можно довести ползунками.' },
  { icon: 'sun-2-bold-duotone', title: 'Свет и цвет', text: 'Экспозиция, контраст, насыщенность, теплота, дымка, виньетка и зерно. Всё меняется в реальном времени.' },
  { icon: 'crop-bold-duotone', title: 'Кадр и форма', text: 'Семь пропорций, поворот на 90°, отражение по горизонтали и вертикали, цветной фон для прозрачных мест.' },
  { icon: 'text-bold-duotone', title: 'Текст, который работает', text: 'Три шрифта, насыщенность, размер, цвет, выравнивание, подложка, поворот и прозрачность. Перетаскивайте прямо по кадру.' },
  { icon: 'sticker-smile-circle-2-bold-duotone', title: 'Стикеры и акценты', text: 'Шесть графических форм: звезда, сердце, круг, искра, лента и взрыв. Красятся, вращаются и меняют размер.' },
  { icon: 'gallery-wide-bold-duotone', title: 'Рамки', text: 'Полароид, киноплёнка и лёгкие уголки видоискателя. Рамка входит в экспорт и легко снимается.' },
  { icon: 'layers-bold-duotone', title: 'Слои и история', text: 'Меняйте порядок, скрывайте и дублируйте слои. До 60 шагов отмены, горячие клавиши и работа с клавиатуры.' },
  { icon: 'download-minimalistic-bold-duotone', title: 'Честный экспорт', text: 'PNG, JPG или WebP с выбором качества. До 4096 px по длинной стороне, без водяных знаков и регистрации.' }
];

const VIDEO_FEATURES = [
  { icon: 'scissors-bold-duotone', title: 'Точная обрезка', text: 'Двигайте начало и конец на таймлайне или стрелками с шагом 0,1 секунды. В экспорт попадёт только выделенный фрагмент.' },
  { icon: 'magic-stick-3-bold-duotone', title: 'Цвет на весь ролик', text: 'Те же девять пресетов и ручные настройки света. Обработка применяется к каждому кадру при воспроизведении и экспорте.' },
  { icon: 'clapperboard-text-bold-duotone', title: 'Титры и подложки', text: 'Добавляйте надписи, перетаскивайте по кадру, меняйте шрифт, цвет, размер и поворот. Два готовых видео-шаблона титров.' },
  { icon: 'music-note-2-bold-duotone', title: 'Звук под контролем', text: 'Отключите звук или измените громкость. Если в исходнике есть дорожка, она попадёт в WebM (Opus).' },
  { icon: 'clapperboard-bold-duotone', title: 'Плёнка реальных кадров', text: 'Таймлайн собирает миниатюры из вашего видео, чтобы было видно, где начинается нужный момент.' },
  { icon: 'videocamera-bold-duotone', title: 'Экспорт WebM', text: 'Запись в реальном времени в выбранном фрагменте. До 1280 px, битрейт 5 Мбит/с, без водяных знаков.' }
];

export default function Features() {
  const previews = useMemo(() => ['golden-hour', 'coffee-club'].map((slug) => TEMPLATES.find((t) => t.slug === slug)).filter(Boolean).map((t) => buildTemplateDocument(t!)), []);
  useSeo({
    title: 'Возможности фото- и видеоредактора',
    description: 'Полный список инструментов МОТИВа: свет и цвет, пресеты, текст, стикеры, рамки, слои, обрезка видео, титры, звук и экспорт без водяных знаков.',
    path: '/features'
  });
  return (
    <div className="page features-page">
      <section className="page-hero container">
        <div className="page-hero__copy">
          <p className="eyebrow">Возможности</p>
          <h1 className="display page-hero__title">Больше возможностей. Меньше визуального шума.</h1>
          <p className="lead">В МОТИВе есть всё для повседневной обработки фото и коротких видео. Ниже — честный список того, что уже работает в кликабельном прототипе, без обещаний «магии», которой пока нет.</p>
          <div className="page-hero__actions">
            <Link to="/photo" className="btn btn--primary btn--lg"><Icon name="camera-bold-duotone" size={22} /> Открыть фоторедактор</Link>
            <Link to="/video" className="btn btn--outline btn--lg"><Icon name="videocamera-bold-duotone" size={22} /> Открыть видео</Link>
          </div>
        </div>
        <div className="page-hero__art" aria-hidden="true">
          <div className="feature-art feature-art--back"><PhotoPreview doc={previews[1]} backingWidth={500} /></div>
          <div className="feature-art feature-art--front"><PhotoPreview doc={previews[0]} backingWidth={500} /></div>
          <div className="feature-art__badge"><Icon name="check-circle-bold-duotone" size={20} /> Всё работает офлайн</div>
        </div>
      </section>

      <section className="section feature-block" aria-labelledby="photo-features-title">
        <div className="container">
          <Reveal className="feature-block__head">
            <span className="feature-number">01</span>
            <div>
              <p className="eyebrow">Фоторедактор</p>
              <h2 id="photo-features-title" className="display section-title">Свет, цвет и характер кадра.</h2>
            </div>
            <Link to="/photo" className="text-link">Попробовать <Icon name="arrow-right-bold" size={18} /></Link>
          </Reveal>
          <div className="feature-cards">
            {PHOTO_FEATURES.map((feature, index) => (
              <Reveal key={feature.title} className="feature-card" delay={(index % 3) * 60}>
                <span className="feature-card__icon"><Icon name={feature.icon} size={28} /></span>
                <h3>{feature.title}</h3>
                <p>{feature.text}</p>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section feature-block feature-block--video on-dark" aria-labelledby="video-features-title">
        <div className="container">
          <Reveal className="feature-block__head">
            <span className="feature-number">02</span>
            <div>
              <p className="eyebrow eyebrow--light">Видеоредактор</p>
              <h2 id="video-features-title" className="display section-title section-title--light">Короткое видео, которому есть что сказать.</h2>
            </div>
            <Link to="/video" className="text-link text-link--light">Попробовать <Icon name="arrow-right-bold" size={18} /></Link>
          </Reveal>
          <div className="feature-cards feature-cards--video">
            {VIDEO_FEATURES.map((feature, index) => (
              <Reveal key={feature.title} className="feature-card feature-card--dark" delay={(index % 3) * 60}>
                <span className="feature-card__icon"><Icon name={feature.icon} size={28} /></span>
                <h3>{feature.title}</h3>
                <p>{feature.text}</p>
              </Reveal>
            ))}
          </div>
          <Reveal className="feature-video-note">
            <Icon name="info-circle-bold-duotone" size={22} />
            <p>Сейчас на таймлайне один ролик: обрезка, цвет, титры и звук. Склейка нескольких клипов, переходы и экспорт MP4 — в планах после прототипа.</p>
          </Reveal>
        </div>
      </section>

      <section className="section feature-block feature-block--more" aria-labelledby="more-title">
        <div className="container">
          <Reveal className="feature-block__head">
            <span className="feature-number">03</span>
            <div>
              <p className="eyebrow">Вокруг редактора</p>
              <h2 id="more-title" className="display section-title">Продумано до мелочей.</h2>
            </div>
          </Reveal>
          <div className="more-grid">
            <Reveal className="more-card more-card--blue">
              <Icon name="folder-with-files-bold-duotone" size={32} />
              <h3>Мои работы</h3>
              <p>Сохраняйте фото и видео в проекты. Они остаются в браузере (IndexedDB) и открываются с того же устройства даже без сети.</p>
              <Link to="/projects" className="text-link text-link--light">Открыть проекты <Icon name="arrow-right-bold" size={18} /></Link>
            </Reveal>
            <Reveal className="more-card" delay={70}>
              <Icon name="shield-check-bold-duotone" size={32} />
              <h3>Приватность по умолчанию</h3>
              <p>В прототипе нет аккаунтов, трекеров и загрузки медиа на сервер. Всё, что вы редактируете, обрабатывает ваш браузер.</p>
              <Link to="/privacy" className="text-link">Как это работает <Icon name="arrow-right-bold" size={18} /></Link>
            </Reveal>
            <Reveal className="more-card" delay={140}>
              <Icon name="smartphone-bold-duotone" size={32} />
              <h3>Android-приложение</h3>
              <p>Нативная оболочка на Kotlin и Jetpack Compose: быстрый старт, импорт из галереи и те же принципы спокойного интерфейса.</p>
              <Link to="/android" className="text-link">Посмотреть приложение <Icon name="arrow-right-bold" size={18} /></Link>
            </Reveal>
          </div>
        </div>
      </section>

      <section className="container roadmap-section" aria-labelledby="roadmap-title">
        <Reveal className="roadmap">
          <div>
            <p className="eyebrow">Честно о границах</p>
            <h2 id="roadmap-title" className="display">Что уже в прототипе, а что — дальше.</h2>
            <p>Мы не прячем роадмап за словом «скоро». Вот что появится в следующих версиях, когда под прототипом встанет облачный бэкенд и Android-клиент.</p>
          </div>
          <ul className="roadmap__list">
            {[
              'Удаление фона и ретушь по запросу — на устройстве или в защищённом воркере',
              'Многодорожечный видеоредактор: склейка сцен, переходы, скорость, экспорт MP4',
              'Облачная синхронизация проектов и совместная работа по ссылке',
              'Премиальные шаблоны, фирменные наборы и тариф «Студия»',
              'Полноценный Android-редактор с Media3 и экспортом в галерею'
            ].map((item) => (
              <li key={item}><span aria-hidden="true">→</span>{item}</li>
            ))}
          </ul>
        </Reveal>
      </section>
    </div>
  );
}

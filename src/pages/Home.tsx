import { useEffect, useMemo, useRef, useState, type CSSProperties } from 'react';
import { Link } from 'react-router-dom';
import gsap from 'gsap';
import Lenis from 'lenis';
import { PhotoPreview } from '../components/PhotoPreview';
import { Reveal } from '../components/Reveal';
import { ShapeGlyph } from '../features/editor/controls';
import { ZERO_ADJUSTMENTS, presetCssFilter, resolveLook, type EditorPreset } from '../features/editor/filters';
import { buildTemplateDocument, TEMPLATES } from '../features/editor/photo/templates';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';
import { assetUrl } from '../lib/utils';

const HERO_MOODS: Array<{ id: EditorPreset; label: string }> = [
  { id: 'morning', label: 'Утро' },
  { id: 'gold', label: 'Золотой час' },
  { id: 'film', label: 'Плёнка 35' },
  { id: 'mono', label: 'Ч/Б' }
];

const HERO_TEMPLATE_SLUGS = ['weekend', 'golden-hour', 'slow-morning', 'blue-hour'];

const HOME_VALUES = [
  {
    icon: 'magic-stick-3-bold-duotone',
    title: 'Сначала инструмент, потом всё остальное',
    text: 'Над холстом не всплывает реклама, а нужная панель открывается в один клик и закрывается, когда вы вернулись к кадру.'
  },
  {
    icon: 'shield-check-bold-duotone',
    title: 'Файлы остаются у вас',
    text: 'Фото и видео обрабатываются прямо в браузере. Проекты хранятся в памяти устройства, а не на чужом сервере.'
  },
  {
    icon: 'gallery-wide-bold-duotone',
    title: 'Фото и видео — в одном месте',
    text: 'Не нужно переучиваться и покупать два приложения. Свет, цвет, текст и кадр работают одинаково в обоих редакторах.'
  },
  {
    icon: 'download-minimalistic-bold-duotone',
    title: 'Красивый результат без сюрпризов',
    text: 'Экспорт без водяных знаков уже на бесплатном старте. Тарифы объяснены простыми словами, без мелкого шрифта.'
  }
];

const STEPS = [
  { number: '01', title: 'Загрузите', text: 'Перетащите фото или видео в окно. Файл не уходит в сеть — всё происходит на вашем устройстве.' },
  { number: '02', title: 'Настройте', text: 'Выберите настроение, поправьте свет, добавьте текст или обрежьте лишнее. История шагов сохраняется.' },
  { number: '03', title: 'Сохраните', text: 'Заберите PNG, JPG, WebP или WebM без водяных знаков. Или сохраните проект и вернитесь к нему позже.' }
];

export default function Home() {
  const rootRef = useRef<HTMLDivElement>(null);
  const [mood, setMood] = useState<EditorPreset>('gold');
  const [split, setSplit] = useState(38);
  const look = resolveLook(mood, ZERO_ADJUSTMENTS);
  const filter = presetCssFilter(mood);
  const templateDocs = useMemo(
    () => HERO_TEMPLATE_SLUGS.map((slug) => TEMPLATES.find((item) => item.slug === slug)).filter(Boolean).map((template) => buildTemplateDocument(template!)),
    []
  );

  useSeo({
    title: 'МОТИВ — фото и видео, которое хочется показать',
    description: 'МОТИВ — спокойный фото- и видеоредактор: фильтры, свет, текст, рамки, обрезка и экспорт без водяных знаков. Работает в браузере и на Android.',
    path: '/'
  });

  // One strong opening sequence. The headline and LCP image never hide behind animation.
  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const ctx = gsap.context(() => {
      const timeline = gsap.timeline({ defaults: { ease: 'power3.out' } });
      timeline
        .from('.hero__reveal', { y: 18, opacity: 0, duration: 0.65, stagger: 0.08 }, 0.05)
        .from('.hero-photo', { rotate: -5, scale: 0.955, y: 18, duration: 0.95 }, 0.1)
        .from('.hero-float', { y: 22, opacity: 0, duration: 0.55, stagger: 0.1 }, 0.42)
        .from('.hero-stage__moods', { y: 12, opacity: 0, duration: 0.5 }, 0.46);
    }, root);
    return () => ctx.revert();
  }, []);

  // A single smooth-scroll engine, only on the landing page and never under reduced motion.
  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    if (!window.matchMedia('(pointer: fine)').matches) return;
    const lenis = new Lenis({ duration: 1.05, smoothWheel: true, wheelMultiplier: 0.92 });
    let frame = 0;
    const raf = (time: number) => {
      lenis.raf(time);
      frame = requestAnimationFrame(raf);
    };
    frame = requestAnimationFrame(raf);
    return () => {
      cancelAnimationFrame(frame);
      lenis.destroy();
    };
  }, []);

  const warmthAlpha = Math.min(0.32, Math.abs(look.warmth) / 100 * 0.42);
  const veilStyle: CSSProperties = {
    background: look.warmth >= 0 ? `rgba(255, 138, 61, ${warmthAlpha})` : `rgba(63, 124, 255, ${warmthAlpha})`,
    opacity: 1
  };

  return (
    <div ref={rootRef} className="home-page">
      <section className="hero" aria-labelledby="hero-title">
        <div className="container hero__grid">
          <div className="hero__copy">
            <p className="hero__kicker hero__reveal">
              <span className="hero__kicker-mark" aria-hidden="true" />
              Фото и видео в одном спокойном окне
            </p>
            <h1 id="hero-title" className="display hero__title">
              Кадр, который <span className="hero__title-mark">хочется</span> показать.
            </h1>
            <p className="hero__lead hero__reveal">
              МОТИВ — редактор без визуального шума. Свет, цвет, текст, рамки и монтаж собраны так, чтобы вы думали о кадре, а не о кнопках.
            </p>
            <div className="hero__actions hero__reveal">
              <Link to="/photo" className="btn btn--primary btn--lg">
                <Icon name="camera-bold-duotone" size={22} />
                Открыть фоторедактор
              </Link>
              <Link to="/video" className="btn btn--outline btn--lg">
                <Icon name="videocamera-bold-duotone" size={22} />
                Собрать видео
              </Link>
            </div>
            <ul className="hero__facts hero__reveal" aria-label="Коротко о редакторе">
              <li><Icon name="check-circle-bold-duotone" size={20} /> Экспорт без водяных знаков</li>
              <li><Icon name="check-circle-bold-duotone" size={20} /> Работает в браузере и на Android</li>
              <li><Icon name="check-circle-bold-duotone" size={20} /> Файлы не покидают устройство</li>
            </ul>
          </div>

          <div className="hero__visual">
            <div className="hero-stage">
              <span className="hero-stage__ring" aria-hidden="true" />
              <span className="hero-stage__dots" aria-hidden="true" />
              <div
                className="hero-photo"
                style={{ '--split': `${split}%` } as CSSProperties}
              >
                <img
                  className="hero-photo__before"
                  src={assetUrl('media/hero-autumn.webp')}
                  width={960}
                  height={640}
                  alt="Девушка в жёлтом пуховике фотографирует осенний лес на телефон"
                  fetchPriority="high"
                  decoding="async"
                />
                <div className="hero-photo__after" aria-hidden="true">
                  <img src={assetUrl('media/hero-autumn.webp')} width={960} height={640} alt="" style={{ filter }} draggable={false} />
                  <span className="hero-photo__veil" style={veilStyle} />
                  <span className="hero-photo__vignette" style={{ opacity: look.vignette / 110 }} />
                  <span className="hero-photo__badge">выходные</span>
                  <span className="hero-photo__line">лови момент</span>
                  <span className="hero-photo__spark"><ShapeGlyph shape="spark" size={58} /></span>
                </div>
                <span className="hero-photo__label hero-photo__label--before">До</span>
                <span className="hero-photo__label hero-photo__label--after">После · {HERO_MOODS.find((item) => item.id === mood)?.label}</span>
                <span className="hero-photo__divider" aria-hidden="true">
                  <span><Icon name="chevrons-left-right-bold" size={17} /></span>
                </span>
                <input
                  className="hero-photo__range"
                  type="range"
                  min={8}
                  max={92}
                  value={split}
                  aria-label="Сравнить исходный кадр и обработанный"
                  onChange={(event) => setSplit(Number(event.target.value))}
                />
              </div>
              <div className="hero-moods hero-stage__moods" role="group" aria-label="Настроение обработки">
                <span className="hero-moods__label">Настроение</span>
                <div className="hero-moods__list">
                  {HERO_MOODS.map((item) => (
                    <button
                      key={item.id}
                      type="button"
                      className={`mood-button ${mood === item.id ? 'is-active' : ''}`}
                      aria-pressed={mood === item.id}
                      onClick={() => setMood(item.id)}
                    >
                      <span
                        className="mood-button__dot"
                        style={{ filter: presetCssFilter(item.id), backgroundImage: `url(${assetUrl('media/hero-autumn.webp')})` }}
                        aria-hidden="true"
                      />
                      {item.label}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            <div className="hero-float hero-float--palette" aria-hidden="true">
              <div className="hero-float__swatches">
                <span style={{ background: '#ff6a3d' }} />
                <span style={{ background: '#f7e77a' }} />
                <span style={{ background: '#2f49f5' }} />
                <span style={{ background: '#a7ead0' }} />
              </div>
              <div>
                <strong>Тёплый акцент</strong>
                <span>цвет и свет в пару кликов</span>
              </div>
            </div>
            <div className="hero-float hero-float--export" aria-hidden="true">
              <span className="hero-float__icon"><Icon name="download-minimalistic-bold-duotone" size={21} /></span>
              <div>
                <strong>PNG · без водяных знаков</strong>
                <span>экспорт в один клик</span>
              </div>
            </div>
            <p className="hero-drag-hint"><Icon name="chevrons-left-right-bold" size={16} /> Потяните ползунок на фото — покажем разницу</p>
          </div>
        </div>

        <div className="container hero-strip" aria-label="Что важно в МОТИВе">
          <div><strong>20+</strong><span>инструментов портретной ретуши</span></div>
          <div><strong>0</strong><span>водяных знаков на экспорте</span></div>
          <div><strong>2</strong><span>редактора: фото и видео</span></div>
          <div><strong>1</strong><span>спокойное рабочее окно</span></div>
        </div>
      </section>

      <section className="section tools-section" aria-labelledby="tools-title">
        <div className="container">
          <Reveal className="section-heading section-heading--split">
            <div>
              <p className="eyebrow">Два редактора, один характер</p>
              <h2 id="tools-title" className="display section-title">Всё, что нужно кадру. И ни одной лишней кнопки.</h2>
            </div>
            <p className="section-heading__aside">Инструменты собраны по смыслу: сначала настроение, потом детали. Так проще экспериментировать и приятнее возвращаться.</p>
          </Reveal>

          <div className="tool-spot tool-spot--photo">
            <Reveal className="tool-spot__copy">
              <span className="tool-spot__badge"><Icon name="camera-bold-duotone" size={19} /> Фоторедактор · 1.0</span>
              <h3 className="display tool-spot__title">Портрет, свет и характер — за один вдох.</h3>
              <p>Улучшите портрет в один клик или настройте кожу, форму лица, взгляд, губы и макияж вручную. Добавьте сияние, боке или световой блик — и всё это локально на устройстве.</p>
              <ul className="check-list">
                <li><Icon name="check-bold" size={15} /> Ретушь 20+: кожа, форма, взгляд, губы, макияж и волосы</li>
                <li><Icon name="check-bold" size={15} /> Ручная пластика с отменой каждого штриха</li>
                <li><Icon name="check-bold" size={15} /> Эффекты: сияние, боке, световой блик и призма</li>
                <li><Icon name="check-bold" size={15} /> 9 пресетов, 7 настроек света, текст, стикеры и рамки</li>
                <li><Icon name="check-bold" size={15} /> Экспорт PNG, JPG или WebP до 4096 px</li>
              </ul>
              <Link to="/photo" className="btn btn--primary">Попробовать фоторедактор <Icon name="arrow-right-bold" size={19} /></Link>
            </Reveal>
            <Reveal className="tool-spot__visual tool-photo-stack" delay={100}>
              <div className="tool-photo-stack__back">
                <PhotoPreview doc={templateDocs[1]} backingWidth={560} alt="Пример: портрет в тёплой обработке с надписью золотой час" />
              </div>
              <div className="tool-photo-stack__front">
                <PhotoPreview doc={templateDocs[0]} backingWidth={700} alt="Пример: фото из осеннего леса с подписью выходные и лови момент" />
              </div>
              <span className="tool-photo-stack__tag"><Icon name="face-scan-circle-bold-duotone" size={18} /> Ретушь 1.0 · лицо найдено локально</span>
            </Reveal>
          </div>

          <div className="tool-spot tool-spot--video on-dark">
            <Reveal className="tool-spot__visual video-mock" delay={80}>
              <div className="video-mock__frame">
                <img src={assetUrl('media/daisies.webp')} alt="Ромашки в солнечном свете — пример кадра для видео" loading="lazy" decoding="async" />
                <span className="video-mock__grade" aria-hidden="true" />
                <span className="video-mock__caption">лето, не уходи</span>
                <span className="video-mock__chip">твой момент</span>
                <span className="video-mock__play" aria-hidden="true"><Icon name="play-bold" size={26} /></span>
              </div>
              <div className="video-mock__timeline" aria-hidden="true">
                <div className="video-mock__film">
                  {Array.from({ length: 10 }, (_, index) => (
                    <span key={index}><img src={assetUrl('media/daisies.webp')} alt="" loading="lazy" decoding="async" style={{ objectPosition: `${index * 9}% 50%` }} /></span>
                  ))}
                </div>
                <span className="video-mock__range" />
                <span className="video-mock__playhead"><i /></span>
              </div>
              <span className="video-mock__pill"><Icon name="music-note-2-bold-duotone" size={16} /> цвет · титры · обрезка</span>
            </Reveal>
            <Reveal className="tool-spot__copy" delay={140}>
              <span className="tool-spot__badge tool-spot__badge--light"><Icon name="videocamera-bold-duotone" size={20} /> Видеоредактор</span>
              <h3 className="display tool-spot__title">Ритм, титры и настроение — в одном кадре.</h3>
              <p>Обрежьте лишние секунды на дорожке, подберите цвет, добавьте титры и заберите готовый ролик в WebM. Без выгрузки в облако.</p>
              <ul className="check-list check-list--light">
                <li><Icon name="check-bold" size={15} /> Обрезка начала и конца на таймлайне</li>
                <li><Icon name="check-bold" size={15} /> Титры, которые двигаются по кадру</li>
                <li><Icon name="check-bold" size={15} /> Те же 9 настроений света и ручная доводка</li>
                <li><Icon name="check-bold" size={15} /> Экспорт WebM со звуком, если он есть в ролике</li>
              </ul>
              <Link to="/video" className="btn btn--light">Попробовать видеоредактор <Icon name="arrow-right-bold" size={19} /></Link>
            </Reveal>
          </div>
        </div>
      </section>

      <section className="section moods-section" aria-labelledby="moods-title">
        <div className="container">
          <Reveal className="section-heading section-heading--split">
            <div>
              <p className="eyebrow">Шаблоны</p>
              <h2 id="moods-title" className="display section-title">Начните с настроения, а не с пустого холста.</h2>
            </div>
            <div className="section-heading__aside section-heading__aside--action">
              <p>Готовые композиции с текстом и светом. Открывайте шаблон в редакторе и меняйте всё, что захочется.</p>
              <Link to="/templates" className="text-link">Все шаблоны <Icon name="arrow-right-bold" size={18} /></Link>
            </div>
          </Reveal>
          <div className="home-templates">
            {templateDocs.map((templateDoc, index) => {
              const source = TEMPLATES.find((item) => item.title === templateDoc.title);
              return (
                <Reveal key={templateDoc.title} delay={index * 80} className="home-template">
                  <Link to={`/photo?template=${source?.slug ?? ''}`} className="template-tile template-tile--home" aria-label={`Открыть шаблон «${templateDoc.title}» в фоторедакторе`}>
                    <span className="template-tile__canvas">
                      <PhotoPreview doc={templateDoc} backingWidth={620} />
                    </span>
                    <span className="template-tile__meta">
                      <span>
                        <strong>{templateDoc.title}</strong>
                        <small>{source?.subtitle}</small>
                      </span>
                      <span className="template-tile__arrow" aria-hidden="true"><Icon name="arrow-right-up-bold" size={20} /></span>
                    </span>
                  </Link>
                </Reveal>
              );
            })}
          </div>
        </div>
      </section>

      <section className="flow-section on-dark" aria-labelledby="flow-title">
        <div className="container">
          <Reveal className="flow-section__head">
            <p className="eyebrow eyebrow--light">Как это устроено</p>
            <h2 id="flow-title" className="display section-title section-title--light">От идеи до публикации — один спокойный поток.</h2>
          </Reveal>
          <ol className="flow-steps">
            {STEPS.map((step, index) => (
              <Reveal as="li" key={step.number} className="flow-step" delay={index * 90}>
                <span className="flow-step__number" aria-hidden="true">{step.number}</span>
                <div>
                  <h3 className="display">{step.title}</h3>
                  <p>{step.text}</p>
                </div>
              </Reveal>
            ))}
          </ol>
          <Reveal className="flow-section__foot">
            <p><Icon name="bolt-circle-bold-duotone" size={22} /> Всё работает локально: даже без сети редактор откроется из кэша браузера.</p>
            <Link to="/features" className="btn btn--outline-light">Посмотреть все возможности <Icon name="arrow-right-bold" size={18} /></Link>
          </Reveal>
        </div>
      </section>

      <section className="section values-section" aria-labelledby="values-title">
        <div className="container values-layout">
          <Reveal className="values-intro">
            <p className="eyebrow">Наши принципы</p>
            <h2 id="values-title" className="display section-title">Почему в МОТИВе спокойно?</h2>
            <p className="lead">Мы убрали всё, что мешает смотреть на кадр, и оставили то, что помогает воплотить идею.</p>
            <div className="values-note">
              <ShapeGlyph shape="star" size={34} />
              <p>Хороший редактор не кричит о себе. Он просто позволяет сделать красиво.</p>
            </div>
          </Reveal>
          <ul className="value-list">
            {HOME_VALUES.map((value, index) => (
              <Reveal as="li" key={value.title} delay={index * 70} className="value-row">
                <span className="value-row__icon"><Icon name={value.icon} size={27} /></span>
                <div>
                  <h3>{value.title}</h3>
                  <p>{value.text}</p>
                </div>
              </Reveal>
            ))}
          </ul>
        </div>
      </section>

      <section className="container home-pricing-teaser" aria-labelledby="teaser-title">
        <Reveal className="pricing-teaser">
          <div className="pricing-teaser__copy">
            <p className="eyebrow eyebrow--light">Тарифы без загадок</p>
            <h2 id="teaser-title" className="display">Начните бесплатно. Останьтесь, потому что нравится.</h2>
            <p>«Прогулка» — это фоторедактор, шаблоны, локальные проекты и экспорт без водяных знаков за 0 ₽. «Мастерскую» с облаком, 4K и командой покажем честно — без звёздочек.</p>
            <div className="pricing-teaser__actions">
              <Link to="/pricing" className="btn btn--light btn--lg">Смотреть тарифы <Icon name="arrow-right-bold" size={19} /></Link>
              <Link to="/photo" className="btn btn--outline-light btn--lg">Начать бесплатно</Link>
            </div>
          </div>
          <div className="pricing-teaser__plans" aria-hidden="true">
            <div className="teaser-plan">
              <span>Прогулка</span>
              <strong>0 ₽</strong>
              <small>навсегда</small>
              <ul>
                <li>Фото- и видеоредактор</li>
                <li>Без водяных знаков</li>
                <li>Проекты на устройстве</li>
              </ul>
            </div>
            <div className="teaser-plan teaser-plan--lift">
              <span>Мастерская</span>
              <strong>399 ₽</strong>
              <small>в месяц · скоро</small>
              <ul>
                <li>Облачные проекты</li>
                <li>Экспорт видео до 4K</li>
                <li>Премиальные шаблоны</li>
              </ul>
            </div>
          </div>
        </Reveal>
      </section>

      <section className="container final-cta" aria-labelledby="final-title">
        <Reveal className="final-cta__inner">
          <span className="final-cta__spark" aria-hidden="true"><ShapeGlyph shape="spark" size={138} /></span>
          <p className="eyebrow">Ваш ход</p>
          <h2 id="final-title" className="display">Есть идея?<br />Дайте ей мотив.</h2>
          <p>Откройте редактор прямо сейчас — без регистрации, оплаты и ожидания.</p>
          <div className="final-cta__actions">
            <Link to="/photo" className="btn btn--dark btn--lg"><Icon name="camera-bold-duotone" size={22} /> Открыть фоторедактор</Link>
            <Link to="/video" className="btn btn--outline-dark btn--lg"><Icon name="videocamera-bold-duotone" size={22} /> Открыть видео</Link>
          </div>
        </Reveal>
      </section>
    </div>
  );
}

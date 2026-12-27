import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Modal } from '../components/Modal';
import { Reveal } from '../components/Reveal';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';

type Billing = 'monthly' | 'annual';

interface Plan {
  id: 'walk' | 'studio' | 'team';
  name: string;
  tagline: string;
  monthly: number;
  annual: number;
  cta: string;
  featured?: boolean;
  features: string[];
  note?: string;
}

const PLANS: Plan[] = [
  {
    id: 'walk',
    name: 'Прогулка',
    tagline: 'Для повседневных кадров и первых экспериментов',
    monthly: 0,
    annual: 0,
    cta: 'Начать бесплатно',
    features: [
      'Фоторедактор целиком: свет, цвет, текст, стикеры, рамки',
      'Видеоредактор: обрезка, титры, цвет, экспорт WebM до 1280 px',
      'Все 11 шаблонов',
      'Локальные проекты на устройстве',
      'Экспорт без водяных знаков',
      'Работа офлайн как PWA'
    ],
    note: 'Бесплатно навсегда. Без карты и регистрации.'
  },
  {
    id: 'studio',
    name: 'Мастерская',
    tagline: 'Для тех, кто публикует регулярно и хочет больше свободы',
    monthly: 399,
    annual: 319,
    cta: 'Хочу в Мастерскую',
    featured: true,
    features: [
      'Всё из тарифа «Прогулка»',
      'Облачные проекты и синхронизация с Android',
      'Экспорт видео до 4K и повышенный битрейт',
      'Премиальные шаблоны, шрифты и рамки',
      'Приоритетная обработка в очереди',
      'Ранний доступ к AI-инструментам: фон, ретушь, апскейл'
    ],
    note: 'При годовой оплате — 3 828 ₽ в год.'
  },
  {
    id: 'team',
    name: 'Студия',
    tagline: 'Для небольших команд, брендов и авторов с редактором',
    monthly: 990,
    annual: 792,
    cta: 'Для команды',
    features: [
      'Всё из тарифа «Мастерская»',
      'До 5 участников в одном пространстве',
      'Общие папки, комментарии и бренд-киты',
      'Единый счёт и роли участников',
      'Экспорт без ограничений по размеру',
      'Приоритетная поддержка'
    ],
    note: 'При годовой оплате — 9 504 ₽ в год.'
  }
];

const COMPARE_ROWS: Array<{ label: string; values: Array<string | boolean> }> = [
  { label: 'Фоторедактор и экспорт без водяных знаков', values: [true, true, true] },
  { label: 'Шаблоны', values: ['11 базовых', 'Базовые + премиальные', 'Базовые + премиальные'] },
  { label: 'Видеоэкспорт', values: ['WebM до 1280 px', 'до 4K', 'до 4K'] },
  { label: 'Хранение проектов', values: ['На устройстве', 'На устройстве + в облаке', 'Командное облако'] },
  { label: 'Синхронизация с Android', values: [false, true, true] },
  { label: 'Участники', values: ['1', '1', 'До 5'] },
  { label: 'Бренд-киты и общие папки', values: [false, false, true] }
];

const FAQ = [
  {
    q: 'Это правда бесплатно?',
    a: 'Да. Тариф «Прогулка» — бесплатный навсегда: фоторедактор, видеоредактор, шаблоны, локальные проекты и экспорт без водяных знаков. Регистрация не нужна.'
  },
  {
    q: 'Чем тогда отличаются платные тарифы?',
    a: 'Они про удобство для тех, кто работает регулярно: облако и синхронизация, экспорт видео в высоком разрешении, премиальные наборы, ранний доступ к AI-инструментам и совместная работа. Базовые возможности остаются бесплатными.'
  },
  {
    q: 'Почему сейчас нельзя оплатить?',
    a: 'МОТИВ — концепт и кликабельный прототип. Мы показываем цены и состав тарифов, чтобы вы могли оценить продукт, но не берём деньги до запуска. Все функции прототипа открыты бесплатно.'
  },
  {
    q: 'Где хранятся мои проекты?',
    a: 'В прототипе — только в вашем браузере (IndexedDB). Они не отправляются на сервер и не синхронизируются между устройствами. Облачные проекты появятся в «Мастерской» после запуска.'
  },
  {
    q: 'Можно ли будет отменить подписку?',
    a: 'Да, по задумке — в один клик в личном кабинете, без звонков и писем. Доступ сохранится до конца оплаченного периода, проекты можно будет выгрузить. Это правило мы фиксируем до запуска платных тарифов.'
  },
  {
    q: 'Будут ли на бесплатном экспорте водяные знаки?',
    a: 'Нет. Это принципиальная позиция МОТИВа: ваша работа принадлежит вам, а не рекламе редактора.'
  }
];

export default function Pricing() {
  const [billing, setBilling] = useState<Billing>('annual');
  const [pendingPlan, setPendingPlan] = useState<Plan | null>(null);
  useSeo({
    title: 'Тарифы',
    description: 'Тарифы МОТИВа: бесплатный «Прогулка» с экспортом без водяных знаков, «Мастерская» для регулярных публикаций и «Студия» для команд. Честные цены без звёздочек.',
    path: '/pricing'
  });
  return (
    <div className="page pricing-page">
      <section className="container pricing-head">
        <p className="eyebrow">Тарифы</p>
        <h1 className="display page-hero__title">Честно и просто.</h1>
        <p className="lead">Базовый редактор — бесплатно и без водяных знаков. Платные тарифы — для облака, высокого разрешения и совместной работы. Никаких звёздочек и скрытых списаний.</p>
        <div className="billing-toggle" role="group" aria-label="Период оплаты">
          <button type="button" className={billing === 'monthly' ? 'is-active' : ''} aria-pressed={billing === 'monthly'} onClick={() => setBilling('monthly')}>Помесячно</button>
          <button type="button" className={billing === 'annual' ? 'is-active' : ''} aria-pressed={billing === 'annual'} onClick={() => setBilling('annual')}>
            За год <span>−20%</span>
          </button>
        </div>
        <p className="concept-note"><Icon name="info-circle-bold-duotone" size={18} /> Это концепция тарифов. В прототипе оплата не подключена, а все функции редактора доступны бесплатно.</p>
      </section>

      <section className="container pricing-grid" aria-label="Тарифные планы">
        {PLANS.map((plan, index) => {
          const price = billing === 'annual' ? plan.annual : plan.monthly;
          return (
            <Reveal key={plan.id} className={`price-card ${plan.featured ? 'price-card--featured' : ''}`} delay={index * 80}>
              {plan.featured ? <span className="price-card__flag">Выбирают чаще всего</span> : null}
              <div className="price-card__head">
                <h2 className="display">{plan.name}</h2>
                <p>{plan.tagline}</p>
              </div>
              <div className="price-card__price">
                <strong>{price === 0 ? '0' : price.toLocaleString('ru-RU')} ₽</strong>
                <span>{price === 0 ? 'навсегда' : 'в месяц'}</span>
              </div>
              <p className="price-card__billing">{plan.id === 'walk' ? 'Без карты и регистрации' : billing === 'annual' ? `Списывается раз в год: ${(plan.annual * 12).toLocaleString('ru-RU')} ₽` : 'Списывается раз в месяц, отмена в один клик'}</p>
              {plan.id === 'walk' ? (
                <Link to="/photo" className="btn btn--outline btn--lg btn--full">{plan.cta}</Link>
              ) : (
                <button type="button" className={`btn btn--lg btn--full ${plan.featured ? 'btn--primary' : 'btn--dark'}`} onClick={() => setPendingPlan(plan)}>
                  {plan.cta}
                </button>
              )}
              <ul className="price-card__features">
                {plan.features.map((feature) => (
                  <li key={feature}><Icon name="check-circle-bold-duotone" size={20} /> {feature}</li>
                ))}
              </ul>
              {plan.note ? <p className="price-card__note">{plan.note}</p> : null}
            </Reveal>
          );
        })}
      </section>

      <section className="container compare-section" aria-labelledby="compare-title">
        <Reveal className="section-heading">
          <p className="eyebrow">Сравнение</p>
          <h2 id="compare-title" className="display section-title">Что входит в каждый тариф</h2>
        </Reveal>
        <div className="compare-scroll no-scrollbar" tabIndex={0} role="region" aria-label="Таблица сравнения тарифов, прокручивается по горизонтали">
          <table className="compare-table">
            <thead>
              <tr>
                <th scope="col">Возможность</th>
                {PLANS.map((plan) => <th key={plan.id} scope="col">{plan.name}</th>)}
              </tr>
            </thead>
            <tbody>
              {COMPARE_ROWS.map((row) => (
                <tr key={row.label}>
                  <th scope="row">{row.label}</th>
                  {row.values.map((value, index) => (
                    <td key={index}>
                      {typeof value === 'boolean' ? (
                        value ? <span className="compare-yes"><Icon name="check-circle-bold-duotone" size={21} /><span className="visually-hidden">Входит</span></span> : <span className="compare-no"><Icon name="close-circle-bold-duotone" size={21} /><span className="visually-hidden">Не входит</span></span>
                      ) : value}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="container pricing-faq" aria-labelledby="faq-title">
        <Reveal className="section-heading">
          <p className="eyebrow">Вопросы</p>
          <h2 id="faq-title" className="display section-title">Без мелкого шрифта</h2>
        </Reveal>
        <div className="faq-list">
          {FAQ.map((item, index) => (
            <Reveal key={item.q} delay={index * 45}>
              <details className="faq-item">
                <summary>
                  <span>{item.q}</span>
                  <span className="faq-item__plus" aria-hidden="true"><Icon name="add-circle-bold-duotone" size={24} /></span>
                </summary>
                <p>{item.a}</p>
              </details>
            </Reveal>
          ))}
        </div>
      </section>

      <Modal
        open={pendingPlan !== null}
        onClose={() => setPendingPlan(null)}
        title="Оплата ещё не подключена"
        description="Сейчас МОТИВ — концепт и кликабельный прототип."
        size="sm"
      >
        <p className="modal-text">
          Тариф «{pendingPlan?.name}» запланирован для запуска. В прототипе мы не просим карту и не оформляем подписку: фоторедактор, видеоредактор, шаблоны и локальные проекты уже открыты бесплатно.
        </p>
        <div className="modal__actions">
          <button type="button" className="btn btn--outline" onClick={() => setPendingPlan(null)}>Понятно</button>
          <Link to="/photo" className="btn btn--primary">Открыть редактор <Icon name="arrow-right-bold" size={18} /></Link>
        </div>
      </Modal>
    </div>
  );
}

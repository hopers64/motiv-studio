import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { PhotoPreview } from '../components/PhotoPreview';
import { Reveal } from '../components/Reveal';
import { buildTemplateDocument, TEMPLATES, TEMPLATE_CATEGORIES, type TemplateCategory } from '../features/editor/photo/templates';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';

type Filter = 'Все' | TemplateCategory;

export default function Templates() {
  const [filter, setFilter] = useState<Filter>('Все');
  const [query, setQuery] = useState('');
  useSeo({
    title: 'Шаблоны для фото и сторис',
    description: 'Готовые шаблоны МОТИВа: портреты, путешествия, еда, кино и минимализм. Открывайте в фоторедакторе и меняйте всё под себя.',
    path: '/templates'
  });
  const docs = useMemo(() => TEMPLATES.map((template) => ({ template, doc: buildTemplateDocument(template) })), []);
  const normalizedQuery = query.trim().toLowerCase();
  const visible = docs.filter(({ template }) => {
    const matchesFilter = filter === 'Все' || template.category === filter;
    const matchesQuery =
      !normalizedQuery ||
      [template.title, template.subtitle, template.category, template.format, ...template.layers.map((layer) => ('text' in layer ? layer.text : ''))]
        .join(' ')
        .toLowerCase()
        .includes(normalizedQuery);
    return matchesFilter && matchesQuery;
  });
  return (
    <div className="page templates-page">
      <section className="container templates-head">
        <div>
          <p className="eyebrow">Шаблоны МОТИВа</p>
          <h1 className="display page-hero__title">Начните с настроения.</h1>
          <p className="lead">Одиннадцать готовых композиций: свет, цвет и текст уже подобраны. Открывайте любую в редакторе — фото, надписи и рамки можно менять как угодно.</p>
        </div>
        <div className="templates-head__note">
          <Icon name="magic-stick-3-bold-duotone" size={24} />
          <p>Шаблон — это не готовый результат, а хорошая отправная точка. Все слои остаются редактируемыми.</p>
        </div>
      </section>

      <section className="container templates-toolbar" aria-label="Поиск и фильтры шаблонов">
        <div className="filter-chips no-scrollbar" role="group" aria-label="Категории шаблонов">
          {TEMPLATE_CATEGORIES.map((category) => (
            <button
              key={category}
              type="button"
              className={`filter-chip ${filter === category ? 'is-active' : ''}`}
              aria-pressed={filter === category}
              onClick={() => setFilter(category)}
            >
              {category}
              <span>{category === 'Все' ? docs.length : docs.filter((item) => item.template.category === category).length}</span>
            </button>
          ))}
        </div>
        <label className="search-field">
          <Icon name="magnifer-bold-duotone" size={21} />
          <span className="visually-hidden">Поиск по шаблонам</span>
          <input
            type="search"
            placeholder="Найти шаблон: кофе, море, портрет…"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          {query ? (
            <button type="button" aria-label="Очистить поиск" onClick={() => setQuery('')}><Icon name="close-circle-bold-duotone" size={20} /></button>
          ) : null}
        </label>
      </section>

      <section className="container templates-grid-wrap" aria-live="polite" aria-label="Результаты">
        <p className="templates-count">
          {visible.length > 0 ? `Найдено: ${visible.length} ${visible.length === 1 ? 'шаблон' : visible.length < 5 ? 'шаблона' : 'шаблонов'}` : 'Ничего не нашлось'}
        </p>
        {visible.length === 0 ? (
          <div className="empty-state empty-state--compact">
            <span className="empty-state__icon"><Icon name="gallery-wide-bold-duotone" size={40} /></span>
            <h2 className="display">Такого настроения пока нет</h2>
            <p>Попробуйте другое слово или вернитесь ко всем шаблонам. А можете открыть пустой редактор и создать своё настроение с нуля.</p>
            <div className="empty-state__actions">
              <button type="button" className="btn btn--primary" onClick={() => { setQuery(''); setFilter('Все'); }}>Показать все шаблоны</button>
              <Link to="/photo" className="btn btn--outline">Открыть редактор</Link>
            </div>
          </div>
        ) : (
          <div className="templates-grid">
            {visible.map(({ template, doc }, index) => (
              <Reveal key={template.slug} as="article" className="template-card" delay={(index % 4) * 55}>
                <span className="template-card__canvas">
                  <PhotoPreview doc={doc} backingWidth={640} alt={`Шаблон «${template.title}»: ${template.subtitle.toLowerCase()}`} />
                  <span className="template-card__format">{template.format}</span>
                </span>
                <div className="template-card__body">
                  <div className="template-card__title-row">
                    <div>
                      <h2>{template.title}</h2>
                      <p>{template.subtitle}</p>
                    </div>
                    <span className="template-card__category">{template.category}</span>
                  </div>
                  <Link to={`/photo?template=${template.slug}`} className="btn btn--dark btn--full template-card__open">
                    Использовать шаблон
                    <Icon name="arrow-right-bold" size={18} />
                  </Link>
                </div>
              </Reveal>
            ))}
          </div>
        )}
      </section>

      <section className="container templates-bottom-cta">
        <Reveal className="inline-cta">
          <div>
            <span className="inline-cta__icon"><Icon name="pen-new-square-bold-duotone" size={28} /></span>
            <h2 className="display">Нет настроения подходящего? Придумайте своё.</h2>
            <p>Загрузите любой кадр и соберите композицию с нуля: свет, текст, стикеры и рамки — всё в ваших руках.</p>
          </div>
          <Link to="/photo" className="btn btn--light btn--lg">Создать с нуля <Icon name="arrow-right-bold" size={19} /></Link>
        </Reveal>
      </section>
    </div>
  );
}

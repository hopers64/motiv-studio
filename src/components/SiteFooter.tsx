import { Link } from 'react-router-dom';
import { Brand } from './Brand';
import { Icon } from '../lib/icons';

const footerColumns = [
  {
    title: 'Создавать',
    links: [
      { label: 'Фоторедактор', to: '/photo' },
      { label: 'Видеоредактор', to: '/video' },
      { label: 'Шаблоны', to: '/templates' },
      { label: 'Мои работы', to: '/projects' }
    ]
  },
  {
    title: 'Узнать',
    links: [
      { label: 'Возможности', to: '/features' },
      { label: 'Тарифы', to: '/pricing' },
      { label: 'Android-приложение', to: '/android' },
      { label: 'Помощь', to: '/help' }
    ]
  },
  {
    title: 'О проекте',
    links: [
      { label: 'Приватность', to: '/privacy' },
      { label: 'Условия использования', to: '/terms' },
      { label: 'Исходный код на GitHub', href: 'https://github.com/hopers64/motiv-studio' }
    ]
  }
];

export function SiteFooter() {
  return (
    <footer className="site-footer">
      <div className="site-footer__glow" aria-hidden="true" />
      <div className="container site-footer__top">
        <div className="site-footer__pitch">
          <Brand className="brand--light" markSize={42} />
          <p>Спокойный редактор для ярких идей. Ваши файлы остаются у вас — обработка идёт прямо в браузере.</p>
          <div className="site-footer__badges" aria-label="Преимущества">
            <span><Icon name="shield-check-bold-duotone" size={18} /> Локальная обработка</span>
            <span><Icon name="download-minimalistic-bold-duotone" size={18} /> Без водяных знаков</span>
          </div>
        </div>
        <div className="site-footer__columns">
          {footerColumns.map((column) => (
            <div key={column.title} className="site-footer__column">
              <h2>{column.title}</h2>
              <ul>
                {column.links.map((link) =>
                  'to' in link ? (
                    <li key={link.label}>
                      <Link to={link.to!}>{link.label}</Link>
                    </li>
                  ) : (
                    <li key={link.label}>
                      <a href={link.href} target="_blank" rel="noreferrer">
                        {link.label}
                        <Icon name="arrow-right-up-bold" size={15} />
                      </a>
                    </li>
                  )
                )}
              </ul>
            </div>
          ))}
        </div>
      </div>
      <div className="container site-footer__bottom">
        <p>© 2026 МОТИВ. Концепт продукта и кликабельный прототип.</p>
        <p>Фото и видео обрабатываются на вашем устройстве.</p>
      </div>
    </footer>
  );
}

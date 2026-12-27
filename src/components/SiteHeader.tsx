import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { Brand } from './Brand';
import { Icon } from '../lib/icons';

const NAV_LINKS = [
  { to: '/features', label: 'Возможности' },
  { to: '/templates', label: 'Шаблоны' },
  { to: '/pricing', label: 'Тарифы' },
  { to: '/android', label: 'Android' }
];

export function SiteHeader() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const dialogRef = useRef<HTMLDialogElement>(null);
  const location = useLocation();

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    setMenuOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (menuOpen && !dialog.open) dialog.showModal();
    if (!menuOpen && dialog.open) dialog.close();
  }, [menuOpen]);

  return (
    <header className={`site-header ${scrolled ? 'is-scrolled' : ''}`.trim()}>
      <div className="site-header__inner">
        <Brand />
        <nav className="site-nav" aria-label="Основная навигация">
          {NAV_LINKS.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              className={({ isActive }) => `site-nav__link ${isActive ? 'is-active' : ''}`}
            >
              {link.label}
            </NavLink>
          ))}
        </nav>
        <div className="site-header__actions">
          <Link to="/projects" className="header-projects" aria-label="Мои работы">
            <Icon name="folder-with-files-bold-duotone" size={22} />
            <span>Мои работы</span>
          </Link>
          <Link to="/photo" className="btn btn--primary btn--sm site-header__cta">
            <Icon name="magic-stick-3-bold-duotone" size={18} />
            <span>Создать</span>
          </Link>
          <button
            type="button"
            className="menu-toggle"
            aria-label={menuOpen ? 'Закрыть меню' : 'Открыть меню'}
            aria-expanded={menuOpen}
            aria-controls="mobile-menu"
            onClick={() => setMenuOpen((open) => !open)}
          >
            <Icon name={menuOpen ? 'close-bold' : 'hamburger-menu-bold'} size={24} />
          </button>
        </div>
      </div>
      <dialog
        id="mobile-menu"
        ref={dialogRef}
        className="mobile-dialog"
        aria-label="Меню сайта"
        onClose={() => setMenuOpen(false)}
        onClick={(event) => {
          if (event.target === dialogRef.current) setMenuOpen(false);
        }}
      >
        <div className="mobile-dialog__top">
          <span className="mobile-dialog__caption">Куда идём?</span>
          <button type="button" className="icon-button" aria-label="Закрыть меню" onClick={() => setMenuOpen(false)}>
            <Icon name="close-bold" size={22} />
          </button>
        </div>
        <nav className="mobile-dialog__nav" aria-label="Мобильная навигация">
          {NAV_LINKS.map((link, index) => (
            <NavLink key={link.to} to={link.to} onClick={() => setMenuOpen(false)}>
              <span>{link.label}</span>
              <span className="mobile-dialog__index">0{index + 1}</span>
            </NavLink>
          ))}
          <NavLink to="/projects" onClick={() => setMenuOpen(false)}>
            <span>Мои работы</span>
            <span className="mobile-dialog__index">05</span>
          </NavLink>
          <NavLink to="/help" onClick={() => setMenuOpen(false)}>
            <span>Помощь</span>
            <span className="mobile-dialog__index">06</span>
          </NavLink>
        </nav>
        <div className="mobile-dialog__actions">
          <Link to="/photo" className="btn btn--primary btn--lg btn--full" onClick={() => setMenuOpen(false)}>
            <Icon name="camera-bold-duotone" size={22} />
            Открыть фоторедактор
          </Link>
          <Link to="/video" className="btn btn--outline btn--lg btn--full" onClick={() => setMenuOpen(false)}>
            <Icon name="videocamera-bold-duotone" size={22} />
            Открыть видеоредактор
          </Link>
        </div>
      </dialog>
    </header>
  );
}

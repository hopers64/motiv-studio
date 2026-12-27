import { Link } from 'react-router-dom';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';
import { ShapeGlyph } from '../features/editor/controls';

export default function NotFound() {
  useSeo({ title: 'Страница не найдена', description: 'Такой страницы в МОТИВе нет. Вернитесь на главную или откройте редактор.', path: '/404', noindex: true });
  return (
    <div className="page notfound-page">
      <div className="container notfound">
        <span className="notfound__spark" aria-hidden="true"><ShapeGlyph shape="spark" size={110} /></span>
        <p className="notfound__code display">404</p>
        <h1 className="display">Кадр потерялся.</h1>
        <p className="lead">Такой страницы нет — возможно, ссылка устарела или в адресе опечатка. Но у вас всё ещё есть холст, свет и пара идей.</p>
        <div className="notfound__actions">
          <Link to="/" className="btn btn--primary btn--lg">На главную</Link>
          <Link to="/photo" className="btn btn--outline btn--lg"><Icon name="camera-bold-duotone" size={21} /> Открыть редактор</Link>
        </div>
      </div>
    </div>
  );
}

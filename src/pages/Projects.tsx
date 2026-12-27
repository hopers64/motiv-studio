import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Modal } from '../components/Modal';
import { useToast } from '../components/Toast';
import { useSeo } from '../hooks/useSeo';
import { deleteProject, listProjects, type ProjectRecord } from '../lib/db';
import { Icon } from '../lib/icons';
import { formatDate, formatShortTime } from '../lib/utils';

type ProjectFilter = 'all' | 'photo' | 'video';

export default function Projects() {
  const navigate = useNavigate();
  const toast = useToast();
  const [records, setRecords] = useState<ProjectRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [filter, setFilter] = useState<ProjectFilter>('all');
  const [pendingDelete, setPendingDelete] = useState<ProjectRecord | null>(null);
  const [deleting, setDeleting] = useState(false);
  useSeo({
    title: 'Мои работы',
    description: 'Сохранённые фото и видео проекты МОТИВа. Они хранятся локально в вашем браузере.',
    path: '/projects',
    noindex: true
  });

  const load = useCallback(async () => {
    setLoading(true);
    setError(false);
    try {
      setRecords(await listProjects());
    } catch {
      setError(true);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const photoCount = records.filter((record) => record.kind === 'photo').length;
  const videoCount = records.filter((record) => record.kind === 'video').length;
  const visible = records.filter((record) => filter === 'all' || record.kind === filter);

  const openProject = (record: ProjectRecord) => {
    navigate(`/${record.kind === 'photo' ? 'photo' : 'video'}?project=${record.id}`);
  };

  const confirmDelete = async () => {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      await deleteProject(pendingDelete.id);
      setRecords((current) => current.filter((record) => record.id !== pendingDelete.id));
      toast('Проект удалён с этого устройства', 'info');
      setPendingDelete(null);
    } catch {
      toast('Не удалось удалить проект', 'error');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div className="page projects-page">
      <section className="container projects-head">
        <div>
          <p className="eyebrow">Личное пространство</p>
          <h1 className="display page-hero__title">Мои работы</h1>
          <p className="lead">Здесь живут ваши сохранённые кадры и ролики. Они хранятся только в этом браузере — без аккаунта и облака.</p>
        </div>
        <div className="projects-head__actions">
          <Link to="/photo" className="btn btn--primary"><Icon name="camera-bold-duotone" size={21} /> Новый кадр</Link>
          <Link to="/video" className="btn btn--outline"><Icon name="videocamera-bold-duotone" size={21} /> Новый ролик</Link>
        </div>
      </section>

      <section className="container projects-content">
        {loading ? (
          <div className="projects-grid" aria-label="Загружаем проекты" role="status">
            {Array.from({ length: 3 }, (_, index) => (
              <div key={index} className="project-skeleton">
                <span className="skeleton project-skeleton__image" />
                <span className="skeleton project-skeleton__line project-skeleton__line--wide" />
                <span className="skeleton project-skeleton__line" />
              </div>
            ))}
          </div>
        ) : error ? (
          <div className="empty-state" role="alert">
            <span className="empty-state__icon empty-state__icon--error"><Icon name="danger-circle-bold-duotone" size={42} /></span>
            <h2 className="display">Не получилось открыть хранилище</h2>
            <p>Возможно, браузер запретил локальное хранилище или открыт режим приватности с ограничениями. Попробуйте ещё раз или откройте сайт в обычном окне Chrome.</p>
            <div className="empty-state__actions">
              <button type="button" className="btn btn--primary" onClick={() => void load()}>Попробовать снова</button>
              <Link to="/photo" className="btn btn--outline">Перейти в редактор</Link>
            </div>
          </div>
        ) : records.length === 0 ? (
          <div className="empty-state empty-state--projects">
            <span className="empty-state__art" aria-hidden="true">
              <span className="empty-art-card empty-art-card--one"><Icon name="gallery-wide-bold-duotone" size={46} /></span>
              <span className="empty-art-card empty-art-card--two"><Icon name="videocamera-bold-duotone" size={42} /></span>
              <span className="empty-art-spark"><Icon name="magic-stick-3-bold-duotone" size={28} /></span>
            </span>
            <h2 className="display">Пока здесь тихо.<br />Давайте это исправим.</h2>
            <p>Создайте кадр или ролик и нажмите «Сохранить» в верхней панели редактора. Работа появится здесь и её можно будет продолжить с того же устройства.</p>
            <div className="empty-state__actions">
              <Link to="/photo" className="btn btn--primary btn--lg"><Icon name="camera-bold-duotone" size={22} /> Создать первый кадр</Link>
              <Link to="/video" className="btn btn--outline btn--lg"><Icon name="videocamera-bold-duotone" size={22} /> Собрать видео</Link>
            </div>
            <p className="empty-state__hint"><Icon name="shield-check-bold-duotone" size={18} /> Проекты не отправляются в интернет и остаются на устройстве.</p>
          </div>
        ) : (
          <>
            <div className="projects-toolbar">
              <div className="filter-chips" role="group" aria-label="Фильтр проектов">
                {([
                  { id: 'all' as const, label: 'Все', count: records.length },
                  { id: 'photo' as const, label: 'Фото', count: photoCount },
                  { id: 'video' as const, label: 'Видео', count: videoCount }
                ]).map((item) => (
                  <button key={item.id} type="button" className={`filter-chip ${filter === item.id ? 'is-active' : ''}`} aria-pressed={filter === item.id} onClick={() => setFilter(item.id)}>
                    {item.label}<span>{item.count}</span>
                  </button>
                ))}
              </div>
              <span className="projects-storage-note"><Icon name="shield-check-bold-duotone" size={18} /> Хранятся в этом браузере</span>
            </div>
            {visible.length === 0 ? (
              <div className="empty-state empty-state--compact">
                <span className="empty-state__icon"><Icon name={filter === 'video' ? 'videocamera-plus-bold-duotone' : 'gallery-add-bold-duotone'} size={38} /></span>
                <h2 className="display">{filter === 'video' ? 'Видео пока не сохранены' : 'Фото пока не сохранены'}</h2>
                <p>Создайте работу в редакторе и нажмите «Сохранить» — она появится в этом списке.</p>
                <div className="empty-state__actions">
                  <Link to={filter === 'video' ? '/video' : '/photo'} className="btn btn--primary">Перейти в редактор</Link>
                </div>
              </div>
            ) : (
              <div className="projects-grid">
                {visible.map((record) => (
                  <article key={record.id} className="project-card">
                    <button type="button" className="project-card__preview" onClick={() => openProject(record)} aria-label={`Открыть проект «${record.title}»`}>
                      {record.thumbnail ? <img src={record.thumbnail} alt="" /> : <span className="project-card__noimage"><Icon name={record.kind === 'video' ? 'videocamera-bold-duotone' : 'gallery-wide-bold-duotone'} size={42} /></span>}
                      <span className={`project-card__kind project-card__kind--${record.kind}`}>
                        <Icon name={record.kind === 'photo' ? 'camera-bold-duotone' : 'videocamera-bold-duotone'} size={17} />
                        {record.kind === 'photo' ? 'Фото' : 'Видео'}
                      </span>
                      <span className="project-card__play" aria-hidden="true"><Icon name={record.kind === 'photo' ? 'pen-new-square-bold-duotone' : 'play-bold'} size={22} /></span>
                    </button>
                    <div className="project-card__body">
                      <div className="project-card__title">
                        <h2>{record.title}</h2>
                        <p>
                          {record.kind === 'photo' && record.doc.kind === 'photo'
                            ? `${Math.round(record.doc.naturalWidth * record.doc.crop.w)} × ${Math.round(record.doc.naturalHeight * record.doc.crop.h)} px`
                            : record.doc.kind === 'video'
                              ? `${formatShortTime(Math.max(0, record.doc.trimEnd - record.doc.trimStart))} · WebM`
                              : 'Проект'}
                          {' · '}{formatDate(record.updatedAt)}
                        </p>
                      </div>
                      <div className="project-card__actions">
                        <button type="button" className="btn btn--dark btn--sm" onClick={() => openProject(record)}>
                          <Icon name="pen-new-square-bold-duotone" size={18} /> Открыть
                        </button>
                        <button type="button" className="icon-button icon-button--bare icon-button--danger" aria-label={`Удалить проект «${record.title}»`} title="Удалить" onClick={() => setPendingDelete(record)}>
                          <Icon name="trash-bin-minimalistic-bold-duotone" size={21} />
                        </button>
                      </div>
                    </div>
                  </article>
                ))}
              </div>
            )}
          </>
        )}
      </section>

      <Modal
        open={pendingDelete !== null}
        onClose={() => { if (!deleting) setPendingDelete(null); }}
        title="Удалить проект?"
        description="Это действие нельзя отменить на устройстве."
        size="sm"
      >
        <p className="modal-text">Проект «{pendingDelete?.title}» и его сохранённые изменения будут удалены из хранилища этого браузера. Экспортированные файлы в папке «Загрузки» останутся на месте.</p>
        <div className="modal__actions">
          <button type="button" className="btn btn--outline" onClick={() => setPendingDelete(null)} disabled={deleting}>Оставить</button>
          <button type="button" className="btn btn--danger" onClick={() => void confirmDelete()} disabled={deleting}>
            <Icon name="trash-bin-minimalistic-bold-duotone" size={19} />
            {deleting ? 'Удаляем…' : 'Удалить проект'}
          </button>
        </div>
      </Modal>
    </div>
  );
}

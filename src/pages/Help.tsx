import { Link } from 'react-router-dom';
import { Reveal } from '../components/Reveal';
import { useSeo } from '../hooks/useSeo';
import { Icon } from '../lib/icons';

const HELP_CARDS = [
  {
    icon: 'camera-bold-duotone',
    title: 'Фоторедактор',
    text: 'Загрузите фото, выберите настроение и поправьте свет. Текст и стикеры перетаскивайте прямо по холсту. Экспорт — кнопка в правом верхнем углу.',
    to: '/photo',
    action: 'Открыть фоторедактор'
  },
  {
    icon: 'videocamera-bold-duotone',
    title: 'Видеоредактор',
    text: 'Загрузите ролик, обрежьте края на дорожке, добавьте титры и цвет. Экспорт записывает выделенный фрагмент в WebM в реальном времени.',
    to: '/video',
    action: 'Открыть видео'
  },
  {
    icon: 'folder-with-files-bold-duotone',
    title: 'Проекты',
    text: 'Кнопка «Сохранить» в верхней панели редактора сохраняет работу в раздел «Мои работы». Он живёт в локальном хранилище этого браузера.',
    to: '/projects',
    action: 'К моим работам'
  }
];

const FAQ = [
  ['Куда попадают мои фото и видео?', 'В прототипе — никуда: файлы читаются и обрабатываются прямо в браузере. Сохранённые проекты лежат в IndexedDB на этом устройстве. Сервера, аккаунтов и аналитики здесь нет.'],
  ['Какие форматы изображений поддерживаются?', 'JPG, PNG, WebP, AVIF и GIF (первый кадр). Файл до 25 МБ. Если длинная сторона больше 4096 px, редактор один раз уменьшает изображение до 4096 px, чтобы работа оставалась плавной.'],
  ['Почему экспорт фото ограничен 4096 px?', 'Это сознательный баланс для локальной обработки в браузере: так редактор остаётся быстрым даже на телефоне. В платной «Мастерской» заявлен экспорт без этого ограничения.'],
  ['Почему видео экспортируется в реальном времени?', 'Прототип записывает canvas-поток через MediaRecorder: ролик воспроизводится и одновременно кодируется. Поэтому 10-секундный фрагмент занимает около 10 секунд. Не переключайте вкладку во время записи.'],
  ['В каком формате сохраняется видео?', 'WebM (VP9/VP8 + Opus при наличии звуковой дорожки). Это формат, который умеет записывать браузер без тяжёлых кодеков. MP4 появится в следующей версии видеоредактора.'],
  ['Почему видео без звука?', 'Звук попадает в экспорт, только если он есть в исходном ролике и браузер разрешает захват аудиодорожки (Chrome и Edge). Демо-ролик «Цветок» без звука.'],
  ['Работает ли сайт без интернета?', 'Да, после первого визита: service worker кэширует оболочку, шрифты, иконки и изображения. Видеофайл демо-ролика кэшируется браузером по обычным правилам.'],
  ['Где скачать Android-приложение?', 'На странице «Android» доступна тестовая debug-сборка APK. Это не Google Play; для установки понадобится разрешить установку из неизвестного источника.'],
  ['Почему шаблоны не сохраняют моё фото?', 'Шаблон открывается как новый кадр с выбранным демо-фото и слоями. Замените фото кнопкой «Заменить фото» — текст, рамка и настроение останутся, а слои можно подвинуть под новую композицию.']
];

const SHORTCUTS = [
  ['Ctrl / ⌘ + Z', 'Отменить шаг'],
  ['Ctrl / ⌘ + Shift + Z', 'Повторить шаг'],
  ['Ctrl / ⌘ + S', 'Сохранить проект'],
  ['Delete / Backspace', 'Удалить выбранный слой'],
  ['Стрелки', 'Двигать выбранный слой на 0,5%'],
  ['Shift + стрелки', 'Двигать слой на 2%'],
  ['Escape', 'Снять выделение / выйти из сравнения'],
  ['Пробел (видео)', 'Воспроизвести или поставить на паузу']
];

export default function Help() {
  useSeo({
    title: 'Помощь и частые вопросы',
    description: 'Как работает МОТИВ: импорт фото и видео, экспорт, форматы, локальное хранение проектов, горячие клавиши и ответы на частые вопросы.',
    path: '/help'
  });
  return (
    <div className="page help-page">
      <section className="container page-hero page-hero--center">
        <p className="eyebrow">Помощь</p>
        <h1 className="display page-hero__title">Всё понятно с первого раза.</h1>
        <p className="lead">Короткие ответы о том, как устроен МОТИВ. Если что-то пошло не так, начните с этих вопросов — здесь нет мелкого шрифта.</p>
      </section>
      <section className="container help-cards">
        {HELP_CARDS.map((card, index) => (
          <Reveal key={card.title} className="help-card" delay={index * 70}>
            <span className="help-card__icon"><Icon name={card.icon} size={28} /></span>
            <h2>{card.title}</h2>
            <p>{card.text}</p>
            <Link to={card.to} className="text-link">{card.action} <Icon name="arrow-right-bold" size={18} /></Link>
          </Reveal>
        ))}
      </section>
      <section className="container help-layout">
        <div>
          <Reveal className="section-heading">
            <p className="eyebrow">Вопросы и ответы</p>
            <h2 className="display section-title">Частые вопросы</h2>
          </Reveal>
          <div className="faq-list">
            {FAQ.map(([q, a], index) => (
              <Reveal key={q} delay={index * 35}>
                <details className="faq-item">
                  <summary><span>{q}</span><span className="faq-item__plus" aria-hidden="true"><Icon name="add-circle-bold-duotone" size={24} /></span></summary>
                  <p>{a}</p>
                </details>
              </Reveal>
            ))}
          </div>
        </div>
        <aside className="shortcuts-card" aria-labelledby="shortcuts-title">
          <Reveal>
            <span className="shortcuts-card__icon"><Icon name="keyboard-bold-duotone" size={26} /></span>
            <h2 id="shortcuts-title" className="display">Горячие клавиши</h2>
            <p>Для работы за компьютером. На телефоне всё доступно касанием.</p>
            <dl className="shortcut-list">
              {SHORTCUTS.map(([keys, action]) => (
                <div key={keys}><dt>{action}</dt><dd><kbd>{keys}</kbd></dd></div>
              ))}
            </dl>
            <div className="shortcuts-card__note"><Icon name="info-circle-bold-duotone" size={19} /><p>На Android-устройствах с клавиатурой работают те же сочетания в веб-версии.</p></div>
          </Reveal>
        </aside>
      </section>
      <section className="container help-contact">
        <Reveal className="inline-cta inline-cta--soft">
          <div>
            <span className="inline-cta__icon"><Icon name="chat-round-line-bold-duotone" size={28} /></span>
            <h2 className="display">Нашли ошибку или хотите задать вопрос?</h2>
            <p>Откройте issue в репозитории проекта на GitHub — так вопрос не потеряется, а ответ поможет всем.</p>
          </div>
          <a href="https://github.com/hopers64/motiv-studio/issues" target="_blank" rel="noreferrer" className="btn btn--dark btn--lg">Написать в GitHub <Icon name="arrow-right-up-bold" size={19} /></a>
        </Reveal>
      </section>
    </div>
  );
}

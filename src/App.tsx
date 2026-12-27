import { lazy, Suspense, useEffect } from 'react';
import { BrowserRouter, Route, Routes, useLocation } from 'react-router-dom';
import { SiteFooter } from './components/SiteFooter';
import { SiteHeader } from './components/SiteHeader';
import { ToastProvider } from './components/Toast';
import { BrandMark } from './components/Brand';
import Home from './pages/Home';
import Features from './pages/Features';
import Templates from './pages/Templates';
import Pricing from './pages/Pricing';
import Projects from './pages/Projects';
import Android from './pages/Android';
import Help from './pages/Help';
import Legal from './pages/Legal';
import NotFound from './pages/NotFound';

const PhotoEditor = lazy(() => import('./features/editor/photo/PhotoEditor'));
const VideoEditor = lazy(() => import('./features/editor/video/VideoEditor'));

function ScrollToTop() {
  const { pathname } = useLocation();
  useEffect(() => {
    window.scrollTo({ top: 0, left: 0, behavior: 'instant' as ScrollBehavior });
  }, [pathname]);
  return null;
}

function EditorFallback({ label }: { label: string }) {
  return (
    <div className="editor-fallback" role="status" aria-live="polite">
      <BrandMark size={46} />
      <span className="mini-loader" aria-hidden="true" />
      <p>{label}</p>
    </div>
  );
}

function AppFrame() {
  const { pathname } = useLocation();
  const isEditor = pathname === '/photo' || pathname === '/video';
  const isHome = pathname === '/';
  return (
    <>
      <a className="skip-link" href="#main-content">Перейти к содержимому</a>
      {!isEditor ? <SiteHeader /> : null}
      <div id="main-content" tabIndex={-1} className={isHome ? 'app-main app-main--home' : 'app-main'}>
        <Suspense fallback={<EditorFallback label="Открываем рабочее пространство…" />}>
          <Routes>
            <Route path="/" element={<Home />} />
            <Route path="/features" element={<Features />} />
            <Route path="/templates" element={<Templates />} />
            <Route path="/pricing" element={<Pricing />} />
            <Route path="/projects" element={<Projects />} />
            <Route path="/android" element={<Android />} />
            <Route path="/help" element={<Help />} />
            <Route path="/privacy" element={<Legal kind="privacy" />} />
            <Route path="/terms" element={<Legal kind="terms" />} />
            <Route
              path="/photo"
              element={
                <Suspense fallback={<EditorFallback label="Готовим фоторедактор…" />}>
                  <PhotoEditor />
                </Suspense>
              }
            />
            <Route
              path="/video"
              element={
                <Suspense fallback={<EditorFallback label="Готовим видеоредактор…" />}>
                  <VideoEditor />
                </Suspense>
              }
            />
            <Route path="*" element={<NotFound />} />
          </Routes>
        </Suspense>
      </div>
      {!isEditor ? <SiteFooter /> : null}
    </>
  );
}

export default function App() {
  const basename = import.meta.env.BASE_URL.replace(/\/$/, '') || '/';
  return (
    <BrowserRouter basename={basename}>
      <ToastProvider>
        <ScrollToTop />
        <AppFrame />
      </ToastProvider>
    </BrowserRouter>
  );
}

import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type CSSProperties,
  type DragEvent,
  type KeyboardEvent as ReactKeyboardEvent,
  type PointerEvent as ReactPointerEvent
} from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Brand } from '../../../components/Brand';
import { Modal } from '../../../components/Modal';
import { useToast } from '../../../components/Toast';
import { useHistory } from '../../../hooks/useHistory';
import { useSeo } from '../../../hooks/useSeo';
import { getProject, saveProject } from '../../../lib/db';
import { Icon } from '../../../lib/icons';
import { clamp, downloadBlob, formatShortTime, formatTime, slugifyFilename, uid } from '../../../lib/utils';
import { PanelIntro, RangeControl, ShapeGlyph, SwatchPicker } from '../controls';
import {
  FILTER_PRESETS,
  ZERO_ADJUSTMENTS,
  presetCssFilter,
  type Adjustments,
  type EditorPreset
} from '../filters';
import type { FontId, TextLayer } from '../photo/types';
import { VIDEO_TEMPLATES, createVideoDocument, createVideoTitleLayer, defaultVideoDocument } from './defaults';
import { drawVideoFrame, hitTestVideoLayers } from './render';
import type { VideoDocument } from './types';

type VideoTool = 'filters' | 'light' | 'titles' | 'trim' | 'sound';

const TOOLS: Array<{ id: VideoTool; label: string; icon: string }> = [
  { id: 'filters', label: 'Фильтры', icon: 'magic-stick-3-bold-duotone' },
  { id: 'light', label: 'Свет', icon: 'sun-2-bold-duotone' },
  { id: 'titles', label: 'Титры', icon: 'clapperboard-text-bold-duotone' },
  { id: 'trim', label: 'Обрезка', icon: 'scissors-bold-duotone' },
  { id: 'sound', label: 'Звук', icon: 'music-note-2-bold-duotone' }
];
const COLOR_SWATCHES = ['#ffffff', '#111a16', '#f7e77a', '#ff6a3d', '#2f49f5', '#f3f4ee', '#ffb3cf', '#a7ead0'];
const BG_SWATCHES = ['#f3f4ee', '#f7e77a', '#ff6a3d', '#2f49f5', '#111a16', '#ffb3cf', '#a7ead0', '#ffffff'];
const ACCEPTED_VIDEO = 'video/mp4,video/webm,video/quicktime,video/ogg';

function signed(value: number): string {
  return value > 0 ? `+${value}` : `${value}`;
}

function seekAndWait(video: HTMLVideoElement, time: number): Promise<void> {
  return new Promise((resolve) => {
    if (Math.abs(video.currentTime - time) < 0.02 && video.readyState >= 2) {
      resolve();
      return;
    }
    let settled = false;
    const done = () => {
      if (settled) return;
      settled = true;
      video.removeEventListener('seeked', done);
      window.clearTimeout(timer);
      resolve();
    };
    const timer = window.setTimeout(done, 1800);
    video.addEventListener('seeked', done, { once: true });
    video.currentTime = Math.max(0, time);
  });
}

function loadVideoMetadata(src: string): Promise<{ duration: number; width: number; height: number }> {
  return new Promise((resolve, reject) => {
    const video = document.createElement('video');
    video.preload = 'metadata';
    video.muted = true;
    video.playsInline = true;
    const cleanup = () => {
      video.removeAttribute('src');
      video.load();
    };
    video.onloadedmetadata = () => {
      const duration = Number.isFinite(video.duration) ? video.duration : 0;
      const width = video.videoWidth;
      const height = video.videoHeight;
      cleanup();
      if (!width || !height || !duration) reject(new Error('Не удалось определить параметры видео'));
      else resolve({ duration, width, height });
    };
    video.onerror = () => {
      cleanup();
      reject(new Error('Формат видео не поддерживается браузером. Попробуйте MP4 (H.264) или WebM.'));
    };
    video.src = src;
  });
}

function makeEven(value: number): number {
  return Math.max(2, Math.round(value / 2) * 2);
}

export default function VideoEditor() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const toast = useToast();
  const history = useHistory<VideoDocument>(() => defaultVideoDocument());
  const doc = history.present;
  const [tool, setTool] = useState<VideoTool>('filters');
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [ready, setReady] = useState(false);
  const [metaDuration, setMetaDuration] = useState(0);
  const [currentTime, setCurrentTime] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [frames, setFrames] = useState<string[]>([]);
  const [framesLoading, setFramesLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [dragOver, setDragOver] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [exportOpen, setExportOpen] = useState(false);
  const [exportProgress, setExportProgress] = useState(0);
  const [saving, setSaving] = useState(false);
  const [titleInput, setTitleInput] = useState(doc.title);
  const [currentProjectId, setCurrentProjectId] = useState<string | null>(null);
  const [createdAt, setCreatedAt] = useState<number | null>(null);

  const videoRef = useRef<HTMLVideoElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const timelineRef = useRef<HTMLDivElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const paintRef = useRef<() => void>(() => undefined);
  const rafRef = useRef(0);
  const exportRafRef = useRef(0);
  const dragRef = useRef<{ id: string; offsetX: number; offsetY: number } | null>(null);
  const trimDragRef = useRef<'seek' | 'start' | 'end' | null>(null);
  const lastUiTickRef = useRef(0);
  const cancelExportRef = useRef(false);
  const objectUrlRef = useRef<string | null>(null);
  const uploadedBlobRef = useRef<Blob | null>(null);
  const skipLoadRef = useRef<string | null>(null);
  const prevSrcRef = useRef(doc.src);
  const exportingRef = useRef(false);
  const docRef = useRef(doc);
  docRef.current = doc;
  exportingRef.current = exporting;

  useSeo({
    title: `${doc.title || 'Видеоредактор'} — видеоредактор`,
    description: 'Монтируйте видео в браузере: фильтры, свет, титры, обрезка и экспорт WebM без водяных знаков.',
    path: '/video',
    noindex: true
  });

  const selectedLayer = doc.layers.find((layer) => layer.id === selectedId) ?? null;
  const aspect = doc.width > 0 && doc.height > 0 ? doc.width / doc.height : 16 / 9;
  const duration = metaDuration || doc.duration || 0;
  const canExportVideo = typeof window !== 'undefined' && typeof MediaRecorder !== 'undefined';

  useEffect(() => {
    setTitleInput(doc.title);
  }, [doc.title]);

  useEffect(() => {
    if (selectedId && !doc.layers.some((layer) => layer.id === selectedId)) setSelectedId(null);
  }, [doc.layers, selectedId]);

  // Load a saved video project when ?project= is present.
  useEffect(() => {
    const projectId = params.get('project');
    if (!projectId || skipLoadRef.current === projectId) {
      if (skipLoadRef.current === projectId) skipLoadRef.current = null;
      return;
    }
    let active = true;
    getProject(projectId)
      .then((record) => {
        if (!active) return;
        if (!record || record.doc.kind !== 'video') {
          toast('Видеопроект не найден', 'error');
          return;
        }
        let src = record.doc.src;
        if (record.videoBlob) {
          if (objectUrlRef.current) URL.revokeObjectURL(objectUrlRef.current);
          src = URL.createObjectURL(record.videoBlob);
          objectUrlRef.current = src;
          uploadedBlobRef.current = record.videoBlob;
        }
        history.reset({ ...record.doc, src });
        setCurrentProjectId(record.id);
        setCreatedAt(record.createdAt);
        setSelectedId(null);
        setTool('filters');
      })
      .catch(() => {
        if (active) toast('Не удалось открыть видеопроект', 'error');
      });
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  useEffect(() => {
    return () => {
      cancelAnimationFrame(rafRef.current);
      cancelAnimationFrame(exportRafRef.current);
      if (objectUrlRef.current) URL.revokeObjectURL(objectUrlRef.current);
    };
  }, []);

  // Reset transient state only when the source actually changes. A layout effect
  // avoids wiping metadata that a fast local cache can deliver before paint.
  useLayoutEffect(() => {
    if (prevSrcRef.current === doc.src) return;
    prevSrcRef.current = doc.src;
    setReady(false);
    setLoadError(null);
    setPlaying(false);
    setCurrentTime(0);
    setMetaDuration(0);
    setFrames([]);
    setFramesLoading(true);
  }, [doc.src]);

  // Preview audio follows the document, except while an export captures the original track.
  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;
    video.volume = clamp(doc.volume, 0, 1);
    if (!exporting) video.muted = doc.muted;
  }, [doc.volume, doc.muted, exporting]);

  const paintPreview = useCallback(() => {
    const video = videoRef.current;
    const canvas = canvasRef.current;
    if (!video || !canvas) return;
    const current = docRef.current;
    const ratio = current.width > 0 && current.height > 0 ? current.width / current.height : 16 / 9;
    const maxDim = 1280;
    const targetW = ratio >= 1 ? maxDim : makeEven(maxDim * ratio);
    const targetH = ratio >= 1 ? makeEven(maxDim / ratio) : maxDim;
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }
    drawVideoFrame(canvas, video, current, {
      selectedId,
      showSelection: tool === 'titles'
    });
  }, [selectedId, tool]);
  paintRef.current = paintPreview;

  useEffect(() => {
    if (!ready) return;
    const frame = requestAnimationFrame(() => paintRef.current());
    return () => cancelAnimationFrame(frame);
  }, [doc, ready, paintPreview]);

  const stopLoop = useCallback(() => {
    cancelAnimationFrame(rafRef.current);
  }, []);

  const startLoop = useCallback(() => {
    cancelAnimationFrame(rafRef.current);
    const step = () => {
      const video = videoRef.current;
      if (!video || video.paused) return;
      const end = docRef.current.trimEnd;
      if (Number.isFinite(end) && video.currentTime >= end - 0.015) {
        video.pause();
        setPlaying(false);
        paintRef.current();
        return;
      }
      paintRef.current();
      const now = performance.now();
      if (now - lastUiTickRef.current > 80) {
        lastUiTickRef.current = now;
        setCurrentTime(video.currentTime);
      }
      rafRef.current = requestAnimationFrame(step);
    };
    rafRef.current = requestAnimationFrame(step);
  }, []);

  const handleLoadedMetadata = () => {
    const video = videoRef.current;
    if (!video) return;
    const durationValue = Number.isFinite(video.duration) ? video.duration : 0;
    const width = video.videoWidth || 960;
    const height = video.videoHeight || 540;
    setReady(true);
    setMetaDuration(durationValue);
    setLoadError(null);
    if (!docRef.current.duration || docRef.current.duration <= 0) {
      history.set((current) => ({
        ...current,
        duration: durationValue,
        width,
        height,
        trimStart: 0,
        trimEnd: durationValue
      }));
    } else if (Math.abs(docRef.current.width - width) > 1 || Math.abs(docRef.current.height - height) > 1) {
      history.set((current) => ({ ...current, width, height }));
    }
    try {
      video.currentTime = clamp(docRef.current.trimStart, 0, Math.max(0, durationValue - 0.01));
    } catch {
      // Some browsers reject a seek until data is ready; loadeddata will repaint.
    }
  };

  // Native listeners are attached after commit and immediately re-check readyState.
  // A fast local cache can deliver metadata before React's synthetic listener is ready.
  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;
    const onMeta = () => handleLoadedMetadata();
    const onData = () => {
      setReady(true);
      requestAnimationFrame(() => paintRef.current());
    };
    video.addEventListener('loadedmetadata', onMeta);
    video.addEventListener('loadeddata', onData);
    if (video.readyState >= 1) onMeta();
    if (video.readyState >= 2) onData();
    return () => {
      video.removeEventListener('loadedmetadata', onMeta);
      video.removeEventListener('loadeddata', onData);
    };
    // handleLoadedMetadata reads the latest document from docRef.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [doc.src]);

  const seekTo = useCallback((time: number) => {
    const video = videoRef.current;
    if (!video || !Number.isFinite(duration)) return;
    const next = clamp(time, 0, Math.max(0, duration));
    try {
      video.currentTime = next;
    } catch {
      // Ignore seek before metadata is available.
    }
    setCurrentTime(next);
  }, [duration]);

  const togglePlay = useCallback(() => {
    const video = videoRef.current;
    if (!video || !ready) return;
    if (video.paused) {
      if (!Number.isFinite(docRef.current.trimEnd) || docRef.current.trimEnd - docRef.current.trimStart < 0.1) {
        toast('Сначала оставьте в обрезке хотя бы 0,2 секунды', 'error');
        return;
      }
      if (video.currentTime < docRef.current.trimStart || video.currentTime >= docRef.current.trimEnd - 0.03) {
        video.currentTime = docRef.current.trimStart;
      }
      video.muted = docRef.current.muted;
      video.volume = clamp(docRef.current.volume, 0, 1);
      video
        .play()
        .then(() => {
          setPlaying(true);
          startLoop();
        })
        .catch(() => toast('Не удалось запустить воспроизведение', 'error'));
    } else {
      video.pause();
      setPlaying(false);
      stopLoop();
    }
  }, [ready, startLoop, stopLoop, toast]);

  const patchDoc = useCallback(
    (patch: Partial<VideoDocument>, coalesce?: string) => {
      history.set((current) => ({ ...current, ...patch }), coalesce);
    },
    [history]
  );

  const updateLayer = useCallback(
    (id: string, patch: Partial<TextLayer>, coalesce?: string) => {
      history.set(
        (current) => ({
          ...current,
          layers: current.layers.map((layer) => (layer.id === id ? { ...layer, ...patch } : layer))
        }),
        coalesce
      );
    },
    [history]
  );

  const addTitle = () => {
    const layer = createVideoTitleLayer({ x: 0.5, y: doc.layers.length > 0 ? 0.6 : 0.78 });
    patchDoc({ layers: [...doc.layers, layer] });
    setSelectedId(layer.id);
    setTool('titles');
  };

  const deleteLayer = useCallback(
    (id: string) => {
      if (!docRef.current.layers.some((layer) => layer.id === id)) return;
      history.set((current) => ({ ...current, layers: current.layers.filter((layer) => layer.id !== id) }));
      setSelectedId((current) => (current === id ? null : current));
    },
    [history]
  );

  const duplicateLayer = (id: string) => {
    const source = docRef.current.layers.find((layer) => layer.id === id);
    if (!source) return;
    const copy = { ...source, id: uid('vt'), x: clamp(source.x + 0.035, 0.02, 0.98), y: clamp(source.y + 0.035, 0.02, 0.98) };
    patchDoc({ layers: [...docRef.current.layers, copy] });
    setSelectedId(copy.id);
  };

  const reorderLayer = (id: string, dir: -1 | 1) => {
    const index = docRef.current.layers.findIndex((layer) => layer.id === id);
    const target = index + dir;
    if (index < 0 || target < 0 || target >= docRef.current.layers.length) return;
    const layers = [...docRef.current.layers];
    [layers[index], layers[target]] = [layers[target], layers[index]];
    patchDoc({ layers });
  };

  const handleUpload = useCallback(
    async (file: File) => {
      if (!file.type.startsWith('video/')) {
        toast('Это не видео. Выберите MP4, WebM или MOV.', 'error');
        return;
      }
      if (file.size > 300 * 1024 * 1024) {
        toast('Видео больше 300 МБ. Для локального монтажа выберите файл поменьше.', 'error');
        return;
      }
      const url = URL.createObjectURL(file);
      try {
        const meta = await loadVideoMetadata(url);
        if (objectUrlRef.current) URL.revokeObjectURL(objectUrlRef.current);
        objectUrlRef.current = url;
        uploadedBlobRef.current = file;
        const next = createVideoDocument(url, file.name, meta.duration, meta.width, meta.height, {
          title: file.name.replace(/\.[^.]+$/, '').slice(0, 40) || 'Новый ролик'
        });
        history.reset(next);
        setSelectedId(null);
        setTool('filters');
        setCurrentProjectId(null);
        setCreatedAt(null);
        setPlaying(false);
        stopLoop();
        skipLoadRef.current = null;
        navigate('/video', { replace: true });
        toast('Видео открыто. Можно обрезать, красить и добавлять титры.', 'success');
      } catch (error) {
        URL.revokeObjectURL(url);
        toast(error instanceof Error ? error.message : 'Не удалось открыть видео', 'error');
      }
    },
    [history, navigate, stopLoop, toast]
  );

  // Generate a film strip of real frames from the clip.
  useEffect(() => {
    if (!ready || !duration || !Number.isFinite(duration)) return;
    let cancelled = false;
    const temp = document.createElement('video');
    temp.src = doc.src;
    temp.muted = true;
    temp.playsInline = true;
    temp.preload = 'auto';
    const cleanup = () => {
      temp.onloadedmetadata = null;
      temp.onseeked = null;
      temp.onerror = null;
      temp.removeAttribute('src');
      temp.load();
    };
    const seekTemp = (time: number) =>
      new Promise<void>((resolve) => {
        let done = false;
        const finish = () => {
          if (done) return;
          done = true;
          temp.removeEventListener('seeked', finish);
          window.clearTimeout(timeout);
          resolve();
        };
        const timeout = window.setTimeout(finish, 1500);
        temp.addEventListener('seeked', finish, { once: true });
        try {
          temp.currentTime = time;
        } catch {
          finish();
        }
      });
    temp.onloadedmetadata = async () => {
      try {
        const count = 10;
        const canvas = document.createElement('canvas');
        canvas.width = 160;
        canvas.height = 100;
        const ctx = canvas.getContext('2d');
        if (!ctx) throw new Error('no ctx');
        const collected: string[] = [];
        for (let index = 0; index < count; index += 1) {
          if (cancelled) return;
          await seekTemp(((index + 0.5) / count) * duration);
          ctx.fillStyle = '#111a16';
          ctx.fillRect(0, 0, canvas.width, canvas.height);
          const sourceRatio = (temp.videoWidth || 16) / (temp.videoHeight || 9);
          const boxRatio = canvas.width / canvas.height;
          let dw = canvas.width;
          let dh = canvas.height;
          let dx = 0;
          let dy = 0;
          if (sourceRatio > boxRatio) {
            dw = canvas.height * sourceRatio;
            dx = (canvas.width - dw) / 2;
          } else {
            dh = canvas.width / sourceRatio;
            dy = (canvas.height - dh) / 2;
          }
          try {
            ctx.drawImage(temp, dx, dy, dw, dh);
          } catch {
            // A frame may not be ready yet; the neutral tile still keeps the timeline usable.
          }
          collected.push(canvas.toDataURL('image/jpeg', 0.62));
        }
        if (!cancelled) setFrames(collected);
      } catch {
        // Timeline still works without thumbnails.
      } finally {
        if (!cancelled) setFramesLoading(false);
        cleanup();
      }
    };
    temp.onerror = () => {
      if (!cancelled) setFramesLoading(false);
      cleanup();
    };
    return () => {
      cancelled = true;
      cleanup();
    };
  }, [doc.src, ready, duration]);

  const canvasPointToNormalized = (clientX: number, clientY: number) => {
    const canvas = canvasRef.current;
    if (!canvas) return null;
    const rect = canvas.getBoundingClientRect();
    return {
      x: clamp((clientX - rect.left) / rect.width, 0, 1),
      y: clamp((clientY - rect.top) / rect.height, 0, 1)
    };
  };

  const handleCanvasPointerDown = (event: ReactPointerEvent<HTMLCanvasElement>) => {
    if (tool !== 'titles' || !ready) return;
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    const point = canvasPointToNormalized(event.clientX, event.clientY);
    if (!canvas || !ctx || !point) return;
    const hit = hitTestVideoLayers(ctx, doc.layers, canvas.width, canvas.height, point.x * canvas.width, point.y * canvas.height);
    if (!hit) {
      setSelectedId(null);
      return;
    }
    setSelectedId(hit.id);
    dragRef.current = { id: hit.id, offsetX: point.x - hit.x, offsetY: point.y - hit.y };
    setDragging(true);
    event.currentTarget.setPointerCapture(event.pointerId);
  };

  const handleCanvasPointerMove = (event: ReactPointerEvent<HTMLCanvasElement>) => {
    const drag = dragRef.current;
    if (!drag) return;
    const point = canvasPointToNormalized(event.clientX, event.clientY);
    if (!point) return;
    updateLayer(drag.id, { x: clamp(point.x - drag.offsetX, -0.05, 1.05), y: clamp(point.y - drag.offsetY, -0.05, 1.05) }, `drag-${drag.id}`);
  };

  const endCanvasDrag = (event?: ReactPointerEvent<HTMLCanvasElement>) => {
    if (!dragRef.current) return;
    dragRef.current = null;
    setDragging(false);
    history.seal();
    if (event && event.currentTarget.hasPointerCapture(event.pointerId)) event.currentTarget.releasePointerCapture(event.pointerId);
  };

  const handleCanvasKeyDown = (event: ReactKeyboardEvent<HTMLCanvasElement>) => {
    if (!selectedId) return;
    const step = event.shiftKey ? 0.02 : 0.005;
    let dx = 0;
    let dy = 0;
    if (event.key === 'ArrowLeft') dx = -step;
    else if (event.key === 'ArrowRight') dx = step;
    else if (event.key === 'ArrowUp') dy = -step;
    else if (event.key === 'ArrowDown') dy = step;
    else if (event.key === 'Delete' || event.key === 'Backspace') {
      event.preventDefault();
      deleteLayer(selectedId);
      return;
    } else if (event.key === 'Escape') {
      setSelectedId(null);
      return;
    } else {
      return;
    }
    event.preventDefault();
    const layer = docRef.current.layers.find((item) => item.id === selectedId);
    if (!layer) return;
    updateLayer(selectedId, { x: clamp(layer.x + dx, -0.05, 1.05), y: clamp(layer.y + dy, -0.05, 1.05) }, `nudge-${selectedId}`);
  };

  const handleTimelinePointerDown = (event: ReactPointerEvent<HTMLDivElement>) => {
    if (!duration || !Number.isFinite(duration)) return;
    const target = event.target as HTMLElement;
    const handle = target.closest<HTMLElement>('[data-handle]')?.dataset.handle;
    trimDragRef.current = handle === 'start' ? 'start' : handle === 'end' ? 'end' : 'seek';
    event.currentTarget.setPointerCapture(event.pointerId);
    applyTimelinePointer(event.clientX);
  };

  const applyTimelinePointer = (clientX: number) => {
    const track = timelineRef.current;
    const mode = trimDragRef.current;
    if (!track || !mode || !duration) return;
    const rect = track.getBoundingClientRect();
    const time = clamp((clientX - rect.left) / rect.width, 0, 1) * duration;
    const current = docRef.current;
    if (mode === 'seek') {
      seekTo(time);
    } else if (mode === 'start') {
      const next = clamp(time, 0, Math.max(0, current.trimEnd - 0.2));
      history.set((d) => ({ ...d, trimStart: next }), 'trim-start');
      if (videoRef.current && videoRef.current.currentTime < next) seekTo(next);
      setCurrentTime(next);
    } else {
      const next = clamp(time, Math.min(duration, current.trimStart + 0.2), duration);
      history.set((d) => ({ ...d, trimEnd: next }), 'trim-end');
      if (videoRef.current && videoRef.current.currentTime > next) seekTo(next);
    }
  };

  const handleTimelinePointerMove = (event: ReactPointerEvent<HTMLDivElement>) => {
    if (trimDragRef.current) applyTimelinePointer(event.clientX);
  };

  const endTimelineDrag = (event?: ReactPointerEvent<HTMLDivElement>) => {
    if (!trimDragRef.current) return;
    trimDragRef.current = null;
    history.seal();
    if (event && event.currentTarget.hasPointerCapture(event.pointerId)) event.currentTarget.releasePointerCapture(event.pointerId);
  };

  const nudgeTrim = (handle: 'start' | 'end', delta: number) => {
    const current = docRef.current;
    if (handle === 'start') {
      const value = clamp(current.trimStart + delta, 0, Math.max(0, current.trimEnd - 0.2));
      patchDoc({ trimStart: value });
    } else {
      const value = clamp(current.trimEnd + delta, Math.min(duration, current.trimStart + 0.2), duration);
      patchDoc({ trimEnd: value });
    }
  };

  const updateAdjustment = (key: keyof Adjustments, value: number) => {
    history.set((current) => ({ ...current, adjustments: { ...current.adjustments, [key]: value } }), `adj-${key}`);
  };

  const handleSave = useCallback(async () => {
    const video = videoRef.current;
    const canvas = canvasRef.current;
    if (!video || !canvas || !ready || saving) return;
    setSaving(true);
    try {
      const current = docRef.current;
      const thumb = document.createElement('canvas');
      const width = 560;
      const height = Math.max(1, Math.round(width / (current.width / current.height || 16 / 9)));
      drawVideoFrame(thumb, video, current, { width, height });
      const thumbnail = thumb.toDataURL('image/jpeg', 0.82);
      let blob = uploadedBlobRef.current;
      if (!blob && !current.src.startsWith('blob:')) {
        try {
          const response = await fetch(current.src);
          if (response.ok) blob = await response.blob();
        } catch {
          blob = null;
        }
      }
      const id = currentProjectId ?? uid('prj');
      const now = Date.now();
      const isNew = !currentProjectId;
      const storedDoc: VideoDocument = { ...current, src: blob ? '' : current.src, title: current.title || 'Новый ролик' };
      await saveProject({
        id,
        kind: 'video',
        title: storedDoc.title,
        thumbnail,
        createdAt: createdAt ?? now,
        updatedAt: now,
        doc: storedDoc,
        videoBlob: blob ?? undefined
      });
      setCurrentProjectId(id);
      if (isNew) setCreatedAt(now);
      skipLoadRef.current = id;
      navigate(`/video?project=${id}`, { replace: true });
      toast(isNew ? 'Ролик сохранён в «Мои работы»' : 'Изменения сохранены');
    } catch {
      toast('Не удалось сохранить ролик. Возможно, файл слишком большой для хранилища браузера.', 'error');
    } finally {
      setSaving(false);
    }
  }, [createdAt, currentProjectId, navigate, ready, saving, toast]);

  const finishExport = () => {
    cancelAnimationFrame(exportRafRef.current);
    setExporting(false);
    setExportOpen(false);
    setExportProgress(0);
    const video = videoRef.current;
    if (video) {
      video.muted = docRef.current.muted;
      video.volume = clamp(docRef.current.volume, 0, 1);
    }
  };

  const startExport = async () => {
    const video = videoRef.current;
    if (!video || !ready || exporting) return;
    const anyVideo = video as HTMLVideoElement & {
      captureStream?: () => MediaStream;
      mozCaptureStream?: () => MediaStream;
    };
    if (typeof MediaRecorder === 'undefined' || typeof HTMLCanvasElement.prototype.captureStream !== 'function') {
      toast('Этот браузер не умеет собирать видео. Откройте проект в актуальном Chrome или Edge.', 'error');
      return;
    }
    const current = docRef.current;
    if (current.trimEnd - current.trimStart < 0.2) {
      toast('Оставьте в ролике хотя бы 0,2 секунды', 'error');
      return;
    }
    video.pause();
    stopLoop();
    cancelExportRef.current = false;
    setExportProgress(0);
    setExportOpen(true);
    setExporting(true);

    const ratio = (video.videoWidth || current.width || 16) / (video.videoHeight || current.height || 9);
    const sourceWidth = video.videoWidth || current.width || 960;
    const wantedWidth = sourceWidth < 640 ? Math.min(1280, sourceWidth * 2) : Math.min(1280, sourceWidth);
    const targetW = makeEven(wantedWidth);
    const targetH = makeEven(targetW / ratio);
    const exportCanvas = document.createElement('canvas');
    exportCanvas.width = targetW;
    exportCanvas.height = targetH;
    drawVideoFrame(exportCanvas, video, current);

    await seekAndWait(video, current.trimStart);
    drawVideoFrame(exportCanvas, video, current);

    const canvasStream = exportCanvas.captureStream(30);
    const tracks: MediaStreamTrack[] = [...canvasStream.getVideoTracks()];
    let audioTracks: MediaStreamTrack[] = [];
    if (!current.muted) {
      try {
        const capture = anyVideo.captureStream?.bind(video) ?? anyVideo.mozCaptureStream?.bind(video);
        if (capture) {
          const sourceStream = capture();
          audioTracks = sourceStream.getAudioTracks();
          tracks.push(...audioTracks);
        }
      } catch {
        audioTracks = [];
      }
    }
    const stream = new MediaStream(tracks);
    const candidates = ['video/webm;codecs=vp9,opus', 'video/webm;codecs=vp8,opus', 'video/webm'];
    const mimeType = candidates.find((candidate) => MediaRecorder.isTypeSupported(candidate));
    let recorder: MediaRecorder;
    try {
      recorder = new MediaRecorder(stream, { ...(mimeType ? { mimeType } : {}), videoBitsPerSecond: 5_000_000 });
    } catch {
      recorder = new MediaRecorder(stream);
    }
    const chunks: Blob[] = [];
    recorder.ondataavailable = (event) => {
      if (event.data.size > 0) chunks.push(event.data);
    };
    const stopRecording = () => {
      cancelAnimationFrame(exportRafRef.current);
      try {
        if (recorder.state !== 'inactive') recorder.stop();
      } catch {
        // Ignore an already stopped recorder.
      }
    };
    const stopped = new Promise<void>((resolve) => {
      recorder.onstop = () => resolve();
    });
    video.onended = () => stopRecording();
    video.muted = current.muted;
    video.volume = clamp(current.volume, 0, 1);
    recorder.start(250);
    const startedAt = performance.now();
    let lastUi = 0;
    const exportTick = () => {
      if (cancelExportRef.current) {
        stopRecording();
        return;
      }
      drawVideoFrame(exportCanvas, video, current);
      const span = Math.max(0.01, current.trimEnd - current.trimStart);
      const progress = clamp((video.currentTime - current.trimStart) / span, 0, 1);
      const now = performance.now();
      if (now - lastUi > 100) {
        lastUi = now;
        setExportProgress(Math.round(progress * 100));
      }
      if (video.currentTime >= current.trimEnd - 0.02 || video.ended || now - startedAt > (span + 8) * 1000) {
        stopRecording();
        return;
      }
      exportRafRef.current = requestAnimationFrame(exportTick);
    };
    video
      .play()
      .then(() => {
        exportRafRef.current = requestAnimationFrame(exportTick);
      })
      .catch(() => stopRecording());
    await stopped;
    try {
      video.pause();
    } catch {
      // Ignore pause failures after recording.
    }
    video.onended = null;
    canvasStream.getTracks().forEach((track) => track.stop());
    audioTracks.forEach((track) => track.stop());
    const cancelled = cancelExportRef.current;
    finishExport();
    if (cancelled) {
      toast('Экспорт отменён', 'info');
      return;
    }
    if (!chunks.length) {
      toast('Не удалось записать видео. Попробуйте ещё раз или выберите Chrome.', 'error');
      return;
    }
    const blob = new Blob(chunks, { type: 'video/webm' });
    downloadBlob(blob, `${slugifyFilename(current.title || 'motiv')}-motiv.webm`);
    toast(`Видео готово: ${targetW} × ${targetH}, WebM${current.muted ? ' без звука' : ''}`);
  };

  const cancelExport = () => {
    cancelExportRef.current = true;
    try {
      videoRef.current?.pause();
    } catch {
      // The recording loop also checks the cancel flag.
    }
  };

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setDragOver(false);
    const file = event.dataTransfer.files?.[0];
    if (file) void handleUpload(file);
  };

  // Keyboard shortcuts: Space toggles playback, arrows nudge a title, Ctrl+Z/Y step history.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const typing = target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable);
      if (typing) return;
      if (document.querySelector('dialog[open]')) return;
      const mod = event.ctrlKey || event.metaKey;
      if (mod && event.key.toLowerCase() === 'z') {
        event.preventDefault();
        if (event.shiftKey) history.redo();
        else history.undo();
      } else if (mod && event.key.toLowerCase() === 'y') {
        event.preventDefault();
        history.redo();
      } else if (mod && event.key.toLowerCase() === 's') {
        event.preventDefault();
        void handleSave();
      } else if (event.key === ' ' && !selectedId) {
        event.preventDefault();
        togglePlay();
      } else if (event.key === ' ' && event.target === videoRef.current) {
        event.preventDefault();
        togglePlay();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [handleSave, history, selectedId, togglePlay]);

  const resetLook = () => patchDoc({ preset: 'original', adjustments: { ...ZERO_ADJUSTMENTS } });
  const progressPercent = duration > 0 ? clamp((currentTime / duration) * 100, 0, 100) : 0;
  const startPercent = duration > 0 ? clamp((doc.trimStart / duration) * 100, 0, 100) : 0;
  const endPercent = duration > 0 ? clamp((doc.trimEnd / duration) * 100, 0, 100) : 100;
  const selectedText = selectedLayer?.type === 'text' ? selectedLayer : null;

  return (
    <div className="editor-app editor-app--video">
      <header className="editor-bar">
        <div className="editor-bar__left">
          <Brand markSize={34} />
          <span className="editor-bar__divider" aria-hidden="true" />
          <span className="editor-bar__kind editor-bar__kind--video">
            <Icon name="videocamera-bold-duotone" size={19} />
            Видео
          </span>
          <input
            className="editor-title"
            aria-label="Название ролика"
            value={titleInput}
            maxLength={60}
            onChange={(event) => {
              setTitleInput(event.target.value);
              patchDoc({ title: event.target.value }, 'title');
            }}
            onBlur={history.seal}
          />
        </div>
        <div className="editor-bar__right">
          <div className="editor-history" role="group" aria-label="История изменений">
            <button type="button" className="icon-button icon-button--bare" aria-label="Отменить (Ctrl+Z)" disabled={!history.canUndo} onClick={history.undo}>
              <Icon name="undo-left-round-bold-duotone" size={22} />
            </button>
            <button type="button" className="icon-button icon-button--bare" aria-label="Повторить (Ctrl+Shift+Z)" disabled={!history.canRedo} onClick={history.redo}>
              <Icon name="undo-right-round-bold-duotone" size={22} />
            </button>
          </div>
          <button type="button" className="btn btn--outline btn--sm editor-save" onClick={() => void handleSave()} disabled={saving || !ready} aria-label="Сохранить проект">
            <Icon name="folder-check-bold-duotone" size={19} />
            <span>{saving ? 'Сохраняем…' : 'Сохранить'}</span>
          </button>
          <button type="button" className="btn btn--primary btn--sm" onClick={() => void startExport()} disabled={!ready || exporting || !canExportVideo}>
            <Icon name="download-minimalistic-bold-duotone" size={20} />
            <span>Экспорт</span>
          </button>
        </div>
      </header>

      <div className="editor-workspace">
        <nav className="tool-rail" aria-label="Инструменты видеоредактора">
          <div className="tool-rail__tools">
            {TOOLS.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`tool-button ${tool === item.id ? 'is-active' : ''}`}
                aria-pressed={tool === item.id}
                onClick={() => {
                  setTool(item.id);
                  if (item.id !== 'titles') setSelectedId(null);
                }}
              >
                <Icon name={item.icon} size={25} />
                <span>{item.label}</span>
              </button>
            ))}
          </div>
          <button type="button" className="tool-button tool-button--upload" onClick={() => fileInputRef.current?.click()}>
            <Icon name="upload-minimalistic-bold-duotone" size={25} />
            <span>Загрузить</span>
          </button>
        </nav>

        <main className="workspace-stage video-workspace" aria-label="Видеопредпросмотр и таймлайн">
          <div
            className={`video-stage ${dragOver ? 'is-dragover' : ''}`}
            onDragEnter={(event) => {
              event.preventDefault();
              setDragOver(true);
            }}
            onDragOver={(event) => event.preventDefault()}
            onDragLeave={(event) => {
              if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setDragOver(false);
            }}
            onDrop={handleDrop}
          >
            <video
              ref={videoRef}
              className="video-source"
              src={doc.src || undefined}
              playsInline
              preload="auto"
              aria-hidden="true"
              onSeeked={() => requestAnimationFrame(() => paintRef.current())}
              onTimeUpdate={() => {
                if (!exportingRef.current) {
                  paintRef.current();
                  const v = videoRef.current;
                  if (v) setCurrentTime(v.currentTime);
                }
              }}
              onPlay={() => {
                setPlaying(true);
                if (!exportingRef.current) startLoop();
              }}
              onPause={() => {
                setPlaying(false);
                stopLoop();
                paintRef.current();
              }}
              onEnded={() => {
                setPlaying(false);
                stopLoop();
                paintRef.current();
              }}
              onError={() => {
                setLoadError('Не удалось открыть видео. Замените файл или попробуйте MP4 (H.264) / WebM.');
              }}
            />
            <div className="video-stage__top">
              <span className="video-pill"><Icon name="videocamera-bold-duotone" size={17} /> {formatShortTime(currentTime)}</span>
              {doc.muted ? <span className="video-pill"><Icon name="volume-cross-bold-duotone" size={17} /> без звука</span> : null}
              {framesLoading && ready ? <span className="video-pill"><span className="mini-loader mini-loader--tiny" aria-hidden="true" /> кадры ленты</span> : null}
            </div>
            {loadError ? (
              <div className="video-error" role="alert">
                <Icon name="danger-circle-bold-duotone" size={38} />
                <strong>Видео не открылось</strong>
                <p>{loadError}</p>
                <button type="button" className="btn btn--dark btn--sm" onClick={() => fileInputRef.current?.click()}>Выбрать другое видео</button>
              </div>
            ) : null}
            {!ready && !loadError ? (
              <div className="video-loading" role="status">
                <span className="mini-loader" aria-hidden="true" />
                Готовим видеопредпросмотр…
              </div>
            ) : null}
            <div className="video-frame" style={{ aspectRatio: `${aspect}`, opacity: ready ? 1 : 0 }}>
              <canvas
                ref={canvasRef}
                tabIndex={0}
                className={`video-canvas ${dragging ? 'is-dragging' : ''}`}
                aria-label="Кадр видео. В режиме титров нажмите на надпись, чтобы выбрать и перетащить её. Стрелки двигают выбранный слой, Delete удаляет."
                onPointerDown={handleCanvasPointerDown}
                onPointerMove={handleCanvasPointerMove}
                onPointerUp={endCanvasDrag}
                onPointerCancel={endCanvasDrag}
                onKeyDown={handleCanvasKeyDown}
              />
              <div className="video-frame__vignette" aria-hidden="true" />
            </div>
            {dragOver ? (
              <div className="drop-overlay" aria-hidden="true">
                <Icon name="videocamera-plus-bold-duotone" size={46} />
                <strong>Отпустите — откроем видео</strong>
                <span>MP4, WebM или MOV · до 300 МБ</span>
              </div>
            ) : null}
            <input
              ref={fileInputRef}
              className="visually-hidden"
              type="file"
              accept={ACCEPTED_VIDEO}
              aria-label="Загрузить видео с устройства"
              onChange={(event) => {
                const file = event.target.files?.[0];
                event.target.value = '';
                if (file) void handleUpload(file);
              }}
            />
            <button type="button" className="stage-replace" onClick={() => fileInputRef.current?.click()}>
              <Icon name="videocamera-plus-bold-duotone" size={19} />
              Заменить видео
            </button>
            <span className="stage-size">{doc.width || 16 * 60} × {doc.height || 9 * 60} · {formatShortTime(duration)}</span>
          </div>

          <div className="video-controls">
            <button type="button" className="play-button" onClick={togglePlay} disabled={!ready} aria-label={playing ? 'Пауза' : 'Воспроизвести ролик'}>
              <Icon name={playing ? 'pause-bold' : 'play-bold'} size={24} />
            </button>
            <div className="video-time" aria-live="off">
              <strong>{formatShortTime(currentTime)}</strong>
              <span>/ {formatShortTime(duration)}</span>
            </div>
            <input
              className="video-scrubber"
              type="range"
              aria-label="Позиция в ролике"
              min={0}
              max={Math.max(0.01, duration)}
              step={0.01}
              value={clamp(currentTime, 0, Math.max(0.01, duration))}
              disabled={!ready || exporting}
              style={{ '--scrub': `${progressPercent}%` } as CSSProperties}
              onChange={(event) => seekTo(Number(event.target.value))}
            />
            <span className="video-controls__hint">Пробел — play / pause</span>
          </div>

          <div className="video-timeline" aria-label="Таймлайн">
            <div className="video-timeline__head">
              <span><Icon name="clapperboard-bold-duotone" size={18} /> Дорожка ролика</span>
              <span>{formatTime(doc.trimEnd - doc.trimStart)} в экспорте</span>
            </div>
            <div
              ref={timelineRef}
              className="timeline-track"
              onPointerDown={handleTimelinePointerDown}
              onPointerMove={handleTimelinePointerMove}
              onPointerUp={endTimelineDrag}
              onPointerCancel={endTimelineDrag}
            >
              <div className="timeline-frames" aria-hidden="true">
                {frames.length > 0
                  ? frames.map((frame, index) => <img key={index} src={frame} alt="" draggable={false} />)
                  : Array.from({ length: 10 }, (_, index) => <span key={index} className={`timeline-placeholder ${framesLoading ? 'is-loading' : ''}`} />)}
              </div>
              <div className="timeline-dim" style={{ left: 0, width: `${startPercent}%` }} aria-hidden="true" />
              <div className="timeline-dim" style={{ left: `${endPercent}%`, right: 0 }} aria-hidden="true" />
              <div className="timeline-range" style={{ left: `${startPercent}%`, width: `${Math.max(0, endPercent - startPercent)}%` }} aria-hidden="true" />
              <button
                type="button"
                className="timeline-handle timeline-handle--start"
                data-handle="start"
                style={{ left: `${startPercent}%` }}
                aria-label={`Начало обрезки: ${formatShortTime(doc.trimStart)}. Стрелки меняют на 0,1 секунды`}
                onKeyDown={(event) => {
                  if (event.key === 'ArrowLeft') {
                    event.preventDefault();
                    nudgeTrim('start', -0.1);
                  } else if (event.key === 'ArrowRight') {
                    event.preventDefault();
                    nudgeTrim('start', 0.1);
                  }
                }}
              >
                <span aria-hidden="true" />
              </button>
              <button
                type="button"
                className="timeline-handle timeline-handle--end"
                data-handle="end"
                style={{ left: `${endPercent}%` }}
                aria-label={`Конец обрезки: ${formatShortTime(doc.trimEnd)}. Стрелки меняют на 0,1 секунды`}
                onKeyDown={(event) => {
                  if (event.key === 'ArrowLeft') {
                    event.preventDefault();
                    nudgeTrim('end', -0.1);
                  } else if (event.key === 'ArrowRight') {
                    event.preventDefault();
                    nudgeTrim('end', 0.1);
                  }
                }}
              >
                <span aria-hidden="true" />
              </button>
              <div className="timeline-playhead" style={{ left: `${progressPercent}%` }} aria-hidden="true">
                <span />
              </div>
            </div>
            <div className="video-timeline__hint">
              <span><Icon name="info-circle-bold-duotone" size={16} /> Тяните за края, чтобы обрезать</span>
              <span>{doc.layers.length > 0 ? `Титров на дорожке: ${doc.layers.length}` : 'Титров пока нет'}</span>
            </div>
          </div>
        </main>

        <aside className="editor-panel" aria-label="Настройки инструмента">
          <div className="editor-panel__scroll">
            {tool === 'filters' ? (
              <section className="panel-section" aria-label="Фильтры видео">
                <PanelIntro title="Настроение ролика">Один пресет — весь ролик. Свет и титры можно менять отдельно.</PanelIntro>
                <div className="filter-grid" role="group" aria-label="Пресеты обработки видео">
                  {FILTER_PRESETS.map((preset) => {
                    const active = doc.preset === preset.id;
                    const poster = frames[Math.floor(frames.length / 2)];
                    return (
                      <button
                        key={preset.id}
                        type="button"
                        className={`filter-card ${active ? 'is-active' : ''}`}
                        aria-pressed={active}
                        onClick={() => patchDoc({ preset: preset.id as EditorPreset, adjustments: { ...ZERO_ADJUSTMENTS } })}
                      >
                        <span className="filter-card__picture">
                          {poster ? (
                            <img src={poster} alt="" style={{ filter: presetCssFilter(preset.id) }} draggable={false} />
                          ) : <span className="filter-card__fallback" />}
                          {active ? <span className="filter-card__check" aria-hidden="true"><Icon name="check-bold" size={13} /></span> : null}
                        </span>
                        <span className="filter-card__name">{preset.label}</span>
                      </button>
                    );
                  })}
                </div>
                <div className="panel-note">
                  <Icon name="info-circle-bold-duotone" size={19} />
                  <p>В экспорте цвет и зерно записываются в каждый кадр. Оригинальный файл не меняется.</p>
                </div>
                <button type="button" className="btn btn--outline btn--sm btn--full" onClick={resetLook} disabled={doc.preset === 'original' && Object.values(doc.adjustments).every((value) => value === 0)}>
                  <Icon name="refresh-square-bold-duotone" size={18} />
                  Сбросить обработку
                </button>
              </section>
            ) : null}

            {tool === 'light' ? (
              <section className="panel-section" aria-label="Свет видео">
                <PanelIntro title="Свет и цвет">Ползунки работают поверх выбранного фильтра.</PanelIntro>
                <div className="panel-group">
                  <RangeControl label="Экспозиция" value={doc.adjustments.exposure} min={-50} max={50} display={signed(doc.adjustments.exposure)} onChange={(value) => updateAdjustment('exposure', value)} onSeal={history.seal} />
                  <RangeControl label="Контраст" value={doc.adjustments.contrast} min={-100} max={100} display={signed(doc.adjustments.contrast)} onChange={(value) => updateAdjustment('contrast', value)} onSeal={history.seal} />
                  <RangeControl label="Насыщенность" value={doc.adjustments.saturation} min={-100} max={100} display={signed(doc.adjustments.saturation)} onChange={(value) => updateAdjustment('saturation', value)} onSeal={history.seal} />
                  <RangeControl label="Теплота" value={doc.adjustments.warmth} min={-100} max={100} display={signed(doc.adjustments.warmth)} onChange={(value) => updateAdjustment('warmth', value)} onSeal={history.seal} />
                </div>
                <div className="panel-divider" />
                <div className="panel-group">
                  <RangeControl label="Дымка" value={doc.adjustments.fade} min={0} max={30} display={`${doc.adjustments.fade}`} onChange={(value) => updateAdjustment('fade', value)} onSeal={history.seal} />
                  <RangeControl label="Виньетка" value={doc.adjustments.vignette} min={0} max={80} display={`${doc.adjustments.vignette}`} onChange={(value) => updateAdjustment('vignette', value)} onSeal={history.seal} />
                  <RangeControl label="Зерно" value={doc.adjustments.grain} min={0} max={60} display={`${doc.adjustments.grain}`} onChange={(value) => updateAdjustment('grain', value)} onSeal={history.seal} />
                </div>
                <button type="button" className="btn btn--outline btn--sm btn--full" onClick={() => history.set((current) => ({ ...current, adjustments: { ...ZERO_ADJUSTMENTS } }))} disabled={Object.values(doc.adjustments).every((value) => value === 0)}>
                  Сбросить ползунки
                </button>
              </section>
            ) : null}

            {tool === 'titles' ? (
              <section className="panel-section" aria-label="Титры">
                <PanelIntro title="Титры">Надпись живёт весь ролик. Выберите её на кадре и перетащите в нужное место.</PanelIntro>
                {ready ? (
                  <div className="video-templates">
                    <span className="field__label">Быстрый старт</span>
                    <div className="video-templates__row">
                      {VIDEO_TEMPLATES.map((template) => (
                        <button
                          key={template.title}
                          type="button"
                          className="template-mini-button"
                          onClick={() => {
                            const layers = template.layers.map((layer) => ({ ...layer, id: uid('vt') }));
                            patchDoc({ preset: template.preset, adjustments: { ...ZERO_ADJUSTMENTS }, layers });
                            setSelectedId(layers[0]?.id ?? null);
                            toast(`Титры «${template.title}» на месте`, 'info');
                          }}
                        >
                          <Icon name="magic-stick-3-bold-duotone" size={17} />
                          {template.title}
                        </button>
                      ))}
                    </div>
                  </div>
                ) : null}
                {selectedText ? (
                  <div className="layer-editor">
                    <div className="field">
                      <label className="field__label" htmlFor="video-title-content">Текст титра</label>
                      <textarea id="video-title-content" className="text-input text-area" rows={2} maxLength={90} value={selectedText.text} onChange={(event) => updateLayer(selectedText.id, { text: event.target.value }, `text-${selectedText.id}`)} onBlur={history.seal} />
                    </div>
                    <div className="field">
                      <span className="field__label">Шрифт</span>
                      <div className="segmented segmented--three" role="group" aria-label="Шрифт титра">
                        {([
                          { id: 'display' as const, label: 'Unbounded', style: { fontFamily: 'var(--font-display)', fontSize: '0.72rem' } },
                          { id: 'sans' as const, label: 'Onest', style: { fontFamily: 'var(--font-body)' } },
                          { id: 'serif' as const, label: 'Serif', style: { fontFamily: 'var(--font-serif)' } }
                        ]).map((font) => (
                          <button key={font.id} type="button" className={selectedText.font === font.id ? 'is-active' : ''} aria-pressed={selectedText.font === font.id} style={font.style} onClick={() => updateLayer(selectedText.id, { font: font.id as FontId })}>
                            {font.label}
                          </button>
                        ))}
                      </div>
                    </div>
                    <RangeControl label="Размер" value={Math.round(selectedText.size * 1000) / 10} min={3} max={22} step={0.5} display={`${Math.round(selectedText.size * 100)}%`} onChange={(value) => updateLayer(selectedText.id, { size: value / 100 }, `size-${selectedText.id}`)} onSeal={history.seal} />
                    <SwatchPicker label="Цвет текста" value={selectedText.color} colors={COLOR_SWATCHES} onChange={(color) => updateLayer(selectedText.id, { color })} />
                    <label className="switch-row">
                      <span>
                        <strong>Подложка</strong>
                        <small>Плашка для читаемости на видео</small>
                      </span>
                      <input type="checkbox" checked={selectedText.badge} onChange={(event) => updateLayer(selectedText.id, { badge: event.target.checked })} />
                      <span className="switch" aria-hidden="true" />
                    </label>
                    {selectedText.badge ? <SwatchPicker label="Цвет подложки" value={selectedText.bg} colors={BG_SWATCHES} onChange={(bg) => updateLayer(selectedText.id, { bg })} /> : null}
                    <RangeControl label="Поворот" value={Math.round(selectedText.rotation)} min={-30} max={30} display={`${signed(selectedText.rotation)}°`} onChange={(value) => updateLayer(selectedText.id, { rotation: value }, `rot-${selectedText.id}`)} onSeal={history.seal} />
                    <div className="layer-actions" role="group" aria-label="Действия с титром">
                      <button type="button" className="btn btn--outline btn--sm" onClick={() => reorderLayer(selectedText.id, 1)}>Выше</button>
                      <button type="button" className="btn btn--outline btn--sm" onClick={() => reorderLayer(selectedText.id, -1)}>Ниже</button>
                      <button type="button" className="icon-button icon-button--bare" onClick={() => duplicateLayer(selectedText.id)} aria-label="Дублировать титр"><Icon name="copy-bold-duotone" size={20} /></button>
                      <button type="button" className="icon-button icon-button--bare icon-button--danger" onClick={() => deleteLayer(selectedText.id)} aria-label="Удалить титр"><Icon name="trash-bin-minimalistic-bold-duotone" size={20} /></button>
                    </div>
                  </div>
                ) : (
                  <div className="panel-empty">
                    <Icon name="clapperboard-text-bold-duotone" size={34} />
                    <p>{doc.layers.length ? 'Нажмите на надпись на кадре, чтобы изменить её.' : 'Добавьте первый титр — он появится на всём ролике.'}</p>
                  </div>
                )}
                <button type="button" className="btn btn--primary btn--sm btn--full" onClick={addTitle}>
                  <Icon name="add-circle-bold-duotone" size={20} />
                  Добавить титр
                </button>
              </section>
            ) : null}

            {tool === 'trim' ? (
              <section className="panel-section" aria-label="Обрезка видео">
                <PanelIntro title="Длина ролика">Оставьте только нужные секунды. Экспорт запишет выделенный фрагмент.</PanelIntro>
                <div className="trim-stats">
                  <div><span>В ролике</span><strong>{formatShortTime(duration)}</strong></div>
                  <div><span>В экспорте</span><strong>{formatShortTime(Math.max(0, doc.trimEnd - doc.trimStart))}</strong></div>
                </div>
                <div className="panel-group">
                  <RangeControl label="Начало" value={Number(doc.trimStart.toFixed(2))} min={0} max={Math.max(0.2, duration - 0.2)} step={0.1} display={formatShortTime(doc.trimStart)} onChange={(value) => patchDoc({ trimStart: clamp(value, 0, Math.max(0, doc.trimEnd - 0.2)) }, 'trim-start-range')} onSeal={history.seal} />
                  <RangeControl label="Конец" value={Number(doc.trimEnd.toFixed(2))} min={Math.min(duration, 0.2)} max={Math.max(0.2, duration)} step={0.1} display={formatShortTime(doc.trimEnd)} onChange={(value) => patchDoc({ trimEnd: clamp(value, Math.min(duration, doc.trimStart + 0.2), duration) }, 'trim-end-range')} onSeal={history.seal} />
                </div>
                <div className="trim-actions">
                  <button type="button" className="btn btn--outline btn--sm" onClick={() => patchDoc({ trimStart: clamp(currentTime, 0, doc.trimEnd - 0.2) })}>
                    Начать с этой точки
                  </button>
                  <button type="button" className="btn btn--outline btn--sm" onClick={() => patchDoc({ trimEnd: clamp(currentTime, doc.trimStart + 0.2, duration) })}>
                    Закончить здесь
                  </button>
                </div>
                <button type="button" className="btn btn--outline btn--sm btn--full" onClick={() => patchDoc({ trimStart: 0, trimEnd: duration })} disabled={doc.trimStart === 0 && Math.abs(doc.trimEnd - duration) < 0.05}>
                  <Icon name="refresh-square-bold-duotone" size={18} />
                  Вернуть весь ролик
                </button>
                <div className="panel-note">
                  <Icon name="info-circle-bold-duotone" size={19} />
                  <p>В прототипе на дорожке один клип: обрезка, цвет, титры и звук. Склейка нескольких сцен — следующий шаг роадмапа.</p>
                </div>
              </section>
            ) : null}

            {tool === 'sound' ? (
              <section className="panel-section" aria-label="Звук">
                <PanelIntro title="Звук ролика">Оставьте оригинальную дорожку или выключите её.</PanelIntro>
                <label className="switch-row switch-row--card">
                  <span>
                    <strong>Без звука</strong>
                    <small>Отключить звук в предпросмотре и экспорте</small>
                  </span>
                  <input type="checkbox" checked={doc.muted} onChange={(event) => patchDoc({ muted: event.target.checked })} />
                  <span className="switch" aria-hidden="true" />
                </label>
                <div className={doc.muted ? 'is-disabled-soft' : ''}>
                  <RangeControl label="Громкость" value={Math.round(doc.volume * 100)} min={0} max={100} display={`${Math.round(doc.volume * 100)}%`} onChange={(value) => patchDoc({ volume: value / 100 }, 'volume')} onSeal={history.seal} disabled={doc.muted} />
                </div>
                <div className="panel-note">
                  <Icon name="volume-loud-bold-duotone" size={19} />
                  <p>Звук записывается в WebM (Opus), если он есть в исходнике и доступен браузеру. Для видео без звуковой дорожки экспорт будет без звука.</p>
                </div>
                <div className="sound-visual" aria-hidden="true">
                  {Array.from({ length: 28 }, (_, index) => (
                    <span key={index} style={{ height: `${18 + Math.abs(Math.sin(index * 1.7)) * (doc.muted ? 10 : 62)}%` }} />
                  ))}
                </div>
              </section>
            ) : null}
          </div>
        </aside>
      </div>

      <Modal
        open={exportOpen}
        title={exporting ? 'Собираем видео' : 'Экспорт готов'}
        description="Ролик записывается в реальном времени. Не переключайте вкладку до окончания."
        onClose={() => {
          if (exporting) cancelExport();
        }}
        size="sm"
      >
        <div className="export-progress" role="status" aria-live="polite">
          <div className="export-progress__top">
            <span className="export-summary__icon export-summary__icon--video"><Icon name="videocamera-bold-duotone" size={25} /></span>
            <div>
              <strong>{doc.title || 'Новый ролик'}</strong>
              <span>WebM · {Math.max(0, doc.trimEnd - doc.trimStart).toFixed(1)} сек · {doc.muted ? 'без звука' : 'со звуком, если он есть в файле'}</span>
            </div>
          </div>
          <div className="progress-bar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={exportProgress} aria-label="Запись видео">
            <span style={{ width: `${exportProgress}%` }} />
          </div>
          <div className="export-progress__meta">
            <span>{exportProgress < 100 ? 'Рисуем кадры, свет и титры…' : 'Завершаем файл…'}</span>
            <strong>{exportProgress}%</strong>
          </div>
        </div>
        <div className="modal__actions">
          <button type="button" className="btn btn--outline" onClick={cancelExport} disabled={!exporting}>Отменить запись</button>
        </div>
      </Modal>
    </div>
  );
}

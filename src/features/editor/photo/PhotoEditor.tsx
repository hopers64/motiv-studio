import { useCallback, useEffect, useMemo, useRef, useState, type CSSProperties, type DragEvent, type PointerEvent as ReactPointerEvent, type KeyboardEvent as ReactKeyboardEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Brand } from '../../../components/Brand';
import { Modal } from '../../../components/Modal';
import { useToast } from '../../../components/Toast';
import { useCanvasImage } from '../../../hooks/useCanvasImage';
import { useHistory } from '../../../hooks/useHistory';
import { useSeo } from '../../../hooks/useSeo';
import { Icon } from '../../../lib/icons';
import { getProject, saveProject } from '../../../lib/db';
import { clamp, downloadBlob, slugifyFilename, uid } from '../../../lib/utils';
import { PanelIntro, RangeControl, ShapeGlyph, SwatchPicker } from '../controls';
import {
  FILTER_PRESETS,
  ZERO_ADJUSTMENTS,
  presetCssFilter,
  type Adjustments,
  type EditorPreset
} from '../filters';
import { createPhotoDocument, createShapeLayer, createTextLayer, defaultPhotoDocument } from './defaults';
import { normalizePhotoDocument } from './defaults';
import { hitTestLayers, renderPhotoToCanvas } from './render';
import { buildTemplateDocument, getTemplate } from './templates';
import { detectFaceLandmarks } from '../retouch/face';
import { processPhotoPipeline } from '../retouch/engine';
import { EffectsPanel } from '../retouch/EffectsPanel';
import { RetouchPanel, type FaceStatus } from '../retouch/RetouchPanel';
import {
  AUTO_RETOUCH,
  EMPTY_EFFECTS,
  EMPTY_RETOUCH,
  hasActiveEffects,
  hasActiveRetouch,
  normalizeEffects,
  normalizeRetouch,
  retouchToolsFor,
  type EffectSettings,
  type LiquifyStroke,
  type RetouchCategoryId,
  type RetouchSettings,
  type RetouchToolId
} from '../retouch/types';
import {
  FRAME_LABELS,
  SHAPE_LABELS,
  centeredAspectCrop,
  orientedDimensions,
  outputAspect,
  outputSize,
  type FrameId,
  type PhotoDocument,
  type PhotoLayer,
  type ShapeId,
  type ShapeLayer,
  type TextLayer
} from './types';

type ToolId = 'crop' | 'light' | 'filters' | 'text' | 'stickers' | 'frames' | 'layers' | 'retouch' | 'effects';
type RailMode = 'basics' | 'filters' | 'retouch' | 'effects' | 'stickers';
type BasicsTool = 'light' | 'crop' | 'text' | 'frames' | 'layers';
type ExportFormat = 'png' | 'jpeg' | 'webp';

const MODES: Array<{ id: RailMode; label: string; icon: string }> = [
  { id: 'basics', label: 'Основы', icon: 'sun-2-bold-duotone' },
  { id: 'filters', label: 'Фильтры', icon: 'magic-stick-3-bold-duotone' },
  { id: 'retouch', label: 'Ретушь', icon: 'face-scan-circle-bold-duotone' },
  { id: 'effects', label: 'Эффекты', icon: 'magic-wand-bold-duotone' },
  { id: 'stickers', label: 'Стикеры', icon: 'sticker-smile-circle-2-bold-duotone' }
];

const BASICS_TABS: Array<{ id: BasicsTool; label: string; icon: string }> = [
  { id: 'light', label: 'Свет', icon: 'sun-2-bold-duotone' },
  { id: 'crop', label: 'Кадр', icon: 'crop-bold-duotone' },
  { id: 'text', label: 'Текст', icon: 'text-bold-duotone' },
  { id: 'frames', label: 'Рамки', icon: 'gallery-wide-bold-duotone' },
  { id: 'layers', label: 'Слои', icon: 'layers-bold-duotone' }
];

const COLOR_SWATCHES = ['#ffffff', '#111a16', '#f7e77a', '#ff6a3d', '#2f49f5', '#f3f4ee', '#ffb3cf', '#a7ead0'];
const BG_SWATCHES = ['#f3f4ee', '#f7e77a', '#ff6a3d', '#2f49f5', '#111a16', '#ffb3cf', '#a7ead0', '#ffffff'];
const SHAPES: ShapeId[] = ['star', 'heart', 'circle', 'spark', 'tape', 'burst'];
const ASPECTS: Array<{ label: string; hint: string; ratio: number | null }> = [
  { label: 'Исходный', hint: 'без обрезки', ratio: null },
  { label: '1:1', hint: 'квадрат', ratio: 1 },
  { label: '4:5', hint: 'портрет', ratio: 0.8 },
  { label: '3:4', hint: 'классика', ratio: 0.75 },
  { label: '3:2', hint: 'фото', ratio: 1.5 },
  { label: '16:9', hint: 'широкий', ratio: 16 / 9 },
  { label: '9:16', hint: 'сторис', ratio: 9 / 16 }
];
const FRAMES: FrameId[] = ['none', 'polaroid', 'film', 'corners'];

function loadImage(dataUrl: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.onload = () => resolve(image);
    image.onerror = () => reject(new Error('Не удалось прочитать изображение'));
    image.src = dataUrl;
  });
}

async function preparePhotoFile(file: File): Promise<{ dataUrl: string; width: number; height: number; name: string }> {
  if (!file.type.startsWith('image/')) {
    throw new Error('Это не изображение. Выберите JPG, PNG, WebP или AVIF.');
  }
  if (file.size > 25 * 1024 * 1024) {
    throw new Error('Файл больше 25 МБ. Уменьшите его размер и попробуйте снова.');
  }
  const original = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(new Error('Не удалось открыть файл'));
    reader.readAsDataURL(file);
  });
  const image = await loadImage(original);
  let width = image.naturalWidth;
  let height = image.naturalHeight;
  if (!width || !height) throw new Error('Формат изображения не поддерживается браузером');
  if (Math.max(width, height) <= 4096) {
    return { dataUrl: original, width, height, name: file.name };
  }
  // Keep local editing responsive: 8K inputs are scaled once to a 4096px long edge.
  const scale = 4096 / Math.max(width, height);
  width = Math.round(width * scale);
  height = Math.round(height * scale);
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Браузер не смог подготовить изображение');
  ctx.fillStyle = '#f3f4ee';
  ctx.fillRect(0, 0, width, height);
  ctx.drawImage(image, 0, 0, width, height);
  return { dataUrl: canvas.toDataURL('image/jpeg', 0.92), width, height, name: file.name };
}

function signed(value: number): string {
  return value > 0 ? `+${value}` : `${value}`;
}

function cropLabel(doc: PhotoDocument): string {
  const { width, height } = orientedDimensions(doc);
  const unit = Math.min(width, height);
  for (const aspect of ASPECTS) {
    const expected = centeredAspectCrop(width, height, aspect.ratio);
    if (
      Math.abs(expected.x - doc.crop.x) < 0.002 &&
      Math.abs(expected.y - doc.crop.y) < 0.002 &&
      Math.abs(expected.w - doc.crop.w) < 0.002 &&
      Math.abs(expected.h - doc.crop.h) < 0.002
    ) {
      return aspect.label;
    }
  }
  if (unit <= 0) return 'Свой';
  return 'Свой';
}

function layerName(layer: PhotoLayer): string {
  if (layer.type === 'text') {
    const text = layer.text.trim().replace(/\s+/g, ' ');
    return text ? (text.length > 26 ? `${text.slice(0, 26)}…` : text) : 'Пустая надпись';
  }
  return SHAPE_LABELS[layer.shape];
}

export default function PhotoEditor() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const toast = useToast();
  const template = useMemo(() => getTemplate(params.get('template')), [params]);
  const history = useHistory<PhotoDocument>(() => (template ? buildTemplateDocument(template) : defaultPhotoDocument()));
  const doc = history.present;
  const { image, status } = useCanvasImage(doc.baseSrc);
  const [tool, setTool] = useState<ToolId>(template ? 'filters' : 'retouch');
  const [basicsTool, setBasicsTool] = useState<BasicsTool>('light');
  const [retouchCategory, setRetouchCategory] = useState<RetouchCategoryId>('skin');
  const [retouchTool, setRetouchTool] = useState<RetouchToolId>('auto');
  const [faceStatus, setFaceStatus] = useState<FaceStatus>('idle');
  const [faceRetry, setFaceRetry] = useState(0);
  const [processedCanvas, setProcessedCanvas] = useState<HTMLCanvasElement | null>(null);
  const [processing, setProcessing] = useState(false);
  const [brushSize, setBrushSize] = useState(8);
  const [brushStrength, setBrushStrength] = useState(55);
  const [liquifyCursor, setLiquifyCursor] = useState({ x: 0, y: 0, visible: false });
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [compare, setCompare] = useState(false);
  const [dragging, setDragging] = useState(false);
  const [dragOver, setDragOver] = useState(false);
  const [stageSize, setStageSize] = useState({ width: 0, height: 0 });
  const [fontsReady, setFontsReady] = useState(false);
  const [exportOpen, setExportOpen] = useState(false);
  const [exportFormat, setExportFormat] = useState<ExportFormat>('png');
  const [quality, setQuality] = useState(92);
  const [exporting, setExporting] = useState(false);
  const [currentProjectId, setCurrentProjectId] = useState<string | null>(null);
  const [createdAt, setCreatedAt] = useState<number | null>(null);
  const [saving, setSaving] = useState(false);
  const [titleInput, setTitleInput] = useState(doc.title);

  const canvasRef = useRef<HTMLCanvasElement>(null);
  const stageRef = useRef<HTMLDivElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const dragRef = useRef<{ id: string; offsetX: number; offsetY: number } | null>(null);
  const liquifyRef = useRef<{ lastX: number; lastY: number; session: number } | null>(null);
  const strokeSessionRef = useRef(0);
  const faceTokenRef = useRef(0);
  const skipLoadRef = useRef<string | null>(null);

  useSeo({
    title: `${doc.title || 'Фоторедактор'} — фоторедактор`,
    description: 'Портретный фоторедактор в браузере: ретушь кожи и лица, макияж, цвет волос, световые эффекты, фильтры, текст, рамки и экспорт без водяных знаков.',
    path: '/photo',
    noindex: true
  });

  const selectedLayer = doc.layers.find((layer) => layer.id === selectedId) ?? null;
  const aspect = outputAspect(doc);
  const size = outputSize(doc);

  const fit = useMemo(() => {
    const availW = Math.max(120, (stageSize.width || 640) - 8);
    const availH = Math.max(120, (stageSize.height || 460) - 8);
    let width = Math.min(availW, availH * aspect);
    let height = width / aspect;
    if (height > availH) {
      height = availH;
      width = height * aspect;
    }
    return { width: Math.max(48, width), height: Math.max(48, height) };
  }, [stageSize.width, stageSize.height, aspect]);

  // Fonts change metrics. Re-render once both bundled families are ready.
  useEffect(() => {
    let active = true;
    if ('fonts' in document) {
      Promise.all([
        document.fonts.load('600 48px "Unbounded Variable"', 'МОТИВ'),
        document.fonts.load('500 24px "Onest Variable"', 'МОТИВ')
      ])
        .then(() => document.fonts.ready)
        .then(() => {
          if (active) setFontsReady(true);
        })
        .catch(() => {
          if (active) setFontsReady(true);
        });
    } else {
      setFontsReady(true);
    }
    return () => {
      active = false;
    };
  }, []);

  // Restore a saved project or explain why it is unavailable.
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
        if (record && record.doc.kind === 'photo') {
          const restored = normalizePhotoDocument(record.doc);
          history.reset(restored);
          setTitleInput(restored.title);
          setCurrentProjectId(record.id);
          setCreatedAt(record.createdAt);
          setSelectedId(null);
          setTool('filters');
          setBasicsTool('light');
          faceTokenRef.current += 1;
          setFaceStatus(restored.landmarks && restored.landmarks.length >= 468 ? 'ready' : 'idle');
        } else {
          toast('Проект не найден. Возможно, он был удалён.', 'error');
        }
      })
      .catch(() => {
        if (active) toast('Не удалось открыть сохранённый проект', 'error');
      });
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  useEffect(() => {
    if (template) {
      toast(`Шаблон «${template.title}» открыт. Меняйте всё, что захотите.`, 'info');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (selectedId && !doc.layers.some((layer) => layer.id === selectedId)) setSelectedId(null);
  }, [doc.layers, selectedId]);

  useEffect(() => {
    setTitleInput(doc.title);
  }, [doc.title]);

  useEffect(() => {
    const node = stageRef.current;
    if (!node) return;
    const measure = () => {
      const rect = node.getBoundingClientRect();
      const styles = window.getComputedStyle(node);
      const padX = parseFloat(styles.paddingLeft) + parseFloat(styles.paddingRight);
      const padY = parseFloat(styles.paddingTop) + parseFloat(styles.paddingBottom);
      setStageSize({ width: Math.max(0, rect.width - padX), height: Math.max(0, rect.height - padY) });
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(node);
    window.addEventListener('resize', measure);
    return () => {
      observer.disconnect();
      window.removeEventListener('resize', measure);
    };
  }, []);

  const retouchActive = hasActiveRetouch(doc.retouch);
  const effectsActive = hasActiveEffects(doc.effects);

  // On-device face mesh. It is requested only when a portrait tool or a
  // face-aware effect is open, and is stored with the document for later exports.
  useEffect(() => {
    if (status !== 'loaded' || !image) return;
    if (tool !== 'retouch' && tool !== 'effects') return;
    if (doc.landmarks && doc.landmarks.length >= 468) {
      if (faceStatus !== 'ready') setFaceStatus('ready');
      return;
    }
    if (faceStatus !== 'idle') return;
    const token = (faceTokenRef.current += 1);
    setFaceStatus('loading');
    detectFaceLandmarks(image)
      .then((points) => {
        if (token !== faceTokenRef.current) return;
        if (points && points.length >= 468) {
          history.set((current) => ({ ...current, landmarks: points }), 'face-landmarks');
          setFaceStatus('ready');
        } else {
          setFaceStatus('none');
        }
      })
      .catch(() => {
        if (token === faceTokenRef.current) setFaceStatus('error');
      });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [image, status, tool, doc.landmarks, faceStatus, faceRetry]);

  // Retouch and light effects are pixel operations on a working-resolution copy.
  // Debounce keeps slider drags fluid; the export path reruns at full resolution.
  useEffect(() => {
    if (status !== 'loaded' || !image) {
      setProcessedCanvas(null);
      setProcessing(false);
      return;
    }
    if (!retouchActive && !effectsActive) {
      setProcessedCanvas(null);
      setProcessing(false);
      return;
    }
    let cancelled = false;
    setProcessing(true);
    const timer = window.setTimeout(() => {
      try {
        const canvas = processPhotoPipeline(image, doc.naturalWidth, doc.naturalHeight, doc.landmarks ?? null, doc.retouch, doc.effects, 1280);
        if (!cancelled) {
          setProcessedCanvas(canvas);
          setProcessing(false);
        }
      } catch {
        if (!cancelled) {
          setProcessedCanvas(null);
          setProcessing(false);
          toast('Не удалось применить ретушь. Попробуйте другой кадр или уменьшите силу.', 'error');
        }
      }
    }, 50);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [image, status, doc.landmarks, doc.retouch, doc.effects, retouchActive, effectsActive]);

  const paint = useCallback(() => {
    const canvas = canvasRef.current;
    if (!canvas || !image || status !== 'loaded') return;
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    const backingW = Math.max(1, Math.round(fit.width * dpr));
    const backingH = Math.max(1, Math.round(fit.height * dpr));
    renderPhotoToCanvas(canvas, doc, compare ? image : (processedCanvas ?? image), {
      width: backingW,
      height: backingH,
      selectedId,
      showSelection: !compare && tool !== 'crop',
      original: compare
    });
  }, [compare, doc, fit.height, fit.width, image, processedCanvas, selectedId, status, tool]);

  useEffect(() => {
    let frame = requestAnimationFrame(paint);
    return () => cancelAnimationFrame(frame);
  }, [paint, fontsReady]);

  const patchDoc = useCallback(
    (patch: Partial<PhotoDocument>, coalesce?: string) => {
      history.set((current) => ({ ...current, ...patch }), coalesce);
    },
    [history]
  );

  const updateLayer = useCallback(
    (id: string, patch: Partial<TextLayer> | Partial<ShapeLayer>, coalesce?: string) => {
      history.set(
        (current) => ({
          ...current,
          layers: current.layers.map((layer) => (layer.id === id ? ({ ...layer, ...patch } as PhotoLayer) : layer))
        }),
        coalesce
      );
    },
    [history]
  );

  const addText = () => {
    const layer = createTextLayer({
      x: doc.crop.x + doc.crop.w * 0.5,
      y: doc.crop.y + doc.crop.h * 0.5
    });
    patchDoc({ layers: [...doc.layers, layer] });
    setSelectedId(layer.id);
    setBasicsTool('text');
    setTool('text');
    setCompare(false);
  };

  const addShape = (shape: ShapeId) => {
    const layer = createShapeLayer(shape, {
      x: doc.crop.x + doc.crop.w * 0.78,
      y: doc.crop.y + doc.crop.h * 0.22
    });
    patchDoc({ layers: [...doc.layers, layer] });
    setSelectedId(layer.id);
    setTool('stickers');
    setCompare(false);
  };

  const deleteLayer = useCallback(
    (id: string) => {
      if (!doc.layers.some((layer) => layer.id === id)) return;
      history.set((current) => ({ ...current, layers: current.layers.filter((layer) => layer.id !== id) }));
      setSelectedId((current) => (current === id ? null : current));
    },
    [doc.layers, history]
  );

  const duplicateLayer = (id: string) => {
    const source = doc.layers.find((layer) => layer.id === id);
    if (!source) return;
    const copy = {
      ...source,
      id: uid(source.type === 'text' ? 'txt' : 'shape'),
      x: clamp(source.x + 0.035, 0.02, 0.98),
      y: clamp(source.y + 0.035, 0.02, 0.98)
    } as PhotoLayer;
    patchDoc({ layers: [...doc.layers, copy] });
    setSelectedId(copy.id);
  };

  const reorderLayer = (id: string, direction: -1 | 1) => {
    const index = doc.layers.findIndex((layer) => layer.id === id);
    const target = index + direction;
    if (index < 0 || target < 0 || target >= doc.layers.length) return;
    const layers = [...doc.layers];
    [layers[index], layers[target]] = [layers[target], layers[index]];
    patchDoc({ layers });
  };

  const handleSelect = (layer: PhotoLayer) => {
    setSelectedId(layer.id);
    if (layer.type === 'text') {
      setBasicsTool('text');
      setTool('text');
    } else {
      setTool('stickers');
    }
    setCompare(false);
  };

  const handleUpload = useCallback(
    async (file: File) => {
      try {
        const prepared = await preparePhotoFile(file);
        const next = createPhotoDocument(prepared.dataUrl, prepared.name, prepared.width, prepared.height, {
          title: prepared.name.replace(/\.[^.]+$/, '').slice(0, 40) || 'Новый кадр'
        });
        history.reset(next);
        setSelectedId(null);
        setCurrentProjectId(null);
        setCreatedAt(null);
        setCompare(false);
        faceTokenRef.current += 1;
        setFaceStatus('idle');
        setFaceRetry((value) => value + 1);
        setRetouchCategory('skin');
        setRetouchTool('auto');
        setBasicsTool('light');
        setTool('filters');
        skipLoadRef.current = null;
        navigate('/photo', { replace: true });
        toast(prepared.width === 4096 || prepared.height === 4096 ? 'Фото готово. Большие изображения приведены к длинной стороне 4096 px.' : 'Фото открыто в редакторе', 'success');
      } catch (error) {
        toast(error instanceof Error ? error.message : 'Не удалось открыть изображение', 'error');
      }
    },
    [history, navigate, toast]
  );

  const fullResBase = useCallback(
    (maxSide: number): CanvasImageSource => {
      if (!image) throw new Error('Изображение ещё не готово');
      if (!hasActiveRetouch(doc.retouch) && !hasActiveEffects(doc.effects)) return image;
      return processPhotoPipeline(image, doc.naturalWidth, doc.naturalHeight, doc.landmarks ?? null, doc.retouch, doc.effects, maxSide);
    },
    [doc, image]
  );

  const handleSave = useCallback(async () => {
    if (!image || saving) return;
    setSaving(true);
    try {
      if ('fonts' in document) await document.fonts.ready;
      const canvas = document.createElement('canvas');
      const width = 560;
      const height = Math.max(1, Math.round(width / outputAspect(doc)));
      renderPhotoToCanvas(canvas, doc, fullResBase(1600), { width, height });
      const thumbnail = canvas.toDataURL('image/jpeg', 0.82);
      const id = currentProjectId ?? uid('prj');
      const now = Date.now();
      const isNew = !currentProjectId;
      await saveProject({
        id,
        kind: 'photo',
        title: doc.title || 'Новый кадр',
        thumbnail,
        createdAt: createdAt ?? now,
        updatedAt: now,
        doc: { ...doc, title: doc.title || 'Новый кадр' }
      });
      setCurrentProjectId(id);
      if (isNew) setCreatedAt(now);
      skipLoadRef.current = id;
      navigate(`/photo?project=${id}`, { replace: true });
      toast(isNew ? 'Кадр сохранён в «Мои работы»' : 'Изменения сохранены');
    } catch {
      toast('Не удалось сохранить проект. Проверьте, доступно ли хранилище браузера.', 'error');
    } finally {
      setSaving(false);
    }
  }, [createdAt, currentProjectId, doc, fullResBase, image, navigate, saving, toast]);

  const handleExport = async () => {
    if (!image || exporting) return;
    setExporting(true);
    try {
      if ('fonts' in document) await document.fonts.ready;
      const canvas = document.createElement('canvas');
      const native = outputSize(doc);
      const scale = Math.min(1, 4096 / Math.max(native.width, native.height));
      const width = Math.max(1, Math.round(native.width * scale));
      const height = Math.max(1, Math.round(native.height * scale));
      renderPhotoToCanvas(canvas, doc, fullResBase(4096), { width, height });
      const mime = `image/${exportFormat}`;
      const blob = await new Promise<Blob | null>((resolve) =>
        canvas.toBlob(resolve, mime, exportFormat === 'png' ? undefined : quality / 100)
      );
      if (!blob) throw new Error('Браузер не смог собрать файл');
      const extension = exportFormat === 'jpeg' ? 'jpg' : exportFormat;
      downloadBlob(blob, `${slugifyFilename(doc.title || 'motiv')}-motiv.${extension}`);
      setExportOpen(false);
      toast(`Готово: ${width} × ${height}, ${extension.toUpperCase()}, без водяного знака`);
    } catch {
      toast('Не удалось экспортировать файл. Попробуйте другой формат.', 'error');
    } finally {
      setExporting(false);
    }
  };

  const handleRotate = () => {
    history.set((current) => ({
      ...current,
      rotation: (((current.rotation + 90) % 360) as PhotoDocument['rotation']),
      crop: { x: 0, y: 0, w: 1, h: 1 }
    }));
  };

  const applyAspect = (ratio: number | null) => {
    const { width, height } = orientedDimensions(doc);
    patchDoc({ crop: centeredAspectCrop(width, height, ratio) });
  };

  const canvasPointToOriented = (clientX: number, clientY: number) => {
    const canvas = canvasRef.current;
    if (!canvas) return null;
    const rect = canvas.getBoundingClientRect();
    const { width: W, height: H } = orientedDimensions(doc);
    const outX = ((clientX - rect.left) / rect.width) * W * doc.crop.w + doc.crop.x * W;
    const outY = ((clientY - rect.top) / rect.height) * H * doc.crop.h + doc.crop.y * H;
    return { x: outX, y: outY, W, H };
  };

  /** Oriented canvas point → normalised coordinates of the original, unrotated photo. */
  const canvasPointToBaseNorm = (clientX: number, clientY: number) => {
    const point = canvasPointToOriented(clientX, clientY);
    if (!point) return null;
    const dx = point.x - point.W / 2;
    const dy = point.y - point.H / 2;
    const theta = (doc.rotation * Math.PI) / 180;
    const cos = Math.cos(theta);
    const sin = Math.sin(theta);
    let bx = dx * cos + dy * sin;
    let by = -dx * sin + dy * cos;
    if (doc.flipX) bx = -bx;
    if (doc.flipY) by = -by;
    return {
      x: clamp(bx / doc.naturalWidth + 0.5, 0, 1),
      y: clamp(by / doc.naturalHeight + 0.5, 0, 1)
    };
  };

  const updateLiquifyCursor = (event: ReactPointerEvent<HTMLCanvasElement>) => {
    const rect = event.currentTarget.getBoundingClientRect();
    setLiquifyCursor({ x: event.clientX - rect.left, y: event.clientY - rect.top, visible: true });
  };

  const handleCanvasPointerDown = (event: ReactPointerEvent<HTMLCanvasElement>) => {
    if (compare || tool === 'crop' || !image || status !== 'loaded') return;
    if (tool === 'retouch') {
      if (retouchTool !== 'liquify') return;
      const norm = canvasPointToBaseNorm(event.clientX, event.clientY);
      if (!norm) return;
      strokeSessionRef.current += 1;
      liquifyRef.current = { lastX: norm.x, lastY: norm.y, session: strokeSessionRef.current };
      setDragging(true);
      setCompare(false);
      updateLiquifyCursor(event);
      event.currentTarget.setPointerCapture(event.pointerId);
      event.preventDefault();
      return;
    }
    const point = canvasPointToOriented(event.clientX, event.clientY);
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!point || !ctx) return;
    const hit = hitTestLayers(ctx, doc.layers, point.W, point.H, point.x, point.y, 8);
    if (!hit) {
      setSelectedId(null);
      return;
    }
    setSelectedId(hit.id);
    setTool(hit.type === 'text' ? 'text' : 'stickers');
    dragRef.current = {
      id: hit.id,
      offsetX: point.x - hit.x * point.W,
      offsetY: point.y - hit.y * point.H
    };
    setDragging(true);
    event.currentTarget.setPointerCapture(event.pointerId);
  };

  const handleCanvasPointerMove = (event: ReactPointerEvent<HTMLCanvasElement>) => {
    if (tool === 'retouch' && retouchTool === 'liquify') updateLiquifyCursor(event);
    const liquify = liquifyRef.current;
    if (liquify) {
      const norm = canvasPointToBaseNorm(event.clientX, event.clientY);
      if (!norm) return;
      const dx = norm.x - liquify.lastX;
      const dy = norm.y - liquify.lastY;
      if (Math.hypot(dx, dy) < 0.0012) return;
      const stroke: LiquifyStroke = {
        x0: liquify.lastX,
        y0: liquify.lastY,
        x1: norm.x,
        y1: norm.y,
        radius: brushSize / 100,
        strength: (brushStrength / 100) * 0.85
      };
      liquify.lastX = norm.x;
      liquify.lastY = norm.y;
      history.set(
        (current) => ({
          ...current,
          retouch: { ...normalizeRetouch(current.retouch), strokes: [...normalizeRetouch(current.retouch).strokes, stroke] }
        }),
        `liquify-${liquify.session}`
      );
      return;
    }
    const drag = dragRef.current;
    if (!drag) return;
    const point = canvasPointToOriented(event.clientX, event.clientY);
    if (!point) return;
    const x = clamp((point.x - drag.offsetX) / point.W, -0.05, 1.05);
    const y = clamp((point.y - drag.offsetY) / point.H, -0.05, 1.05);
    updateLayer(drag.id, { x, y }, `drag-${drag.id}`);
  };

  const endDrag = (event?: ReactPointerEvent<HTMLCanvasElement>) => {
    if (liquifyRef.current) {
      liquifyRef.current = null;
      setDragging(false);
      history.seal();
      if (event && event.currentTarget.hasPointerCapture(event.pointerId)) {
        event.currentTarget.releasePointerCapture(event.pointerId);
      }
      return;
    }
    if (!dragRef.current) return;
    dragRef.current = null;
    setDragging(false);
    history.seal();
    if (event && event.currentTarget.hasPointerCapture(event.pointerId)) {
      event.currentTarget.releasePointerCapture(event.pointerId);
    }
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
      event.preventDefault();
      setSelectedId(null);
      return;
    } else {
      return;
    }
    event.preventDefault();
    const layer = doc.layers.find((item) => item.id === selectedId);
    if (!layer) return;
    updateLayer(selectedId, { x: clamp(layer.x + dx, -0.05, 1.05), y: clamp(layer.y + dy, -0.05, 1.05) }, `nudge-${selectedId}`);
  };

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setDragOver(false);
    const file = event.dataTransfer.files?.[0];
    if (file) void handleUpload(file);
  };

  // Editor-level keyboard shortcuts never intercept typing in inputs.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const typing = target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable);
      if (typing) return;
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
      } else if ((event.key === 'Delete' || event.key === 'Backspace') && selectedId) {
        if (document.querySelector('dialog[open]')) return;
        event.preventDefault();
        deleteLayer(selectedId);
      } else if (event.key === 'Escape') {
        if (compare) setCompare(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [compare, deleteLayer, handleSave, history, selectedId]);

  const resetLook = () => {
    patchDoc({ preset: 'original', adjustments: { ...ZERO_ADJUSTMENTS } });
  };

  const updateAdjustment = (key: keyof Adjustments, value: number) => {
    history.set(
      (current) => ({ ...current, adjustments: { ...current.adjustments, [key]: value } }),
      `adj-${key}`
    );
  };

  const activeMode: RailMode =
    tool === 'filters' ? 'filters' : tool === 'retouch' ? 'retouch' : tool === 'effects' ? 'effects' : tool === 'stickers' ? 'stickers' : 'basics';

  const selectMode = (mode: RailMode) => {
    setCompare(false);
    if (mode === 'basics') {
      setTool(basicsTool);
      if (basicsTool !== 'text' && basicsTool !== 'layers') setSelectedId(null);
    } else if (mode === 'filters') {
      setTool('filters');
      setSelectedId(null);
    } else if (mode === 'retouch') {
      setTool('retouch');
      setSelectedId(null);
    } else if (mode === 'effects') {
      setTool('effects');
      setSelectedId(null);
    } else {
      setTool('stickers');
      setSelectedId(null);
    }
  };

  const selectBasics = (next: BasicsTool) => {
    setBasicsTool(next);
    setTool(next);
    if (next === 'crop' || next === 'light' || next === 'frames') setSelectedId(null);
  };

  const updateRetouch = (patch: Partial<RetouchSettings>, coalesce?: string) => {
    history.set((current) => ({ ...current, retouch: { ...normalizeRetouch(current.retouch), ...patch } }), coalesce);
  };

  const updateEffects = (patch: Partial<EffectSettings>, coalesce?: string) => {
    history.set((current) => ({ ...current, effects: { ...normalizeEffects(current.effects), ...patch } }), coalesce);
  };

  const applyAutoPortrait = () => {
    if (faceStatus !== 'ready') return;
    history.set((current) => ({
      ...current,
      retouch: { ...normalizeRetouch(current.retouch), ...AUTO_RETOUCH, strokes: normalizeRetouch(current.retouch).strokes }
    }));
    setCompare(false);
    toast('Автопортрет готов. Откройте инструмент в списке, чтобы подстроить силу под себя.', 'success');
  };

  const resetRetouch = () => {
    history.set((current) => ({ ...current, retouch: { ...EMPTY_RETOUCH, strokes: [] } }));
    setRetouchCategory('skin');
    setRetouchTool('auto');
  };

  const chooseRetouchCategory = (category: RetouchCategoryId) => {
    setRetouchCategory(category);
    const first = retouchToolsFor(category)[0];
    if (first) setRetouchTool(first.id);
    setCompare(false);
    if (category !== 'plastic') setLiquifyCursor((cursor) => ({ ...cursor, visible: false }));
  };

  const chooseRetouchTool = (next: RetouchToolId) => {
    setRetouchTool(next);
    setCompare(false);
    if (next !== 'liquify') setLiquifyCursor((cursor) => ({ ...cursor, visible: false }));
  };

  const retryFace = () => {
    setFaceStatus('idle');
    setFaceRetry((value) => value + 1);
  };

  const undoStroke = () => {
    history.set((current) => {
      const retouch = normalizeRetouch(current.retouch);
      return { ...current, retouch: { ...retouch, strokes: retouch.strokes.slice(0, -1) } };
    });
  };

  const clearStrokes = () => {
    history.set((current) => {
      const retouch = normalizeRetouch(current.retouch);
      return { ...current, retouch: { ...retouch, strokes: [] } };
    });
  };

  const applyEffectRecipe = (values: EffectSettings) => {
    history.set((current) => ({ ...current, effects: { ...normalizeEffects(values) } }));
    setCompare(false);
  };

  const activeCrop = cropLabel(doc);
  const selectedText = selectedLayer?.type === 'text' ? selectedLayer : null;
  const selectedShape = selectedLayer?.type === 'shape' ? selectedLayer : null;
  const isPoly = doc.layers.length > 0;

  return (
    <div className="editor-app editor-app--photo">
      <header className="editor-bar">
        <div className="editor-bar__left">
          <Brand markSize={34} />
          <span className="editor-bar__divider" aria-hidden="true" />
          <span className="editor-bar__kind">
            <Icon name="camera-bold-duotone" size={19} />
            Фото
          </span>
          <input
            className="editor-title"
            aria-label="Название работы"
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
            <button type="button" className="icon-button icon-button--bare" aria-label="Отменить (Ctrl+Z)" title="Отменить · Ctrl+Z" disabled={!history.canUndo} onClick={history.undo}>
              <Icon name="undo-left-round-bold-duotone" size={22} />
            </button>
            <button type="button" className="icon-button icon-button--bare" aria-label="Повторить (Ctrl+Shift+Z)" title="Повторить · Ctrl+Shift+Z" disabled={!history.canRedo} onClick={history.redo}>
              <Icon name="undo-right-round-bold-duotone" size={22} />
            </button>
          </div>
          <button type="button" className={`editor-compare ${compare ? 'is-active' : ''}`} aria-pressed={compare} onClick={() => setCompare((value) => !value)}>
            <Icon name={compare ? 'eye-bold-duotone' : 'eye-closed-bold-duotone'} size={20} />
            <span>{compare ? 'Показать обработку' : 'Исходник'}</span>
          </button>
          <button type="button" className="btn btn--outline btn--sm editor-save" onClick={() => void handleSave()} disabled={saving || status !== 'loaded'} aria-label="Сохранить проект">
            <Icon name="folder-check-bold-duotone" size={19} />
            <span>{saving ? 'Сохраняем…' : 'Сохранить'}</span>
          </button>
          <button type="button" className="btn btn--primary btn--sm" onClick={() => setExportOpen(true)} disabled={status !== 'loaded'}>
            <Icon name="download-minimalistic-bold-duotone" size={20} />
            <span>Экспорт</span>
          </button>
        </div>
      </header>

      <div className="editor-workspace">
        <nav className="tool-rail" aria-label="Режимы фоторедактора">
          <div className="tool-rail__tools">
            {MODES.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`tool-button ${activeMode === item.id ? 'is-active' : ''}`}
                aria-pressed={activeMode === item.id}
                onClick={() => selectMode(item.id)}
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

        <main className="workspace-stage" aria-label="Холст">
          <div
            ref={stageRef}
            className={`photo-stage ${dragOver ? 'is-dragover' : ''}`}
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
            {status === 'loading' ? (
              <div className="canvas-message" role="status">
                <span className="mini-loader" aria-hidden="true" />
                Открываем кадр…
              </div>
            ) : null}
            {status === 'error' ? (
              <div className="canvas-message canvas-message--error" role="alert">
                <Icon name="danger-circle-bold-duotone" size={34} />
                <strong>Кадр не открылся</strong>
                <span>Попробуйте загрузить JPG, PNG или WebP.</span>
                <button type="button" className="btn btn--dark btn--sm" onClick={() => fileInputRef.current?.click()}>
                  Выбрать фото
                </button>
              </div>
            ) : null}
            <div
              className={`photo-canvas-wrap ${tool === 'retouch' && retouchTool === 'liquify' ? 'is-liquify' : ''}`}
              style={{ width: fit.width, height: fit.height, opacity: status === 'loaded' ? 1 : 0 }}
            >
              <canvas
                ref={canvasRef}
                tabIndex={0}
                className={`photo-canvas ${dragging ? 'is-dragging' : ''} ${tool === 'retouch' && retouchTool === 'liquify' ? 'is-liquify' : ''}`}
                style={{ width: fit.width, height: fit.height }}
                aria-label={
                  tool === 'retouch' && retouchTool === 'liquify'
                    ? 'Холст фоторедактора, режим ручной пластики. Проведите указателем, чтобы подвинуть детали кадра.'
                    : 'Холст фоторедактора. Нажмите на текст или стикер, чтобы выбрать и перетащить. Стрелки двигают выбранный слой, Delete удаляет, Escape снимает выделение.'
                }
                onPointerDown={handleCanvasPointerDown}
                onPointerMove={handleCanvasPointerMove}
                onPointerUp={endDrag}
                onPointerCancel={endDrag}
                onPointerLeave={() => {
                  if (!liquifyRef.current) setLiquifyCursor((cursor) => ({ ...cursor, visible: false }));
                }}
                onKeyDown={handleCanvasKeyDown}
              />
              {tool === 'retouch' && retouchTool === 'liquify' && liquifyCursor.visible ? (
                <span
                  className="liquify-cursor"
                  aria-hidden="true"
                  style={{
                    left: liquifyCursor.x,
                    top: liquifyCursor.y,
                    width: Math.max(16, (brushSize / 100) * Math.min(doc.naturalWidth, doc.naturalHeight) * Math.min(fit.width / (orientedDimensions(doc).width * doc.crop.w), fit.height / (orientedDimensions(doc).height * doc.crop.h))),
                    height: Math.max(16, (brushSize / 100) * Math.min(doc.naturalWidth, doc.naturalHeight) * Math.min(fit.width / (orientedDimensions(doc).width * doc.crop.w), fit.height / (orientedDimensions(doc).height * doc.crop.h)))
                  }}
                />
              ) : null}
            </div>
            {processing ? (
              <div className="stage-processing" role="status">
                <span className="mini-loader mini-loader--light" aria-hidden="true" />
                Применяем ретушь…
              </div>
            ) : null}
            {dragOver ? (
              <div className="drop-overlay" aria-hidden="true">
                <Icon name="gallery-add-bold-duotone" size={46} />
                <strong>Отпустите — откроем в редакторе</strong>
                <span>JPG, PNG, WebP или AVIF · до 25 МБ</span>
              </div>
            ) : null}
            <input
              ref={fileInputRef}
              className="visually-hidden"
              type="file"
              accept="image/jpeg,image/png,image/webp,image/avif,image/gif"
              aria-label="Загрузить фото с устройства"
              onChange={(event) => {
                const file = event.target.files?.[0];
                event.target.value = '';
                if (file) void handleUpload(file);
              }}
            />
            <button type="button" className="stage-replace" onClick={() => fileInputRef.current?.click()}>
              <Icon name="gallery-add-bold-duotone" size={19} />
              Заменить фото
            </button>
            <span className="stage-size" aria-label={`Размер кадра ${size.width} на ${size.height}`}>
              {size.width} × {size.height}
              {compare ? ' · исходник' : isPoly ? ` · слоёв: ${doc.layers.length}` : ''}
            </span>
          </div>
        </main>

        <aside className="editor-panel" aria-label="Настройки инструмента">
          <div className="editor-panel__scroll">
            {activeMode === 'basics' ? (
              <div className="basics-tabs" role="tablist" aria-label="Разделы режима «Основы»">
                {BASICS_TABS.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    role="tab"
                    aria-selected={basicsTool === item.id}
                    className={`basics-tab ${basicsTool === item.id ? 'is-active' : ''}`}
                    onClick={() => selectBasics(item.id)}
                  >
                    <Icon name={item.icon} size={18} />
                    <span>{item.label}</span>
                  </button>
                ))}
              </div>
            ) : null}

            {tool === 'retouch' ? (
              <RetouchPanel
                settings={doc.retouch}
                faceStatus={faceStatus}
                processing={processing}
                category={retouchCategory}
                tool={retouchTool}
                brushSize={brushSize}
                brushStrength={brushStrength}
                onCategory={chooseRetouchCategory}
                onTool={chooseRetouchTool}
                onChange={updateRetouch}
                onSeal={history.seal}
                onAuto={applyAutoPortrait}
                onReset={resetRetouch}
                onRetryFace={retryFace}
                onBrushSize={setBrushSize}
                onBrushStrength={setBrushStrength}
                onUndoStroke={undoStroke}
                onClearStrokes={clearStrokes}
              />
            ) : null}

            {tool === 'effects' ? (
              <EffectsPanel
                settings={doc.effects}
                processing={processing}
                onChange={updateEffects}
                onSeal={history.seal}
                onRecipe={applyEffectRecipe}
                onReset={() => history.set((current) => ({ ...current, effects: { ...EMPTY_EFFECTS } }))}
              />
            ) : null}

            {tool === 'filters' ? (
              <section className="panel-section" aria-label="Фильтры">
                <PanelIntro title="Настроение кадра">Выберите плёнку и добавьте света в инструменте «Свет».</PanelIntro>
                <div className="filter-grid" role="group" aria-label="Пресеты обработки">
                  {FILTER_PRESETS.map((preset) => {
                    const active = doc.preset === preset.id;
                    return (
                      <button
                        key={preset.id}
                        type="button"
                        className={`filter-card ${active ? 'is-active' : ''}`}
                        aria-pressed={active}
                        onClick={() => {
                          setCompare(false);
                          patchDoc({ preset: preset.id as EditorPreset, adjustments: { ...ZERO_ADJUSTMENTS } });
                        }}
                      >
                        <span className="filter-card__picture">
                          <img src={doc.baseSrc} alt="" style={{ filter: presetCssFilter(preset.id) }} draggable={false} />
                          {active ? (
                            <span className="filter-card__check" aria-hidden="true">
                              <Icon name="check-bold" size={13} />
                            </span>
                          ) : null}
                        </span>
                        <span className="filter-card__name">{preset.label}</span>
                      </button>
                    );
                  })}
                </div>
                <div className="panel-note">
                  <Icon name="info-circle-bold-duotone" size={19} />
                  <p>Пресет меняет свет и цвет мгновенно. Ваши холст, слои и кадрирование остаются на месте.</p>
                </div>
                <button type="button" className="btn btn--outline btn--sm btn--full" onClick={resetLook} disabled={doc.preset === 'original' && Object.values(doc.adjustments).every((value) => value === 0)}>
                  <Icon name="refresh-square-bold-duotone" size={18} />
                  Сбросить обработку
                </button>
              </section>
            ) : null}

            {tool === 'light' ? (
              <section className="panel-section" aria-label="Свет и цвет">
                <PanelIntro title="Свет и цвет">Тонкая настройка поверх выбранного настроения.</PanelIntro>
                <div className="panel-group">
                  <RangeControl label="Экспозиция" value={doc.adjustments.exposure} min={-50} max={50} display={signed(doc.adjustments.exposure)} onChange={(value) => updateAdjustment('exposure', value)} onSeal={history.seal} />
                  <RangeControl label="Контраст" value={doc.adjustments.contrast} min={-100} max={100} display={signed(doc.adjustments.contrast)} onChange={(value) => updateAdjustment('contrast', value)} onSeal={history.seal} />
                  <RangeControl label="Насыщенность" value={doc.adjustments.saturation} min={-100} max={100} display={signed(doc.adjustments.saturation)} onChange={(value) => updateAdjustment('saturation', value)} onSeal={history.seal} />
                  <RangeControl label="Теплота" value={doc.adjustments.warmth} min={-100} max={100} display={signed(doc.adjustments.warmth)} onChange={(value) => updateAdjustment('warmth', value)} onSeal={history.seal} />
                </div>
                <div className="panel-divider" />
                <div className="panel-group">
                  <RangeControl label="Дымка" value={doc.adjustments.fade} min={0} max={100} display={`${doc.adjustments.fade}`} onChange={(value) => updateAdjustment('fade', value)} onSeal={history.seal} />
                  <RangeControl label="Виньетка" value={doc.adjustments.vignette} min={0} max={100} display={`${doc.adjustments.vignette}`} onChange={(value) => updateAdjustment('vignette', value)} onSeal={history.seal} />
                  <RangeControl label="Зерно" value={doc.adjustments.grain} min={0} max={100} display={`${doc.adjustments.grain}`} onChange={(value) => updateAdjustment('grain', value)} onSeal={history.seal} />
                </div>
                <button
                  type="button"
                  className="btn btn--outline btn--sm btn--full"
                  onClick={() => history.set((current) => ({ ...current, adjustments: { ...ZERO_ADJUSTMENTS } }))}
                  disabled={Object.values(doc.adjustments).every((value) => value === 0)}
                >
                  Сбросить ползунки
                </button>
              </section>
            ) : null}

            {tool === 'crop' ? (
              <section className="panel-section" aria-label="Кадр">
                <PanelIntro title="Кадр и форма">Оставьте главное в кадре. Пропорции применяются сразу.</PanelIntro>
                <div className="panel-group">
                  <span className="field__label">Пропорции · сейчас {activeCrop}</span>
                  <div className="aspect-grid" role="group" aria-label="Пропорции кадра">
                    {ASPECTS.map((item) => {
                      const active = activeCrop === item.label;
                      return (
                        <button key={item.label} type="button" className={`aspect-button ${active ? 'is-active' : ''}`} aria-pressed={active} onClick={() => applyAspect(item.ratio)}>
                          <span className={`aspect-icon aspect-icon--${item.label.replace(':', '-')}`} aria-hidden="true" />
                          <span className="aspect-button__label">{item.label}</span>
                          <span className="aspect-button__hint">{item.hint}</span>
                        </button>
                      );
                    })}
                  </div>
                </div>
                <div className="panel-divider" />
                <span className="field__label">Поворот и отражение</span>
                <div className="transform-grid">
                  <button type="button" className="transform-button" onClick={handleRotate}>
                    <Icon name="refresh-bold-duotone" size={22} />
                    <span>Повернуть 90°</span>
                  </button>
                  <button type="button" className={`transform-button ${doc.flipX ? 'is-active' : ''}`} aria-pressed={doc.flipX} onClick={() => patchDoc({ flipX: !doc.flipX })}>
                    <Icon name="flip-horizontal-bold-duotone" size={22} />
                    <span>Отразить по горизонтали</span>
                  </button>
                  <button type="button" className={`transform-button ${doc.flipY ? 'is-active' : ''}`} aria-pressed={doc.flipY} onClick={() => patchDoc({ flipY: !doc.flipY })}>
                    <Icon name="flip-vertical-bold-duotone" size={22} />
                    <span>Отразить по вертикали</span>
                  </button>
                </div>
                <div className="field">
                  <span className="field__label">Фон для прозрачных мест</span>
                  <SwatchPicker label="Цвет фона" value={doc.background} colors={BG_SWATCHES} onChange={(color) => patchDoc({ background: color })} />
                </div>
                <button
                  type="button"
                  className="btn btn--outline btn--sm btn--full"
                  onClick={() => history.set((current) => ({ ...current, rotation: 0, flipX: false, flipY: false, crop: { x: 0, y: 0, w: 1, h: 1 }, background: '#f3f4ee' }))}
                  disabled={doc.rotation === 0 && !doc.flipX && !doc.flipY && doc.crop.w === 1 && doc.crop.h === 1 && doc.background === '#f3f4ee'}
                >
                  <Icon name="refresh-square-bold-duotone" size={18} />
                  Вернуть исходную форму
                </button>
              </section>
            ) : null}

            {tool === 'text' ? (
              <section className="panel-section" aria-label="Текст">
                <PanelIntro title="Текст на кадре">Добавьте мысль, подпись или заголовок. Слой можно перетаскивать по холсту.</PanelIntro>
                {!selectedText ? (
                  <div className="panel-empty">
                    <Icon name="text-bold-duotone" size={34} />
                    <p>{selectedShape ? 'Сейчас выбран стикер. Его настройки — во вкладке «Стикеры».' : 'Нажмите на надпись на холсте или добавьте новую.'}</p>
                  </div>
                ) : (
                  <div className="layer-editor">
                    <div className="field">
                      <label className="field__label" htmlFor="text-layer-content">Текст</label>
                      <textarea
                        id="text-layer-content"
                        className="text-input text-area"
                        rows={2}
                        maxLength={120}
                        value={selectedText.text}
                        onChange={(event) => updateLayer(selectedText.id, { text: event.target.value }, `text-${selectedText.id}`)}
                        onBlur={history.seal}
                      />
                    </div>
                    <div className="field">
                      <span className="field__label">Шрифт</span>
                      <div className="segmented segmented--three" role="group" aria-label="Шрифт">
                        {([
                          { id: 'display' as const, label: 'Unbounded', style: { fontFamily: 'var(--font-display)', fontSize: '0.72rem' } },
                          { id: 'sans' as const, label: 'Onest', style: { fontFamily: 'var(--font-body)' } },
                          { id: 'serif' as const, label: 'Serif', style: { fontFamily: 'var(--font-serif)' } }
                        ]).map((font) => (
                          <button key={font.id} type="button" className={selectedText.font === font.id ? 'is-active' : ''} aria-pressed={selectedText.font === font.id} style={font.style} onClick={() => updateLayer(selectedText.id, { font: font.id })}>
                            {font.label}
                          </button>
                        ))}
                      </div>
                    </div>
                    <div className="field">
                      <span className="field__label">Насыщенность шрифта</span>
                      <div className="segmented segmented--four" role="group" aria-label="Насыщенность шрифта">
                        {([400, 500, 600, 700] as const).map((weight) => (
                          <button key={weight} type="button" className={selectedText.weight === weight ? 'is-active' : ''} aria-pressed={selectedText.weight === weight} style={{ fontWeight: weight }} onClick={() => updateLayer(selectedText.id, { weight })}>
                            {weight === 400 ? 'Обычный' : weight === 500 ? 'Средний' : weight === 600 ? 'Плотный' : 'Жирный'}
                          </button>
                        ))}
                      </div>
                    </div>
                    <RangeControl label="Размер" value={Math.round(selectedText.size * 1000) / 10} min={2} max={24} step={0.5} display={`${Math.round(selectedText.size * 100)}%`} onChange={(value) => updateLayer(selectedText.id, { size: value / 100 }, `size-${selectedText.id}`)} onSeal={history.seal} />
                    <SwatchPicker label="Цвет текста" value={selectedText.color} colors={COLOR_SWATCHES} onChange={(color) => updateLayer(selectedText.id, { color })} />
                    <div className="field">
                      <span className="field__label">Выравнивание</span>
                      <div className="segmented segmented--three" role="group" aria-label="Выравнивание текста">
                        {([
                          { id: 'left' as const, label: 'Слева', icon: 'align-left-bold-duotone' },
                          { id: 'center' as const, label: 'Центр', icon: 'align-horizontal-center-bold-duotone' },
                          { id: 'right' as const, label: 'Справа', icon: 'align-right-bold-duotone' }
                        ]).map((align) => (
                          <button key={align.id} type="button" className={selectedText.align === align.id ? 'is-active' : ''} aria-pressed={selectedText.align === align.id} aria-label={align.label} onClick={() => updateLayer(selectedText.id, { align: align.id })}>
                            <Icon name={align.icon} size={19} />
                          </button>
                        ))}
                      </div>
                    </div>
                    <label className="switch-row">
                      <span>
                        <strong>Подложка</strong>
                        <small>Плашка за текстом для читаемости</small>
                      </span>
                      <input type="checkbox" checked={selectedText.badge} onChange={(event) => updateLayer(selectedText.id, { badge: event.target.checked })} />
                      <span className="switch" aria-hidden="true" />
                    </label>
                    {selectedText.badge ? <SwatchPicker label="Цвет подложки" value={selectedText.bg} colors={BG_SWATCHES} onChange={(bg) => updateLayer(selectedText.id, { bg })} /> : null}
                    <RangeControl label="Поворот" value={selectedText.rotation} min={-45} max={45} display={`${signed(selectedText.rotation)}°`} onChange={(value) => updateLayer(selectedText.id, { rotation: value }, `rot-${selectedText.id}`)} onSeal={history.seal} />
                    <RangeControl label="Прозрачность" value={Math.round(selectedText.opacity * 100)} min={10} max={100} display={`${Math.round(selectedText.opacity * 100)}%`} onChange={(value) => updateLayer(selectedText.id, { opacity: value / 100 }, `op-${selectedText.id}`)} onSeal={history.seal} />
                    <LayerActions layer={selectedLayer} onDuplicate={() => duplicateLayer(selectedText.id)} onDelete={() => deleteLayer(selectedText.id)} onMove={(dir) => reorderLayer(selectedText.id, dir)} />
                  </div>
                )}
                <button type="button" className="btn btn--primary btn--sm btn--full" onClick={addText}>
                  <Icon name="add-circle-bold-duotone" size={20} />
                  Добавить текст
                </button>
              </section>
            ) : null}

            {tool === 'stickers' ? (
              <section className="panel-section" aria-label="Стикеры">
                <PanelIntro title="Стикеры и формы">Графические акценты, которые можно двигать и красить.</PanelIntro>
                <div className="shape-grid" role="group" aria-label="Добавить стикер">
                  {SHAPES.map((shape) => (
                    <button key={shape} type="button" className="shape-button" onClick={() => addShape(shape)}>
                      <span className={`shape-button__glyph shape-button__glyph--${shape}`}>
                        <ShapeGlyph shape={shape} size={38} />
                      </span>
                      <span>{SHAPE_LABELS[shape]}</span>
                    </button>
                  ))}
                </div>
                {selectedShape ? (
                  <div className="layer-editor">
                    <div className="layer-editor__selected">
                      <span className="layer-icon"><Icon name="sticker-smile-circle-2-bold-duotone" size={20} /></span>
                      <div>
                        <strong>{SHAPE_LABELS[selectedShape.shape]}</strong>
                        <small>выбранный стикер</small>
                      </div>
                    </div>
                    <SwatchPicker label="Цвет" value={selectedShape.color} colors={COLOR_SWATCHES} onChange={(color) => updateLayer(selectedShape.id, { color })} />
                    <RangeControl label="Размер" value={Math.round(selectedShape.size * 1000) / 10} min={4} max={60} step={0.5} display={`${Math.round(selectedShape.size * 100)}%`} onChange={(value) => updateLayer(selectedShape.id, { size: value / 100 }, `size-${selectedShape.id}`)} onSeal={history.seal} />
                    <RangeControl label="Поворот" value={Math.round(selectedShape.rotation)} min={-180} max={180} display={`${Math.round(selectedShape.rotation)}°`} onChange={(value) => updateLayer(selectedShape.id, { rotation: value }, `rot-${selectedShape.id}`)} onSeal={history.seal} />
                    <RangeControl label="Прозрачность" value={Math.round(selectedShape.opacity * 100)} min={10} max={100} display={`${Math.round(selectedShape.opacity * 100)}%`} onChange={(value) => updateLayer(selectedShape.id, { opacity: value / 100 }, `op-${selectedShape.id}`)} onSeal={history.seal} />
                    <LayerActions layer={selectedLayer} onDuplicate={() => duplicateLayer(selectedShape.id)} onDelete={() => deleteLayer(selectedShape.id)} onMove={(dir) => reorderLayer(selectedShape.id, dir)} />
                  </div>
                ) : (
                  <div className="panel-note">
                    <Icon name="info-circle-bold-duotone" size={19} />
                    <p>Нажмите на форму выше, чтобы добавить её. Затем перетаскивайте по кадру или выберите на холсте.</p>
                  </div>
                )}
              </section>
            ) : null}

            {tool === 'frames' ? (
              <section className="panel-section" aria-label="Рамки">
                <PanelIntro title="Рамка для настроения">Полароид, киноплёнка или лёгкий видоискатель. Рамка входит в экспорт.</PanelIntro>
                <div className="frame-grid" role="group" aria-label="Выберите рамку">
                  {FRAMES.map((frame) => (
                    <button key={frame} type="button" className={`frame-card ${doc.frame === frame ? 'is-active' : ''}`} aria-pressed={doc.frame === frame} onClick={() => patchDoc({ frame })}>
                      <span className={`frame-sample frame-sample--${frame}`} aria-hidden="true">
                        <img src={doc.baseSrc} alt="" draggable={false} />
                        {doc.frame === frame ? <span className="frame-card__check"><Icon name="check-bold" size={13} /></span> : null}
                      </span>
                      <span>{FRAME_LABELS[frame]}</span>
                    </button>
                  ))}
                </div>
                <div className="panel-note">
                  <Icon name="info-circle-bold-duotone" size={19} />
                  <p>Рамка рисуется поверх готового кадра и не меняет исходное фото. Её можно убрать в любой момент.</p>
                </div>
              </section>
            ) : null}

            {tool === 'layers' ? (
              <section className="panel-section" aria-label="Слои">
                <PanelIntro title="Слои">Порядок, видимость и выбор. Верхний слой в списке находится ближе к зрителю.</PanelIntro>
                {doc.layers.length === 0 ? (
                  <div className="panel-empty">
                    <Icon name="layers-minimalistic-bold-duotone" size={36} />
                    <p>Пока здесь только фотография. Добавьте текст или стикер — они появятся в списке.</p>
                    <div className="panel-empty__actions">
                      <button type="button" className="btn btn--primary btn--sm" onClick={addText}>Добавить текст</button>
                      <button type="button" className="btn btn--outline btn--sm" onClick={() => setTool('stickers')}>К стикерам</button>
                    </div>
                  </div>
                ) : (
                  <>
                    <ul className="layers-list">
                      {[...doc.layers].reverse().map((layer) => (
                        <li key={layer.id} className={`layer-row ${selectedId === layer.id ? 'is-selected' : ''}`}>
                          <button type="button" className="layer-row__main" onClick={() => handleSelect(layer)} aria-pressed={selectedId === layer.id}>
                            <span className="layer-icon">
                              {layer.type === 'text' ? <Icon name="text-bold-duotone" size={19} /> : <ShapeGlyph shape={layer.shape} size={19} />}
                            </span>
                            <span className="layer-row__name">{layerName(layer)}</span>
                          </button>
                          <button type="button" className="icon-button icon-button--bare icon-button--tiny" aria-label={layer.visible ? `Скрыть слой «${layerName(layer)}»` : `Показать слой «${layerName(layer)}»`} aria-pressed={!layer.visible} onClick={() => updateLayer(layer.id, { visible: !layer.visible })}>
                            <Icon name={layer.visible ? 'eye-bold-duotone' : 'eye-closed-bold-duotone'} size={19} />
                          </button>
                        </li>
                      ))}
                    </ul>
                    {selectedLayer ? (
                      <div className="layer-editor">
                        <LayerActions layer={selectedLayer} onDuplicate={() => duplicateLayer(selectedLayer.id)} onDelete={() => deleteLayer(selectedLayer.id)} onMove={(dir) => reorderLayer(selectedLayer.id, dir)} />
                      </div>
                    ) : (
                      <p className="panel-hint">Выберите слой в списке или на холсте, чтобы изменить порядок или удалить его.</p>
                    )}
                    <div className="panel-divider" />
                    <div className="panel-empty__actions">
                      <button type="button" className="btn btn--outline btn--sm" onClick={addText}><Icon name="text-bold-duotone" size={17} /> Текст</button>
                      <button type="button" className="btn btn--outline btn--sm" onClick={() => setTool('stickers')}><Icon name="sticker-smile-circle-2-bold-duotone" size={18} /> Стикер</button>
                    </div>
                  </>
                )}
              </section>
            ) : null}
          </div>
        </aside>
      </div>

      <Modal
        open={exportOpen}
        title="Экспорт кадра"
        description="Готовый файл сохранится без водяных знаков. Обработка проходит на вашем устройстве."
        onClose={() => {
          if (!exporting) setExportOpen(false);
        }}
        size="sm"
      >
        <div className="export-summary">
          <span className="export-summary__icon"><Icon name="gallery-wide-bold-duotone" size={25} /></span>
          <div>
            <strong>{doc.title || 'Новый кадр'}</strong>
            <span>{size.width} × {size.height} px · {cropLabel(doc)}</span>
          </div>
        </div>
        <fieldset className="format-fieldset">
          <legend>Формат файла</legend>
          <div className="format-options">
            {([
              { id: 'png' as const, label: 'PNG', hint: 'без потерь' },
              { id: 'jpeg' as const, label: 'JPG', hint: 'меньше вес' },
              { id: 'webp' as const, label: 'WebP', hint: 'лёгкий' }
            ]).map((format) => (
              <label key={format.id} className={`format-option ${exportFormat === format.id ? 'is-active' : ''}`}>
                <input type="radio" name="export-format" value={format.id} checked={exportFormat === format.id} onChange={() => setExportFormat(format.id)} />
                <strong>{format.label}</strong>
                <span>{format.hint}</span>
              </label>
            ))}
          </div>
        </fieldset>
        {exportFormat !== 'png' ? (
          <RangeControl label="Качество" value={quality} min={60} max={100} display={`${quality}%`} onChange={setQuality} />
        ) : (
          <p className="panel-hint">PNG сохраняет максимальную детализацию и поддерживает прозрачность.</p>
        )}
        <div className="modal__actions">
          <button type="button" className="btn btn--outline" onClick={() => setExportOpen(false)} disabled={exporting}>Отмена</button>
          <button type="button" className="btn btn--primary" onClick={() => void handleExport()} disabled={exporting}>
            {exporting ? <span className="mini-loader mini-loader--light" aria-hidden="true" /> : <Icon name="download-minimalistic-bold-duotone" size={20} />}
            {exporting ? 'Собираем файл…' : 'Сохранить файл'}
          </button>
        </div>
      </Modal>
    </div>
  );
}

interface LayerActionsProps {
  layer: PhotoLayer | null;
  onDuplicate: () => void;
  onDelete: () => void;
  onMove: (direction: -1 | 1) => void;
}

function LayerActions({ layer, onDuplicate, onDelete, onMove }: LayerActionsProps) {
  if (!layer) return null;
  return (
    <div className="layer-actions" role="group" aria-label="Действия со слоем">
      <button type="button" className="btn btn--outline btn--sm" onClick={() => onMove(1)}><Icon name="layers-minimalistic-bold-duotone" size={18} /> Выше</button>
      <button type="button" className="btn btn--outline btn--sm" onClick={() => onMove(-1)}><Icon name="layers-bold-duotone" size={18} /> Ниже</button>
      <button type="button" className="icon-button icon-button--bare" onClick={onDuplicate} aria-label="Дублировать слой" title="Дублировать"><Icon name="copy-bold-duotone" size={20} /></button>
      <button type="button" className="icon-button icon-button--bare icon-button--danger" onClick={onDelete} aria-label="Удалить слой" title="Удалить"><Icon name="trash-bin-minimalistic-bold-duotone" size={20} /></button>
    </div>
  );
}

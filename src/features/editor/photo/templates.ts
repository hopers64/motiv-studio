import { assetUrl } from '../../../lib/utils';
import { ZERO_ADJUSTMENTS, type EditorPreset } from '../filters';
import { BUNDLED_PHOTO_META, createPhotoDocument } from './defaults';
import {
  centeredAspectCrop,
  orientedDimensions,
  type FrameId,
  type PhotoDocument,
  type PhotoLayer,
  type ShapeLayer,
  type ShapeId,
  type TextLayer
} from './types';

export type TemplateCategory = 'Портрет' | 'Путешествия' | 'Еда' | 'Кино' | 'Минимализм' | 'Лето';

type TextDraft = Omit<TextLayer, 'id'> & { id?: string };
type ShapeDraft = Omit<ShapeLayer, 'id'> & { id?: string };

export interface TemplateDefinition {
  slug: string;
  title: string;
  subtitle: string;
  category: TemplateCategory;
  format: string;
  image: string;
  preset: EditorPreset;
  aspect?: number;
  frame?: FrameId;
  background?: string;
  /** x, y and size are specified relative to the final cropped frame. */
  layers: Array<TextDraft | ShapeDraft>;
}

export const TEMPLATE_CATEGORIES: Array<'Все' | TemplateCategory> = [
  'Все',
  'Портрет',
  'Путешествия',
  'Еда',
  'Кино',
  'Минимализм',
  'Лето'
];

export const TEMPLATES: TemplateDefinition[] = [
  {
    slug: 'golden-hour',
    title: 'Золотой час',
    subtitle: 'Тёплый постер для портрета',
    category: 'Портрет',
    format: '4:5',
    image: 'media/portrait-gold.webp',
    preset: 'gold',
    aspect: 0.8,
    layers: [
      { type: 'shape', shape: 'spark', x: 0.81, y: 0.13, size: 0.16, color: '#f7e77a', rotation: 8, opacity: 1, visible: true },
      {
        type: 'text',
        text: 'золотой час',
        x: 0.5,
        y: 0.865,
        size: 0.074,
        color: '#ffffff',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'тёплый портрет',
        x: 0.5,
        y: 0.93,
        size: 0.034,
        color: '#f7e77a',
        font: 'sans',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'weekend',
    title: 'Выходные',
    subtitle: 'Для кадров, пойманных по пути',
    category: 'Путешествия',
    format: '3:2',
    image: 'media/hero-autumn.webp',
    preset: 'morning',
    layers: [
      {
        type: 'text',
        text: 'выходные',
        x: 0.18,
        y: 0.13,
        size: 0.052,
        color: '#111a16',
        font: 'sans',
        weight: 700,
        align: 'center',
        badge: true,
        bg: '#ff6a3d',
        rotation: -3,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'лови момент',
        x: 0.62,
        y: 0.835,
        size: 0.086,
        color: '#ffffff',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      { type: 'shape', shape: 'spark', x: 0.9, y: 0.8, size: 0.16, color: '#f7e77a', rotation: 12, opacity: 1, visible: true }
    ]
  },
  {
    slug: 'slow-morning',
    title: 'Медленное утро',
    subtitle: 'Завтрак, который не надо торопить',
    category: 'Еда',
    format: '1:1',
    image: 'media/waffles-orange.webp',
    preset: 'dream',
    aspect: 1,
    layers: [
      {
        type: 'text',
        text: 'медленное утро',
        x: 0.5,
        y: 0.135,
        size: 0.05,
        color: '#111a16',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#fbf7ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'без спешки',
        x: 0.5,
        y: 0.89,
        size: 0.042,
        color: '#111a16',
        font: 'sans',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#fbf7ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'blue-hour',
    title: 'Тише',
    subtitle: 'Холодный воздух высоких гор',
    category: 'Путешествия',
    format: '2:3',
    image: 'media/mountain-blue.webp',
    preset: 'cool',
    layers: [
      {
        type: 'text',
        text: 'выше облаков',
        x: 0.5,
        y: 0.11,
        size: 0.035,
        color: '#111a16',
        font: 'sans',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#f7e77a',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'тише.',
        x: 0.5,
        y: 0.8,
        size: 0.125,
        color: '#ffffff',
        font: 'display',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      { type: 'shape', shape: 'spark', x: 0.82, y: 0.88, size: 0.1, color: '#f7e77a', rotation: 0, opacity: 1, visible: true }
    ]
  },
  {
    slug: 'cover-star',
    title: 'Твой выход',
    subtitle: 'Обложка, которую замечают',
    category: 'Портрет',
    format: '4:5',
    image: 'media/beauty-close.webp',
    preset: 'clean',
    aspect: 0.8,
    layers: [
      {
        type: 'text',
        text: 'ТВОЙ ВЫХОД',
        x: 0.5,
        y: 0.84,
        size: 0.07,
        color: '#111a16',
        font: 'display',
        weight: 700,
        align: 'center',
        badge: true,
        bg: '#f7e77a',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'уверенность — это свет',
        x: 0.5,
        y: 0.92,
        size: 0.034,
        color: '#ffffff',
        font: 'sans',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'city-notes',
    title: 'Город как ритм',
    subtitle: 'Плёнка для прогулки без маршрута',
    category: 'Минимализм',
    format: '1:1',
    image: 'media/curved-house.webp',
    preset: 'film',
    aspect: 1,
    layers: [
      { type: 'shape', shape: 'circle', x: 0.8, y: 0.16, size: 0.15, color: '#ff6a3d', rotation: 0, opacity: 1, visible: true },
      {
        type: 'text',
        text: 'город как ритм',
        x: 0.5,
        y: 0.88,
        size: 0.054,
        color: '#111a16',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#f3f4ee',
        rotation: -2,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'daisy-summer',
    title: 'Лето внутри',
    subtitle: 'Светлый постер для солнечного дня',
    category: 'Лето',
    format: '4:5',
    image: 'media/daisies.webp',
    preset: 'morning',
    aspect: 0.8,
    layers: [
      { type: 'shape', shape: 'spark', x: 0.82, y: 0.13, size: 0.18, color: '#f7e77a', rotation: 10, opacity: 1, visible: true },
      {
        type: 'text',
        text: 'лето внутри',
        x: 0.5,
        y: 0.81,
        size: 0.085,
        color: '#ffffff',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'сохрани этот день',
        x: 0.5,
        y: 0.92,
        size: 0.036,
        color: '#111a16',
        font: 'sans',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#ff6a3d',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'sea-you',
    title: 'Море зовёт',
    subtitle: 'Тёплая открытка с дороги',
    category: 'Путешествия',
    format: '4:3',
    image: 'media/sail-sunset.webp',
    preset: 'gold',
    layers: [
      {
        type: 'text',
        text: 'сохрани это лето',
        x: 0.5,
        y: 0.11,
        size: 0.034,
        color: '#111a16',
        font: 'sans',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'море зовёт',
        x: 0.5,
        y: 0.84,
        size: 0.1,
        color: '#fff3d6',
        font: 'display',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'coffee-club',
    title: 'Ещё одну',
    subtitle: 'Плакат для кофейного настроения',
    category: 'Еда',
    format: '4:5',
    image: 'media/coffee-latte.webp',
    preset: 'film',
    aspect: 0.8,
    layers: [
      {
        type: 'text',
        text: 'ещё одну',
        x: 0.5,
        y: 0.13,
        size: 0.07,
        color: '#111a16',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#f7e77a',
        rotation: -2,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'кофе-клуб',
        x: 0.5,
        y: 0.89,
        size: 0.05,
        color: '#ffffff',
        font: 'sans',
        weight: 600,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'just-flowers',
    title: 'Просто цветы',
    subtitle: 'Нежность в квадрате',
    category: 'Минимализм',
    format: '1:1',
    image: 'media/blue-bouquet.webp',
    preset: 'dream',
    aspect: 1,
    layers: [
      {
        type: 'text',
        text: 'просто цветы',
        x: 0.5,
        y: 0.84,
        size: 0.078,
        color: '#111a16',
        font: 'serif',
        weight: 700,
        align: 'center',
        badge: true,
        bg: '#fbf7ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'и немного нежности',
        x: 0.5,
        y: 0.935,
        size: 0.032,
        color: '#111a16',
        font: 'sans',
        weight: 500,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  },
  {
    slug: 'until-dawn',
    title: 'До рассвета',
    subtitle: 'Вечерний кадр в стиле кино',
    category: 'Кино',
    format: '1:1',
    image: 'media/pink-hair.webp',
    preset: 'neon',
    aspect: 1,
    frame: 'corners',
    layers: [
      {
        type: 'text',
        text: 'до рассвета',
        x: 0.5,
        y: 0.83,
        size: 0.105,
        color: '#ffffff',
        font: 'display',
        weight: 600,
        align: 'center',
        badge: false,
        bg: '#f3f4ee',
        rotation: 0,
        opacity: 1,
        visible: true
      },
      {
        type: 'text',
        text: 'вечерний кадр',
        x: 0.5,
        y: 0.14,
        size: 0.034,
        color: '#111a16',
        font: 'sans',
        weight: 600,
        align: 'center',
        badge: true,
        bg: '#f7e77a',
        rotation: 0,
        opacity: 1,
        visible: true
      }
    ]
  }
];

export function getTemplate(slug: string | null | undefined): TemplateDefinition | undefined {
  if (!slug) return undefined;
  return TEMPLATES.find((template) => template.slug === slug);
}

function wrapTemplateLayer(layer: TextDraft | ShapeDraft, index: number): PhotoLayer {
  return { ...layer, id: `tpl_${index}_${layer.type}_${layer.x.toFixed(2)}_${layer.y.toFixed(2)}` } as PhotoLayer;
}

/** Builds a full editor document. Template layer coordinates are relative to the cropped output. */
export function buildTemplateDocument(template: TemplateDefinition): PhotoDocument {
  const meta = BUNDLED_PHOTO_META[template.image] ?? { width: 960, height: 640, file: template.image };
  const rotation = 0 as const;
  const oriented = orientedDimensions({
    naturalWidth: meta.width,
    naturalHeight: meta.height,
    rotation
  });
  const crop = centeredAspectCrop(oriented.width, oriented.height, template.aspect ?? null);
  const fullMin = Math.min(oriented.width, oriented.height);
  const outMin = Math.min(oriented.width * crop.w, oriented.height * crop.h);
  const layers = template.layers.map((draft, index) => {
    const placed = {
      ...draft,
      x: crop.x + draft.x * crop.w,
      y: crop.y + draft.y * crop.h,
      size: draft.size * (outMin / fullMin)
    };
    return wrapTemplateLayer(placed as TextDraft | ShapeDraft, index);
  });
  return createPhotoDocument(assetUrl(template.image), template.image.split('/').pop() ?? 'photo.webp', meta.width, meta.height, {
    title: template.title,
    preset: template.preset,
    adjustments: { ...ZERO_ADJUSTMENTS },
    rotation,
    crop,
    frame: template.frame ?? 'none',
    background: template.background ?? '#f3f4ee',
    layers
  });
}

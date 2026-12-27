import { assetUrl, uid } from '../../../lib/utils';
import { ZERO_ADJUSTMENTS, type Adjustments, type EditorPreset } from '../filters';
import {
  EMPTY_EFFECTS,
  EMPTY_RETOUCH,
  normalizeEffects,
  normalizeRetouch
} from '../retouch/types';
import {
  FULL_CROP,
  type FontId,
  type FrameId,
  type PhotoDocument,
  type PhotoLayer,
  type ShapeId,
  type ShapeLayer,
  type TextLayer
} from './types';

export const DEFAULT_PHOTO = 'media/portrait-gold.webp';

export function createTextLayer(partial: Partial<TextLayer> = {}): TextLayer {
  return {
    id: uid('txt'),
    type: 'text',
    text: 'Ваш текст',
    x: 0.5,
    y: 0.78,
    size: 0.085,
    color: '#ffffff',
    font: 'display',
    weight: 600,
    align: 'center',
    rotation: 0,
    opacity: 1,
    visible: true,
    badge: false,
    bg: '#f3f4ee',
    ...partial
  };
}

export function createShapeLayer(shape: ShapeId, partial: Partial<ShapeLayer> = {}): ShapeLayer {
  const defaults: Record<ShapeId, { color: string; size: number }> = {
    star: { color: '#f7e77a', size: 0.2 },
    heart: { color: '#ff5c35', size: 0.2 },
    circle: { color: '#2f49f5', size: 0.16 },
    spark: { color: '#f7e77a', size: 0.22 },
    tape: { color: '#f3e8c9', size: 0.18 },
    burst: { color: '#ff5c35', size: 0.2 }
  };
  return {
    id: uid('shape'),
    type: 'shape',
    shape,
    x: 0.8,
    y: 0.2,
    rotation: shape === 'tape' ? -8 : 0,
    opacity: 1,
    visible: true,
    ...defaults[shape],
    ...partial
  };
}

export function createPhotoDocument(
  baseSrc: string,
  baseName: string,
  naturalWidth: number,
  naturalHeight: number,
  partial: Partial<Omit<PhotoDocument, 'version' | 'kind' | 'baseSrc' | 'baseName' | 'naturalWidth' | 'naturalHeight'>> = {}
): PhotoDocument {
  return {
    version: 1,
    kind: 'photo',
    title: 'Новый кадр',
    baseSrc,
    baseName,
    naturalWidth,
    naturalHeight,
    preset: 'original',
    adjustments: { ...ZERO_ADJUSTMENTS },
    rotation: 0,
    flipX: false,
    flipY: false,
    crop: { ...FULL_CROP },
    background: '#f3f4ee',
    frame: 'none',
    layers: [],
    retouch: { ...EMPTY_RETOUCH, strokes: [] },
    effects: { ...EMPTY_EFFECTS },
    landmarks: null,
    ...partial
  };
}

export function defaultPhotoDocument(): PhotoDocument {
  return createPhotoDocument(assetUrl(DEFAULT_PHOTO), 'portrait-gold.webp', 960, 640);
}

/** Upgrades documents saved before retouch/effects existed. */
export function normalizePhotoDocument(doc: PhotoDocument): PhotoDocument {
  return {
    ...doc,
    retouch: normalizeRetouch(doc.retouch),
    effects: normalizeEffects(doc.effects),
    landmarks: doc.landmarks ?? null
  };
}

export interface PhotoSourceMeta {
  file: string;
  width: number;
  height: number;
}

/** Natural dimensions of bundled demo images (StockSnap CC0, resized to 960px). */
export const BUNDLED_PHOTO_META: Record<string, PhotoSourceMeta> = {
  'media/hero-autumn.webp': { file: 'media/hero-autumn.webp', width: 960, height: 640 },
  'media/portrait-gold.webp': { file: 'media/portrait-gold.webp', width: 960, height: 640 },
  'media/beauty-close.webp': { file: 'media/beauty-close.webp', width: 960, height: 1440 },
  'media/friends-view.webp': { file: 'media/friends-view.webp', width: 960, height: 640 },
  'media/mountain-blue.webp': { file: 'media/mountain-blue.webp', width: 960, height: 1440 },
  'media/mountain-clouds.webp': { file: 'media/mountain-clouds.webp', width: 960, height: 525 },
  'media/coffee-latte.webp': { file: 'media/coffee-latte.webp', width: 960, height: 640 },
  'media/coffee-flatlay.webp': { file: 'media/coffee-flatlay.webp', width: 960, height: 720 },
  'media/waffles-orange.webp': { file: 'media/waffles-orange.webp', width: 960, height: 640 },
  'media/curved-house.webp': { file: 'media/curved-house.webp', width: 960, height: 719 },
  'media/daisies.webp': { file: 'media/daisies.webp', width: 960, height: 720 },
  'media/sail-sunset.webp': { file: 'media/sail-sunset.webp', width: 960, height: 720 },
  'media/hiker-smile.webp': { file: 'media/hiker-smile.webp', width: 960, height: 640 },
  'media/pink-hair.webp': { file: 'media/pink-hair.webp', width: 960, height: 640 },
  'media/blue-bouquet.webp': { file: 'media/blue-bouquet.webp', width: 960, height: 640 },
  'media/floral-crown.webp': { file: 'media/floral-crown.webp', width: 960, height: 1440 },
  'media/citrus.webp': { file: 'media/citrus.webp', width: 960, height: 640 },
  'media/turquoise-bay.webp': { file: 'media/turquoise-bay.webp', width: 960, height: 539 }
};

export interface TemplateLayer {
  layer: Omit<PhotoLayer, 'id'> & { id?: string };
}

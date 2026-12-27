import type { Adjustments, EditorPreset } from '../filters';
import type { EffectSettings, NormalizedPoint, RetouchSettings } from '../retouch/types';

export type FontId = 'display' | 'sans' | 'serif';
export type FrameId = 'none' | 'polaroid' | 'film' | 'corners';
export type ShapeId = 'star' | 'heart' | 'circle' | 'spark' | 'tape' | 'burst';

export interface Crop {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface BaseLayer {
  id: string;
  x: number;
  y: number;
  rotation: number;
  opacity: number;
  visible: boolean;
}

export interface TextLayer extends BaseLayer {
  type: 'text';
  text: string;
  /** Font size as a fraction of min(oriented width, oriented height). */
  size: number;
  color: string;
  font: FontId;
  weight: 400 | 500 | 600 | 700;
  align: 'left' | 'center' | 'right';
  badge: boolean;
  bg: string;
}

export interface ShapeLayer extends BaseLayer {
  type: 'shape';
  shape: ShapeId;
  color: string;
  /** Size as a fraction of min(oriented width, oriented height). */
  size: number;
}

export type PhotoLayer = TextLayer | ShapeLayer;

export interface PhotoDocument {
  version: 1;
  kind: 'photo';
  title: string;
  baseSrc: string;
  baseName: string;
  naturalWidth: number;
  naturalHeight: number;
  preset: EditorPreset;
  adjustments: Adjustments;
  rotation: 0 | 90 | 180 | 270;
  flipX: boolean;
  flipY: boolean;
  crop: Crop;
  background: string;
  frame: FrameId;
  layers: PhotoLayer[];
  /** Portrait retouch, applied locally before the look and overlays. */
  retouch: RetouchSettings;
  /** Creative light effects, applied locally before the look and overlays. */
  effects: EffectSettings;
  /** Face mesh from the on-device landmark model; normalised to the original photo. */
  landmarks?: NormalizedPoint[] | null;
}

export const FULL_CROP: Crop = { x: 0, y: 0, w: 1, h: 1 };

export const FONT_STACKS: Record<FontId, string> = {
  display: '"Unbounded Variable", "Arial Black", sans-serif',
  sans: '"Onest Variable", "Segoe UI", sans-serif',
  serif: 'Georgia, "Times New Roman", serif'
};

export const SHAPE_LABELS: Record<ShapeId, string> = {
  star: 'Звезда',
  heart: 'Сердце',
  circle: 'Круг',
  spark: 'Искра',
  tape: 'Лента',
  burst: 'Взрыв'
};

export const FRAME_LABELS: Record<FrameId, string> = {
  none: 'Без рамки',
  polaroid: 'Полароид',
  film: 'Киноплёнка',
  corners: 'Кадр в фокусе'
};

export function orientedDimensions(doc: Pick<PhotoDocument, 'naturalWidth' | 'naturalHeight' | 'rotation'>): {
  width: number;
  height: number;
} {
  return doc.rotation === 90 || doc.rotation === 270
    ? { width: doc.naturalHeight, height: doc.naturalWidth }
    : { width: doc.naturalWidth, height: doc.naturalHeight };
}

/**
 * Returns the largest centred crop with the requested aspect ratio (width / height).
 * The crop is expressed in oriented image coordinates.
 */
export function centeredAspectCrop(width: number, height: number, ratio: number | null): Crop {
  if (!ratio || width <= 0 || height <= 0) return { ...FULL_CROP };
  const current = width / height;
  if (Math.abs(current - ratio) < 0.0001) return { ...FULL_CROP };
  if (current > ratio) {
    const w = (height * ratio) / width;
    return { x: (1 - w) / 2, y: 0, w, h: 1 };
  }
  const h = width / ratio / height;
  return { x: 0, y: (1 - h) / 2, w: 1, h };
}

export function outputSize(doc: PhotoDocument): { width: number; height: number } {
  const { width, height } = orientedDimensions(doc);
  return {
    width: Math.max(1, Math.round(width * doc.crop.w)),
    height: Math.max(1, Math.round(height * doc.crop.h))
  };
}

export function outputAspect(doc: PhotoDocument): number {
  const { width, height } = outputSize(doc);
  return width / height;
}

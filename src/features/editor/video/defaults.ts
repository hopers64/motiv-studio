import { assetUrl, uid } from '../../../lib/utils';
import { ZERO_ADJUSTMENTS } from '../filters';
import { createTextLayer } from '../photo/defaults';
import type { TextLayer } from '../photo/types';
import { DEFAULT_VIDEO_FILE, type VideoDocument } from './types';

export function createVideoDocument(
  src: string,
  name: string,
  duration: number,
  width: number,
  height: number,
  partial: Partial<Omit<VideoDocument, 'version' | 'kind' | 'src' | 'name' | 'duration' | 'width' | 'height'>> = {}
): VideoDocument {
  return {
    version: 1,
    kind: 'video',
    title: 'Новый ролик',
    src,
    name,
    duration,
    width,
    height,
    trimStart: 0,
    trimEnd: duration,
    muted: false,
    volume: 1,
    preset: 'original',
    adjustments: { ...ZERO_ADJUSTMENTS },
    layers: [],
    ...partial
  };
}

export function defaultVideoDocument(): VideoDocument {
  return createVideoDocument(assetUrl(DEFAULT_VIDEO_FILE), 'flower-demo.mp4', 0, 960, 540, { title: 'Цветок · демо' });
}

export function createVideoTitleLayer(partial: Partial<TextLayer> = {}): TextLayer {
  return createTextLayer({
    text: 'Твой момент',
    x: 0.5,
    y: 0.78,
    size: 0.095,
    weight: 600,
    ...partial
  });
}

export interface VideoTemplate {
  title: string;
  startTime: number;
  layers: TextLayer[];
  preset: VideoDocument['preset'];
}

export const VIDEO_TEMPLATES: VideoTemplate[] = [
  {
    title: 'Тёплая открытка',
    startTime: 0,
    preset: 'gold',
    layers: [
      createVideoTitleLayer({ id: uid('vt'), text: 'твой момент', x: 0.5, y: 0.8, size: 0.1, color: '#ffffff', font: 'display', weight: 600 }),
      createTextLayer({ id: uid('vt'), type: 'text', text: 'мотив · видео', x: 0.5, y: 0.12, size: 0.036, color: '#111a16', font: 'sans', weight: 600, badge: true, bg: '#f7e77a' })
    ]
  },
  {
    title: 'Плёнка о лете',
    startTime: 0,
    preset: 'film',
    layers: [
      createTextLayer({ id: uid('vt'), type: 'text', text: 'лето, не уходи', x: 0.5, y: 0.82, size: 0.08, color: '#fff6df', font: 'serif', weight: 700, align: 'center' }),
      createTextLayer({ id: uid('vt'), type: 'text', text: 'кадр 01', x: 0.12, y: 0.1, size: 0.032, color: '#fff6df', font: 'sans', weight: 500, align: 'center', badge: false })
    ]
  }
];

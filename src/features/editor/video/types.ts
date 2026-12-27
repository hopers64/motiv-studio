import type { Adjustments, EditorPreset } from '../filters';
import type { PhotoDocument, TextLayer } from '../photo/types';

export interface VideoDocument {
  version: 1;
  kind: 'video';
  title: string;
  src: string;
  name: string;
  duration: number;
  width: number;
  height: number;
  trimStart: number;
  trimEnd: number;
  muted: boolean;
  volume: number;
  preset: EditorPreset;
  adjustments: Adjustments;
  layers: TextLayer[];
}

export type VideoSource = Pick<PhotoDocument, 'title'> & { src: string; name: string };

export const DEFAULT_VIDEO_FILE = 'media/flower-demo.mp4';

import { lookToCssFilter, resolveLook, type LookValues } from '../filters';
import {
  FONT_STACKS,
  orientedDimensions,
  type PhotoDocument,
  type PhotoLayer,
  type ShapeLayer,
  type TextLayer
} from './types';

export interface RenderPhotoOptions {
  /** When provided, the canvas backing store is resized to these pixel dimensions. */
  width?: number;
  height?: number;
  /** Draws a selection frame around this layer. Never use for exports. */
  selectedId?: string | null;
  /** Draws the selection frame and handles around selectedId. */
  showSelection?: boolean;
  /** Shows the base image without a look, overlays or layers ("До"). */
  original?: boolean;
}

export interface LayerBounds {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface TextLayout {
  lines: string[];
  fontSize: number;
  lineHeight: number;
  padX: number;
  padY: number;
  blockWidth: number;
  blockHeight: number;
  textWidth: number;
}

interface PreparedLayer {
  layer: PhotoLayer;
  bounds: LayerBounds;
}

let grainCanvas: HTMLCanvasElement | null = null;

function getGrainCanvas(): HTMLCanvasElement {
  if (grainCanvas) return grainCanvas;
  const canvas = document.createElement('canvas');
  canvas.width = 144;
  canvas.height = 144;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    const image = ctx.createImageData(canvas.width, canvas.height);
    let seed = 20261227;
    const next = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967295;
    };
    for (let i = 0; i < image.data.length; i += 4) {
      const value = Math.round(128 + (next() - 0.5) * 190);
      image.data[i] = value;
      image.data[i + 1] = value;
      image.data[i + 2] = value;
      image.data[i + 3] = Math.round(85 + next() * 170);
    }
    ctx.putImageData(image, 0, 0);
  }
  grainCanvas = canvas;
  return canvas;
}

function roundedRect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  const radius = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + radius, y);
  ctx.arcTo(x + w, y, x + w, y + h, radius);
  ctx.arcTo(x + w, y + h, x, y + h, radius);
  ctx.arcTo(x, y + h, x, y, radius);
  ctx.arcTo(x, y, x + w, y, radius);
  ctx.closePath();
}

function wrapText(ctx: CanvasRenderingContext2D, text: string, maxWidth: number): string[] {
  const result: string[] = [];
  const paragraphs = text.replace(/\r\n/g, '\n').split('\n');
  for (const paragraph of paragraphs) {
    if (!paragraph.trim()) {
      result.push(' ');
      continue;
    }
    const words = paragraph.split(/\s+/).filter(Boolean);
    let line = '';
    for (const word of words) {
      const candidate = line ? `${line} ${word}` : word;
      if (ctx.measureText(candidate).width <= maxWidth || !line) {
        line = candidate;
      } else {
        result.push(line);
        line = word;
      }
      // Very long words (or narrow crops) are split by characters.
      while (ctx.measureText(line).width > maxWidth && line.length > 1) {
        let cut = line.length - 1;
        while (cut > 1 && ctx.measureText(line.slice(0, cut)).width > maxWidth) cut -= 1;
        result.push(line.slice(0, cut));
        line = line.slice(cut);
      }
    }
    if (line) result.push(line);
  }
  return result.length ? result : [' '];
}

export function layoutText(
  ctx: CanvasRenderingContext2D,
  layer: TextLayer,
  orientedWidth: number,
  orientedHeight: number
): TextLayout {
  const unit = Math.min(orientedWidth, orientedHeight);
  const fontSize = Math.max(8, layer.size * unit);
  ctx.save();
  ctx.font = `${layer.weight} ${fontSize}px ${FONT_STACKS[layer.font]}`;
  ctx.textBaseline = 'middle';
  const maxWidth = orientedWidth * 0.84;
  const lines = wrapText(ctx, layer.text || ' ', maxWidth);
  const textWidth = Math.min(maxWidth, Math.max(...lines.map((line) => ctx.measureText(line || ' ').width)));
  ctx.restore();
  const lineHeight = fontSize * 1.12;
  const padX = layer.badge ? fontSize * 0.42 : 0;
  const padY = layer.badge ? fontSize * 0.26 : 0;
  return {
    lines,
    fontSize,
    lineHeight,
    padX,
    padY,
    blockWidth: textWidth + padX * 2,
    blockHeight: lines.length * lineHeight + padY * 2,
    textWidth
  };
}

/** Bounding box of a layer in oriented-image pixels. Rotation is treated as an AABB. */
export function getLayerBounds(
  ctx: CanvasRenderingContext2D,
  layer: PhotoLayer,
  orientedWidth: number,
  orientedHeight: number
): LayerBounds {
  const unit = Math.min(orientedWidth, orientedHeight);
  let width: number;
  let height: number;
  if (layer.type === 'text') {
    const layout = layoutText(ctx, layer, orientedWidth, orientedHeight);
    width = layout.blockWidth;
    height = layout.blockHeight;
  } else {
    width = layer.size * unit * (layer.shape === 'tape' ? 1.65 : 1);
    height = layer.size * unit * (layer.shape === 'tape' ? 0.45 : 1);
  }
  return {
    x: layer.x * orientedWidth - width / 2,
    y: layer.y * orientedHeight - height / 2,
    width,
    height
  };
}

export function hitTestLayers(
  ctx: CanvasRenderingContext2D,
  layers: PhotoLayer[],
  orientedWidth: number,
  orientedHeight: number,
  px: number,
  py: number,
  extraPadding = 6
): PhotoLayer | null {
  for (let i = layers.length - 1; i >= 0; i -= 1) {
    const layer = layers[i];
    if (!layer.visible) continue;
    const bounds = getLayerBounds(ctx, layer, orientedWidth, orientedHeight);
    if (
      px >= bounds.x - extraPadding &&
      px <= bounds.x + bounds.width + extraPadding &&
      py >= bounds.y - extraPadding &&
      py <= bounds.y + bounds.height + extraPadding
    ) {
      return layer;
    }
  }
  return null;
}

function traceShape(ctx: CanvasRenderingContext2D, layer: ShapeLayer, unit: number) {
  const radius = (layer.size * unit) / 2;
  ctx.beginPath();
  switch (layer.shape) {
    case 'circle': {
      ctx.arc(0, 0, radius, 0, Math.PI * 2);
      break;
    }
    case 'star':
    case 'burst': {
      const points = layer.shape === 'burst' ? 12 : 5;
      const inner = radius * (layer.shape === 'burst' ? 0.76 : 0.46);
      for (let i = 0; i < points * 2; i += 1) {
        const angle = -Math.PI / 2 + (i * Math.PI) / points;
        const r = i % 2 === 0 ? radius : inner;
        const x = Math.cos(angle) * r;
        const y = Math.sin(angle) * r;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.closePath();
      break;
    }
    case 'spark': {
      const pinch = radius * 0.13;
      ctx.moveTo(0, -radius);
      ctx.quadraticCurveTo(pinch, -pinch, radius, 0);
      ctx.quadraticCurveTo(pinch, pinch, 0, radius);
      ctx.quadraticCurveTo(-pinch, pinch, -radius, 0);
      ctx.quadraticCurveTo(-pinch, -pinch, 0, -radius);
      ctx.closePath();
      break;
    }
    case 'heart': {
      const r = radius;
      ctx.moveTo(0, r * 0.9);
      ctx.bezierCurveTo(-r * 1.35, r * 0.05, -r * 0.95, -r * 0.98, 0, -r * 0.3);
      ctx.bezierCurveTo(r * 0.95, -r * 0.98, r * 1.35, r * 0.05, 0, r * 0.9);
      ctx.closePath();
      break;
    }
    case 'tape': {
      const width = radius * 3.3;
      const height = radius * 0.9;
      roundedRect(ctx, -width / 2, -height / 2, width, height, Math.max(2, height * 0.08));
      break;
    }
  }
}

function drawShape(ctx: CanvasRenderingContext2D, layer: ShapeLayer, unit: number) {
  ctx.save();
  ctx.rotate((layer.rotation * Math.PI) / 180);
  ctx.globalAlpha = layer.opacity * (layer.shape === 'tape' ? 0.86 : 1);
  traceShape(ctx, layer, unit);
  ctx.fillStyle = layer.color;
  ctx.fill();
  if (layer.shape === 'tape') {
    ctx.save();
    ctx.clip();
    ctx.globalAlpha = layer.opacity * 0.2;
    ctx.strokeStyle = '#ffffff';
    ctx.lineWidth = Math.max(1, unit * 0.0025);
    const width = layer.size * unit * 1.65;
    for (let x = -width; x < width; x += unit * 0.018) {
      ctx.beginPath();
      ctx.moveTo(x, -unit * 0.1);
      ctx.lineTo(x + unit * 0.05, unit * 0.1);
      ctx.stroke();
    }
    ctx.restore();
  }
  ctx.restore();
}

export function drawText(
  ctx: CanvasRenderingContext2D,
  layer: TextLayer,
  orientedWidth: number,
  orientedHeight: number
) {
  const layout = layoutText(ctx, layer, orientedWidth, orientedHeight);
  ctx.save();
  ctx.rotate((layer.rotation * Math.PI) / 180);
  ctx.globalAlpha = layer.opacity;
  ctx.font = `${layer.weight} ${layout.fontSize}px ${FONT_STACKS[layer.font]}`;
  ctx.textBaseline = 'middle';
  ctx.textAlign = layer.align;

  if (layer.badge) {
    roundedRect(ctx, -layout.blockWidth / 2, -layout.blockHeight / 2, layout.blockWidth, layout.blockHeight, layout.fontSize * 0.38);
    ctx.fillStyle = layer.bg;
    ctx.fill();
  } else {
    ctx.shadowColor = 'rgba(0, 0, 0, 0.24)';
    ctx.shadowBlur = layout.fontSize * 0.16;
    ctx.shadowOffsetY = layout.fontSize * 0.045;
  }

  const innerWidth = layer.badge ? layout.blockWidth - layout.padX * 2 : layout.textWidth;
  let alignX = 0;
  if (layer.align === 'left') alignX = -innerWidth / 2;
  if (layer.align === 'right') alignX = innerWidth / 2;
  ctx.fillStyle = layer.color;
  const top = -layout.blockHeight / 2 + layout.padY;
  layout.lines.forEach((line, index) => {
    ctx.fillText(line || ' ', alignX, top + layout.lineHeight * (index + 0.5));
  });
  ctx.restore();
}

export function drawLookOverlays(ctx: CanvasRenderingContext2D, look: LookValues, width: number, height: number) {
  if (look.warmth !== 0) {
    const positive = look.warmth > 0;
    ctx.save();
    ctx.globalCompositeOperation = 'soft-light';
    ctx.globalAlpha = (Math.abs(look.warmth) / 100) * 0.62;
    ctx.fillStyle = positive ? '#ff8a3d' : '#3f7cff';
    ctx.fillRect(0, 0, width, height);
    ctx.restore();
  }
  if (look.fade > 0) {
    ctx.save();
    ctx.globalAlpha = (look.fade / 100) * 0.4;
    ctx.fillStyle = '#f5ebdb';
    ctx.fillRect(0, 0, width, height);
    ctx.restore();
  }
  if (look.vignette > 0) {
    const cx = width / 2;
    const cy = height / 2;
    const max = Math.hypot(width, height) / 2;
    const gradient = ctx.createRadialGradient(cx, cy, max * 0.35, cx, cy, max * 1.02);
    gradient.addColorStop(0, 'rgba(5, 7, 12, 0)');
    gradient.addColorStop(0.72, `rgba(5, 7, 12, ${(look.vignette / 100) * 0.17})`);
    gradient.addColorStop(1, `rgba(5, 7, 12, ${(look.vignette / 100) * 0.78})`);
    ctx.save();
    ctx.fillStyle = gradient;
    ctx.fillRect(0, 0, width, height);
    ctx.restore();
  }
  if (look.grain > 0) {
    const pattern = ctx.createPattern(getGrainCanvas(), 'repeat');
    if (pattern) {
      ctx.save();
      ctx.globalCompositeOperation = 'overlay';
      ctx.globalAlpha = (look.grain / 100) * 0.52;
      ctx.fillStyle = pattern;
      ctx.fillRect(0, 0, width, height);
      ctx.restore();
    }
  }
}

function drawFrame(ctx: CanvasRenderingContext2D, frame: PhotoDocument['frame'], width: number, height: number) {
  const min = Math.min(width, height);
  if (frame === 'polaroid') {
    const side = min * 0.055;
    const bottom = Math.max(side * 1.9, height * 0.13);
    ctx.save();
    ctx.fillStyle = '#fbf7ee';
    ctx.fillRect(0, 0, width, side);
    ctx.fillRect(0, height - bottom, width, bottom);
    ctx.fillRect(0, 0, side, height);
    ctx.fillRect(width - side, 0, side, height);
    ctx.strokeStyle = 'rgba(20, 25, 25, 0.12)';
    ctx.lineWidth = Math.max(1, min * 0.002);
    ctx.strokeRect(side, side, width - side * 2, height - side - bottom);
    ctx.restore();
  } else if (frame === 'film') {
    const bar = height * 0.09;
    ctx.save();
    ctx.fillStyle = '#0c0f0d';
    ctx.fillRect(0, 0, width, bar);
    ctx.fillRect(0, height - bar, width, bar);
    const holeW = width * 0.032;
    const holeH = bar * 0.42;
    const step = width * 0.062;
    ctx.fillStyle = '#f2ecd9';
    for (let x = step * 0.35; x + holeW < width; x += step) {
      roundedRect(ctx, x, bar * 0.29, holeW, holeH, holeH * 0.22);
      ctx.fill();
      roundedRect(ctx, x, height - bar + bar * 0.29, holeW, holeH, holeH * 0.22);
      ctx.fill();
    }
    ctx.fillStyle = 'rgba(255, 170, 80, 0.85)';
    ctx.font = `600 ${Math.max(8, bar * 0.2)}px "Onest Variable", sans-serif`;
    ctx.textAlign = 'right';
    ctx.textBaseline = 'middle';
    ctx.fillText('MOTIV 400  ▸ 24', width - step * 0.4, bar * 0.5);
    ctx.restore();
  } else if (frame === 'corners') {
    const inset = min * 0.042;
    const len = min * 0.085;
    ctx.save();
    ctx.strokeStyle = '#ffffff';
    ctx.lineWidth = Math.max(2, min * 0.008);
    ctx.lineCap = 'square';
    ctx.shadowColor = 'rgba(0,0,0,0.28)';
    ctx.shadowBlur = min * 0.01;
    const corners: Array<[number, number, number, number, number, number]> = [
      [inset, inset, 1, 1, len, len],
      [width - inset, inset, -1, 1, len, len],
      [inset, height - inset, 1, -1, len, len],
      [width - inset, height - inset, -1, -1, len, len]
    ];
    for (const [x, y, dx, dy, lx, ly] of corners) {
      ctx.beginPath();
      ctx.moveTo(x + dx * lx, y);
      ctx.lineTo(x, y);
      ctx.lineTo(x, y + dy * ly);
      ctx.stroke();
    }
    ctx.restore();
  }
}

/**
 * Draws the complete document or its untouched base into a canvas.
 * The function is intentionally pure: it never reads React state and is shared by preview and export.
 */
export function renderPhotoToCanvas(
  canvas: HTMLCanvasElement,
  doc: PhotoDocument,
  image: CanvasImageSource,
  options: RenderPhotoOptions = {}
): Map<string, LayerBounds> {
  if (options.width && options.height) {
    canvas.width = Math.max(1, Math.round(options.width));
    canvas.height = Math.max(1, Math.round(options.height));
  }
  const ctx = canvas.getContext('2d');
  if (!ctx) return new Map();
  const { width: W, height: H } = orientedDimensions(doc);
  const cropW = W * doc.crop.w;
  const cropH = H * doc.crop.h;
  ctx.setTransform(1, 0, 0, 1, 0, 0);
  ctx.globalAlpha = 1;
  ctx.globalCompositeOperation = 'source-over';
  ctx.filter = 'none';
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  const sx = canvas.width / cropW;
  const sy = canvas.height / cropH;
  const look = resolveLook(doc.preset, doc.adjustments);

  ctx.save();
  ctx.scale(sx, sy);
  ctx.translate(-doc.crop.x * W, -doc.crop.y * H);
  ctx.fillStyle = doc.background;
  ctx.fillRect(0, 0, W, H);
  ctx.save();
  ctx.translate(W / 2, H / 2);
  ctx.rotate((doc.rotation * Math.PI) / 180);
  ctx.scale(doc.flipX ? -1 : 1, doc.flipY ? -1 : 1);
  if (!options.original) ctx.filter = lookToCssFilter(look);
  ctx.drawImage(image, -doc.naturalWidth / 2, -doc.naturalHeight / 2, doc.naturalWidth, doc.naturalHeight);
  ctx.restore();

  const bounds = new Map<string, LayerBounds>();
  if (!options.original) {
    const unit = Math.min(W, H);
    for (const layer of doc.layers) {
      bounds.set(layer.id, getLayerBounds(ctx, layer, W, H));
      if (!layer.visible) continue;
      ctx.save();
      ctx.translate(layer.x * W, layer.y * H);
      if (layer.type === 'text') drawText(ctx, layer, W, H);
      else drawShape(ctx, layer, unit);
      ctx.restore();
    }
  }
  ctx.restore();

  if (!options.original) {
    ctx.save();
    ctx.scale(sx, sy);
    drawLookOverlays(ctx, look, cropW, cropH);
    drawFrame(ctx, doc.frame, cropW, cropH);
    ctx.restore();
  }

  if (options.showSelection && options.selectedId) {
    const layer = doc.layers.find((item) => item.id === options.selectedId);
    const box = bounds.get(options.selectedId);
    if (layer?.visible && box) {
      const pad = Math.max(6, Math.min(cropW, cropH) * 0.012);
      const x = (box.x - doc.crop.x * W - pad) * sx;
      const y = (box.y - doc.crop.y * H - pad) * sy;
      const w = (box.width + pad * 2) * sx;
      const h = (box.height + pad * 2) * sy;
      ctx.save();
      ctx.lineWidth = Math.max(2, Math.min(canvas.width, canvas.height) * 0.004);
      ctx.strokeStyle = '#ffffff';
      ctx.setLineDash([Math.max(6, canvas.width * 0.012), Math.max(4, canvas.width * 0.007)]);
      ctx.strokeRect(x, y, w, h);
      ctx.setLineDash([]);
      ctx.strokeStyle = '#2f49f5';
      ctx.lineWidth = Math.max(1, Math.min(canvas.width, canvas.height) * 0.002);
      ctx.strokeRect(x, y, w, h);
      const handle = Math.max(8, Math.min(canvas.width, canvas.height) * 0.018);
      ctx.fillStyle = '#2f49f5';
      for (const [hx, hy] of [
        [x, y],
        [x + w, y],
        [x, y + h],
        [x + w, y + h]
      ]) {
        ctx.beginPath();
        ctx.arc(hx, hy, handle / 2, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }
  }

  return bounds;
}

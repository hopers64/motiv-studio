import { lookToCssFilter, resolveLook } from '../filters';
import { drawLookOverlays, drawText, getLayerBounds } from '../photo/render';
import type { TextLayer } from '../photo/types';
import type { VideoDocument } from './types';

export interface RenderVideoOptions {
  width?: number;
  height?: number;
  selectedId?: string | null;
  showSelection?: boolean;
}

export function hitTestVideoLayers(
  ctx: CanvasRenderingContext2D,
  layers: TextLayer[],
  width: number,
  height: number,
  px: number,
  py: number
): TextLayer | null {
  for (let i = layers.length - 1; i >= 0; i -= 1) {
    const layer = layers[i];
    if (!layer.visible) continue;
    const bounds = getLayerBounds(ctx, layer, width, height);
    if (px >= bounds.x - 8 && px <= bounds.x + bounds.width + 8 && py >= bounds.y - 8 && py <= bounds.y + bounds.height + 8) {
      return layer;
    }
  }
  return null;
}

/**
 * Draws one video frame with the same look and titles as the exported file.
 * Canvas coordinates are normalised to the frame, so the result is resolution independent.
 */
export function drawVideoFrame(
  canvas: HTMLCanvasElement,
  video: HTMLVideoElement,
  doc: VideoDocument,
  options: RenderVideoOptions = {}
): void {
  if (options.width && options.height) {
    canvas.width = Math.round(options.width);
    canvas.height = Math.round(options.height);
  }
  const ctx = canvas.getContext('2d');
  if (!ctx) return;
  const W = canvas.width;
  const H = canvas.height;
  const look = resolveLook(doc.preset, doc.adjustments);
  ctx.setTransform(1, 0, 0, 1, 0, 0);
  ctx.globalAlpha = 1;
  ctx.globalCompositeOperation = 'source-over';
  ctx.filter = 'none';
  ctx.fillStyle = '#0b100d';
  ctx.fillRect(0, 0, W, H);
  if (video.readyState >= 2 && video.videoWidth > 0) {
    ctx.save();
    ctx.filter = lookToCssFilter(look);
    ctx.drawImage(video, 0, 0, W, H);
    ctx.restore();
  }
  ctx.save();
  drawLookOverlays(ctx, look, W, H);
  ctx.restore();

  for (const layer of doc.layers) {
    if (!layer.visible) continue;
    ctx.save();
    ctx.translate(layer.x * W, layer.y * H);
    drawText(ctx, layer, W, H);
    ctx.restore();
  }

  if (options.showSelection && options.selectedId) {
    const layer = doc.layers.find((item) => item.id === options.selectedId);
    if (layer?.visible) {
      const b = getLayerBounds(ctx, layer, W, H);
      const pad = Math.max(6, Math.min(W, H) * 0.012);
      const x = b.x - pad;
      const y = b.y - pad;
      const w = b.width + pad * 2;
      const h = b.height + pad * 2;
      ctx.save();
      ctx.lineWidth = Math.max(2, Math.min(W, H) * 0.004);
      ctx.strokeStyle = '#ffffff';
      ctx.setLineDash([Math.max(6, W * 0.012), Math.max(4, W * 0.007)]);
      ctx.strokeRect(x, y, w, h);
      ctx.setLineDash([]);
      ctx.strokeStyle = '#2f49f5';
      ctx.lineWidth = Math.max(1, Math.min(W, H) * 0.002);
      ctx.strokeRect(x, y, w, h);
      const handle = Math.max(8, Math.min(W, H) * 0.018);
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
}

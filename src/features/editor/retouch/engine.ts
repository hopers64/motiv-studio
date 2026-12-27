import {
  EMPTY_EFFECTS,
  EMPTY_RETOUCH,
  PALETTES,
  hasActiveEffects,
  hasActiveRetouch,
  type EffectSettings,
  type LiquifyStroke,
  type NormalizedPoint,
  type RetouchSettings
} from './types';

/**
 * Local portrait pipeline.
 *
 * Colour work happens on a working-resolution canvas: skin masks are built with
 * Path2D + blur, then blended per pixel. Geometry edits are backward warps with
 * bilinear sampling; manual liquify strokes are applied last. Creative effects
 * run on the same canvas, so preview and export stay visually identical.
 */

type Ctx = CanvasRenderingContext2D;
interface Pt {
  x: number;
  y: number;
}

const FACE_OVAL = [10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400, 377, 152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109];
const LIPS_OUTER = [61, 185, 40, 39, 37, 0, 267, 269, 270, 409, 291, 375, 321, 405, 314, 17, 84, 181, 91, 146];
const LIPS_INNER = [78, 191, 80, 81, 82, 13, 312, 311, 310, 415, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95];
const RIGHT_EYE_UPPER = [33, 246, 161, 160, 159, 158, 157, 173, 133];
const LEFT_EYE_UPPER = [263, 466, 388, 387, 386, 385, 384, 398, 362];
const RIGHT_EYE_LOWER = [33, 7, 163, 144, 145, 153, 154, 155, 133];
const LEFT_EYE_LOWER = [263, 249, 390, 373, 374, 380, 381, 382, 362];
const RIGHT_BROW = [70, 63, 105, 66, 107];
const LEFT_BROW = [300, 293, 334, 296, 336];

const clamp = (value: number, min = 0, max = 1) => Math.min(max, Math.max(min, value));
const lerp = (a: number, b: number, t: number) => a + (b - a) * t;
const smooth = (t: number) => {
  const x = clamp(t);
  return x * x * (3 - 2 * x);
};

function hexToRgb(hex: string): [number, number, number] {
  const value = hex.replace('#', '');
  const full = value.length === 3 ? value.split('').map((char) => char + char).join('') : value;
  const num = parseInt(full, 16);
  return [(num >> 16) & 255, (num >> 8) & 255, num & 255];
}

function makeCanvas(width: number, height: number): HTMLCanvasElement {
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(width));
  canvas.height = Math.max(1, Math.round(height));
  return canvas;
}

function context2d(canvas: HTMLCanvasElement, readBack = false): Ctx {
  const ctx = canvas.getContext('2d', readBack ? { willReadFrequently: true } : undefined);
  if (!ctx) throw new Error('Canvas 2D недоступен');
  return ctx;
}

function blurCopy(source: HTMLCanvasElement, radius: number): HTMLCanvasElement {
  const out = makeCanvas(source.width, source.height);
  const ctx = context2d(out);
  ctx.filter = `blur(${Math.max(0.5, radius)}px)`;
  ctx.drawImage(source, 0, 0);
  ctx.filter = 'none';
  return out;
}

function polygon(ctx: Ctx, pts: Pt[], scale = 1) {
  let cx = 0;
  let cy = 0;
  for (const point of pts) {
    cx += point.x;
    cy += point.y;
  }
  cx /= pts.length;
  cy /= pts.length;
  ctx.beginPath();
  pts.forEach((point, index) => {
    const x = cx + (point.x - cx) * scale;
    const y = cy + (point.y - cy) * scale;
    if (index === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  });
  ctx.closePath();
}

function ellipse(ctx: Ctx, cx: number, cy: number, rx: number, ry: number, rotation = 0) {
  ctx.beginPath();
  ctx.ellipse(cx, cy, Math.max(0.5, rx), Math.max(0.5, ry), rotation, 0, Math.PI * 2);
}

function polyline(ctx: Ctx, pts: Pt[], move = true) {
  pts.forEach((point, index) => {
    if (index === 0 && move) ctx.moveTo(point.x, point.y);
    else ctx.lineTo(point.x, point.y);
  });
}

interface Geometry {
  W: number;
  H: number;
  points: Pt[];
  faceOval: Pt[];
  eyes: Array<{
    cx: number;
    cy: number;
    ix: number;
    iy: number;
    width: number;
    height: number;
    upper: Pt[];
    lower: Pt[];
    brow: Pt[];
  }>;
  cheeks: Pt[];
  lipsOuter: Pt[];
  lipsInner: Pt[];
  mouthCorners: [Pt, Pt];
  noseBridge: Pt;
  noseTip: Pt;
  noseBase: Pt;
  faceCx: number;
  faceCy: number;
  faceW: number;
  faceH: number;
  topY: number;
  chinY: number;
}

function buildGeometry(landmarks: NormalizedPoint[], W: number, H: number): Geometry {
  const p = (index: number): Pt => ({ x: landmarks[index].x * W, y: landmarks[index].y * H });
  const list = (indices: number[]) => indices.map(p);
  const mean = (pts: Pt[]): Pt => ({ x: pts.reduce((sum, pt) => sum + pt.x, 0) / pts.length, y: pts.reduce((sum, pt) => sum + pt.y, 0) / pts.length });
  const faceOval = list(FACE_OVAL);
  const faceCx = mean(faceOval).x;
  const faceCy = mean(faceOval).y;
  let topY = Infinity;
  let chinY = -Infinity;
  let minX = Infinity;
  let maxX = -Infinity;
  for (const point of faceOval) {
    topY = Math.min(topY, point.y);
    chinY = Math.max(chinY, point.y);
    minX = Math.min(minX, point.x);
    maxX = Math.max(maxX, point.x);
  }
  const faceW = maxX - minX;
  const faceH = chinY - topY;
  const makeEye = (upperIdx: number[], lowerIdx: number[], browIdx: number[], irisIdx: number) => {
    const upper = list(upperIdx);
    const lower = list(lowerIdx);
    const edges = [...upper, ...lower];
    let minEx = Infinity;
    let maxEx = -Infinity;
    let minEy = Infinity;
    let maxEy = -Infinity;
    for (const point of edges) {
      minEx = Math.min(minEx, point.x);
      maxEx = Math.max(maxEx, point.x);
      minEy = Math.min(minEy, point.y);
      maxEy = Math.max(maxEy, point.y);
    }
    const iris = landmarks[irisIdx] ? p(irisIdx) : mean([upper[4], lower[4]]);
    return {
      cx: (minEx + maxEx) / 2,
      cy: (minEy + maxEy) / 2,
      ix: iris.x,
      iy: iris.y,
      width: Math.max(8, maxEx - minEx),
      height: Math.max(4, maxEy - minEy),
      upper,
      lower,
      brow: list(browIdx)
    };
  };
  return {
    W,
    H,
    points: landmarks.map((point) => ({ x: point.x * W, y: point.y * H })),
    faceOval,
    eyes: [makeEye(RIGHT_EYE_UPPER, RIGHT_EYE_LOWER, RIGHT_BROW, 468), makeEye(LEFT_EYE_UPPER, LEFT_EYE_LOWER, LEFT_BROW, 473)],
    cheeks: [p(50), p(280)],
    lipsOuter: list(LIPS_OUTER),
    lipsInner: list(LIPS_INNER),
    mouthCorners: [p(61), p(291)],
    noseBridge: p(168),
    noseTip: p(4),
    noseBase: p(2),
    faceCx,
    faceCy,
    faceW,
    faceH,
    topY,
    chinY
  };
}

/** Alpha mask from a drawing recipe. Returns Float32 weights in [0,1]. */
function makeMask(W: number, H: number, draw: (ctx: Ctx) => void): Float32Array {
  const canvas = makeCanvas(W, H);
  const ctx = context2d(canvas, true);
  ctx.fillStyle = '#ffffff';
  ctx.strokeStyle = '#ffffff';
  draw(ctx);
  const data = ctx.getImageData(0, 0, W, H).data;
  const mask = new Float32Array(W * H);
  for (let i = 0, j = 3; i < mask.length; i += 1, j += 4) mask[i] = data[j] / 255;
  return mask;
}

function finishMask(canvas: HTMLCanvasElement): Float32Array {
  const ctx = context2d(canvas, true);
  const data = ctx.getImageData(0, 0, canvas.width, canvas.height).data;
  const mask = new Float32Array(canvas.width * canvas.height);
  for (let i = 0, j = 3; i < mask.length; i += 1, j += 4) mask[i] = data[j] / 255;
  return mask;
}

function gaussian(dx: number, dy: number, rx: number, ry: number): number {
  const q = (dx * dx) / (rx * rx) + (dy * dy) / (ry * ry);
  return q >= 1.6 ? 0 : Math.exp(-q * 1.6);
}

/** Source pixel with bilinear interpolation. */
function sample(data: Uint8ClampedArray, W: number, H: number, x: number, y: number, out: [number, number, number, number]) {
  if (x < 0 || y < 0 || x > W - 1 || y > H - 1) {
    out[0] = out[1] = out[2] = out[3] = 0;
    return false;
  }
  const x0 = Math.floor(x);
  const y0 = Math.floor(y);
  const x1 = Math.min(W - 1, x0 + 1);
  const y1 = Math.min(H - 1, y0 + 1);
  const fx = x - x0;
  const fy = y - y0;
  const i00 = (y0 * W + x0) * 4;
  const i10 = (y0 * W + x1) * 4;
  const i01 = (y1 * W + x0) * 4;
  const i11 = (y1 * W + x1) * 4;
  for (let c = 0; c < 4; c += 1) {
    out[c] = lerp(lerp(data[i00 + c], data[i10 + c], fx), lerp(data[i01 + c], data[i11 + c], fx), fy);
  }
  return true;
}

/**
 * Generic backward warp. `map` receives destination coordinates and returns
 * the source coordinates to read from. Only the padding-expanded bounding box
 * is processed.
 */
function warp(canvas: HTMLCanvasElement, bounds: { x0: number; y0: number; x1: number; y1: number }, map: (x: number, y: number) => [number, number]) {
  const W = canvas.width;
  const H = canvas.height;
  const ctx = context2d(canvas, true);
  const x0 = Math.max(0, Math.floor(bounds.x0));
  const y0 = Math.max(0, Math.floor(bounds.y0));
  const x1 = Math.min(W, Math.ceil(bounds.x1));
  const y1 = Math.min(H, Math.ceil(bounds.y1));
  if (x1 <= x0 || y1 <= y0) return;
  const src = ctx.getImageData(0, 0, W, H).data;
  const region = ctx.getImageData(x0, y0, x1 - x0, y1 - y0);
  const out = region.data;
  const sampleBuf: [number, number, number, number] = [0, 0, 0, 0];
  let k = 0;
  for (let y = y0; y < y1; y += 1) {
    for (let x = x0; x < x1; x += 1, k += 4) {
      const [sx, sy] = map(x + 0.5, y + 0.5);
      if (sx === x + 0.5 && sy === y + 0.5) continue;
      if (sample(src, W, H, sx - 0.5, sy - 0.5, sampleBuf)) {
        out[k] = sampleBuf[0];
        out[k + 1] = sampleBuf[1];
        out[k + 2] = sampleBuf[2];
        out[k + 3] = 255;
      }
    }
  }
  ctx.putImageData(region, x0, y0);
}

function applyGeometry(canvas: HTMLCanvasElement, g: Geometry, retouch: RetouchSettings) {
  const { W, H } = g;
  const unit = Math.min(W, H);
  const faceSlim = clamp(retouch.faceSlim / 50, -1, 1);
  if (Math.abs(faceSlim) > 0.01) {
    const k = faceSlim * 0.17;
    const radiusX = g.faceW * 0.62;
    const radiusY = g.faceH * 0.63;
    warp(
      canvas,
      { x0: g.faceCx - g.faceW * 0.95, y0: g.topY - g.faceH * 0.12, x1: g.faceCx + g.faceW * 0.95, y1: g.chinY + g.faceH * 0.12 },
      (x, y) => {
        const dx = x - g.faceCx;
        const dy = y - g.faceCy;
        const w = Math.exp(-((dx * dx) / (radiusX * radiusX) + (dy * dy) / (radiusY * radiusY)) * 1.25);
        // Positive "похудение" reads from farther away horizontally → narrower face.
        return [g.faceCx + dx * (1 + k * w), y];
      }
    );
  }
  const eyeAmount = retouch.eyeEnlarge / 100;
  if (eyeAmount > 0.01) {
    for (const eye of g.eyes) {
      const R = eye.width * 1.05;
      warp(canvas, { x0: eye.cx - R, y0: eye.cy - R, x1: eye.cx + R, y1: eye.cy + R }, (x, y) => {
        const dx = x - eye.cx;
        const dy = y - eye.cy;
        const distance = Math.hypot(dx, dy);
        if (distance >= R) return [x, y];
        const falloff = Math.pow(1 - (distance * distance) / (R * R), 2);
        const scale = 1 + eyeAmount * 0.23 * falloff;
        return [eye.cx + dx / scale, eye.cy + dy / scale];
      });
    }
  }
  const noseAmount = retouch.noseSlim / 100;
  if (noseAmount > 0.01) {
    const R = g.faceW * 0.19;
    const midY = lerp(g.noseBridge.y, g.noseTip.y, 0.62);
    const span = g.faceH * 0.26;
    const axisAt = (y: number) => lerp(g.noseBridge.x, g.noseTip.x, clamp((y - g.noseBridge.y) / Math.max(1, g.noseTip.y - g.noseBridge.y), -0.2, 1));
    warp(canvas, { x0: g.noseBridge.x - R, y0: midY - span, x1: g.noseBridge.x + R * 2, y1: midY + span }, (x, y) => {
      if (Math.abs(y - midY) >= span) return [x, y];
      const axis = axisAt(y);
      const dx = x - axis;
      if (Math.abs(dx) >= R) return [x, y];
      const falloffX = Math.pow(1 - (dx * dx) / (R * R), 2);
      const falloffY = Math.pow(Math.cos(((y - midY) / span) * (Math.PI / 2)), 2);
      return [axis + dx * (1 + noseAmount * 0.26 * falloffX * falloffY), y];
    });
  }
  const smile = retouch.smile / 100;
  if (smile > 0.01) {
    for (const corner of g.mouthCorners) {
      const R = g.faceW * 0.15;
      const lift = g.faceH * 0.026 * smile;
      warp(canvas, { x0: corner.x - R, y0: corner.y - R, x1: corner.x + R, y1: corner.y + R * 0.5 }, (x, y) => {
        const w = gaussian(x - corner.x, y - corner.y, R * 0.72, R * 0.62);
        return [x, y + lift * w];
      });
    }
  }
  const browLift = retouch.browLift / 100;
  if (browLift > 0.01) {
    for (const eye of g.eyes) {
      const center = eye.brow[2];
      const R = g.faceW * 0.2;
      const lift = g.faceH * 0.022 * browLift;
      warp(canvas, { x0: center.x - R, y0: center.y - R, x1: center.x + R, y1: center.y + R }, (x, y) => {
        const w = gaussian(x - center.x, y - center.y, R * 0.75, R * 0.48);
        return [x, y + lift * w];
      });
    }
  }
  void unit;
}

function applyMakeup(ctx: Ctx, g: Geometry, retouch: RetouchSettings) {
  const { W, H } = g;
  const unit = Math.min(W, H);
  ctx.save();
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';

  const eyeshadow = retouch.eyeshadow / 100;
  if (eyeshadow > 0.01) {
    const color = hexToRgb(PALETTES.eyeshadow[retouch.eyeshadowTone]?.color ?? PALETTES.eyeshadow[0].color);
    const overlay = makeCanvas(W, H);
    const octx = context2d(overlay);
    octx.filter = `blur(${Math.max(1.2, unit * 0.011)}px)`;
    for (const eye of g.eyes) {
      const cx = eye.cx;
      const cy = eye.cy - eye.height * 0.52;
      octx.save();
      octx.translate(cx, cy);
      octx.rotate((eye.upper[0].x > eye.upper[8].x ? 1 : -1) * -0.09);
      const gradient = octx.createRadialGradient(0, 0, eye.width * 0.06, 0, 0, eye.width * 0.6);
      gradient.addColorStop(0, `rgba(${color[0]},${color[1]},${color[2]},${0.82 * eyeshadow})`);
      gradient.addColorStop(0.62, `rgba(${color[0]},${color[1]},${color[2]},${0.46 * eyeshadow})`);
      gradient.addColorStop(1, `rgba(${color[0]},${color[1]},${color[2]},0)`);
      octx.fillStyle = gradient;
      octx.beginPath();
      octx.ellipse(0, 0, eye.width * 0.62, eye.width * 0.36, 0, 0, Math.PI * 2);
      octx.fill();
      octx.restore();
    }
    octx.filter = 'none';
    ctx.globalCompositeOperation = 'multiply';
    ctx.globalAlpha = 0.78;
    ctx.drawImage(overlay, 0, 0);
    ctx.globalCompositeOperation = 'source-over';
    ctx.globalAlpha = 0.34;
    ctx.drawImage(overlay, 0, 0);
    ctx.globalAlpha = 1;
  }

  const eyeliner = retouch.eyeliner / 100;
  if (eyeliner > 0.01) {
    ctx.strokeStyle = '#171414';
    ctx.globalAlpha = clamp(eyeliner * 0.95);
    for (const eye of g.eyes) {
      ctx.lineWidth = Math.max(1.2, eye.width * 0.062 * (0.55 + eyeliner * 0.7));
      ctx.beginPath();
      const pts = eye.upper.map((point) => ({ x: point.x, y: point.y - eye.height * 0.08 }));
      polyline(ctx, pts);
      const outer = pts[0];
      const next = pts[1];
      const dirX = outer.x - next.x;
      ctx.quadraticCurveTo(outer.x + dirX * 0.3, outer.y - eye.height * 0.12, outer.x + dirX * (0.55 + eyeliner * 0.45), outer.y - eye.height * (0.15 + eyeliner * 0.2));
      ctx.stroke();
      ctx.lineWidth = Math.max(1, eye.width * 0.03);
      ctx.beginPath();
      polyline(ctx, eye.upper.slice(0, 6).map((point) => ({ x: point.x, y: point.y + eye.height * 0.05 })));
      ctx.stroke();
    }
    ctx.globalAlpha = 1;
  }

  const mascara = retouch.mascara / 100;
  if (mascara > 0.01) {
    ctx.strokeStyle = '#151313';
    for (const eye of g.eyes) {
      const count = eye.upper.length - 1;
      for (let pass = 0; pass < 2; pass += 1) {
        ctx.globalAlpha = clamp(mascara * (pass === 0 ? 0.86 : 0.5));
        ctx.lineWidth = Math.max(0.9, eye.width * (pass === 0 ? 0.022 : 0.014));
        for (let index = 0; index < count; index += 1) {
          const point = eye.upper[index];
          if (index === 0 || index === count - 1) continue;
          const outerBias = 1 - index / count; // outer corner tends to have longer lashes
          const angle = (outerBias - 0.35) * 0.9 + (pass === 0 ? 0 : 0.28);
          const length = eye.height * (pass === 0 ? 1.15 : 0.72) * (0.55 + outerBias * 0.55) * (0.35 + mascara * 0.75);
          const sx = point.x;
          const sy = point.y - eye.height * 0.02;
          const ex = sx + Math.sin(angle) * length * 0.72;
          const ey = sy - Math.cos(angle) * length;
          ctx.beginPath();
          ctx.moveTo(sx, sy);
          ctx.quadraticCurveTo(sx + (ex - sx) * 0.25, sy - length * 0.55, ex, ey);
          ctx.stroke();
        }
      }
    }
    ctx.globalAlpha = 1;
  }

  const browPencil = retouch.browPencil / 100;
  if (browPencil > 0.01) {
    const color = hexToRgb(PALETTES.browPencil[retouch.browPencilTone]?.color ?? PALETTES.browPencil[0].color);
    ctx.strokeStyle = `rgb(${color[0]},${color[1]},${color[2]})`;
    ctx.globalAlpha = clamp(browPencil * 0.72);
    for (const eye of g.eyes) {
      const brow = eye.brow;
      const meanY = brow.reduce((sum, point) => sum + point.y, 0) / brow.length;
      const thickness = g.faceH * 0.036 * (0.55 + browPencil * 0.55);
      ctx.lineWidth = Math.max(1.3, thickness);
      ctx.beginPath();
      ctx.moveTo(brow[0].x, meanY + thickness * 0.1);
      ctx.quadraticCurveTo(brow[2].x, meanY - thickness * 0.55, brow[4].x, meanY + thickness * 0.25);
      ctx.stroke();
      ctx.lineWidth = Math.max(0.8, thickness * 0.4);
      for (let i = 0; i < 6; i += 1) {
        const t = (i + 0.5) / 6;
        const x = lerp(brow[0].x, brow[4].x, t);
        const y = meanY - thickness * 0.25;
        ctx.beginPath();
        ctx.moveTo(x, y + thickness * 0.35);
        ctx.lineTo(x + thickness * 0.45, y - thickness * 0.35);
        ctx.stroke();
      }
    }
    ctx.globalAlpha = 1;
  }
  ctx.restore();
}

function applyHairColor(canvas: HTMLCanvasElement, g: Geometry, retouch: RetouchSettings) {
  const amount = retouch.hairColor / 100;
  if (amount <= 0.01) return;
  const { W, H } = g;
  const maskCanvas = makeCanvas(W, H);
  const m = context2d(maskCanvas);
  m.fillStyle = '#ffffff';
  const cx = g.faceCx;
  const crown = g.topY;
  // Hair volume: crown + sideburns, minus the face oval.
  ellipse(m, cx, crown - g.faceH * 0.13, g.faceW * 0.64, g.faceH * 0.36);
  m.fill();
  ellipse(m, cx, crown + g.faceH * 0.19, g.faceW * 0.6, g.faceH * 0.46);
  m.fill();
  m.globalCompositeOperation = 'destination-out';
  m.filter = `blur(${Math.max(1, Math.min(W, H) * 0.006)}px)`;
  polygon(m, g.faceOval);
  m.fill();
  m.filter = 'none';
  const alpha = m.getImageData(0, 0, W, H).data;
  const ctx = context2d(canvas, true);
  const image = ctx.getImageData(0, 0, W, H);
  const data = image.data;
  const [tr, tg, tb] = hexToRgb(PALETTES.hair[retouch.hairTone]?.color ?? PALETTES.hair[0].color);
  for (let pixel = 0, i = 0; pixel < alpha.length; pixel += 1, i += 4) {
    let mask = alpha[i] / 255;
    if (mask < 0.02) continue;
    const r = data[i];
    const gr = data[i + 1];
    const b = data[i + 2];
    const lum = (0.2126 * r + 0.7152 * gr + 0.0722 * b) / 255;
    const sat = (Math.max(r, gr, b) - Math.min(r, gr, b)) / (Math.max(r, gr, b) || 1);
    // Hair in a portrait is usually darker and more saturated than the wall behind it.
    const region = mask * (lum < 0.5 ? 1 : lum < 0.72 ? 0.72 : sat > 0.34 ? 0.6 : 0.12);
    if (region < 0.02) continue;
    const w = clamp(region * amount * 0.82);
    const targetR = tr * (0.35 + lum * 1.25);
    const targetG = tg * (0.35 + lum * 1.25);
    const targetB = tb * (0.35 + lum * 1.25);
    data[i] = lerp(r, targetR, w);
    data[i + 1] = lerp(gr, targetG, w);
    data[i + 2] = lerp(b, targetB, w);
  }
  ctx.putImageData(image, 0, 0);
}

function applyLiquifyStroke(canvas: HTMLCanvasElement, stroke: LiquifyStroke) {
  const W = canvas.width;
  const H = canvas.height;
  const x0 = stroke.x0 * W;
  const y0 = stroke.y0 * H;
  const x1 = stroke.x1 * W;
  const y1 = stroke.y1 * H;
  const dxMove = x1 - x0;
  const dyMove = y1 - y0;
  if (Math.hypot(dxMove, dyMove) < 0.3) return;
  const R = Math.max(4, stroke.radius * Math.min(W, H));
  const mx = (x0 + x1) / 2;
  const my = (y0 + y1) / 2;
  const strength = clamp(stroke.strength, 0, 1);
  warp(canvas, { x0: mx - R, y0: my - R, x1: mx + R, y1: my + R }, (x, y) => {
    const dx = x - mx;
    const dy = y - my;
    const distance = Math.hypot(dx, dy);
    if (distance >= R) return [x, y];
    const falloff = Math.pow(1 - (distance * distance) / (R * R), 2);
    return [x - dxMove * strength * falloff, y - dyMove * strength * falloff];
  });
}

function applyPrism(canvas: HTMLCanvasElement, amount: number) {
  const W = canvas.width;
  const H = canvas.height;
  const ctx = context2d(canvas, true);
  const src = ctx.getImageData(0, 0, W, H);
  const out = new ImageData(new Uint8ClampedArray(src.data), W, H);
  const maxShift = W * 0.009 * (amount / 100);
  const cx = W / 2;
  for (let y = 0; y < H; y += 1) {
    for (let x = 0; x < W; x += 1) {
      const edge = Math.pow(Math.abs(x - cx) / cx, 1.4);
      const shift = maxShift * edge;
      const i = (y * W + x) * 4;
      const xr = clamp(Math.round(x - shift), 0, W - 1);
      const xb = clamp(Math.round(x + shift), 0, W - 1);
      out.data[i] = src.data[(y * W + xr) * 4];
      out.data[i + 2] = src.data[(y * W + xb) * 4 + 2];
    }
  }
  ctx.putImageData(out, 0, 0);
}

function drawLeak(ctx: Ctx, W: number, H: number, amount: number, colors: [string, string]) {
  const strength = clamp(amount / 100);
  if (strength <= 0.005) return;
  ctx.save();
  ctx.globalCompositeOperation = 'screen';
  const [r1, g1, b1] = hexToRgb(colors[0]);
  const [r2, g2, b2] = hexToRgb(colors[1]);
  const paints: Array<[number, number, number, string]> = [
    [W * 1.02, H * 0.02, W * 0.72, `rgba(${r1},${g1},${b1},${0.74 * strength})`],
    [W * 0.94, H * 0.22, W * 0.38, `rgba(${r2},${g2},${b2},${0.58 * strength})`],
    [-W * 0.04, H * 0.98, W * 0.58, `rgba(${r1},${g1},${b1},${0.36 * strength})`]
  ];
  for (const [cx, cy, radius, color] of paints) {
    const gradient = ctx.createRadialGradient(cx, cy, 0, cx, cy, radius);
    gradient.addColorStop(0, color);
    gradient.addColorStop(0.48, color.replace(/[\d.]+\)$/, `${0.48 * strength})`));
    gradient.addColorStop(1, color.replace(/[\d.]+\)$/, '0)'));
    ctx.fillStyle = gradient;
    ctx.fillRect(0, 0, W, H);
  }
  ctx.restore();
}

function expandedPolygon(pts: Pt[], cx: number, cy: number, scale: number): Pt[] {
  return pts.map((point) => ({ x: cx + (point.x - cx) * scale, y: cy + (point.y - cy) * scale }));
}

/**
 * Runs the complete local pipeline. `maxSide` limits working resolution:
 * previews use ~1280 px, exports up to 4096 px.
 */
export function processPhotoPipeline(
  source: CanvasImageSource,
  srcW: number,
  srcH: number,
  landmarks: NormalizedPoint[] | null | undefined,
  retouchInput: RetouchSettings | undefined,
  effectsInput: EffectSettings | undefined,
  maxSide = 1400
): HTMLCanvasElement {
  const retouch: RetouchSettings = { ...EMPTY_RETOUCH, ...(retouchInput ?? {}), strokes: retouchInput?.strokes ?? [] };
  const effects: EffectSettings = { ...EMPTY_EFFECTS, ...(effectsInput ?? {}) };
  const scale = Math.min(1, maxSide / Math.max(srcW, srcH));
  const W = Math.max(1, Math.round(srcW * scale));
  const H = Math.max(1, Math.round(srcH * scale));
  const canvas = makeCanvas(W, H);
  const ctx = context2d(canvas, true);
  ctx.drawImage(source, 0, 0, W, H);

  const doEffects = hasActiveEffects(effects);
  const doRetouch = hasActiveRetouch(retouch);
  if (!doRetouch && !doEffects) return canvas;
  const g = landmarks && landmarks.length >= 468 ? buildGeometry(landmarks, W, H) : null;

  if (g && doRetouch) {
    const unit = Math.min(W, H);
    const blurLight = blurCopy(canvas, Math.max(1.6, unit * 0.0045));
    const blurStrong = blurCopy(canvas, Math.max(2.6, unit * 0.009));
    const lightData = context2d(blurLight, true).getImageData(0, 0, W, H).data;
    const strongData = context2d(blurStrong, true).getImageData(0, 0, W, H).data;
    const skinOps = retouch.smooth + retouch.blemish + retouch.wrinkles + retouch.matte + retouch.tan + retouch.blush > 0;
    let skinMask: Float32Array | null = null;
    if (skinOps) {
      const canvasMask = makeCanvas(W, H);
      const mc = context2d(canvasMask);
      mc.filter = `blur(${Math.max(1.4, unit * 0.006)}px)`;
      polygon(mc, expandedPolygon(g.faceOval, g.faceCx, g.faceCy, 1.012));
      mc.fill();
      mc.filter = `blur(${Math.max(0.8, unit * 0.0028)}px)`;
      mc.globalCompositeOperation = 'destination-out';
      for (const eye of g.eyes) {
        ellipse(mc, eye.cx, eye.cy, eye.width * 0.57, Math.max(eye.height * 0.82, eye.width * 0.23));
        mc.fill();
        const browMid = eye.brow[2];
        ellipse(mc, browMid.x, browMid.y, g.faceW * 0.2, g.faceH * 0.036);
        mc.fill();
      }
      const lipCentre = {
        x: g.lipsOuter.reduce((sum, point) => sum + point.x, 0) / g.lipsOuter.length,
        y: g.lipsOuter.reduce((sum, point) => sum + point.y, 0) / g.lipsOuter.length
      };
      polygon(mc, expandedPolygon(g.lipsOuter, lipCentre.x, lipCentre.y, 1.06));
      mc.fill();
      mc.filter = 'none';
      skinMask = finishMask(canvasMask);
    }
    let wrinkleMask: Float32Array | null = null;
    if (retouch.wrinkles > 0) {
      wrinkleMask = makeMask(W, H, (m) => {
        m.filter = `blur(${Math.max(3, unit * 0.014)}px)`;
        ellipse(m, g.faceCx, g.topY + g.faceH * 0.14, g.faceW * 0.3, g.faceH * 0.1);
        m.fill();
        for (const corner of g.mouthCorners) {
          const nx = lerp(g.noseBase.x, corner.x, 0.55);
          const ny = lerp(g.noseBase.y, corner.y, 0.42);
          ellipse(m, nx, ny, g.faceW * 0.055, g.faceH * 0.115, corner.x < g.faceCx ? -0.42 : 0.42);
          m.fill();
        }
        for (const eye of g.eyes) {
          const outer = eye.upper[0];
          ellipse(m, outer.x, outer.y + eye.height * 0.15, g.faceW * 0.065, g.faceH * 0.055);
          m.fill();
        }
        m.filter = 'none';
      });
    }
    let tZoneMask: Float32Array | null = null;
    if (retouch.matte > 0) {
      tZoneMask = makeMask(W, H, (m) => {
        m.filter = `blur(${Math.max(2, unit * 0.008)}px)`;
        ellipse(m, g.faceCx, g.topY + g.faceH * 0.2, g.faceW * 0.24, g.faceH * 0.12);
        m.fill();
        const midNose = { x: lerp(g.noseBridge.x, g.noseTip.x, 0.55), y: lerp(g.noseBridge.y, g.noseTip.y, 0.55) };
        ellipse(m, midNose.x, midNose.y, g.faceW * 0.07, g.faceH * 0.17);
        m.fill();
        for (const cheek of g.cheeks) ellipse(m, cheek.x, cheek.y - g.faceH * 0.025, g.faceW * 0.105, g.faceH * 0.055);
        m.fill();
        m.filter = 'none';
      });
    }
    const lipsMask = makeMask(W, H, (m) => {
      m.filter = `blur(${Math.max(0.7, unit * 0.0018)}px)`;
      polygon(m, g.lipsOuter);
      m.fill();
      m.globalCompositeOperation = 'destination-out';
      polygon(m, g.lipsInner, 0.985);
      m.fill();
    });
    const mouthMask = makeMask(W, H, (m) => {
      m.filter = `blur(${Math.max(0.6, unit * 0.0014)}px)`;
      polygon(m, g.lipsInner, 0.93);
      m.fill();
    });

    const cheeks = g.cheeks.map((cheek) => ({ x: cheek.x, y: cheek.y - g.faceH * 0.01 }));
    const blushRx = g.faceW * 0.19;
    const blushRy = g.faceH * 0.082;
    const tanRgb = hexToRgb(PALETTES.tan[retouch.tanTone]?.color ?? PALETTES.tan[1].color);
    const tanLum = 0.2126 * tanRgb[0] + 0.7152 * tanRgb[1] + 0.0722 * tanRgb[2];
    const tanMul = [tanRgb[0] / tanLum, tanRgb[1] / tanLum, tanRgb[2] / tanLum];
    const blushRgb = hexToRgb(PALETTES.blush[retouch.blushTone]?.color ?? PALETTES.blush[0].color);
    const lipRgb = hexToRgb(PALETTES.lip[retouch.lipTone]?.color ?? PALETTES.lip[1].color);
    const eyeRgb = hexToRgb(PALETTES.eyeColor[retouch.eyeColorTone]?.color ?? PALETTES.eyeColor[0].color);
    const eyeRegions = g.eyes.map((eye) => ({
      eye,
      rx: eye.width * 0.6,
      ry: Math.max(eye.height * 0.86, eye.width * 0.25),
      irisRx: eye.width * 0.2,
      irisRy: eye.width * 0.2
    }));
    const image = ctx.getImageData(0, 0, W, H);
    const data = image.data;
    for (let pixel = 0, i = 0; pixel < data.length / 4; pixel += 1, i += 4) {
      let r = data[i];
      let gr = data[i + 1];
      let b = data[i + 2];
      let lum = (0.2126 * r + 0.7152 * gr + 0.0722 * b) / 255;
      const skin = skinMask ? skinMask[pixel] : 0;
      if (skin > 0.01) {
        if (retouch.smooth > 0) {
          const w = clamp(skin * (retouch.smooth / 100) * 0.72);
          r = lerp(r, lightData[i], w);
          gr = lerp(gr, lightData[i + 1], w);
          b = lerp(b, lightData[i + 2], w);
        }
        if (retouch.blemish > 0) {
          const blurLum = (0.2126 * lightData[i] + 0.7152 * lightData[i + 1] + 0.0722 * lightData[i + 2]) / 255;
          const blurLumStrong = (0.2126 * strongData[i] + 0.7152 * strongData[i + 1] + 0.0722 * strongData[i + 2]) / 255;
          const localContrast = Math.abs(lum - blurLum) * 4.8 + Math.abs(lum - blurLumStrong) * 2.4;
          const redness = Math.max(0, r - Math.max(gr, b) - 18) / 255;
          const spot = clamp(localContrast + redness * 2.1 - 0.15);
          const w = clamp(skin * (retouch.blemish / 100) * (0.16 + spot * 0.72));
          r = lerp(r, strongData[i] * 0.6 + lightData[i] * 0.4, w);
          gr = lerp(gr, strongData[i + 1] * 0.6 + lightData[i + 1] * 0.4, w);
          b = lerp(b, strongData[i + 2] * 0.6 + lightData[i + 2] * 0.4, w);
        }
        if (retouch.wrinkles > 0 && wrinkleMask) {
          const w = clamp(skin * wrinkleMask[pixel] * (retouch.wrinkles / 100) * 0.86);
          r = lerp(r, strongData[i], w);
          gr = lerp(gr, strongData[i + 1], w);
          b = lerp(b, strongData[i + 2], w);
        }
        if (retouch.matte > 0 && tZoneMask) {
          const highlight = Math.max(0, (lum - 0.58) / 0.42);
          const w = clamp(tZoneMask[pixel] * skin * (retouch.matte / 100) * highlight);
          r *= 1 - w * 0.22;
          gr *= 1 - w * 0.19;
          b *= 1 - w * 0.15;
        }
        if (retouch.tan > 0) {
          const w = clamp(skin * (retouch.tan / 100) * 0.56);
          r = lerp(r, r * tanMul[0], w);
          gr = lerp(gr, gr * tanMul[1], w);
          b = lerp(b, b * tanMul[2], w);
        }
        if (retouch.blush > 0) {
          let cheek = 0;
          for (const c of cheeks) cheek = Math.max(cheek, gaussian(pixel % W - c.x, Math.floor(pixel / W) - c.y, blushRx, blushRy));
          if (cheek > 0.01) {
            const w = clamp(skin * cheek * (retouch.blush / 100) * 0.62);
            r = lerp(r, r * 0.36 + blushRgb[0] * 0.64, w);
            gr = lerp(gr, gr * 0.36 + blushRgb[1] * 0.64, w);
            b = lerp(b, b * 0.36 + blushRgb[2] * 0.64, w);
          }
        }
      }
      if (retouch.lipAmount > 0) {
        const w = clamp(lipsMask[pixel] * (retouch.lipAmount / 100) * 0.76);
        if (w > 0.005) {
          const factor = 0.42 + lum * 1.05;
          r = lerp(r, lipRgb[0] * factor, w);
          gr = lerp(gr, lipRgb[1] * factor, w);
          b = lerp(b, lipRgb[2] * factor, w);
        }
      }
      if (retouch.teeth > 0) {
        const mouth = mouthMask[pixel];
        if (mouth > 0.03) {
          const max = Math.max(r, gr, b);
          const min = Math.min(r, gr, b);
          const sat = max > 0 ? (max - min) / max : 0;
          if (lum > 0.3 && sat < 0.48) {
            const w = mouth * (retouch.teeth / 100);
            r += (249 - r) * 0.2 * w;
            gr += (250 - gr) * 0.26 * w;
            b += (252 - b) * 0.45 * w;
          }
        }
      }
      if (retouch.eyeBrighten > 0 || retouch.redEye > 0 || retouch.eyeColor > 0) {
        const px = pixel % W;
        const py = Math.floor(pixel / W);
        for (const region of eyeRegions) {
          const dx = px - region.eye.cx;
          const dy = py - region.eye.cy;
          const eyeW = clamp(1 - (dx * dx) / (region.rx * region.rx) - (dy * dy) / (region.ry * region.ry));
          if (eyeW > 0.01 && retouch.eyeBrighten > 0) {
            const w = Math.sqrt(eyeW) * (retouch.eyeBrighten / 100);
            r += (255 - r) * 0.2 * w;
            gr += (255 - gr) * 0.22 * w;
            b += (255 - b) * 0.2 * w;
          }
          const idx = px - region.eye.ix;
          const idy = py - region.eye.iy;
          const iris = clamp(1 - (idx * idx) / (region.irisRx * region.irisRx) - (idy * idy) / (region.irisRy * region.irisRy));
          if (iris > 0.01) {
            const iw = smooth(iris);
            if (retouch.redEye > 0 && r > gr * 1.16 && r > b * 1.14) {
              const w = iw * (retouch.redEye / 100);
              r = lerp(r, Math.max(gr, b) * 1.06, w * 0.86);
              gr = lerp(gr, gr * 1.06, w * 0.5);
            }
            if (retouch.eyeColor > 0) {
              const w = iw * (retouch.eyeColor / 100) * 0.74;
              const factor = 0.36 + lum * 1.28;
              r = lerp(r, eyeRgb[0] * factor, w);
              gr = lerp(gr, eyeRgb[1] * factor, w);
              b = lerp(b, eyeRgb[2] * factor, w);
            }
          }
        }
      }
      data[i] = r;
      data[i + 1] = gr;
      data[i + 2] = b;
    }
    ctx.putImageData(image, 0, 0);
    applyMakeup(ctx, g, retouch);
    applyHairColor(canvas, g, retouch);
    applyGeometry(canvas, g, retouch);
  }

  // Manual liquify works even where the landmark model cannot find a face.
  if (retouch.strokes && retouch.strokes.length) {
    for (const stroke of retouch.strokes) applyLiquifyStroke(canvas, stroke);
  }

  if (doEffects) {
    if (effects.bokeh > 0) {
      const amount = clamp(effects.bokeh / 100);
      const radius = Math.max(2.4, unitOr(W, H) * 0.024 * (0.35 + amount * 0.8));
      const blurred = blurCopy(canvas, radius);
      const bctx = context2d(blurred);
      const mask = makeCanvas(W, H);
      const m = context2d(mask);
      m.fillStyle = '#ffffff';
      m.fillRect(0, 0, W, H);
      m.fillStyle = '#000000';
      m.filter = `blur(${Math.max(3, Math.min(W, H) * 0.012)}px)`;
      if (g) {
        polygon(m, expandedPolygon(g.faceOval, g.faceCx, g.faceCy, 1.2));
        m.fill();
      } else {
        ellipse(m, W * 0.5, H * 0.48, W * 0.25, H * 0.4);
        m.fill();
      }
      m.filter = 'none';
      bctx.globalCompositeOperation = 'destination-in';
      bctx.drawImage(mask, 0, 0);
      ctx.drawImage(blurred, 0, 0);
    }
    if (effects.prism > 0) applyPrism(canvas, effects.prism);
    if (effects.glow > 0) {
      const amount = effects.glow / 100;
      const blurred = blurCopy(canvas, Math.max(3, unitOr(W, H) * 0.018));
      ctx.save();
      ctx.globalCompositeOperation = 'screen';
      ctx.globalAlpha = clamp(amount * 0.62);
      ctx.filter = 'brightness(1.03) saturate(1.04)';
      ctx.drawImage(blurred, 0, 0);
      ctx.restore();
      ctx.save();
      ctx.globalCompositeOperation = 'source-over';
      ctx.globalAlpha = clamp(amount * 0.12);
      ctx.drawImage(blurred, 0, 0);
      ctx.restore();
    }
    if (effects.leak > 0) {
      const palette = effects.leakTone === 'rose' ? (['#ff6f95', '#ffd0b5'] as [string, string]) : effects.leakTone === 'ice' ? (['#4ea1ff', '#b9f1ff'] as [string, string]) : (['#ff8b4a', '#ffe08a'] as [string, string]);
      drawLeak(ctx, W, H, effects.leak, palette);
    }
  }
  return canvas;
}

function unitOr(W: number, H: number): number {
  return Math.min(W, H);
}

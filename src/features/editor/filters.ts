export type EditorPreset =
  | 'original'
  | 'morning'
  | 'gold'
  | 'film'
  | 'mono'
  | 'cool'
  | 'neon'
  | 'dream'
  | 'clean';

export interface Adjustments {
  /** −50…50: adds to the exposure/brightness of the selected look. */
  exposure: number;
  /** −100…100: relative contrast. */
  contrast: number;
  /** −100…100: relative saturation. */
  saturation: number;
  /** −100…100: blue (negative) or amber (positive) light. */
  warmth: number;
  /** 0…100: lifts shadows with a warm paper veil. */
  fade: number;
  /** 0…100: darkens the edges. */
  vignette: number;
  /** 0…100: analogue grain. */
  grain: number;
}

export interface LookValues {
  brightness: number;
  contrast: number;
  saturate: number;
  sepia: number;
  grayscale: number;
  /** Degrees, negative rotates hues towards cooler pinks/blues. */
  hue: number;
  warmth: number;
  fade: number;
  vignette: number;
  grain: number;
}

export interface FilterPreset {
  id: EditorPreset;
  label: string;
  note: string;
  base: LookValues;
}

export const ZERO_ADJUSTMENTS: Adjustments = {
  exposure: 0,
  contrast: 0,
  saturation: 0,
  warmth: 0,
  fade: 0,
  vignette: 0,
  grain: 0
};

const neutral: LookValues = {
  brightness: 1,
  contrast: 1,
  saturate: 1,
  sepia: 0,
  grayscale: 0,
  hue: 0,
  warmth: 0,
  fade: 0,
  vignette: 0,
  grain: 0
};

export const FILTER_PRESETS: FilterPreset[] = [
  { id: 'original', label: 'Оригинал', note: 'чистый кадр', base: { ...neutral } },
  {
    id: 'morning',
    label: 'Утро',
    note: 'мягкий свет',
    base: { ...neutral, brightness: 1.07, contrast: 1.02, saturate: 1.12, sepia: 0.04, warmth: 10, fade: 4 }
  },
  {
    id: 'gold',
    label: 'Золотой час',
    note: 'тёплый янтарь',
    base: { ...neutral, brightness: 1.04, contrast: 1.06, saturate: 1.22, sepia: 0.18, hue: -6, warmth: 24, vignette: 12, grain: 8 }
  },
  {
    id: 'film',
    label: 'Плёнка 35',
    note: 'зерно и дымка',
    base: { ...neutral, brightness: 0.99, contrast: 1.1, saturate: 0.86, sepia: 0.16, warmth: 8, fade: 10, vignette: 22, grain: 28 }
  },
  {
    id: 'mono',
    label: 'Ч/Б',
    note: 'графика света',
    base: { ...neutral, brightness: 1.02, contrast: 1.16, grayscale: 1, grain: 14, vignette: 10 }
  },
  {
    id: 'cool',
    label: 'Холодный воздух',
    note: 'синие тени',
    base: { ...neutral, brightness: 1.01, contrast: 1.04, saturate: 0.9, hue: -8, warmth: -26, fade: 5 }
  },
  {
    id: 'neon',
    label: 'Неон',
    note: 'яркий вечер',
    base: { ...neutral, brightness: 0.98, contrast: 1.18, saturate: 1.55, hue: -12, warmth: -6, vignette: 16, grain: 10 }
  },
  {
    id: 'dream',
    label: 'Сон',
    note: 'молочная дымка',
    base: { ...neutral, brightness: 1.1, contrast: 0.9, saturate: 0.9, sepia: 0.08, warmth: 10, fade: 22 }
  },
  {
    id: 'clean',
    label: 'Чистый',
    note: 'точные цвета',
    base: { ...neutral, brightness: 1.03, contrast: 1.05, saturate: 0.95, warmth: -3 }
  }
];

export const PRESET_BY_ID: Record<EditorPreset, FilterPreset> = Object.fromEntries(
  FILTER_PRESETS.map((preset) => [preset.id, preset])
) as Record<EditorPreset, FilterPreset>;

/** Convert the selected preset plus relative slider adjustments into a single look. */
export function resolveLook(preset: EditorPreset, adjustments: Adjustments): LookValues {
  const base = (PRESET_BY_ID[preset] ?? PRESET_BY_ID.original).base;
  const round = (value: number) => Math.round(value * 1000) / 1000;
  return {
    ...base,
    brightness: Math.max(0.25, round(base.brightness + adjustments.exposure / 100)),
    contrast: Math.max(0.25, round(base.contrast + adjustments.contrast / 100)),
    saturate: Math.max(0, round(base.saturate + adjustments.saturation / 100)),
    warmth: Math.round(Math.max(-100, Math.min(100, base.warmth + adjustments.warmth))),
    fade: Math.max(0, Math.min(100, base.fade + adjustments.fade)),
    vignette: Math.max(0, Math.min(100, base.vignette + adjustments.vignette)),
    grain: Math.max(0, Math.min(100, base.grain + adjustments.grain))
  };
}

/** CSS filter for DOM previews. Canvas overlays (warmth/fade/grain) are added in render.ts. */
export function lookToCssFilter(look: LookValues): string {
  return [
    `brightness(${look.brightness.toFixed(3)})`,
    `contrast(${look.contrast.toFixed(3)})`,
    `saturate(${look.saturate.toFixed(3)})`,
    `sepia(${look.sepia.toFixed(3)})`,
    `grayscale(${look.grayscale.toFixed(3)})`,
    `hue-rotate(${look.hue.toFixed(1)}deg)`
  ].join(' ');
}

export function presetCssFilter(preset: EditorPreset): string {
  return lookToCssFilter(resolveLook(preset, ZERO_ADJUSTMENTS));
}

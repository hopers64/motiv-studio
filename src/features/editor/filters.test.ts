import { describe, expect, it } from 'vitest';
import {
  FILTER_PRESETS,
  PRESET_BY_ID,
  ZERO_ADJUSTMENTS,
  presetCssFilter,
  resolveLook
} from './filters';

describe('look resolution', () => {
  it('keeps the original preset neutral', () => {
    expect(resolveLook('original', ZERO_ADJUSTMENTS)).toEqual(PRESET_BY_ID.original.base);
  });

  it('adds exposure, contrast and saturation to the selected preset', () => {
    const result = resolveLook('gold', { ...ZERO_ADJUSTMENTS, exposure: 10, contrast: -6, saturation: 4 });
    expect(result.brightness).toBeCloseTo(1.14, 3);
    expect(result.contrast).toBeCloseTo(1.0, 3);
    expect(result.saturate).toBeCloseTo(1.26, 3);
    expect(result.warmth).toBe(24);
  });

  it('clamps channels that would produce invalid CSS or pixels', () => {
    const dark = resolveLook('original', { ...ZERO_ADJUSTMENTS, exposure: -500, contrast: -500, saturation: -500, warmth: -500, fade: 500 });
    expect(dark.brightness).toBe(0.25);
    expect(dark.contrast).toBe(0.25);
    expect(dark.saturate).toBe(0);
    expect(dark.warmth).toBe(-100);
    expect(dark.fade).toBe(100);

    const bright = resolveLook('gold', { ...ZERO_ADJUSTMENTS, exposure: 500, warmth: 500, vignette: 500, grain: 500 });
    expect(bright.warmth).toBe(100);
    expect(bright.vignette).toBe(100);
    expect(bright.grain).toBe(100);
  });

  it('offers eight distinct looks plus the original', () => {
    expect(FILTER_PRESETS).toHaveLength(9);
    expect(new Set(FILTER_PRESETS.map((preset) => preset.id)).size).toBe(9);
    for (const preset of FILTER_PRESETS) {
      expect(presetCssFilter(preset.id)).toContain('brightness(');
    }
  });
});

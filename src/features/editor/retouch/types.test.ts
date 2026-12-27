import { describe, expect, it } from 'vitest';
import {
  AUTO_RETOUCH,
  EFFECT_RECIPES,
  EMPTY_EFFECTS,
  EMPTY_RETOUCH,
  PALETTES,
  RETOUCH_CATEGORIES,
  RETOUCH_TOOLS,
  hasActiveEffects,
  hasActiveRetouch,
  normalizeEffects,
  normalizeRetouch,
  retouchToolsFor
} from './types';

describe('retouch model', () => {
  it('starts neutral and normalises documents saved by older versions', () => {
    expect(hasActiveRetouch(EMPTY_RETOUCH)).toBe(false);
    expect(hasActiveRetouch(undefined)).toBe(false);
    expect(normalizeRetouch(undefined)).toEqual(EMPTY_RETOUCH);
    const restored = normalizeRetouch({ smooth: 30, lipTone: 2 });
    expect(restored.smooth).toBe(30);
    expect(restored.lipTone).toBe(2);
    expect(restored.strokes).toEqual([]);
    expect(restored.strokes).not.toBe(EMPTY_RETOUCH.strokes);
  });

  it('does not treat a chosen palette shade alone as an active edit', () => {
    expect(hasActiveRetouch({ ...EMPTY_RETOUCH, lipTone: 4, eyeColorTone: 2 })).toBe(false);
    expect(hasActiveRetouch({ ...EMPTY_RETOUCH, lipAmount: 1 })).toBe(true);
    expect(hasActiveRetouch({ ...EMPTY_RETOUCH, strokes: [{ x0: 0.5, y0: 0.5, x1: 0.51, y1: 0.5, radius: 0.08, strength: 0.5 }] })).toBe(true);
  });

  it('offers every reviewed tool category, unique ids and in-range palette indices', () => {
    const ids = RETOUCH_TOOLS.map((tool) => tool.id);
    expect(new Set(ids).size).toBe(ids.length);
    expect(RETOUCH_TOOLS.length).toBeGreaterThanOrEqual(20);
    expect(RETOUCH_CATEGORIES.map((category) => category.id)).toEqual(['skin', 'shape', 'eyes', 'lips', 'makeup', 'hair', 'plastic']);
    for (const tool of RETOUCH_TOOLS) {
      expect(RETOUCH_CATEGORIES.some((category) => category.id === tool.category)).toBe(true);
      expect(retouchToolsFor(tool.category)).toContain(tool);
      if (tool.palette && tool.toneKey) {
        const current = (EMPTY_RETOUCH as unknown as Record<string, number>)[tool.toneKey];
        expect(current).toBeGreaterThanOrEqual(0);
        expect(current).toBeLessThan(PALETTES[tool.palette].length);
      }
    }
    expect(retouchToolsFor('plastic').map((tool) => tool.id)).toEqual(['liquify']);
  });

  it('auto portrait is a real, bounded preset', () => {
    const active = hasActiveRetouch({ ...EMPTY_RETOUCH, ...AUTO_RETOUCH });
    expect(active).toBe(true);
    expect(AUTO_RETOUCH.smooth).toBeGreaterThan(0);
    expect(AUTO_RETOUCH.teeth).toBeGreaterThan(0);
    for (const value of Object.values(AUTO_RETOUCH)) expect(value as number).toBeLessThanOrEqual(100);
  });
});

describe('effects model', () => {
  it('normalises neutral effects and detects activity', () => {
    expect(normalizeEffects(undefined)).toEqual(EMPTY_EFFECTS);
    expect(hasActiveEffects(undefined)).toBe(false);
    expect(hasActiveEffects(EMPTY_EFFECTS)).toBe(false);
    expect(hasActiveEffects({ ...EMPTY_EFFECTS, leakTone: 'rose' })).toBe(false);
    expect(hasActiveEffects({ ...EMPTY_EFFECTS, glow: 1 })).toBe(true);
    expect(hasActiveEffects({ ...EMPTY_EFFECTS, prism: 12 })).toBe(true);
  });

  it('every one-click recipe is visible and bounded', () => {
    expect(EFFECT_RECIPES.length).toBeGreaterThanOrEqual(4);
    for (const recipe of EFFECT_RECIPES) {
      expect(hasActiveEffects(recipe.values)).toBe(true);
      for (const key of ['glow', 'bokeh', 'leak', 'prism'] as const) {
        expect(recipe.values[key]).toBeGreaterThanOrEqual(0);
        expect(recipe.values[key]).toBeLessThanOrEqual(100);
      }
    }
  });
});

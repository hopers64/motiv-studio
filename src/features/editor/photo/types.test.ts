import { describe, expect, it } from 'vitest';
import { ZERO_ADJUSTMENTS } from '../filters';
import { BUNDLED_PHOTO_META, createPhotoDocument } from './defaults';
import { buildTemplateDocument, getTemplate, TEMPLATES, TEMPLATE_CATEGORIES } from './templates';
import { centeredAspectCrop, orientedDimensions, outputAspect, outputSize } from './types';

describe('photo geometry', () => {
  it('takes the largest centred crop for a wide source', () => {
    const crop = centeredAspectCrop(960, 640, 0.8);
    expect(crop.h).toBe(1);
    expect(crop.w).toBeCloseTo((640 * 0.8) / 960, 5);
    expect(crop.x).toBeCloseTo((1 - crop.w) / 2, 5);
    expect(crop.y).toBe(0);
  });

  it('crops height for a narrow source', () => {
    const crop = centeredAspectCrop(960, 1440, 1);
    expect(crop.w).toBe(1);
    expect(crop.h).toBeCloseTo(960 / 1440, 5);
    expect(crop.x).toBe(0);
    expect(crop.y).toBeCloseTo((1 - crop.h) / 2, 5);
  });

  it('returns the full image when the aspect already matches or is absent', () => {
    expect(centeredAspectCrop(1200, 800, 1.5)).toEqual({ x: 0, y: 0, w: 1, h: 1 });
    expect(centeredAspectCrop(1200, 800, null)).toEqual({ x: 0, y: 0, w: 1, h: 1 });
  });

  it('swaps oriented dimensions after a quarter turn', () => {
    const doc = createPhotoDocument('x', 'x.webp', 960, 640, { rotation: 90 });
    expect(orientedDimensions(doc)).toEqual({ width: 640, height: 960 });
    const output = outputSize(doc);
    expect(output).toEqual({ width: 640, height: 960 });
  });

  it('computes export dimensions from the active crop', () => {
    const doc = createPhotoDocument('x', 'x.webp', 960, 640, { crop: centeredAspectCrop(960, 640, 0.8) });
    const size = outputSize(doc);
    expect(size.width).toBe(512);
    expect(size.height).toBe(640);
    expect(outputAspect(doc)).toBeCloseTo(0.8, 5);
  });
});

describe('templates', () => {
  it('ships eleven unique editable templates across the declared categories', () => {
    expect(TEMPLATES).toHaveLength(11);
    expect(new Set(TEMPLATES.map((template) => template.slug)).size).toBe(11);
    for (const template of TEMPLATES) {
      expect(TEMPLATE_CATEGORIES).toContain(template.category);
      expect(template.layers.length).toBeGreaterThan(0);
      expect(getTemplate(template.slug)).toBe(template);
      expect(BUNDLED_PHOTO_META[template.image]).toBeDefined();
    }
    expect(getTemplate('missing')).toBeUndefined();
    expect(getTemplate(null)).toBeUndefined();
  });

  it('places every template layer inside the visible cropped area', () => {
    for (const template of TEMPLATES) {
      const doc = buildTemplateDocument(template);
      expect(doc.preset).toBe(template.preset);
      expect(doc.adjustments).toEqual(ZERO_ADJUSTMENTS);
      for (const layer of doc.layers) {
        expect(layer.x).toBeGreaterThanOrEqual(doc.crop.x);
        expect(layer.x).toBeLessThanOrEqual(doc.crop.x + doc.crop.w);
        expect(layer.y).toBeGreaterThanOrEqual(doc.crop.y);
        expect(layer.y).toBeLessThanOrEqual(doc.crop.y + doc.crop.h);
        expect(layer.size).toBeGreaterThan(0);
      }
    }
  });

  it('keeps template layer ids stable between builds', () => {
    const template = TEMPLATES[0];
    const first = buildTemplateDocument(template).layers.map((layer) => layer.id);
    const second = buildTemplateDocument(template).layers.map((layer) => layer.id);
    expect(first).toEqual(second);
  });
});

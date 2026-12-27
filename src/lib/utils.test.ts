import { describe, expect, it } from 'vitest';
import { clamp, formatBytes, formatShortTime, formatTime, slugifyFilename } from './utils';

describe('formatting helpers', () => {
  it('formats video time as m:ss', () => {
    expect(formatTime(0)).toBe('0:00');
    expect(formatTime(9.9)).toBe('0:09');
    expect(formatTime(65)).toBe('1:05');
    expect(formatTime(-4)).toBe('0:00');
  });

  it('formats trim handles with tenths', () => {
    expect(formatShortTime(0)).toBe('0:00.0');
    expect(formatShortTime(5.055)).toBe('0:05.1');
    expect(formatShortTime(61.24)).toBe('1:01.2');
  });

  it('builds readable, bounded export file names', () => {
    expect(slugifyFilename('Мой кадр.png')).toBe('мой-кадр');
    expect(slugifyFilename('  Лето 2026!  ')).toBe('лето-2026');
    expect(slugifyFilename('***')).toBe('motiv');
    expect(slugifyFilename('очень длинное название'.repeat(5)).length).toBeLessThanOrEqual(40);
  });

  it('formats bytes for people', () => {
    expect(formatBytes(0)).toBe('0 КБ');
    expect(formatBytes(2048)).toBe('2 КБ');
    expect(formatBytes(5 * 1024 * 1024)).toBe('5,0 МБ');
  });

  it('clamps values to a closed range', () => {
    expect(clamp(-3, 0, 1)).toBe(0);
    expect(clamp(0.5, 0, 1)).toBe(0.5);
    expect(clamp(9, 0, 1)).toBe(1);
  });
});

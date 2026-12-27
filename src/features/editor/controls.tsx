import { useId, type CSSProperties, type ReactNode } from 'react';
import { Icon } from '../../lib/icons';
import type { ShapeId } from './photo/types';

interface RangeControlProps {
  label: string;
  value: number;
  min: number;
  max: number;
  step?: number;
  display?: string;
  onChange: (value: number) => void;
  onSeal?: () => void;
  disabled?: boolean;
}

export function RangeControl({ label, value, min, max, step = 1, display, onChange, onSeal, disabled }: RangeControlProps) {
  const id = useId();
  const progress = Math.max(0, Math.min(100, ((value - min) / (max - min)) * 100));
  return (
    <div className="range-control">
      <div className="range-control__head">
        <label htmlFor={id}>{label}</label>
        <output htmlFor={id}>{display ?? (value > 0 ? `+${value}` : value)}</output>
      </div>
      <input
        id={id}
        type="range"
        min={min}
        max={max}
        step={step}
        value={value}
        disabled={disabled}
        onChange={(event) => onChange(Number(event.target.value))}
        onPointerUp={onSeal}
        onKeyUp={onSeal}
        onBlur={onSeal}
        style={{ '--range-progress': `${progress}%` } as CSSProperties}
      />
    </div>
  );
}

interface SwatchPickerProps {
  label: string;
  value: string;
  colors: string[];
  onChange: (color: string) => void;
}

export function SwatchPicker({ label, value, colors, onChange }: SwatchPickerProps) {
  return (
    <div className="field">
      <span className="field__label">{label}</span>
      <div className="swatches" role="group" aria-label={label}>
        {colors.map((color) => (
          <button
            key={color}
            type="button"
            className={`swatch ${value.toLowerCase() === color.toLowerCase() ? 'is-active' : ''}`}
            style={{ '--swatch': color } as CSSProperties}
            aria-label={`Цвет ${color}`}
            aria-pressed={value.toLowerCase() === color.toLowerCase()}
            onClick={() => onChange(color)}
          />
        ))}
        <label className="swatch swatch--custom" title="Свой цвет">
          <input
            type="color"
            value={/^#[0-9a-f]{6}$/i.test(value) ? value : '#ffffff'}
            aria-label="Выбрать свой цвет"
            onChange={(event) => onChange(event.target.value)}
          />
          <Icon name="palette-bold-duotone" size={17} />
        </label>
      </div>
    </div>
  );
}

export function PanelIntro({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="panel-intro">
      <h2>{title}</h2>
      <p>{children}</p>
    </div>
  );
}

export function ShapeGlyph({ shape, size = 34 }: { shape: ShapeId; size?: number }) {
  if (shape === 'tape') {
    return (
      <svg width={size} height={size} viewBox="-20 -20 40 40" aria-hidden="true">
        <rect x="-17" y="-6" width="34" height="12" rx="2" fill="currentColor" transform="rotate(-8)" />
      </svg>
    );
  }
  const path: Record<Exclude<ShapeId, 'tape' | 'heart' | 'circle' | 'star' | 'burst'>, string> = {
    spark: 'M0 -17C2 -7 4 -4 17 0C4 4 2 7 0 17C-2 7 -4 4 -17 0C-4 -4 -2 -7 0 -17Z'
  };
  if (shape === 'circle') {
    return (
      <svg width={size} height={size} viewBox="-20 -20 40 40" aria-hidden="true">
        <circle r="16" fill="currentColor" />
      </svg>
    );
  }
  if (shape === 'heart') {
    return (
      <svg width={size} height={size} viewBox="-20 -20 40 40" aria-hidden="true">
        <path d="M0 15C-22 2 -15 -16 0 -6C15 -16 22 2 0 15Z" fill="currentColor" />
      </svg>
    );
  }
  if (shape === 'star' || shape === 'burst') {
    const points = shape === 'burst' ? 12 : 5;
    const outer = shape === 'burst' ? 17 : 17;
    const inner = shape === 'burst' ? 13 : 7.8;
    const coords: string[] = [];
    for (let i = 0; i < points * 2; i += 1) {
      const angle = -Math.PI / 2 + (i * Math.PI) / points;
      const r = i % 2 === 0 ? outer : inner;
      coords.push(`${(Math.cos(angle) * r).toFixed(2)},${(Math.sin(angle) * r).toFixed(2)}`);
    }
    return (
      <svg width={size} height={size} viewBox="-20 -20 40 40" aria-hidden="true">
        <polygon points={coords.join(' ')} fill="currentColor" />
      </svg>
    );
  }
  return (
    <svg width={size} height={size} viewBox="-20 -20 40 40" aria-hidden="true">
      <path d={path.spark} fill="currentColor" />
    </svg>
  );
}

export function EditorChip({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'neutral' | 'blue' | 'orange' }) {
  return <span className={`editor-chip editor-chip--${tone}`}>{children}</span>;
}

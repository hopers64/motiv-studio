import type { CSSProperties } from 'react';
import { Icon } from '../../../lib/icons';
import { PanelIntro, RangeControl } from '../controls';
import {
  PALETTES,
  RETOUCH_CATEGORIES,
  RETOUCH_TOOLS,
  type RetouchCategoryId,
  type RetouchPaletteId,
  type RetouchSettings,
  type RetouchToolId,
  type ToneKey
} from './types';

export type FaceStatus = 'idle' | 'loading' | 'ready' | 'none' | 'error';

interface RetouchPanelProps {
  settings: RetouchSettings;
  faceStatus: FaceStatus;
  processing: boolean;
  category: RetouchCategoryId;
  tool: RetouchToolId;
  brushSize: number;
  brushStrength: number;
  onCategory: (category: RetouchCategoryId) => void;
  onTool: (tool: RetouchToolId) => void;
  onChange: (patch: Partial<RetouchSettings>, coalesce?: string) => void;
  onSeal: () => void;
  onAuto: () => void;
  onReset: () => void;
  onRetryFace: () => void;
  onBrushSize: (value: number) => void;
  onBrushStrength: (value: number) => void;
  onUndoStroke: () => void;
  onClearStrokes: () => void;
}

export function RetouchPanel({
  settings,
  faceStatus,
  processing,
  category,
  tool,
  brushSize,
  brushStrength,
  onCategory,
  onTool,
  onChange,
  onSeal,
  onAuto,
  onReset,
  onRetryFace,
  onBrushSize,
  onBrushStrength,
  onUndoStroke,
  onClearStrokes
}: RetouchPanelProps) {
  const tools = RETOUCH_TOOLS.filter((item) => item.category === category);
  const active = RETOUCH_TOOLS.find((item) => item.id === tool) ?? tools[0];
  const activeTools = RETOUCH_TOOLS.filter((item) => item.category === category);
  const selectedTool = activeTools.some((item) => item.id === tool) ? active : activeTools[0];
  const hasAny = Object.entries(settings).some(([key, value]) => key !== 'strokes' && !key.endsWith('Tone') && typeof value === 'number' && value !== 0) || settings.strokes.length > 0;
  const faceReady = faceStatus === 'ready';
  const statusLabel =
    faceStatus === 'ready'
      ? 'Лицо найдено'
      : faceStatus === 'none'
        ? 'Лицо не найдено'
        : faceStatus === 'error'
          ? 'Модель недоступна'
          : 'Ищем лицо…';

  return (
    <section className="panel-section retouch-panel" aria-label="Портретная ретушь">
      <div className="retouch-head">
        <PanelIntro title="Портретная ретушь">Настоящие пиксельные инструменты: кожа, форма, взгляд, губы, макияж и волосы. Всё считается прямо на устройстве.</PanelIntro>
        <span className={`face-status face-status--${faceStatus}`} role="status">
          {faceStatus === 'loading' || faceStatus === 'idle' ? <span className="mini-loader" aria-hidden="true" /> : <Icon name={faceReady ? 'shield-check-bold-duotone' : faceStatus === 'none' ? 'info-circle-bold-duotone' : 'danger-circle-bold-duotone'} size={17} />}
          {statusLabel}
        </span>
      </div>

      {faceStatus === 'loading' || faceStatus === 'idle' ? (
        <div className="retouch-waiting" role="status">
          <span className="retouch-waiting__orb" aria-hidden="true"><Icon name="face-scan-circle-bold-duotone" size={36} /></span>
          <strong>Ищем лицо на кадре</strong>
          <p>Локальная модель определяет 478 точек лица. Первый запуск занимает пару секунд — дальше всё быстрее.</p>
        </div>
      ) : null}

      {faceStatus === 'error' ? (
        <div className="panel-empty retouch-empty" role="alert">
          <Icon name="danger-circle-bold-duotone" size={36} />
          <strong>Не удалось загрузить модель ретуши</strong>
          <p>Проверьте соединение для первой загрузки модели (около 3,7 МБ). Затем она работает офлайн.</p>
          <button type="button" className="btn btn--outline btn--sm" onClick={onRetryFace}>Попробовать снова</button>
        </div>
      ) : null}

      {faceStatus === 'none' ? (
        <div className="panel-empty retouch-empty">
          <Icon name="face-scan-circle-bold-duotone" size={38} />
          <strong>Здесь пока не видно лица</strong>
          <p>Ретушь работает с портретами, где лицо занимает заметную часть кадра. Откройте портрет крупнее — или используйте «Эффекты» и «Фильтры» для любого фото.</p>
          <button type="button" className="btn btn--outline btn--sm" onClick={onRetryFace}>Проверить ещё раз</button>
        </div>
      ) : null}

      {faceReady ? (
        <>
          <div className="retouch-quick">
            <div>
              <strong>Один клик — живой портрет</strong>
              <span>Мягкая кожа, свежий взгляд и естественные акценты</span>
            </div>
            <button type="button" className="btn btn--primary btn--sm retouch-auto" onClick={onAuto}>
              <Icon name="magic-stick-3-bold-duotone" size={19} />
              Улучшить
            </button>
          </div>

          <div className="retouch-cats" role="group" aria-label="Категории ретуши">
            {RETOUCH_CATEGORIES.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`retouch-cat ${category === item.id ? 'is-active' : ''}`}
                aria-pressed={category === item.id}
                onClick={() => onCategory(item.id)}
              >
                <Icon name={item.icon} size={18} />
                {item.label}
              </button>
            ))}
          </div>

          <div className="retouch-tools" role="group" aria-label={`Инструменты категории ${RETOUCH_CATEGORIES.find((item) => item.id === category)?.label ?? ''}`}>
            {tools.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`retouch-tool ${selectedTool.id === item.id ? 'is-active' : ''}`}
                aria-pressed={selectedTool.id === item.id}
                onClick={() => onTool(item.id)}
              >
                <span className="retouch-tool__icon"><Icon name={item.icon} size={21} /></span>
                <span>{item.label}</span>
              </button>
            ))}
          </div>

          <div className={`retouch-control ${processing ? 'is-busy' : ''}`} aria-live="polite">
            <div className="retouch-control__head">
              <span className="retouch-control__icon"><Icon name={selectedTool.icon} size={22} /></span>
              <div>
                <strong>{selectedTool.label}</strong>
                <p>{selectedTool.description}</p>
              </div>
              {processing ? <span className="retouch-control__busy" title="Применяем…"><span className="mini-loader" aria-hidden="true" /></span> : null}
            </div>

            {selectedTool.action === 'auto' ? (
              <>
                <button type="button" className="btn btn--primary btn--sm btn--full" onClick={onAuto}>
                  <Icon name="magic-stick-3-bold-duotone" size={19} />
                  Применить автопортрет
                </button>
                <p className="panel-hint">Автопортрет не заменяет ручную доводку: после него откройте нужный инструмент и подстройте силу под себя.</p>
              </>
            ) : null}

            {selectedTool.action === 'liquify' ? (
              <>
                <div className="retouch-brush">
                  <RangeControl label="Размер кисти" value={brushSize} min={3} max={22} step={0.5} display={`${brushSize}%`} onChange={onBrushSize} onSeal={onSeal} />
                  <RangeControl label="Сила штриха" value={brushStrength} min={10} max={100} display={`${brushStrength}%`} onChange={onBrushStrength} onSeal={onSeal} />
                </div>
                <div className="retouch-brush-note">
                  <Icon name="paint-brush-bold-duotone" size={18} />
                  <p>Проведите по холсту в любом направлении. Небольшие движения — самые естественные. Инструмент работает и на фото без лица.</p>
                </div>
                <div className="retouch-brush-actions">
                  <button type="button" className="btn btn--outline btn--sm" onClick={onUndoStroke} disabled={settings.strokes.length === 0}><Icon name="undo-left-round-bold-duotone" size={18} /> Отменить штрих</button>
                  <button type="button" className="btn btn--outline btn--sm" onClick={onClearStrokes} disabled={settings.strokes.length === 0}>Очистить</button>
                </div>
                <span className="retouch-strokes-count">Штрихов: {settings.strokes.length}</span>
              </>
            ) : null}

            {selectedTool.amountKey ? (
              <RangeControl
                label={selectedTool.sliderLabel ?? 'Сила'}
                value={settings[selectedTool.amountKey]}
                min={selectedTool.min ?? 0}
                max={selectedTool.max ?? 100}
                display={selectedTool.min && selectedTool.min < 0 ? `${settings[selectedTool.amountKey] > 0 ? '+' : ''}${settings[selectedTool.amountKey]}` : `${settings[selectedTool.amountKey]}%`}
                onChange={(value) => onChange({ [selectedTool.amountKey!]: value }, `retouch-${selectedTool.id}-${selectedTool.amountKey}`)}
                onSeal={onSeal}
              />
            ) : null}

            {selectedTool.toneKey && selectedTool.palette ? (
              <ToneSwatches
                palette={selectedTool.palette}
                value={settings[selectedTool.toneKey]}
                label="Оттенок"
                onChange={(index) => {
                  const patch: Partial<RetouchSettings> = { [selectedTool.toneKey as ToneKey]: index };
                  const defaults: Partial<Record<RetouchToolId, number>> = { eyeColor: 55, lipColor: 55, eyeshadow: 30, browPencil: 45, hairColor: 55, tan: 35, blush: 22 };
                  if (selectedTool.amountKey && settings[selectedTool.amountKey] === 0) {
                    patch[selectedTool.amountKey] = defaults[selectedTool.id] ?? 40;
                  }
                  onChange(patch, `retouch-${selectedTool.id}-tone`);
                }}
              />
            ) : null}
          </div>

          <div className="retouch-footer">
            <button type="button" className="btn btn--outline btn--sm btn--full" onClick={onReset} disabled={!hasAny}>
              <Icon name="refresh-square-bold-duotone" size={18} />
              Сбросить ретушь
            </button>
            <p className="panel-note panel-note--plain"><Icon name="shield-check-bold-duotone" size={17} /> Фото и портретные точки не покидают устройство. Ретушь не заменяет исходник: сравните кнопкой «Исходник».</p>
          </div>
        </>
      ) : null}
    </section>
  );
}

export function ToneSwatches({
  palette,
  value,
  label,
  onChange
}: {
  palette: RetouchPaletteId;
  value: number;
  label: string;
  onChange: (index: number) => void;
}) {
  const items = PALETTES[palette];
  return (
    <div className="field tone-field">
      <span className="field__label">{label}</span>
      <div className={`tone-swatches tone-swatches--${palette}`} role="group" aria-label={label}>
        {items.map((item, index) => (
          <button
            key={item.name}
            type="button"
            className={`tone-swatch ${value === index ? 'is-active' : ''}`}
            style={{ '--tone': item.color } as CSSProperties}
            aria-pressed={value === index}
            aria-label={`${item.name} · ${item.color}`}
            title={item.name}
            onClick={() => onChange(index)}
          >
            <span className="tone-swatch__dot" aria-hidden="true" />
            <span>{item.name}</span>
          </button>
        ))}
      </div>
    </div>
  );
}

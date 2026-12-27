import { Icon } from '../../../lib/icons';
import { PanelIntro, RangeControl } from '../controls';
import {
  EFFECT_PALETTES,
  EFFECT_RECIPES,
  EFFECT_TOOLS,
  hasActiveEffects,
  type EffectSettings,
  type EffectTone
} from './types';

interface EffectsPanelProps {
  settings: EffectSettings;
  processing: boolean;
  onChange: (patch: Partial<EffectSettings>, coalesce?: string) => void;
  onSeal: () => void;
  onRecipe: (values: EffectSettings) => void;
  onReset: () => void;
}

export function EffectsPanel({ settings, processing, onChange, onSeal, onRecipe, onReset }: EffectsPanelProps) {
  return (
    <section className="panel-section effects-panel" aria-label="Световые эффекты">
      <PanelIntro title="Свет и оптика">Четыре оптических приёма, которые меняют настроение всего кадра. Комбинируйте их с фильтрами и ретушью.</PanelIntro>

      <div className="effect-recipes" role="group" aria-label="Быстрые рецепты света">
        {EFFECT_RECIPES.map((recipe) => (
          <button key={recipe.name} type="button" className="effect-recipe" title={recipe.hint} onClick={() => onRecipe({ ...recipe.values })}>
            <span>{recipe.name}</span>
          </button>
        ))}
      </div>

      <div className="effects-list">
        {EFFECT_TOOLS.map((tool) => (
          <div key={tool.id} className={`effect-card ${settings[tool.id] > 0 ? 'is-active' : ''} ${processing ? 'is-busy' : ''}`}>
            <div className="effect-card__head">
              <span className="effect-card__icon"><Icon name={tool.icon} size={21} /></span>
              <div>
                <strong>{tool.label}</strong>
                <p>{tool.description}</p>
              </div>
            </div>
            <RangeControl
              label="Интенсивность"
              value={settings[tool.id]}
              min={0}
              max={100}
              display={`${settings[tool.id]}%`}
              onChange={(value) => onChange({ [tool.id]: value }, `effect-${tool.id}`)}
              onSeal={onSeal}
            />
            {tool.id === 'leak' ? (
              <div className="leak-tones" role="group" aria-label="Цвет светового блика">
                {(Object.keys(EFFECT_PALETTES) as EffectTone[]).map((tone) => (
                  <button
                    key={tone}
                    type="button"
                    className={`leak-tone ${settings.leakTone === tone ? 'is-active' : ''}`}
                    aria-pressed={settings.leakTone === tone}
                    onClick={() => onChange({ leakTone: tone }, 'effect-leak-tone')}
                  >
                    <span className="leak-tone__dot" style={{ background: `linear-gradient(135deg, ${EFFECT_PALETTES[tone].colors[0]}, ${EFFECT_PALETTES[tone].colors[1]})` }} aria-hidden="true" />
                    {EFFECT_PALETTES[tone].name}
                  </button>
                ))}
              </div>
            ) : null}
          </div>
        ))}
      </div>

      <button type="button" className="btn btn--outline btn--sm btn--full" onClick={onReset} disabled={!hasActiveEffects(settings)}>
        <Icon name="refresh-square-bold-duotone" size={18} />
        Сбросить эффекты
      </button>
      <div className="panel-note">
        <Icon name="info-circle-bold-duotone" size={19} />
        <p>«Боке» сам находит лицо и размывает только фон. «Призма» и «Сияние» работают с любым кадром. Все эффекты входят в экспорт и сохраняются в проекте.</p>
      </div>
    </section>
  );
}

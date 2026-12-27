/**
 * Portrait retouch & creative effects — an original, local-first interpretation of
 * the tools people expect from a modern portrait editor. No external service is
 * involved: every parameter below is computed in the browser or on the phone.
 */

export interface NormalizedPoint {
  x: number;
  y: number;
}

export type RetouchCategoryId = 'skin' | 'shape' | 'eyes' | 'lips' | 'makeup' | 'hair' | 'plastic';
export type RetouchToolId =
  | 'auto'
  | 'smooth'
  | 'blemish'
  | 'wrinkles'
  | 'matte'
  | 'tan'
  | 'blush'
  | 'faceSlim'
  | 'eyeEnlarge'
  | 'noseSlim'
  | 'smile'
  | 'browLift'
  | 'eyeBrighten'
  | 'redEye'
  | 'eyeColor'
  | 'lipColor'
  | 'teeth'
  | 'eyeshadow'
  | 'eyeliner'
  | 'mascara'
  | 'browPencil'
  | 'hairColor'
  | 'liquify';

export type AmountKey =
  | 'smooth'
  | 'blemish'
  | 'wrinkles'
  | 'matte'
  | 'tan'
  | 'blush'
  | 'faceSlim'
  | 'eyeEnlarge'
  | 'noseSlim'
  | 'smile'
  | 'browLift'
  | 'eyeBrighten'
  | 'redEye'
  | 'eyeColor'
  | 'lipAmount'
  | 'teeth'
  | 'eyeshadow'
  | 'eyeliner'
  | 'mascara'
  | 'browPencil'
  | 'hairColor';

export type ToneKey = 'tanTone' | 'blushTone' | 'eyeColorTone' | 'lipTone' | 'eyeshadowTone' | 'browPencilTone' | 'hairTone';
export type RetouchPaletteId = 'tan' | 'blush' | 'eyeColor' | 'lip' | 'eyeshadow' | 'browPencil' | 'hair';

export interface LiquifyStroke {
  /** Start/end and radius are normalised to the original (unrotated) photo. */
  x0: number;
  y0: number;
  x1: number;
  y1: number;
  radius: number;
  strength: number;
}

export interface RetouchSettings {
  smooth: number;
  blemish: number;
  wrinkles: number;
  matte: number;
  tan: number;
  tanTone: number;
  blush: number;
  blushTone: number;
  faceSlim: number;
  eyeEnlarge: number;
  noseSlim: number;
  smile: number;
  browLift: number;
  eyeBrighten: number;
  redEye: number;
  eyeColor: number;
  eyeColorTone: number;
  lipAmount: number;
  lipTone: number;
  teeth: number;
  eyeshadow: number;
  eyeshadowTone: number;
  eyeliner: number;
  mascara: number;
  browPencil: number;
  browPencilTone: number;
  hairColor: number;
  hairTone: number;
  strokes: LiquifyStroke[];
}

export const EMPTY_RETOUCH: RetouchSettings = {
  smooth: 0,
  blemish: 0,
  wrinkles: 0,
  matte: 0,
  tan: 0,
  tanTone: 1,
  blush: 0,
  blushTone: 0,
  faceSlim: 0,
  eyeEnlarge: 0,
  noseSlim: 0,
  smile: 0,
  browLift: 0,
  eyeBrighten: 0,
  redEye: 0,
  eyeColor: 0,
  eyeColorTone: 1,
  lipAmount: 0,
  lipTone: 1,
  teeth: 0,
  eyeshadow: 0,
  eyeshadowTone: 2,
  eyeliner: 0,
  mascara: 0,
  browPencil: 0,
  browPencilTone: 2,
  hairColor: 0,
  hairTone: 1,
  strokes: []
};

/** A restrained, believable starting point for the one-tap portrait action. */
export const AUTO_RETOUCH: Partial<RetouchSettings> = {
  smooth: 28,
  blemish: 34,
  wrinkles: 20,
  matte: 24,
  tan: 8,
  tanTone: 1,
  blush: 12,
  blushTone: 0,
  faceSlim: 6,
  eyeEnlarge: 10,
  noseSlim: 8,
  smile: 6,
  browLift: 0,
  eyeBrighten: 26,
  redEye: 16,
  eyeColor: 0,
  lipAmount: 18,
  lipTone: 1,
  teeth: 25,
  eyeshadow: 10,
  eyeshadowTone: 0,
  eyeliner: 0,
  mascara: 8,
  browPencil: 12,
  browPencilTone: 2,
  hairColor: 0
};

export const PALETTES: Record<RetouchPaletteId, Array<{ name: string; color: string }>> = {
  tan: [
    { name: 'Светлый', color: '#e8b98d' },
    { name: 'Золотистый', color: '#cf9b6a' },
    { name: 'Бронзовый', color: '#b57b52' },
    { name: 'Глубокий', color: '#8f5d3f' }
  ],
  blush: [
    { name: 'Розовый', color: '#f58f9a' },
    { name: 'Персиковый', color: '#f6a07a' },
    { name: 'Ягодный', color: '#d96683' },
    { name: 'Терракотовый', color: '#d87b63' }
  ],
  eyeColor: [
    { name: 'Карий', color: '#7a4a2b' },
    { name: 'Голубой', color: '#6da6d9' },
    { name: 'Зелёный', color: '#5f9a78' },
    { name: 'Серый', color: '#8794a0' },
    { name: 'Янтарный', color: '#c48a3a' },
    { name: 'Фиалковый', color: '#8a6db8' }
  ],
  lip: [
    { name: 'Нюд', color: '#c88477' },
    { name: 'Розовая', color: '#d76a7e' },
    { name: 'Коралл', color: '#e8685a' },
    { name: 'Ягодная', color: '#b13d65' },
    { name: 'Красная', color: '#c92835' },
    { name: 'Вино', color: '#7d263d' },
    { name: 'Слива', color: '#6c3f75' },
    { name: 'Персик', color: '#e08c72' },
    { name: 'Фуксия', color: '#c83788' },
    { name: 'Карамель', color: '#a86a4a' },
    { name: 'Вишня', color: '#a0223c' },
    { name: 'Тюльпан', color: '#e15a75' }
  ],
  eyeshadow: [
    { name: 'Тон', color: '#b78b6f' },
    { name: 'Золото', color: '#c9a24b' },
    { name: 'Роза', color: '#c68291' },
    { name: 'Слива', color: '#845b8d' },
    { name: 'Изумруд', color: '#4d8a78' },
    { name: 'Сапфир', color: '#4f78b7' },
    { name: 'Медь', color: '#b66f45' },
    { name: 'Сирень', color: '#a48bc4' }
  ],
  browPencil: [
    { name: 'Графит', color: '#3d3b3a' },
    { name: 'Каштан', color: '#5a3a2a' },
    { name: 'Шоколад', color: '#6d4a36' },
    { name: 'Русый', color: '#8a6a4e' },
    { name: 'Рыжий', color: '#9a5d3b' }
  ],
  hair: [
    { name: 'Блонд', color: '#d9b87c' },
    { name: 'Карамель', color: '#b97d4e' },
    { name: 'Медь', color: '#bb5d3b' },
    { name: 'Каштан', color: '#7c4b33' },
    { name: 'Смоль', color: '#2f2a2a' },
    { name: 'Роза', color: '#cf7aa0' },
    { name: 'Лаванда', color: '#9b86d4' }
  ]
};

export const RETOUCH_CATEGORIES: Array<{ id: RetouchCategoryId; label: string; icon: string }> = [
  { id: 'skin', label: 'Кожа', icon: 'dropper-bold-duotone' },
  { id: 'shape', label: 'Форма', icon: 'face-scan-circle-bold-duotone' },
  { id: 'eyes', label: 'Взгляд', icon: 'eye-scan-bold-duotone' },
  { id: 'lips', label: 'Губы', icon: 'heart-bold-duotone' },
  { id: 'makeup', label: 'Макияж', icon: 'palette-2-bold-duotone' },
  { id: 'hair', label: 'Волосы', icon: 'colour-tuneing-bold-duotone' },
  { id: 'plastic', label: 'Пластика', icon: 'paint-brush-bold-duotone' }
];

export interface RetouchToolMeta {
  id: RetouchToolId;
  category: RetouchCategoryId;
  label: string;
  icon: string;
  description: string;
  amountKey?: AmountKey;
  toneKey?: ToneKey;
  palette?: RetouchPaletteId;
  min?: number;
  max?: number;
  sliderLabel?: string;
  action?: 'auto' | 'liquify';
}

export const RETOUCH_TOOLS: RetouchToolMeta[] = [
  // Кожа
  {
    id: 'auto',
    category: 'skin',
    label: 'Автопортрет',
    icon: 'magic-stick-3-bold-duotone',
    description: 'Мягко выровняет тон, освежит взгляд и добавит естественный акцент. Любой параметр потом можно довести вручную.',
    action: 'auto'
  },
  {
    id: 'smooth',
    category: 'skin',
    label: 'Аэрограф',
    icon: 'paint-brush-bold-duotone',
    description: 'Деликатно смягчает текстуру кожи, сохраняя поры и объём лица. Начните с 25–40%.',
    amountKey: 'smooth',
    sliderLabel: 'Гладкость кожи'
  },
  {
    id: 'blemish',
    category: 'skin',
    label: 'Недостатки',
    icon: 'magic-wand-bold-duotone',
    description: 'Находит мелкие несовершенства и выравнивает тон вокруг них. Работает автоматически, без ручной кисти.',
    amountKey: 'blemish',
    sliderLabel: 'Устранение недостатков'
  },
  {
    id: 'wrinkles',
    category: 'skin',
    label: 'Морщины',
    icon: 'sparkles-bold-duotone',
    description: 'Смягчает мелкие заломы на лбу и вокруг рта, не стирая мимику.',
    amountKey: 'wrinkles',
    sliderLabel: 'Разглаживание'
  },
  {
    id: 'matte',
    category: 'skin',
    label: 'Матовость',
    icon: 'sun-fog-bold-duotone',
    description: 'Приглушает блики на лбу, носу и щеках, сохраняя светотень.',
    amountKey: 'matte',
    sliderLabel: 'Матовая кожа'
  },
  {
    id: 'tan',
    category: 'skin',
    label: 'Загар',
    icon: 'sunrise-bold-duotone',
    description: 'Добавляет коже тёплый оттенок: от лёгкого золота до глубокой бронзы.',
    amountKey: 'tan',
    sliderLabel: 'Интенсивность'
  },
  {
    id: 'blush',
    category: 'skin',
    label: 'Румянец',
    icon: 'heart-bold-duotone',
    description: 'Мягко подчёркивает скулы румянцем. Начните с 10–20% — так естественнее.',
    amountKey: 'blush',
    sliderLabel: 'Румянец'
  },
  // Форма лица
  {
    id: 'faceSlim',
    category: 'shape',
    label: 'Похудение',
    icon: 'face-scan-circle-bold-duotone',
    description: 'Плавно сужает овал лица. Отрицательное значение, наоборот, расширяет его.',
    amountKey: 'faceSlim',
    sliderLabel: 'Похудение',
    min: -50,
    max: 50
  },
  {
    id: 'eyeEnlarge',
    category: 'shape',
    label: 'Глаза',
    icon: 'eye-scan-bold-duotone',
    description: 'Немного увеличивает глаза, сохраняя взгляд естественным. Работает вокруг радужки.',
    amountKey: 'eyeEnlarge',
    sliderLabel: 'Выразительность'
  },
  {
    id: 'noseSlim',
    category: 'shape',
    label: 'Нос',
    icon: 'magic-stick-2-bold-duotone',
    description: 'Аккуратно сужает переносицу и крылья носа, не задевая фон.',
    amountKey: 'noseSlim',
    sliderLabel: 'Изящность'
  },
  {
    id: 'smile',
    category: 'shape',
    label: 'Рот',
    icon: 'smile-circle-bold-duotone',
    description: 'Слегка приподнимает уголки губ — мягкая улыбка без искажений.',
    amountKey: 'smile',
    sliderLabel: 'Улыбка'
  },
  {
    id: 'browLift',
    category: 'shape',
    label: 'Брови',
    icon: 'magic-wand-bold-duotone',
    description: 'Приподнимает дуги бровей для более открытого взгляда.',
    amountKey: 'browLift',
    sliderLabel: 'Подъём бровей'
  },
  // Взгляд
  {
    id: 'eyeBrighten',
    category: 'eyes',
    label: 'Яркость глаз',
    icon: 'eye-bold-duotone',
    description: 'Осветляет белки и добавляет глубины радужке, убирая усталую серость.',
    amountKey: 'eyeBrighten',
    sliderLabel: 'Яркость взгляда'
  },
  {
    id: 'redEye',
    category: 'eyes',
    label: 'Красные глаза',
    icon: 'health-bold-duotone',
    description: 'Нейтрализует красный оттенок вспышки в области зрачка.',
    amountKey: 'redEye',
    sliderLabel: 'Удаление красноты'
  },
  {
    id: 'eyeColor',
    category: 'eyes',
    label: 'Цвет глаз',
    icon: 'palette-2-bold-duotone',
    description: 'Меняет оттенок радужки, сохраняя её рисунок и блики.',
    amountKey: 'eyeColor',
    toneKey: 'eyeColorTone',
    palette: 'eyeColor',
    sliderLabel: 'Новый оттенок'
  },
  // Губы
  {
    id: 'lipColor',
    category: 'lips',
    label: 'Цвет губ',
    icon: 'heart-bold-duotone',
    description: 'Подбирает помаду и сохраняет естественную текстуру губ. 12 оттенков на выбор.',
    amountKey: 'lipAmount',
    toneKey: 'lipTone',
    palette: 'lip',
    sliderLabel: 'Плотность цвета'
  },
  {
    id: 'teeth',
    category: 'lips',
    label: 'Зубы',
    icon: 'star-bold-duotone',
    description: 'Убирает желтизну и делает улыбку светлее. Лучше всего работает на открытой улыбке.',
    amountKey: 'teeth',
    sliderLabel: 'Отбеливание'
  },
  // Макияж
  {
    id: 'eyeshadow',
    category: 'makeup',
    label: 'Тени для век',
    icon: 'palette-bold-duotone',
    description: 'Растушёвывает оттенок на подвижном веке. Начните с 20–35%.',
    amountKey: 'eyeshadow',
    toneKey: 'eyeshadowTone',
    palette: 'eyeshadow',
    sliderLabel: 'Насыщенность'
  },
  {
    id: 'eyeliner',
    category: 'makeup',
    label: 'Подводка',
    icon: 'pen-new-square-bold-duotone',
    description: 'Рисует выразительную стрелку по линии верхних ресниц.',
    amountKey: 'eyeliner',
    sliderLabel: 'Толщина и яркость'
  },
  {
    id: 'mascara',
    category: 'makeup',
    label: 'Тушь',
    icon: 'paint-brush-bold-duotone',
    description: 'Добавляет объём и изгиб верхним ресницам.',
    amountKey: 'mascara',
    sliderLabel: 'Объём ресниц'
  },
  {
    id: 'browPencil',
    category: 'makeup',
    label: 'Карандаш',
    icon: 'brush-cross-pen-bold-duotone',
    description: 'Заполняет редкие места и подчёркивает дугу брови. 5 натуральных оттенков.',
    amountKey: 'browPencil',
    toneKey: 'browPencilTone',
    palette: 'browPencil',
    sliderLabel: 'Плотность'
  },
  {
    id: 'hairColor',
    category: 'hair',
    label: 'Цвет волос',
    icon: 'colour-tuneing-bold-duotone',
    description: 'Тонирует волосы выбранным оттенком. Точнее всего работает на портретах с однотонным фоном.',
    amountKey: 'hairColor',
    toneKey: 'hairTone',
    palette: 'hair',
    sliderLabel: 'Пигмент'
  },
  {
    id: 'liquify',
    category: 'plastic',
    label: 'Ручная пластика',
    icon: 'paint-brush-bold-duotone',
    description: 'Проведите по кадру, чтобы мягко подвинуть детали. Каждый штрих хранится в истории проекта.',
    action: 'liquify'
  }
];

export function retouchToolsFor(category: RetouchCategoryId): RetouchToolMeta[] {
  return RETOUCH_TOOLS.filter((tool) => tool.category === category);
}

export function hasActiveRetouch(settings: RetouchSettings | undefined): boolean {
  if (!settings) return false;
  return (
    settings.strokes.length > 0 ||
    Object.entries(settings).some(([key, value]) => key !== 'strokes' && !key.endsWith('Tone') && typeof value === 'number' && value !== 0)
  );
}

export type EffectTone = 'warm' | 'rose' | 'ice';
export type EffectId = 'glow' | 'bokeh' | 'leak' | 'prism';

export interface EffectSettings {
  glow: number;
  bokeh: number;
  leak: number;
  leakTone: EffectTone;
  prism: number;
}

export const EMPTY_EFFECTS: EffectSettings = { glow: 0, bokeh: 0, leak: 0, leakTone: 'warm', prism: 0 };

export const EFFECT_PALETTES: Record<EffectTone, { name: string; colors: [string, string] }> = {
  warm: { name: 'Тёплый', colors: ['#ff8b4a', '#ffe08a'] },
  rose: { name: 'Розовый', colors: ['#ff6f95', '#ffd0b5'] },
  ice: { name: 'Ледяной', colors: ['#4ea1ff', '#b9f1ff'] }
};

export const EFFECT_TOOLS: Array<{
  id: EffectId;
  label: string;
  icon: string;
  description: string;
}> = [
  {
    id: 'glow',
    label: 'Сияние',
    icon: 'sparkles-bold-duotone',
    description: 'Мягкое ортон-свечение: свет будто обволакивает кадр, как на плёнке.'
  },
  {
    id: 'bokeh',
    label: 'Боке',
    icon: 'camera-minimalistic-bold-duotone',
    description: 'Деликатно размывает фон, оставляя лицо или центр в фокусе. Глубина резкости без второго объектива.'
  },
  {
    id: 'leak',
    label: 'Световой блик',
    icon: 'sunrise-bold-duotone',
    description: 'Тёплый засвет из-за края кадра, как от случайного луча солнца в объектив.'
  },
  {
    id: 'prism',
    label: 'Призма',
    icon: 'palette-round-bold-duotone',
    description: 'Радужное расхождение каналов к краям — эффект стеклянной призмы. Начните с 15–30%.'
  }
];

export const EFFECT_RECIPES: Array<{ name: string; hint: string; values: EffectSettings }> = [
  { name: 'Киноплёнка', hint: 'мягкий свет и тёплый засвет', values: { glow: 34, bokeh: 0, leak: 28, leakTone: 'warm', prism: 8 } },
  { name: 'Портрет', hint: 'боке и лёгкое сияние', values: { glow: 16, bokeh: 52, leak: 0, leakTone: 'warm', prism: 0 } },
  { name: 'Неон', hint: 'розовый блик и призма', values: { glow: 22, bokeh: 0, leak: 34, leakTone: 'rose', prism: 26 } },
  { name: 'Лёд', hint: 'холодный засвет и кристалл', values: { glow: 18, bokeh: 0, leak: 26, leakTone: 'ice', prism: 18 } }
];

export function hasActiveEffects(settings: EffectSettings | undefined): boolean {
  if (!settings) return false;
  return settings.glow > 0 || settings.bokeh > 0 || settings.leak > 0 || settings.prism > 0;
}

export function normalizeRetouch(settings: Partial<RetouchSettings> | undefined): RetouchSettings {
  return { ...EMPTY_RETOUCH, ...(settings ?? {}), strokes: settings?.strokes ? [...settings.strokes] : [] };
}

export function normalizeEffects(settings: Partial<EffectSettings> | undefined): EffectSettings {
  return { ...EMPTY_EFFECTS, ...(settings ?? {}) };
}

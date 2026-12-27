export interface ThemeColorPreset {
  id: string;
  label: string;
  accent: string;
  hover: string;
  softLight: string;
  softDark: string;
  secondaryCyan: string;
  secondaryViolet: string;
  ringTextLight: string;
  ringTextDark: string;
}

// Default preset colors sampled directly from the uploaded Connectly logo icon
export const THEME_COLOR_PRESETS: ThemeColorPreset[] = [
  {
    id: 'connectly',
    label: 'Connectly',
    accent: '#347AFA',
    hover: '#2466E0',
    softLight: '#E8F0FF',
    softDark: '#16284F',
    secondaryCyan: '#14C7FE',
    secondaryViolet: '#9769FA',
    ringTextLight: '#1D5ED9',
    ringTextDark: '#7EB0FF',
  },
  {
    id: 'cyan',
    label: 'Cyan Surge',
    accent: '#0EA5E9',
    hover: '#0284C7',
    softLight: '#E0F2FE',
    softDark: '#122C42',
    secondaryCyan: '#14C7FE',
    secondaryViolet: '#38BDF8',
    ringTextLight: '#0369A1',
    ringTextDark: '#7DD3FC',
  },
  {
    id: 'orchid',
    label: 'Orchid Glow',
    accent: '#9769FA',
    hover: '#7C4CE8',
    softLight: '#F3EDFF',
    softDark: '#261D47',
    secondaryCyan: '#6269FC',
    secondaryViolet: '#C778FD',
    ringTextLight: '#6D3BD4',
    ringTextDark: '#CBB2FF',
  },
  {
    id: 'emerald',
    label: 'Emerald',
    accent: '#10B981',
    hover: '#059669',
    softLight: '#E4FBF2',
    softDark: '#112E28',
    secondaryCyan: '#2DD4BF',
    secondaryViolet: '#34D399',
    ringTextLight: '#047857',
    ringTextDark: '#6EE7B7',
  },
  {
    id: 'amber',
    label: 'Solar Amber',
    accent: '#F59E0B',
    hover: '#D97706',
    softLight: '#FEF4E0',
    softDark: '#332612',
    secondaryCyan: '#FB923C',
    secondaryViolet: '#FBBF24',
    ringTextLight: '#B45309',
    ringTextDark: '#FCD34D',
  },
  {
    id: 'rose',
    label: 'Rose Pulse',
    accent: '#EC4899',
    hover: '#DB2777',
    softLight: '#FCE7F3',
    softDark: '#36182C',
    secondaryCyan: '#FB7185',
    secondaryViolet: '#C084FC',
    ringTextLight: '#BE185D',
    ringTextDark: '#F9A8D4',
  },
];

export const DEFAULT_THEME_COLOR_ID = 'connectly';

function hexToRgb(hex: string): {r: number; g: number; b: number} | null {
  const clean = hex.replace('#', '');
  if (!/^[0-9a-fA-F]{6}$/.test(clean)) return null;
  return {
    r: parseInt(clean.slice(0, 2), 16),
    g: parseInt(clean.slice(2, 4), 16),
    b: parseInt(clean.slice(4, 6), 16),
  };
}

function rgbToHex(r: number, g: number, b: number): string {
  const clamp = (n: number) => Math.max(0, Math.min(255, Math.round(n)));
  return `#${clamp(r).toString(16).padStart(2, '0')}${clamp(g).toString(16).padStart(2, '0')}${clamp(b).toString(16).padStart(2, '0')}`;
}

export function resolveThemePalette(themeColor?: string | null): ThemeColorPreset {
  const value = (themeColor || DEFAULT_THEME_COLOR_ID).trim();
  const preset = THEME_COLOR_PRESETS.find((p) => p.id === value);
  if (preset) return preset;

  const rgb = hexToRgb(value);
  if (rgb) {
    const hover = rgbToHex(rgb.r * 0.84, rgb.g * 0.84, rgb.b * 0.84);
    const softLight = rgbToHex(rgb.r * 0.14 + 255 * 0.86, rgb.g * 0.14 + 255 * 0.86, rgb.b * 0.14 + 255 * 0.86);
    const softDark = rgbToHex(rgb.r * 0.24 + 14 * 0.76, rgb.g * 0.24 + 25 * 0.76, rgb.b * 0.24 + 54 * 0.76);
    const textDark = rgbToHex(rgb.r * 0.65 + 255 * 0.35, rgb.g * 0.65 + 255 * 0.35, rgb.b * 0.65 + 255 * 0.35);
    return {
      id: value.toLowerCase(),
      label: 'Custom',
      accent: value.toUpperCase(),
      hover,
      softLight,
      softDark,
      secondaryCyan: '#14C7FE',
      secondaryViolet: '#9769FA',
      ringTextLight: hover,
      ringTextDark: textDark,
    };
  }

  return THEME_COLOR_PRESETS[0];
}

export function applyThemePalette(themeColor?: string | null) {
  if (typeof document === 'undefined') return;
  const p = resolveThemePalette(themeColor);
  const root = document.documentElement;
  root.style.setProperty('--connectly-accent', p.accent);
  root.style.setProperty('--connectly-accent-hover', p.hover);
  root.style.setProperty('--connectly-soft-light', p.softLight);
  root.style.setProperty('--connectly-soft-dark', p.softDark);
  root.style.setProperty('--connectly-cyan', p.secondaryCyan);
  root.style.setProperty('--connectly-violet', p.secondaryViolet);
  root.style.setProperty('--connectly-accent-text-light', p.ringTextLight);
  root.style.setProperty('--connectly-accent-text-dark', p.ringTextDark);
  root.style.setProperty(
    '--connectly-gradient',
    `linear-gradient(135deg, ${p.secondaryCyan} 0%, ${p.accent} 52%, ${p.secondaryViolet} 100%)`,
  );
}

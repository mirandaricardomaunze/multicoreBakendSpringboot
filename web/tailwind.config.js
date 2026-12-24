/**
 * Design tokens — transposição do design system do desktop (manager/docs/UI_DESIGN_SYSTEM.md):
 *  - Theme.java (claro / escuro / alto contraste) e ThemeColors (cromo) → variáveis CSS em src/index.css;
 *  - UIHelper.MODULE_* / ACCENT_* / APPROVED_GREEN / PENDING_YELLOW / REJECTED_RED → cores `module-*` e `accent-*`;
 *  - Spacing (XXS 2 … XXL 32) e densidade (FORM_CONTROL_HEIGHT 32/38/44) → `--control-h`, `--row-h`.
 * Nenhuma página escreve cores soltas: usa estes nomes.
 */
const v = (name) => `rgb(var(--${name}) / <alpha-value>)`;

/** @type {import('tailwindcss').Config} */
export default {
  content: ['./app/index.html', './src/**/*.{ts,tsx}'],
  // fluidWidth() (components/ui) gera sm:w-N a partir das larguras fixas dos campos.
  safelist: [{ pattern: /^w-(24|28|32|36|40|44|48|52|56|60|64|72|80|96)$/, variants: ['sm'] }],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        // ModernButton: normal #3B82F6, hover #2563EB, click #1D4ED8
        brand: { 50: '#eff6ff', 100: '#dbeafe', 200: '#bfdbfe', 300: '#93c5fd', 400: '#60a5fa', 500: '#3b82f6', 600: '#2563eb', 700: '#1d4ed8', 800: '#1e40af', 900: '#1e3a8a' },
        // UIHelper.ACCENT (Violet-500) — linha de acento das abas e gradiente da marca
        accent: { DEFAULT: '#8b5cf6', hover: '#7c3aed', blue: '#3b82f6', cyan: '#06b6d4', orange: '#f97316', pink: '#ec4899', sky: '#0ea5e9' },
        // Cores do logótipo (public/logo.svg): painel da marca no ecrã de entrada
        logo: { navy: '#101a2e', ink: '#0a1120', orange: '#f47216' },
        // Tokens de tema (Theme.java / ThemeColors.java)
        app: v('bg'),
        surface: v('card'),
        fg: v('text'),
        muted: v('muted'),
        line: v('border'),
        grid: v('grid'),
        thead: v('thead'),
        zebra: v('row-alt'),
        field: v('field'),
        selection: v('selection'),
        chrome: { DEFAULT: v('chrome-bg'), border: v('chrome-border'), soft: v('text-soft'), fill: v('subtle-fill') },
        hairline: v('hairline'),
        outline: v('outline'),
      },
      fontFamily: { sans: ['Inter', 'Segoe UI', 'system-ui', 'sans-serif'], mono: ['JetBrains Mono', 'Consolas', 'monospace'] },
      height: { control: 'var(--control-h)', row: 'var(--row-h)' },
      minHeight: { control: 'var(--control-h)' },
      width: { control: 'var(--control-h)' },
      spacing: { xxs: '2px', xs: '4px', sm: '8px', md: '12px', lg: '16px', xl: '24px', xxl: '32px', sidebar: '224px' },
      borderRadius: { card: '12px', control: '8px' },
      boxShadow: {
        card: '0 1px 2px 0 rgb(15 23 42 / 0.04), 0 1px 3px 0 rgb(15 23 42 / 0.06)',
        lift: '0 10px 30px -12px rgb(15 23 42 / 0.25)',
        modal: '0 25px 60px -15px rgb(15 23 42 / 0.45)',
      },
      keyframes: {
        'fade-in': { from: { opacity: 0 }, to: { opacity: 1 } },
        'slide-up': { from: { opacity: 0, transform: 'translateY(8px)' }, to: { opacity: 1, transform: 'none' } },
        'slide-in-left': { from: { transform: 'translateX(-100%)' }, to: { transform: 'none' } },
        'pop': { from: { opacity: 0, transform: 'scale(.97)' }, to: { opacity: 1, transform: 'none' } },
      },
      animation: {
        'fade-in': 'fade-in .15s ease-out',
        'slide-up': 'slide-up .2s ease-out',
        'slide-in-left': 'slide-in-left .2s ease-out',
        pop: 'pop .15s ease-out',
      },
    },
  },
  plugins: [],
};

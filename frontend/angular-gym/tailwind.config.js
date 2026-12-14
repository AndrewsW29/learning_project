/** Tokens mirror config/ux-ui/design-system.md. */
/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ['./src/**/*.{html,ts}'],
  darkMode: 'media',
  theme: {
    extend: {
      colors: {
        surface: 'var(--c-surface)',
        'surface-alt': 'var(--c-surface-alt)',
        text: 'var(--c-text)',
        'text-muted': 'var(--c-text-muted)',
        accent: 'var(--c-accent)',
        border: 'var(--c-border)',
        success: 'var(--c-success)',
        danger: 'var(--c-danger)',
        warning: 'var(--c-warning)',
      },
      spacing: { 1: '4px', 2: '8px', 4: '16px', 6: '24px', 8: '32px', 12: '48px' },
      borderRadius: { control: '10px', card: '16px' },
      maxWidth: { content: '1120px' },
      boxShadow: { menu: '0 1px 3px rgb(15 23 42 / 8%)', dialog: '0 8px 24px rgb(15 23 42 / 16%)' },
      transitionDuration: { fast: '120ms', base: '200ms', slow: '300ms' },
    },
  },
  corePlugins: { preflight: false }, // keep disabled: avoids clashes with Angular Material resets
  plugins: [],
};

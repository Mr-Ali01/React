/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
      },
      colors: {
        primary: 'var(--color-primary)',
        'primary-hover': 'var(--color-primary-hover)',
        'btn-primary': 'var(--color-btn-primary)',
        app: 'var(--color-bg-app)',
        surface: 'var(--color-bg-surface)',
        subtle: 'var(--color-bg-subtle)',
        'content-primary': 'var(--color-text-primary)',
        'content-secondary': 'var(--color-text-secondary)',
        line: 'var(--color-border)',
        'nav-active': 'var(--color-nav-active)',
        'nav-active-text': 'var(--color-nav-active-text)',
        success: 'var(--color-success)',
        warning: 'var(--color-warning)',
        error: 'var(--color-error)',
        info: 'var(--color-info)',
        brand: {
          50: '#f0f9ff',
          100: '#e0f2fe',
          500: '#0ea5e9',
          600: '#0284c7',
          700: '#0369a1',
          900: '#0c4a6e',
        },
      },
      borderRadius: {
        card: '12px',
      },
    },
  },
  plugins: [],
};

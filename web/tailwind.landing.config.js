/** Tailwind da página pública (index.html): só as classes que ela usa, sem o tema da aplicação. */
/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html'],
  theme: {
    extend: {
      colors: { logo: { navy: '#101a2e', ink: '#0a1120', orange: '#f47216', 'orange-dark': '#d9620f' } },
      fontFamily: { sans: ['Inter', 'Segoe UI', 'system-ui', 'sans-serif'] },
    },
  },
};

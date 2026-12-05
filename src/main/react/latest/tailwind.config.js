/** @type {import('tailwindcss').Config} */
module.exports = {
  darkMode: 'class',
  content: ['./src/**/*.{js,jsx,ts,tsx}', './public/index.html'],
  theme: {
    extend: {
      colors: {
        cream: {
          50: '#fafaf6',
          100: '#f4f4ee',
          200: '#e9e9e0',
          300: '#d8d8cc',
        },
        ink: {
          900: '#15171c',
          700: '#2b2f36',
          500: '#5b626e',
          400: '#8a919c',
        },
        moss: {
          600: '#0b6e4f',
          700: '#095c42',
          800: '#074a36',
        },
        orbit: {
          300: '#ffd98a',
          400: '#f7c566',
          500: '#eeb14e',
          600: '#d99a2b',
        },
        space: {
          950: '#04060d',
          900: '#090d1a',
          800: '#101527',
        },
      },
      fontFamily: {
        mono: ['"JetBrains Mono"', '"SFMono-Regular"', 'Menlo', 'Consolas', 'monospace'],
      },
      animation: {
        'float-slow': 'floatY 9s ease-in-out infinite',
        'float-slower': 'floatY 13s ease-in-out infinite',
        'note-drift': 'noteDrift 11s ease-in-out infinite',
        'note-drift-alt': 'noteDriftAlt 14s ease-in-out infinite',
        twinkle: 'twinkle 3.2s ease-in-out infinite',
        blink: 'blink 1.1s steps(2, start) infinite',
        shake: 'shake 0.45s cubic-bezier(.36,.07,.19,.97) both',
        'spin-slow': 'spin 26s linear infinite',
        'pulse-soft': 'pulseSoft 3.6s ease-in-out infinite',
        'rise-in': 'riseIn 0.7s cubic-bezier(.22,1,.36,1) both',
        'fade-in': 'fadeIn 0.5s ease both',
      },
      keyframes: {
        floatY: {
          '0%, 100%': { transform: 'translateY(0px)' },
          '50%': { transform: 'translateY(-18px)' },
        },
        noteDrift: {
          '0%, 100%': { transform: 'translate3d(0,0,0) rotate(-8deg)' },
          '50%': { transform: 'translate3d(10px,-26px,0) rotate(9deg)' },
        },
        noteDriftAlt: {
          '0%, 100%': { transform: 'translate3d(0,0,0) rotate(10deg)' },
          '50%': { transform: 'translate3d(-14px,-20px,0) rotate(-12deg)' },
        },
        twinkle: {
          '0%, 100%': { opacity: '0.25' },
          '50%': { opacity: '1' },
        },
        blink: {
          '0%, 49%': { opacity: '1' },
          '50%, 100%': { opacity: '0' },
        },
        shake: {
          '10%, 90%': { transform: 'translateX(-1px)' },
          '20%, 80%': { transform: 'translateX(2px)' },
          '30%, 50%, 70%': { transform: 'translateX(-4px)' },
          '40%, 60%': { transform: 'translateX(4px)' },
        },
        pulseSoft: {
          '0%, 100%': { opacity: '0.55', transform: 'scale(1)' },
          '50%': { opacity: '0.9', transform: 'scale(1.06)' },
        },
        riseIn: {
          from: { opacity: '0', transform: 'translateY(22px) scale(0.985)' },
          to: { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
        fadeIn: {
          from: { opacity: '0' },
          to: { opacity: '1' },
        },
      },
    },
  },
  plugins: [],
};

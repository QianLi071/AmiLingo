/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ["./public/index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#3a2a1f",
        muted: "#8a7463",
        line: "rgba(255,255,255,0.14)",
        cream: "#fffaf3",
        brand: {
          50: "#fff7eb",
          100: "#ffe8c7",
          200: "#ffd193",
          300: "#ffb55a",
          400: "#ff9d33",
          500: "#ff7a1a",
          600: "#f05a0c",
          700: "#c7430d"
        },
        coral: "#ff6b5e",
        rose: "#ff8fab",
        gold: "#fbbf24"
      },
      fontFamily: {
        sans: ["DM Sans", "Noto Sans SC", "system-ui", "sans-serif"]
      },
      boxShadow: {
        glass: "0 8px 40px rgba(255,122,26,0.10)",
        card: "0 18px 50px rgba(90,50,20,0.10)"
      },
      backdropBlur: {
        xs: "2px"
      },
      borderRadius: {
        "2xl": "18px",
        "3xl": "24px"
      },
      keyframes: {
        float: {
          "0%, 100%": { transform: "translate(0, 0) scale(1)" },
          "50%": { transform: "translate(30px, -40px) scale(1.08)" }
        },
        float2: {
          "0%, 100%": { transform: "translate(0, 0) scale(1)" },
          "50%": { transform: "translate(-40px, 30px) scale(0.94)" }
        },
        fadeUp: {
          from: { opacity: "0", transform: "translateY(16px)" },
          to: { opacity: "1", transform: "translateY(0)" }
        },
        shimmer: {
          "0%": { backgroundPosition: "-200% 0" },
          "100%": { backgroundPosition: "200% 0" }
        }
      },
      animation: {
        float: "float 18s ease-in-out infinite",
        float2: "float2 22s ease-in-out infinite",
        fadeUp: "fadeUp 0.5s ease-out both",
        shimmer: "shimmer 2.4s linear infinite"
      }
    }
  },
  plugins: []
};

import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

const bff = process.env.VITE_BFF_URL || 'http://localhost:8090'

export default defineConfig({
  plugins: [tailwindcss(), react()],
  server: {
    port: 3000,
    proxy: {
      '/results': { target: bff, changeOrigin: true },
      '/login': { target: bff, changeOrigin: true },
      '/logout': { target: bff, changeOrigin: true },
      '/session': { target: bff, changeOrigin: true },
    },
  },
  test: {
    environment: 'node',
    testTimeout: 60_000,
  },
})

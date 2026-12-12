import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

const bff = process.env.VITE_BFF_URL || 'http://localhost:8090'

const bffProxy = {
  '/bff-api': {
    target: bff,
    changeOrigin: true,
    rewrite: (path: string) => path.replace(/^\/bff-api/, '') || '/',
  },
}

export default defineConfig({
  plugins: [tailwindcss(), react()],
  server: {
    port: 3000,
    proxy: bffProxy,
  },
  preview: {
    port: 4173,
    proxy: bffProxy,
  },
  test: {
    environment: 'node',
    testTimeout: 60_000,
  },
})

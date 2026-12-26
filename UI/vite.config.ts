import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The Spring Boot backend has no CORS config, so the dev/preview servers proxy /api to it.
const apiTarget = process.env.VITE_API_TARGET ?? 'http://localhost:8080'
const proxy = { '/api': { target: apiTarget, changeOrigin: true } }

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy },
  preview: { port: 4173, proxy },
})

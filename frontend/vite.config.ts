import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'
import { REACT_PAGE } from './src/pages'

// Всё, кроме страниц на React и файлов самого Vite, в разработке отдаёт lms-app (другой адрес — в переменной LMS_URL).
const backend = `^(?!${REACT_PAGE}$|/(@|src/|node_modules/))`

export default defineConfig(({ command }) => ({
  // Сборку lms-app отдаёт из /app, сервер разработки работает от корня.
  base: command === 'build' ? '/app/' : '/',
  plugins: [react()],
  build: {
    outDir: 'build/dist',
    emptyOutDir: true,
    // Встроенные в стили шрифты и файлы запретил бы заголовок Content-Security-Policy.
    assetsInlineLimit: 0,
  },
  server: {
    port: 5173,
    proxy: { [backend]: process.env.LMS_URL ?? 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: 'src/test/setup.ts',
    // Время показывается по местному поясу, поэтому в тестах он всегда один.
    env: { TZ: 'Europe/Moscow' },
  },
}))

import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The built site is written straight into the backend's static folder, so one jar serves
// the API and the screens together. Nothing needs a separate web server.
export default defineConfig({
  plugins: [react()],
  build: {
    outDir: '../backend/src/main/resources/static',
    emptyOutDir: true,
  },
  server: {
    host: true,
    port: 5173,
    // During development the screens run on 5173 and talk to the API on 8080.
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})

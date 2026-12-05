import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    // Development only: forward API calls to a locally running server.
    proxy: { '/api': 'http://localhost:8080' },
  },
})

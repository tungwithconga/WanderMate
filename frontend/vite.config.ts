import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const srcDir = decodeURIComponent(new URL('./src', import.meta.url).pathname).replace(/^\/([A-Za-z]:)/, '$1');

export default defineConfig({
  plugins: [react()],
  resolve: { alias: { '@': srcDir } },
  server: {
    port: 5173,
    // Dev: gọi /api sang backend Spring Boot ở cổng 8080
    proxy: { '/api': 'http://localhost:8080', '/actuator': 'http://localhost:8080' },
  },
  build: {
    rollupOptions: {
      output: { manualChunks: { leaflet: ['leaflet', 'react-leaflet'] } },
    },
  },
});

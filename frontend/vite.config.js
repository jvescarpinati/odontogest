import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Em desenvolvimento, toda chamada para /api é repassada ao backend Spring (porta 8080).
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  // Testes de interface (npm test) rodam com Vitest num DOM simulado.
  test: {
    environment: 'jsdom',
  },
});

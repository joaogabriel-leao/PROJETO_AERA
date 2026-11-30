import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    // Em dev, o navegador chama /api no proprio Vite (mesma origem), e o Vite
    // repassa para o backend. Assim o cookie de sessao funciona sem depender
    // de CORS (e igual ao recomendado para producao: frontend e API no mesmo dominio).
    proxy: {
      '/api': { target: 'http://127.0.0.1:8080', changeOrigin: false },
    },
  },
})

import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  plugins: [
    react(),
    // Torna o Mensalli instalável no celular (ícone na tela inicial, abre em tela cheia)
    VitePWA({
      registerType: 'autoUpdate',
      injectRegister: 'auto',
      includeAssets: ['favicon.svg', 'apple-touch-icon.png'],
      manifest: {
        name: 'Mensalli',
        short_name: 'Mensalli',
        description: 'Mensalidades dos seus alunos, cobradas e organizadas',
        lang: 'pt-BR',
        start_url: '/',
        scope: '/',
        display: 'standalone',
        orientation: 'portrait',
        background_color: '#f3f5f8',
        theme_color: '#0f2240',
        icons: [
          { src: 'pwa-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'pwa-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'pwa-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
        shortcuts: [
          { name: 'Cobranças em atraso', url: '/cobrancas?status=VENCIDA', icons: [{ src: 'pwa-192.png', sizes: '192x192' }] },
          { name: 'Cadastrar aluno', url: '/alunos?novo=1', icons: [{ src: 'pwa-192.png', sizes: '192x192' }] },
        ],
      },
      workbox: {
        // Só a "casca" do app fica em cache; dados da API sempre vêm da rede
        globPatterns: ['**/*.{js,css,html,svg,png,woff2}'],
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [/^\/api\//],
        runtimeCaching: [
          { urlPattern: ({ url }) => url.pathname.startsWith('/api/'), handler: 'NetworkOnly' },
          {
            urlPattern: ({ url }) => url.origin === 'https://fonts.googleapis.com' || url.origin === 'https://fonts.gstatic.com',
            handler: 'StaleWhileRevalidate',
            options: { cacheName: 'fontes' },
          },
        ],
      },
    }),
  ],
  server: {
    // Em desenvolvimento, /api é encaminhado para o backend Spring Boot
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})

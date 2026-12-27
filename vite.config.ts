import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

const base = process.env.VITE_BASE || '/';

export default defineConfig({
  base,
  plugins: [
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg', 'apple-touch-icon.png', 'icons/*.png'],
      manifest: {
        name: 'МОТИВ — фото и видео редактор',
        short_name: 'МОТИВ',
        description: 'Спокойный редактор фото и видео: свет, цвет, текст, кадр и экспорт без водяных знаков.',
        lang: 'ru',
        start_url: base,
        scope: base,
        display: 'standalone',
        orientation: 'any',
        theme_color: '#2f49f5',
        background_color: '#f3f4ee',
        categories: ['photo', 'video', 'productivity', 'graphics'],
        icons: [
          { src: 'icons/icon-192.png', sizes: '192x192', type: 'image/png', purpose: 'any' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'any' },
          { src: 'icons/icon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' }
        ]
      },
      workbox: {
        navigateFallback: 'index.html',
        globPatterns: ['**/*.{js,css,html,svg,png,webp,woff2}'],
        globIgnores: ['**/media/*.mp4', '**/downloads/*'],
        runtimeCaching: [
          {
            urlPattern: /\/media\/.*\.(?:webp|png|jpg)$/i,
            handler: 'CacheFirst',
            options: {
              cacheName: 'motiv-media',
              expiration: { maxEntries: 60, maxAgeSeconds: 60 * 60 * 24 * 30 }
            }
          },
          {
            // The face-landmark runtime is loaded on demand; cache it after the first retouch.
            urlPattern: /\/(?:mediapipe\/wasm|models)\/.*\.(?:js|wasm|task)$/i,
            handler: 'CacheFirst',
            options: {
              cacheName: 'motiv-portrait-ai',
              expiration: { maxEntries: 16, maxAgeSeconds: 60 * 60 * 24 * 90 }
            }
          }
        ]
      }
    })
  ],
  server: { host: '127.0.0.1', port: 4173 },
  preview: { host: '127.0.0.1', port: 4173 },
  build: { target: 'es2022', sourcemap: false, chunkSizeWarningLimit: 900 }
});

import { defineConfig, loadEnv, type ProxyOptions } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';

// Em desenvolvimento o Vite faz proxy de /api para o backend Spring Boot (o mesmo que o desktop usa).
// Assim o browser fala sempre com a mesma origem e não depende do CORS do backend.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const target = env.VITE_API_TARGET || 'http://localhost:8080';
  // O Origin do browser (localhost:5173) não coincide com o backend; removê-lo faz o pedido
  // chegar ao Spring como same-origin, tal como os pedidos do desktop (que não enviam Origin).
  const apiProxy: ProxyOptions = {
    target,
    changeOrigin: true,
    secure: true,
    configure: (proxy) => {
      proxy.on('proxyReq', (req) => req.removeHeader('origin'));
    },
  };
  return {
    plugins: [react()],
    resolve: { alias: { '@': path.resolve(__dirname, 'src') } },
    server: { port: 5173, proxy: { '/api': apiProxy } },
    preview: { port: 4173, proxy: { '/api': apiProxy } },
    build: { sourcemap: false, chunkSizeWarningLimit: 1500 },
  };
});

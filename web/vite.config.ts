import { defineConfig, loadEnv, type ProxyOptions, type Plugin } from 'vite';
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
    plugins: [react(), appFallback()],
    resolve: { alias: { '@': path.resolve(__dirname, 'src') } },
    server: { port: 5173, proxy: { '/api': apiProxy } },
    preview: { port: 4173, proxy: { '/api': apiProxy } },
    build: {
      sourcemap: false,
      chunkSizeWarningLimit: 1500,
      // Duas páginas: a pública (index.html, só HTML e CSS) e a aplicação (app/index.html), servida em /app/.
      rollupOptions: { input: { publica: path.resolve(__dirname, 'index.html'), app: path.resolve(__dirname, 'app/index.html') } },
    },
  };
});

/** Em desenvolvimento, /app e qualquer rota /app/... abrem a aplicação (em produção faz isto o nginx). */
function appFallback(): Plugin {
  const rewrite = (req: { url?: string }, _res: unknown, next: () => void) => {
    const url = req.url ?? '';
    const pathOnly = url.split('?')[0];
    if (pathOnly === '/app' || (pathOnly.startsWith('/app/') && !pathOnly.slice(5).includes('.'))) req.url = '/app/index.html';
    next();
  };
  return {
    name: 'multicore-app-fallback',
    configureServer: (server) => { server.middlewares.use(rewrite); },
    configurePreviewServer: (server) => { server.middlewares.use(rewrite); },
  };
}

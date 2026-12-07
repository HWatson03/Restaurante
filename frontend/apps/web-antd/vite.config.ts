import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { defineConfig } from '@vben/vite-config';
import { loadEnv } from 'vite';

const appDirectory = fileURLToPath(new URL('.', import.meta.url));
export default defineConfig(async ({ command, mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  // El puerto de Spring Boot está definido en el .env de la raíz del repo.
  // Vite solo carga automáticamente los .env de la app, así que leemos el raíz
  // explícitamente para mantener el proxy alineado con el backend.
  const rootEnv = loadEnv(mode, path.resolve(appDirectory, '../../..'), '');
  const backendHost = env.BACKEND_HOST || 'localhost';
  const backendUrl =
    env.BACKEND_URL || `http://${backendHost}:${rootEnv.PORT || '8080'}`;

  return {
    application: {},
    vite: {
      base: command === 'build' ? '/vue/' : '/',
      server: {
        host: '0.0.0.0',
        port: Number(env.VITE_PORT || 5173),
        proxy: {
          '/api': {
            changeOrigin: true,
            target: backendUrl,
            ws: true,
          },
          '/ws': {
            changeOrigin: true,
            target: backendUrl,
            ws: true,
          },
        },
      },
      build: {
        emptyOutDir: true,
        outDir: path.resolve(appDirectory, 'dist'),
      },
    },
  };
});

import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { defineConfig } from '@vben/vite-config';
import { loadEnv } from 'vite';

const appDirectory = fileURLToPath(new URL('.', import.meta.url));
export default defineConfig(async ({ command, mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const backendUrl = env.BACKEND_URL || 'http://localhost:9596';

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
        outDir: path.resolve(
          appDirectory,
          '../../../src/main/resources/static/vue',
        ),
      },
    },
  };
});

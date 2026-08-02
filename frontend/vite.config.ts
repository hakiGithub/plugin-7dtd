import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { fileURLToPath, URL } from 'node:url';

// 三运行模式参考 gotchas.md §3:
//   wujie      -> 主应用微前端, hash 路由
//   dev        -> 本地开发, base = '/'
//   standalone -> 独立运行, base = '/ui/'
// 详见 src/utils/runtime.ts
const mode = process.env.SDTD_FRONTEND_MODE || 'auto';

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    host: true,
    // dev 模式: 主应用 API 经代理转发到主应用后端
    proxy: {
      '/api': {
        target: process.env.SDTD_DEV_BACKEND || 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    // 产物由 plugin-7dtd-core 打包进 JAR,放 src/main/resources/ui/
    assetsDir: 'assets',
  },
  base: mode === 'standalone' ? '/ui/' : '/',
});

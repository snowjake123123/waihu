import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'

/**
 * 外呼平台前端构建配置
 * 开发环境把 /api 代理到独立后端服务（9997），生产由网关统一转发
 */
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src')
    }
  },
  server: {
    port: 8083,
    host: '0.0.0.0',
    proxy: {
      '/api': {
        target: 'http://localhost:9997',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 2000
  }
})

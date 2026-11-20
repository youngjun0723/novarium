import { defineConfig } from 'vite';

export default defineConfig({
  server: {
    port: 5173,
    // 개발 중에는 /api 요청을 백엔드로 넘긴다. 브라우저 입장에선 같은 출처라 CORS 설정이 필요 없다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
});

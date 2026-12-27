import { defineConfig, devices } from '@playwright/test';

/**
 * SDTD 插件 E2E 配置
 *
 * 两种测试面：
 *   - api.spec.ts：直接打 mock server，验证 REST 契约（信封、字段、状态流转）
 *   - ui.spec.ts：打 mock server 提供的前端产物，验证页面能渲染并取到数据
 *
 * mock server 由 webServer 自动拉起；端口可用 MOCK_PORT 覆盖。
 */
const PORT = Number(process.env.MOCK_PORT || 18080);
const BASE_URL = `http://127.0.0.1:${PORT}`;

export default defineConfig({
  testDir: './tests',
  fullyParallel: false, // mock server 有内存态，串行避免用例互相干扰
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  workers: 1,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : [['list']],

  use: {
    baseURL: BASE_URL,
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
  },

  projects: [
    { name: 'api', testMatch: /api\.spec\.ts/ },
    {
      name: 'ui',
      testMatch: /ui\.spec\.ts/,
      use: { ...devices['Desktop Chrome'] },
    },
  ],

  webServer: {
    command: 'node mock-server.mjs',
    url: `${BASE_URL}/health`,
    reuseExistingServer: !process.env.CI,
    timeout: 30_000,
    env: { MOCK_PORT: String(PORT) },
  },
});

import { defineConfig, devices } from '@playwright/test';

/**
 * 7DTD 插件端到端测试配置
 * ------------------------------------------------------------------
 * 两种后端目标 (通过环境变量 SDTD_E2E_TARGET 切换):
 *   mock (默认)  : 启动 e2e/mock-server.mjs (零依赖, 无需主应用 SDK)
 *   real         : 启动真实 standalone jar (需先 `mvn package` 产出 jar)
 *
 * 运行:
 *   npx playwright test                 # 默认 mock 模式
 *   SDTD_E2E_TARGET=real npx playwright test
 *
 * baseURL 固定为 http://localhost:8081, 与真实 standalone 端口一致。
 */

const target = process.env.SDTD_E2E_TARGET || 'mock';

// webServer 以 playwright.config.ts 所在目录 (e2e/) 为 cwd 执行
const webServerCommand =
  target === 'real'
    ? 'java -jar ../plugin-7dtd-standalone/target/plugin-7dtd-standalone-1.0.0-SNAPSHOT.jar'
    : 'node mock-server.mjs';

export default defineConfig({
  testDir: './tests',
  testMatch: /.*\.spec\.ts/,
  timeout: 30_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'playwright-report' }]],
  use: {
    baseURL: 'http://localhost:8081',
    headless: true,
    // 容器 / 受限环境下 Chromium 必须以 no-sandbox 启动
    launchOptions: {
      // 容器 / 受限环境下 Chromium 必须以 no-sandbox 启动;
      // --no-zygote + --disable-gpu 可避免子进程(zygote/renderer)残留导致 worker 退出挂起
      args: [
        '--no-sandbox',
        '--disable-setuid-sandbox',
        '--disable-dev-shm-usage',
        '--no-zygote',
        '--disable-gpu',
      ],
    },
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: {
    command: webServerCommand,
    url: 'http://localhost:8081/ui/',
    // 本地开发复用已手动启动的 mock/standalone; CI 下也复用
    reuseExistingServer: true,
    timeout: 60_000,
    stdout: 'ignore',
    stderr: 'pipe',
  },
});

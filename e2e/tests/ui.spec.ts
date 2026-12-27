import { test, expect } from '@playwright/test';

/**
 * SDTD 插件前端 UI 测试
 *
 * 前置：frontend/ 已执行 npm run build（dist 存在），mock server 会提供静态资源。
 * dist 不存在时整组跳过，不阻塞 API 契约测试。
 *
 * 职责边界：这里验证「页面能渲染 + 能拿到 mock 数据」，不重复验证后端业务逻辑。
 * 真实 Wujie 容器内的菜单/侧边栏集成由主仓库 e2e/plugins/sdtd 负责。
 */

const ROUTE_PREFIX = '/plugin/sdtd/ui';

async function distReady(request: any) {
  const res = await request.get('/');
  return res.ok();
}

test.describe('前端页面渲染', () => {
  test.beforeEach(async ({ request }) => {
    test.skip(!(await distReady(request)), 'frontend/dist 不存在，先执行 npm run build');
  });

  test('根路径返回 HTML 且含应用挂载点', async ({ page }) => {
    const res = await page.goto('/');
    expect(res?.status()).toBe(200);
    // Vite 产物：至少有一个 #app 或 script 挂载
    await expect(page.locator('#app, #root, [data-v-app]').first()).toBeAttached({ timeout: 10_000 });
  });
});

test.describe('页面路由可达', () => {
  test.beforeEach(async ({ request }) => {
    test.skip(!(await distReady(request)), 'frontend/dist 不存在，先执行 npm run build');
  });

  const routes = [
    { name: '仪表盘', path: `${ROUTE_PREFIX}/dashboard` },
    { name: '控制台', path: `${ROUTE_PREFIX}/console` },
    { name: '玩家管理', path: `${ROUTE_PREFIX}/players` },
    { name: '日志', path: `${ROUTE_PREFIX}/logs` },
    { name: '事件记录', path: `${ROUTE_PREFIX}/events` },
    { name: 'Modlet 管理', path: `${ROUTE_PREFIX}/mods` },
  ];

  for (const r of routes) {
    test(`${r.name} 路由不白屏`, async ({ page }) => {
      const errors: string[] = [];
      page.on('pageerror', (e) => errors.push(e.message));

      await page.goto(r.path, { waitUntil: 'domcontentloaded' });

      // SPA fallback 会返回 index.html；关键是 JS 能挂载且无未捕获异常
      await expect(page.locator('#app, #root, [data-v-app]').first()).toBeAttached({ timeout: 10_000 });
      expect(errors, `页面存在未捕获异常: ${errors.join('; ')}`).toHaveLength(0);
    });
  }
});

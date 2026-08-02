import { test, expect } from '@playwright/test';

/**
 * 7DTD 插件前端 UI 端到端测试
 * ------------------------------------------------------------------
 * 在 standalone 模式 (base=/ui/) 下验证:
 *   1) 启动页能加载、getInfo 成功、重定向到仪表盘
 *   2) 四个 feature 路由 (rcon / maps / map-center / player-stats) 正确渲染
 *   3) 关键交互 (RCON 执行、modlet Tab 切换、地图中心保存、玩家管理 Tab 切换)
 *   4) 未知路由回退到 404 视图
 *
 * 页面标题由 router.afterEach 统一设置为 "{meta.title} - 七日杀", 作为路由渲染的可靠断言。
 * 需要实例的视图通过 URL query ?instanceId=1 提供实例上下文 (与 getInitialProps 一致)。
 */

test.beforeEach(async ({ page }) => {
  // 等待应用外壳出现 = getInfo 成功 + 路由挂载
  await page.goto('/ui/');
  await expect(page.locator('.app-header')).toBeVisible();
  // 不应出现后端不可达的红色错误条
  await expect(page.locator('.alert-error')).toHaveCount(0);
});

test('启动页: 加载并重定向到仪表盘', async ({ page }) => {
  await page.waitForURL('**/ui/dashboard');
  await expect(page).toHaveTitle(/仪表盘/);
  await expect(page.locator('.app-header h1')).toContainText('七日杀');
  // 仪表盘应渲染插件信息面板
  await expect(page.getByText('插件信息')).toBeVisible();
});

test('RCON 控制台: 执行命令渲染输出', async ({ page }) => {
  await page.goto('/ui/rcon?instanceId=1');
  await expect(page).toHaveTitle(/RCON 控制台/);
  await page.getByPlaceholder(/输入 RCON 命令/).fill('gettime');
  await page.getByRole('button', { name: '执行' }).click();
  const output = page.locator('.output');
  await expect(output).toBeVisible();
  await expect(output).toContainText('gettime');
});

test('地图管理: 已安装列表 + 切换仓库清单', async ({ page }) => {
  await page.goto('/ui/maps?instanceId=1');
  await expect(page).toHaveTitle(/地图管理/);
  // 已安装 tab 默认展示 mock 的 BadCompanySM
  await expect(page.getByText('BadCompanySM')).toBeVisible();
  // 切换到仓库清单 tab
  await page.getByRole('button', { name: '仓库清单' }).click();
  await expect(page.getByRole('cell', { name: 'Allocs Commands and Teleport' })).toBeVisible();
});

test('地图中心: 保存 Dashboard 配置后内嵌 iframe', async ({ page }) => {
  await page.goto('/ui/map-center?instanceId=1');
  await expect(page).toHaveTitle(/地图中心/);
  await page.getByPlaceholder(/server:8082/).fill('http://localhost:9999');
  await page.getByRole('button', { name: '保存配置' }).click();
  // 保存后 load() 重新拉取, dashboardUrl 已持久化 -> iframe 出现
  const frame = page.frameLocator('iframe[title="7dtd WebDashboard"]');
  await expect(frame.locator('body')).toBeAttached({ timeout: 10_000 });
});

test('玩家统计: Tab 切换渲染不同数据', async ({ page }) => {
  await page.goto('/ui/player-stats?instanceId=1');
  await expect(page).toHaveTitle(/玩家统计/);
  // 默认“在线/传送” tab 展示 mock 玩家 Steve
  await expect(page.getByText('Steve')).toBeVisible();
  // 封禁 tab
  await page.getByRole('button', { name: '封禁' }).click();
  await expect(page.getByText('cheater_01')).toBeVisible();
  // 钱包 tab (余额/累计充值 两列均为 1000, 取首个匹配即可)
  await page.getByRole('button', { name: '钱包' }).click();
  await expect(page.getByText('1000').first()).toBeVisible();
  // 事件日志 tab
  await page.getByRole('button', { name: '事件日志' }).click();
  await expect(page.getByText('hi')).toBeVisible();
});

test('未知路由: 回退到 404 视图', async ({ page }) => {
  await page.goto('/ui/this-route-does-not-exist');
  await expect(page.locator('.app-header')).toBeVisible();
  await expect(page.getByText('404')).toBeVisible();
});

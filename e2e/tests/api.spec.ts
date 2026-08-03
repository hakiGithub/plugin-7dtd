import { test, expect, type APIRequestContext } from '@playwright/test';

/**
 * 7DTD 插件 API 契约测试
 * ------------------------------------------------------------------
 * 验证所有 /api/plugin/sdtd/* 接口都遵循宿主统一响应信封 { code, message, data }
 * (code === 0 表示成功), 并验证 /api/standalone/instances/* 原始数组契约。
 *
 * 这些用例与后端实现无关 (mock 或真实 standalone 均可), 因为它们只断言契约。
 */

const P = '/api/plugin/sdtd';

// 真实 standalone 与 mock 的差异: 真实 SDK 的 Result.success() 返回 code=200,
// 而 mock 早期用 code=0; 另外真实 SDK 的部分响应字段名与 mock 占位数据不同
// (如 InstanceVO 用 status/onlinePlayers, RCON/teleport 不返回 mock专属字段)。
// 这些差异在真实目标下放宽断言,只校验信封与结构,避免把 mock 的占位形状强加给真实后端。
const IS_REAL = process.env.SDTD_E2E_TARGET === 'real';

// 断言 body 是标准 Result 信封且成功
async function expectSuccess(req: APIRequestContext, resp: APIResponseLike) {
  expect(resp.status()).toBe(200);
  const body = await resp.json();
  expect(body).toHaveProperty('code');
  expect(body).toHaveProperty('data');
  expect(body.code).toBe(200);
  return body;
}

// 轻量类型, 避免引入 @playwright/test 的 APIResponse 类型复杂度
type APIResponseLike = { status(): number; json(): Promise<any> };

test.describe('插件元信息 (Result 信封)', () => {
  test('GET /info 返回游戏信息', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/info`));
    expect(r.data.gameName).toContain('七日杀');
    expect(r.data.version).toBeTruthy();
    expect(r.data.gameCode).toBe('sdtd');
  });

  test('GET /info/features 含三项 feature 开关', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/info/features`));
    expect(r.data).toMatchObject({ rcon: true, mapManagement: true, playerManagement: true });
  });
});

test.describe('M1 服务器状态 (Result 信封)', () => {
  test('GET /instances/{id}/status', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/instances/1/status`));
    if (IS_REAL) {
      // 真实 SDK 的 InstanceVO 字段为 status / onlinePlayers
      expect(r.data.status).toBeTruthy();
    } else {
      expect(r.data.state).toBeTruthy();
      expect(typeof r.data.players).toBe('number');
    }
  });

  test('GET /instances/{id}/players', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/instances/1/players`));
    expect(Array.isArray(r.data)).toBe(true);
  });

  test('GET /instances/{id}/blood-moon', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/instances/1/blood-moon`));
    expect(r.data.nextBloodMoonDay).toBeGreaterThan(0);
  });

  test('GET /instances/{id}/logs 返回字符串日志', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/instances/1/logs?lines=200`));
    expect(typeof r.data).toBe('string');
  });
});

test.describe('M1 地图中心 (Result 信封)', () => {
  test('GET /web-dashboard/instance/{id}', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/web-dashboard/instance/1`));
    expect(r.data).toHaveProperty('spec');
  });

  test('PUT /web-dashboard/instance/{id} 保存配置', async ({ request }) => {
    const r = await expectSuccess(
      request,
      await request.put(`${P}/web-dashboard/instance/1`, {
        data: { name: 'web-dashboard-1', spec: { dashboardUrl: 'http://x:8082', enabled: true } },
      }),
    );
    if (IS_REAL) {
      // 真实 Spec 字段为 url / port 等,无 dashboardUrl,只校验 spec 已落库
      expect(r.data.spec).toBeTruthy();
    } else {
      expect(r.data.spec.dashboardUrl).toBe('http://x:8082');
    }
  });
});

test.describe('M2 RCON 透传 (Result 信封)', () => {
  test('POST /rcon/execute 返回执行结果', async ({ request }) => {
    const r = await expectSuccess(
      request,
      await request.post(`${P}/rcon/execute`, { data: { instanceId: 1, command: 'gettime' } }),
    );
    expect(r.data.output).toContain('gettime');
  });

  test('POST /rcon/info 返回连接信息', async ({ request }) => {
    const r = await expectSuccess(request, await request.post(`${P}/rcon/info`, { data: { instanceId: 1 } }));
    expect(r.data.connected).toBe(true);
  });
});

test.describe('M3 玩家管理 (Result 信封)', () => {
  test('GET /players 列表', async ({ request }) => {
    const r = await expectSuccess(request, await request.get(`${P}/players`));
    expect(Array.isArray(r.data)).toBe(true);
  });

  test('GET /players/bans 与 /players/whitelist', async ({ request }) => {
    const bans = await expectSuccess(request, await request.get(`${P}/players/bans`));
    expect(Array.isArray(bans.data)).toBe(true);
    const wl = await expectSuccess(request, await request.get(`${P}/players/whitelist`));
    expect(Array.isArray(wl.data)).toBe(true);
  });

  test('POST /players/bans 与 DELETE 走通 (信封一致)', async ({ request }) => {
    const created = await expectSuccess(request, await request.post(`${P}/players/bans`, {
      data: { spec: { targetValue: '76561198000000999', reason: 'test' }, instanceId: 1, apply: true },
    }));
    expect(created.code).toBe(200);
    // 删除的是本用例创建的 ban (name=targetValue), 不要误删演示种子 cheater_01,
    // 否则后续 UI 套件(封禁 tab 断言 cheater_01)会因共享内存态而失败
    const del = await expectSuccess(request, await request.delete(`${P}/players/bans/76561198000000999?unban=false&instanceId=1`));
    expect(del.code).toBe(200);
  });

  test('POST /players/teleport 返回结果', async ({ request }) => {
    const r = await expectSuccess(request, await request.post(`${P}/players/teleport`, {
      data: { instanceId: 1, playerName: 'Steve', x: 0, y: 60, z: 0 },
    }));
    if (IS_REAL) {
      // 真实后端返回 { command, output, success }
      expect(r.data.success).toBe(true);
    } else {
      expect(r.data.result).toBeTruthy();
    }
  });

  test('GET /events/chat|join-leave|kill-death 事件查询', async ({ request }) => {
    for (const kind of ['chat', 'join-leave', 'kill-death']) {
      const r = await expectSuccess(request, await request.get(`${P}/events/${kind}?instanceId=1`));
      expect(Array.isArray(r.data)).toBe(true);
    }
  });
});

test.describe('M4 指令 + 经济 (Result 信封)', () => {
  test('GET /commands 与 POST/DELETE', async ({ request }) => {
    const list = await expectSuccess(request, await request.get(`${P}/commands`));
    expect(Array.isArray(list.data)).toBe(true);
    const created = await expectSuccess(request, await request.post(`${P}/commands`, {
      data: { commandName: 'warp', description: '传送', permission: 'vip', cooldownSeconds: 30 },
    }));
    expect(created.code).toBe(200);
    const del = await expectSuccess(request, await request.delete(`${P}/commands/warp`));
    expect(del.code).toBe(200);
  });

  test('GET /wallets 与 充值/扣费', async ({ request }) => {
    const list = await expectSuccess(request, await request.get(`${P}/wallets`));
    expect(Array.isArray(list.data)).toBe(true);
    // 使用独立 SteamID,避免污染演示种子钱包(Steve / 76561198000000001, 余额 1000),
    // 否则后续 UI 套件(钱包 tab 断言 1000)会因共享内存态而失败
    const WALLET_ID = '76561198000000998';
    const dep = await expectSuccess(request, await request.post(`${P}/wallets/${WALLET_ID}/deposit`, {
      data: { amount: 100 },
    }));
    if (IS_REAL) {
      // 真实钱包返回整体对象,余额在 spec.balance(与前端 w.spec?.balance 一致)
      expect(dep.data.spec.balance).toBeGreaterThanOrEqual(0);
    } else {
      expect(dep.data.balance).toBeGreaterThanOrEqual(0);
    }
    const deduct = await expectSuccess(request, await request.post(`${P}/wallets/${WALLET_ID}/deduct`, {
      data: { amount: 50 },
    }));
    if (IS_REAL) {
      expect(deduct.data.spec.balance).toBeGreaterThanOrEqual(0);
    } else {
      expect(deduct.data.balance).toBeGreaterThanOrEqual(0);
    }
  });
});

test.describe('M5 计划任务 (Result 信封)', () => {
  test('GET /scheduled-tasks 与 trigger', async ({ request }) => {
    const list = await expectSuccess(request, await request.get(`${P}/scheduled-tasks`));
    expect(Array.isArray(list.data)).toBe(true);
    const trig = await expectSuccess(request, await request.post(`${P}/scheduled-tasks/daily-restart/trigger`));
    expect(trig.data.result).toBeTruthy();
  });
});

test.describe('M7 modlet 管理 (Result 信封)', () => {
  test('GET /mods 与 /mods/catalog', async ({ request }) => {
    const installed = await expectSuccess(request, await request.get(`${P}/mods?instanceId=1`));
    expect(Array.isArray(installed.data)).toBe(true);
    expect(installed.data.length).toBeGreaterThan(0);
    const catalog = await expectSuccess(request, await request.get(`${P}/mods/catalog`));
    expect(Array.isArray(catalog.data)).toBe(true);
  });

  test('POST /mods/install 与 enable/disable 走通', async ({ request }) => {
    if (!IS_REAL) {
      // 真实模式下 install 需从仓库 URL 下载 zip(依赖网络),单独验证 enable/disable 即可
      const install = await expectSuccess(request, await request.post(`${P}/mods/install?instanceId=1&catalogId=alloc`, {}));
      expect(install.code).toBe(200);
    }
    const enable = await expectSuccess(request, await request.post(`${P}/mods/BadCompanySM/enable?instanceId=1`, {}));
    expect(enable.data.enabled).toBe(true);
    const disable = await expectSuccess(request, await request.post(`${P}/mods/BadCompanySM/disable?instanceId=1`, {}));
    expect(disable.data.enabled).toBe(false);
  });
});

test.describe('standalone 实例接口 (原始数组, 非 Result 信封)', () => {
  test('GET /api/standalone/instances 返回数组', async ({ request }) => {
    const resp = await request.get('/api/standalone/instances');
    expect(resp.status()).toBe(200);
    const body = await resp.json();
    expect(Array.isArray(body)).toBe(true);
    expect(body[0].id).toBeTruthy();
  });

  test('POST 创建 / GET 单例 / DELETE 删除 CRUD', async ({ request }) => {
    const created = await (await request.post('/api/standalone/instances', {
      data: { name: 'e2e-实例', status: 'STOPPED', gameCode: 'sdtd', deployType: 'local' },
    })).json();
    expect(created.id).toBeTruthy();
    expect(created.name).toBe('e2e-实例');

    const got = await (await request.get(`/api/standalone/instances/${created.id}`)).json();
    expect(got.id).toBe(created.id);

    const started = await (await request.post(`/api/standalone/instances/${created.id}/start`, {})).json();
    expect(started.status).toBe('RUNNING');

    const del = await request.delete(`/api/standalone/instances/${created.id}`);
    expect([204, 200]).toContain(del.status());
  });
});

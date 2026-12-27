import { test, expect } from '@playwright/test';

/**
 * SDTD 插件 API 契约测试（P0 范围，ADR-0005）
 *
 * 验证四件事：
 *   1. Result 信封统一：code / message / data / timestamp
 *   2. 端点路径与 SdtdConstants.API_PREFIX 一致
 *   3. 关键字段存在（前端依赖这些字段渲染）
 *   4. 写操作的状态流转（封禁/撤销、白名单增删、modlet 启停）
 */

const API = '/api/plugin/sdtd';

/** 校验统一信封，返回 data */
async function expectEnvelope(res: any, expectedCode = 200) {
  expect(res.status()).toBe(200);
  const body = await res.json();
  expect(body).toHaveProperty('code', expectedCode);
  expect(body).toHaveProperty('message');
  expect(body).toHaveProperty('data');
  expect(body).toHaveProperty('timestamp');
  expect(typeof body.timestamp).toBe('number');
  return body.data;
}

test.describe('插件信息', () => {
  test('GET /info 返回 gameCode 与游戏名', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/info`));
    expect(data.gameCode).toBe('sdtd');
    expect(data.gameName).toBe('七日杀');
    expect(data.version).toBeTruthy();
  });

  test('GET /features 覆盖 P0 六个能力面', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/features`));
    for (const key of ['dashboard', 'console', 'players', 'logs', 'events', 'mods']) {
      expect(data).toHaveProperty(key, true);
    }
  });
});

test.describe('仪表盘', () => {
  test('GET /instances/{id}/dashboard 含状态/FPS/在线数/血月', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/dashboard`));
    expect(data.runStatus).toBeTruthy();
    expect(typeof data.onlinePlayers).toBe('number');
    expect(typeof data.fps).toBe('number');
    expect(data.gameTime).toMatchObject({ day: expect.any(Number) });
    expect(data.bloodMoon).toHaveProperty('active');
    expect(data.bloodMoon).toHaveProperty('daysUntil');
  });

  test('GET /instances/{id}/blood-moon 独立可用', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/blood-moon`));
    expect(data.gameTime.day).toBeGreaterThan(0);
    expect(data.bloodMoon).toHaveProperty('active');
  });
});

test.describe('控制台', () => {
  test('POST /instances/{id}/console 返回命令与输出', async ({ request }) => {
    const data = await expectEnvelope(
      await request.post(`${API}/instances/1/console`, { data: { command: 'version' } })
    );
    expect(data.command).toBe('version');
    expect(data.output).toContain('version');
  });

  test('GET /instances/{id}/console/history 返回记录数组', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/console/history`));
    expect(Array.isArray(data)).toBe(true);
    expect(data.length).toBeGreaterThan(0);
    expect(data[0]).toHaveProperty('command');
  });
});

test.describe('玩家管理', () => {
  test('GET /instances/{id}/players 返回 source 与玩家列表', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/players`));
    expect(['webapi', 'rcon']).toContain(data.source);
    expect(Array.isArray(data.players)).toBe(true);
    expect(data.players.length).toBeGreaterThan(0);
    expect(data.players[0]).toHaveProperty('name');
  });

  test('POST kick 命中指定玩家', async ({ request }) => {
    const data = await expectEnvelope(
      await request.post(`${API}/instances/1/players/PLAYER_002/kick`, { data: { reason: '测试' } })
    );
    expect(data.playerName).toBe('PLAYER_002');
  });

  test('GET /instances/{id}/connection-config 返回端口与凭据状态', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/connection-config`));
    expect(data.webPort).toBe(8081); // SdtdConstants.DEFAULT_WEB_PORT
    expect(data).toHaveProperty('hasAuthToken');
  });

  test('PUT /instances/{id}/connection-config 保存后可读回', async ({ request }) => {
    await expectEnvelope(
      await request.put(`${API}/instances/1/connection-config`, {
        data: { webPort: 9090, authName: 'admin', authToken: 'secret', webDashboardUrl: 'http://x/' },
      })
    );
    const data = await expectEnvelope(await request.get(`${API}/instances/1/connection-config`));
    expect(data.webPort).toBe(9090);
    expect(data.authName).toBe('admin');
    expect(data.hasAuthToken).toBe(true);
  });
});

test.describe('封禁与白名单', () => {
  test('封禁 → 出现在列表 → 撤销后 active=false', async ({ request }) => {
    const created = await expectEnvelope(
      await request.post(`${API}/instances/1/bans`, {
        data: { steamId: '76561198000000099', playerName: 'Tester', reason: '单测' },
      })
    );
    expect(created.id).toBeTruthy();

    const list = await expectEnvelope(await request.get(`${API}/bans`));
    expect(list.some((b: any) => b.id === created.id)).toBe(true);

    await expectEnvelope(await request.post(`${API}/bans/${created.id}/revoke`));
    const after = await expectEnvelope(await request.get(`${API}/bans`));
    const rec = after.find((b: any) => b.id === created.id);
    expect(rec.active).toBe(false);
  });

  test('白名单 增 → 查 → 删', async ({ request }) => {
    await expectEnvelope(
      await request.post(`${API}/whitelist`, {
        data: { steamId: '76561198000000077', playerName: 'Whitelisted' },
      })
    );
    let list = await expectEnvelope(await request.get(`${API}/whitelist`));
    expect(list.some((w: any) => w.steamId === '76561198000000077')).toBe(true);

    await expectEnvelope(
      await request.delete(`${API}/whitelist`, { data: { steamId: '76561198000000077' } })
    );
    list = await expectEnvelope(await request.get(`${API}/whitelist`));
    expect(list.some((w: any) => w.steamId === '76561198000000077')).toBe(false);
  });
});

test.describe('日志', () => {
  test('GET /instances/{id}/logs 返回日志数组', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/logs`));
    expect(Array.isArray(data)).toBe(true);
    expect(data.length).toBeGreaterThan(0);
  });
});

test.describe('事件系统', () => {
  test('三类事件查询各自返回数组', async ({ request }) => {
    for (const type of ['chat', 'join-leave', 'kill-death']) {
      const data = await expectEnvelope(await request.get(`${API}/events/${type}`));
      expect(Array.isArray(data), `${type} 应返回数组`).toBe(true);
    }
  });

  test('POST /events/ingest 接收上报', async ({ request }) => {
    const data = await expectEnvelope(
      await request.post(`${API}/events/ingest`, {
        data: { type: 'chat', playerName: 'PLAYER_001', message: '上报测试' },
      })
    );
    expect(data.received).toBe(true);
  });
});

test.describe('Modlet 管理', () => {
  test('GET /mods/catalog 来自 modlet-catalog.json', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/mods/catalog`));
    expect(Array.isArray(data)).toBe(true);
    expect(data.length).toBeGreaterThan(0);
    expect(data[0]).toHaveProperty('name');
    expect(data[0]).toHaveProperty('downloadUrl');
  });

  test('GET /instances/{id}/mods 返回已装列表', async ({ request }) => {
    const data = await expectEnvelope(await request.get(`${API}/instances/1/mods`));
    expect(Array.isArray(data)).toBe(true);
    expect(data[0]).toHaveProperty('dirName');
    expect(data[0]).toHaveProperty('enabled');
  });

  test('disable → enable 状态回环', async ({ request }) => {
    await expectEnvelope(
      await request.post(`${API}/instances/1/mods/CSMM_Patrons/disable`)
    );
    let list = await expectEnvelope(await request.get(`${API}/instances/1/mods`));
    expect(list.find((m: any) => m.dirName === 'CSMM_Patrons').enabled).toBe(false);

    await expectEnvelope(
      await request.post(`${API}/instances/1/mods/CSMM_Patrons/enable`)
    );
    list = await expectEnvelope(await request.get(`${API}/instances/1/mods`));
    expect(list.find((m: any) => m.dirName === 'CSMM_Patrons').enabled).toBe(true);
  });

  test('从目录安装后出现在已装列表', async ({ request }) => {
    const catalog = await expectEnvelope(await request.get(`${API}/mods/catalog`));
    const target = catalog[catalog.length - 1];

    const installed = await expectEnvelope(
      await request.post(`${API}/instances/1/mods/install-catalog`, { data: { name: target.name } })
    );
    expect(installed.name).toBe(target.name);

    const list = await expectEnvelope(await request.get(`${API}/instances/1/mods`));
    expect(list.some((m: any) => m.name === target.name)).toBe(true);

    await expectEnvelope(
      await request.delete(`${API}/instances/1/mods/${encodeURIComponent(installed.dirName)}`)
    );
  });
});

test.describe('契约边界', () => {
  test('未匹配端点返回 404 且仍是信封结构', async ({ request }) => {
    const res = await request.get(`${API}/no-such-endpoint`);
    expect(res.status()).toBe(404);
    const body = await res.json();
    expect(body.code).toBe(404);
  });

  test('不存在的封禁记录撤销返回 404', async ({ request }) => {
    const res = await request.post(`${API}/bans/not-exist/revoke`);
    expect(res.status()).toBe(200); // mock 用 HTTP 200 + 信封 code 表达业务错误
    const body = await res.json();
    expect(body.code).toBe(404);
  });
});

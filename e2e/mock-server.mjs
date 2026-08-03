/**
 * 7DTD 插件 - 独立运行模式 Mock 后端 + 静态资源服务
 * ------------------------------------------------------------------
 * 用途: 在「主应用 SDK 缺失 / Maven 不可用」的环境下, 以零依赖 Node HTTP 服务
 *       忠实模拟 plugin-7dtd-standalone 的接口契约, 使前端 UI 与浏览器自动化
 *       用例可以立即端到端运行。
 *
 * 它做了两件事:
 *   1) 托管 frontend/dist 静态资源, 入口为 http://localhost:8081/ui/
 *      (与真实 standalone 的 application.yml static-locations=classpath:/ui/ 一致)
 *   2) 实现 /api/plugin/sdtd/* 的 Result 信封契约 (code/message/data)
 *      以及 /api/standalone/instances/* 的原始数组契约 (standalone 模块自有接口)
 *
 * ⚠️ 这是「占位 / 替身」实现, 不是真实业务逻辑。接入主应用 SDK 后, 请用真实的
 *    `java -jar plugin-7dtd-standalone-*.jar` 替代, 同一套 Playwright 用例可直接复用
 *    (参见 e2e/README.md 的 SDTD_E2E_TARGET=real 说明)。
 *
 * 运行: node e2e/mock-server.mjs   (默认端口 8081, 可用 PORT 环境变量覆盖)
 */

import http from 'node:http';
import { readFile, stat } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const PORT = Number(process.env.PORT || 8081);
const DIST_DIR = fileURLToPath(new URL('../frontend/dist', import.meta.url));
const PLUGIN_PREFIX = '/api/plugin/sdtd';
const STANDALONE_PREFIX = '/api/standalone/instances';

// ---------------------------------------------------------------------------
// 统一响应信封 (与宿主 com.gameplatform.common.result.Result 一致)
// ---------------------------------------------------------------------------
function ok(res, data) {
  sendJson(res, 200, { code: 200, message: 'ok', data: data ?? null });
}
function fail(res, msg, code = 1) {
  sendJson(res, 200, { code, message: msg || 'error', data: null });
}
function sendJson(res, status, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
  });
  res.end(body);
}
function readBody(req) {
  return new Promise((resolve) => {
    let data = '';
    req.on('data', (c) => (data += c));
    req.on('end', () => {
      if (!data) return resolve({});
      try {
        resolve(JSON.parse(data));
      } catch {
        resolve({});
      }
    });
  });
}

// ---------------------------------------------------------------------------
// 内存态数据 (模拟真实业务的持久化, 仅用于测试)
// ---------------------------------------------------------------------------
const instances = [
  { id: 1, name: '本地测试实例', status: 'RUNNING', gameCode: 'sdtd', deployType: 'local', createdAt: '2026-08-02T00:00:00Z' },
];
let nextInstanceId = 2;

const mockModlets = [
  { name: 'BadCompanySM', enabled: true, installedVersion: '1.2.1', catalogVersion: '1.2.1', source: 'installed' },
  { name: 'CSMM-Patrons', enabled: false, installedVersion: '0.9.0', catalogVersion: '1.0.0', source: 'installed' },
];
const mockCatalog = [
  { name: 'Allocs Commands and Teleport', version: '1.0.0', author: 'Alloc', url: 'https://example.com/allocs.zip', description: '常用指令与传送点管理' },
  { name: 'CSMM Patrons', version: '1.0.0', author: 'CSMM', url: 'https://example.com/csmm.zip', description: 'CSMM 赞助者功能包' },
  { name: 'BadCompanySM', version: '1.2.1', author: 'BadCompany', url: 'https://example.com/badco.zip', description: '综合管理 modlet' },
];
const mockPlayers = [
  { steamId: '76561198000000001', playerName: 'Steve', playtimeMinutes: 120, lastSeen: '2026-08-02T08:00:00Z' },
];
const mockBans = [
  { name: 'cheater_01', targetValue: '76561198000000099', spec: { playerName: 'Cheater', reason: 'speed hack' }, minutes: 0 },
];
const mockWhitelist = [
  { name: 'vip_01', targetValue: '76561198000000002', spec: { playerName: 'VIP' } },
];
const mockWallets = [
  { name: '76561198000000001', spec: { balance: 1000, totalDeposited: 1000, totalSpent: 0 } },
];
const mockCommands = [
  { commandName: 'home', description: '返回主城', permission: 'default', cooldownSeconds: 0 },
];
const mockScheduledTasks = [
  { name: 'daily-restart', cron: '0 0 4 * * ?', enabled: true, lastRun: null, nextRun: '2026-08-03T04:00:00Z' },
];

// 内存持久化 WebDashboard 配置 (按实例 id)
const webDashboards = {};

// ---------------------------------------------------------------------------
// 插件接口路由表 (pathname 已去掉 PLUGIN_PREFIX)
// ---------------------------------------------------------------------------
const pluginRoutes = [
  // ---- 插件元信息 ----
  { m: 'GET', p: /^\/info$/, h: () => ok0({
    gameCode: 'sdtd', gameName: '七日杀', version: '1.0.0',
    description: 'GamePlatform 七日杀服务管理插件', basePackage: 'com.gameplatform.plugin.sdtd',
    icon: '', frontendEntry: 'index.html',
  }) },
  { m: 'GET', p: /^\/info\/features$/, h: () => ok0({ rcon: true, mapManagement: true, playerManagement: true }) },

  // ---- M1 服务器状态 ----
  { m: 'GET', p: /^\/instances\/(\d+)\/status$/, h: () => ok0({
    state: 'RUNNING', uptimeSeconds: 86400, players: 3, maxPlayers: 8,
    dayNumber: 42, bloodMoonDay: 49, version: 'V1.4',
  }) },
  { m: 'GET', p: /^\/instances\/(\d+)\/players$/, h: () => ok0([
    { playerName: 'Steve', steamId: '76561198000000001', position: '100,60,200' },
  ]) },
  { m: 'GET', p: /^\/instances\/(\d+)\/blood-moon$/, h: () => ok0({ nextBloodMoonDay: 49, daysUntil: 7 }) },
  { m: 'GET', p: /^\/instances\/(\d+)\/logs$/, h: () => ok0('[00:00] Server started\n[00:01] Player Steve connected\n[00:02] Day 42 beginning') },

  // ---- M1 地图中心 ----
  { m: 'GET', p: /^\/web-dashboard\/instance\/(\d+)$/, h: (_r, _res, m) => {
    const id = m[1];
    return ok0(webDashboards[id] || { name: `web-dashboard-${id}`, spec: { dashboardUrl: '', enabled: true } });
  } },
  { m: 'PUT', p: /^\/web-dashboard\/instance\/(\d+)$/, h: (_r, _res, m, body) => {
    const id = m[1];
    webDashboards[id] = body;
    return ok0(body);
  } },

  // ---- M2 RCON 透传 ----
  { m: 'POST', p: /^\/rcon\/execute$/, h: (_r, _res, _m, body) => ok0({ output: `[RCON] ${body?.command ?? ''} -> OK (mock)` }) },
  { m: 'POST', p: /^\/rcon\/info$/, h: () => ok0({ connected: true, version: '1.0', host: 'mock-rcon' }) },

  // ---- M3 玩家管理 ----
  // 注意: 具体子路由 (bans/whitelist/teleport) 必须排在 /players/([^/]+) 通用路由之前,
  //       否则 /players/bans 会被通用单玩家路由 (GET /players/{steamId}) 抢先匹配。
  { m: 'GET', p: /^\/players\/bans$/, h: () => ok0(mockBans) },
  { m: 'POST', p: /^\/players\/bans$/, h: () => ok0({}) },
  { m: 'DELETE', p: /^\/players\/bans\/([^/]+)$/, h: () => ok0(null) },
  { m: 'POST', p: /^\/players\/bans\/execute$/, h: () => ok0({ result: 'ban applied' }) },
  { m: 'POST', p: /^\/players\/bans\/execute-remove$/, h: () => ok0({ result: 'unban applied' }) },
  { m: 'GET', p: /^\/players\/whitelist$/, h: () => ok0(mockWhitelist) },
  { m: 'POST', p: /^\/players\/whitelist$/, h: () => ok0({}) },
  { m: 'DELETE', p: /^\/players\/whitelist\/([^/]+)$/, h: () => ok0(null) },
  { m: 'POST', p: /^\/players\/whitelist\/execute$/, h: () => ok0({ result: 'whitelist applied' }) },
  { m: 'POST', p: /^\/players\/teleport$/, h: () => ok0({ result: 'teleport sent' }) },
  { m: 'GET', p: /^\/players$/, h: () => ok0(mockPlayers) },
  { m: 'GET', p: /^\/players\/([^/]+)$/, h: (_r, _res, m) => ok0(mockPlayers.find((p) => p.steamId === m[1]) || mockPlayers[0]) },
  { m: 'POST', p: /^\/players$/, h: (_r, _res, _m, body) => ok0({ ...body, steamId: body?.steamId || '76561198000000001' }) },
  { m: 'POST', p: /^\/players\/([^/]+)\/playtime$/, h: () => ok0(mockPlayers[0]) },

  // ---- M3 事件查询 ----
  { m: 'GET', p: /^\/events\/chat$/, h: () => ok0([{ playerName: 'Steve', message: 'hi', timestamp: '2026-08-02T08:01:00Z' }]) },
  { m: 'GET', p: /^\/events\/join-leave$/, h: () => ok0([{ playerName: 'Steve', action: 'join', timestamp: '2026-08-02T08:00:00Z' }]) },
  { m: 'GET', p: /^\/events\/kill-death$/, h: () => ok0([{ killer: 'Zombie', victim: 'Steve', timestamp: '2026-08-02T08:05:00Z' }]) },

  // ---- M4 指令 + 经济 ----
  { m: 'GET', p: /^\/commands$/, h: () => ok0(mockCommands) },
  { m: 'POST', p: /^\/commands$/, h: () => ok0({}) },
  { m: 'PUT', p: /^\/commands\/([^/]+)$/, h: () => ok0({}) },
  { m: 'DELETE', p: /^\/commands\/([^/]+)$/, h: () => ok0(null) },
  { m: 'GET', p: /^\/wallets$/, h: () => ok0(mockWallets) },
  { m: 'GET', p: /^\/wallets\/([^/]+)$/, h: (_r, _res, m) => ok0(mockWallets.find((w) => w.steamId === m[1]) || mockWallets[0]) },
  { m: 'GET', p: /^\/wallets\/([^/]+)\/balance$/, h: () => ok0({ balance: 1000 }) },
  { m: 'POST', p: /^\/wallets\/([^/]+)\/deposit$/, h: () => ok0({ balance: 1100 }) },
  { m: 'POST', p: /^\/wallets\/([^/]+)\/deduct$/, h: () => ok0({ balance: 900 }) },
  { m: 'PUT', p: /^\/wallets\/([^/]+)$/, h: () => ok0({}) },

  // ---- M5 计划任务 ----
  { m: 'GET', p: /^\/scheduled-tasks$/, h: () => ok0(mockScheduledTasks) },
  { m: 'POST', p: /^\/scheduled-tasks$/, h: () => ok0({}) },
  { m: 'PUT', p: /^\/scheduled-tasks\/([^/]+)$/, h: () => ok0({}) },
  { m: 'DELETE', p: /^\/scheduled-tasks\/([^/]+)$/, h: () => ok0(null) },
  { m: 'POST', p: /^\/scheduled-tasks\/([^/]+)\/trigger$/, h: () => ok0({ result: 'triggered' }) },

  // ---- M7 modlet 管理 ----
  { m: 'GET', p: /^\/mods$/, h: () => ok0(mockModlets) },
  { m: 'GET', p: /^\/mods\/catalog$/, h: () => ok0(mockCatalog) },
  { m: 'POST', p: /^\/mods\/upload$/, h: () => ok0({ result: 'uploaded' }) },
  { m: 'POST', p: /^\/mods\/install$/, h: () => ok0({ result: 'installed' }) },
  { m: 'DELETE', p: /^\/mods\/([^/]+)$/, h: () => ok0(null) },
  { m: 'POST', p: /^\/mods\/([^/]+)\/enable$/, h: () => ok0({ enabled: true }) },
  { m: 'POST', p: /^\/mods\/([^/]+)\/disable$/, h: () => ok0({ enabled: false }) },
  { m: 'GET', p: /^\/mods\/([^/]+)\/info$/, h: (_r, _res, m) => ok0({ name: m[1], modInfo: { name: m[1], version: '1.0.0', author: 'mock' } }) },

  // ---- 服务器配置 (serverconfig.xml 抽象) ----
  { m: 'GET', p: /^\/server-configs$/, h: () => ok0([{ name: 'default', status: 'DRAFT', version: 1, spec: { serverName: 'My Server', maxPlayers: 8 } }]) },
  { m: 'GET', p: /^\/server-configs\/([^/]+)$/, h: () => ok0({ name: 'default', status: 'DRAFT', version: 1, spec: { serverName: 'My Server', maxPlayers: 8 } }) },
  { m: 'POST', p: /^\/server-configs$/, h: () => ok0({}) },
  { m: 'PUT', p: /^\/server-configs\/([^/]+)$/, h: () => ok0({}) },
  { m: 'DELETE', p: /^\/server-configs\/([^/]+)$/, h: () => ok0(null) },
  { m: 'GET', p: /^\/server-configs\/instance\/(\d+)$/, h: () => ok0({ name: 'default', spec: { serverName: 'My Server', maxPlayers: 8 } }) },
  { m: 'POST', p: /^\/server-configs\/instance\/(\d+)\/from-instance$/, h: () => ok0({ name: 'default', spec: { serverName: 'My Server', maxPlayers: 8 } }) },

  // ---- 事件上报 / 指令决策 ----
  { m: 'POST', p: /^\/events\/ingest$/, h: () => ok0(null) },
  { m: 'POST', p: /^\/command-decisions\/check$/, h: () => ok0({ allowed: true, reason: 'ok', cost: 0 }) },
  { m: 'POST', p: /^\/command-decisions\/confirm$/, h: () => ok0({ confirmed: true }) },
];

// 把 ok0 定义为返回 data 的便捷函数 (供路由表内联使用)
function ok0(data) {
  return { __ok: data };
}

// ---------------------------------------------------------------------------
// standalone 实例接口 (standalone 模块自有, 返回原始数组/对象, 非 Result 信封)
// ---------------------------------------------------------------------------
async function handleStandalone(req, res, url) {
  const rest = url.pathname.slice(STANDALONE_PREFIX.length) || '/';
  if (req.method === 'GET' && rest === '/') return sendJson(res, 200, instances);
  let match = rest.match(/^\/(\d+)$/);
  if (match) {
    const id = Number(match[1]);
    if (req.method === 'GET') {
      const inst = instances.find((i) => i.id === id);
      return inst ? sendJson(res, 200, inst) : sendJson(res, 404, { message: 'not found' });
    }
    if (req.method === 'PUT') {
      const body = await readBody(req);
      const inst = instances.find((i) => i.id === id);
      if (!inst) return sendJson(res, 404, { message: 'not found' });
      Object.assign(inst, body, { id });
      return sendJson(res, 200, inst);
    }
    if (req.method === 'DELETE') return sendJson(res, 204, null);
  }
  match = rest.match(/^\/(\d+)\/(start|stop)$/);
  if (match) {
    const id = Number(match[1]);
    const inst = instances.find((i) => i.id === id);
    if (!inst) return sendJson(res, 404, { message: 'not found' });
    // start -> RUNNING, stop -> STOPPED (与真实 StandaloneInstanceController 一致)
    inst.status = match[2] === 'start' ? 'RUNNING' : 'STOPPED';
    return sendJson(res, 200, { id, status: inst.status });
  }
  if (req.method === 'POST' && rest === '/') {
    const body = await readBody(req);
    const inst = { id: nextInstanceId++, ...body, status: body?.status || 'STOPPED' };
    instances.push(inst);
    return sendJson(res, 201, inst);
  }
  // 兜底: 未匹配返回 404
  sendJson(res, 404, { message: 'not found' });
}

// ---------------------------------------------------------------------------
// 插件接口分发
// ---------------------------------------------------------------------------
async function handlePlugin(req, res, url) {
  const pathname = url.pathname.slice(PLUGIN_PREFIX.length) || '/';
  const isWrite = req.method === 'POST' || req.method === 'PUT' || req.method === 'DELETE';
  const body = isWrite ? await readBody(req) : undefined;
  for (const route of pluginRoutes) {
    if (route.m !== req.method) continue;
    const m = pathname.match(route.p);
    if (!m) continue;
    const r = await Promise.resolve(route.h(req, res, m, body));
    if (r && r.__ok !== undefined) return ok(res, r.__ok);
    return ok(res, {}); // 兜底: 未知 GET 返回空对象, 避免 UI 崩溃
  }
  // 未匹配: GET 返回空成功体, 写操作返回 null
  if (req.method === 'GET') return ok(res, {});
  return ok(res, null);
}

// ---------------------------------------------------------------------------
// 静态资源 (frontend/dist)
// ---------------------------------------------------------------------------
const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.woff2': 'font/woff2',
  '.map': 'application/json',
};

async function serveStatic(res, urlPath) {
  let rel = urlPath;
  if (rel === '/' || rel === '') rel = '/ui/';
  let filePath;
  if (rel === '/ui/' || rel === '/ui') {
    filePath = path.join(DIST_DIR, 'index.html');
  } else if (rel.startsWith('/ui/assets/')) {
    filePath = path.join(DIST_DIR, rel.slice('/ui/'.length));
  } else if (rel.startsWith('/assets/')) {
    filePath = path.join(DIST_DIR, rel.slice(1));
  } else if (rel === '/favicon.ico') {
    filePath = path.join(DIST_DIR, 'assets', 'icon.png');
  } else if (rel.startsWith('/ui/')) {
    // SPA history 回退: /ui/<route> -> index.html
    filePath = path.join(DIST_DIR, 'index.html');
  } else {
    filePath = path.join(DIST_DIR, 'index.html');
  }

  try {
    const s = await stat(filePath);
    if (s.isDirectory()) filePath = path.join(filePath, 'index.html');
    const buf = await readFile(filePath);
    const ext = path.extname(filePath).toLowerCase();
    res.writeHead(200, { 'Content-Type': MIME[ext] || 'application/octet-stream' });
    res.end(buf);
  } catch {
    // 找不到的静态资源一律回退到 index.html (SPA)
    try {
      const buf = await readFile(path.join(DIST_DIR, 'index.html'));
      res.writeHead(200, { 'Content-Type': MIME['.html'] });
      res.end(buf);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('dist not found. Run `npm run build` in frontend/ first.');
    }
  }
}

// ---------------------------------------------------------------------------
// 主请求分发
// ---------------------------------------------------------------------------
const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, `http://localhost:${PORT}`);
    if (url.pathname.startsWith(STANDALONE_PREFIX)) {
      return await handleStandalone(req, res, url);
    }
    if (url.pathname.startsWith(PLUGIN_PREFIX)) {
      return await handlePlugin(req, res, url);
    }
    // 健康检查
    if (url.pathname === '/health') {
      return sendJson(res, 200, { status: 'up' });
    }
    // 其余交给静态资源
    return await serveStatic(res, url.pathname);
  } catch (err) {
    sendJson(res, 500, { code: 1, message: String(err), data: null });
  }
});

server.listen(PORT, () => {
  console.log(`[mock-standalone] 监听 http://localhost:${PORT}/ui/  (dist=${DIST_DIR})`);
});

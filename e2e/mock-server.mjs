/**
 * SDTD 插件 E2E mock server
 *
 * 目的（ADR-0001）：作为测试基建保留，不随插件发布。让前端子应用与 API 契约
 * 可以在没有宿主、没有真实游戏服的情况下被独立验证。
 *
 * 契约来源（务必与后端保持一致）：
 *   - 信封：com.gameplatform.common.result.Result → { code, message, data, timestamp }
 *   - 前缀：SdtdConstants.API_PREFIX = /api/plugin/sdtd
 *   - 端点清单：见插件内 6 个 Controller（P0 范围，ADR-0005）
 *
 * 用法：node mock-server.mjs [port]     # 默认 18080
 */

import http from 'node:http';
import { readFile } from 'node:fs/promises';
import { existsSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.argv[2] || process.env.MOCK_PORT || 18080);

const API = '/api/plugin/sdtd';

/** Result 信封 */
const ok = (data = null) => ({ code: 200, message: '操作成功', data, timestamp: Date.now() });
const fail = (message, code = 500) => ({ code, message, data: null, timestamp: Date.now() });

// ---------- 内存态（每个进程一份，用例之间共享；如需隔离请重启 mock） ----------
const state = {
  bans: [
    { id: 'ban-1', steamId: '76561198000000001', playerName: 'Cheater', reason: '作弊', bannedAt: 1711000000000, active: true },
  ],
  whitelist: [
    { id: 'wl-1', steamId: '76561198000000002', playerName: 'VIP', addedAt: 1711000000000 },
  ],
  mods: [
    { dirName: 'Allocs_Commands_And_Teleport', name: 'Allocs Commands and Teleport', version: '1.0', enabled: true, author: 'Alloc' },
    { dirName: 'CSMM_Patrons', name: 'CSMM-Patrons', version: '3.0', enabled: false, author: 'CSMM' },
  ],
  connectionConfig: {},
};

const catalog = JSON.parse(
  await readFile(path.join(__dirname, '../plugin-7dtd-core/src/main/resources/modlet-catalog.json'), 'utf8')
);

const players = [
  { name: 'PLAYER_001', steamId: '76561198000000001', online: true, health: 100, level: 42,
    position: { x: 512, y: 64, z: -1024 }, ip: '10.0.0.11', ping: 32 },
  { name: 'PLAYER_002', steamId: '76561198000000002', online: true, health: 87, level: 17,
    position: { x: -128, y: 60, z: 256 }, ip: '10.0.0.12', ping: 55 },
];

const events = {
  chat: [
    { id: 'chat-1', instanceId: 1, playerName: 'PLAYER_001', steamId: '76561198000000001',
      message: '大家早上好', type: 'chat', createdAt: 1711000000000 },
  ],
  'join-leave': [
    { id: 'jl-1', instanceId: 1, playerName: 'PLAYER_002', steamId: '76561198000000002',
      eventType: 'join', createdAt: 1711000100000 },
  ],
  'kill-death': [
    { id: 'kd-1', instanceId: 1, killerName: 'PLAYER_001', victimName: 'PLAYER_002',
      weapon: 'gunHandgunT1Pistol', createdAt: 1711000200000 },
  ],
};

// ---------- 路由 ----------

/** 精确路径 + 方法匹配的小工具 */
function route(method, pattern, handler) {
  return { method, pattern, handler };
}

const routes = [
  // ---- Info ----
  route('GET', /^\/info$/, () => ok({ gameCode: 'sdtd', gameName: '七日杀', version: '1.0.0' })),
  route('GET', /^\/features$/, () => ok({
    dashboard: true, console: true, players: true, logs: true, events: true, mods: true,
  })),

  // ---- Dashboard ----
  route('GET', /^\/instances\/(\d+)\/dashboard$/, (m) => ok({
    runStatus: 'RUNNING',
    runStatusDesc: '运行中',
    onlinePlayers: players.filter((p) => p.online).length,
    instanceName: `sdtd-${m[1]}`,
    fps: 58,
    gameTime: { day: 12, hour: 8, minute: 30 },
    bloodMoon: { active: false, daysUntil: 5 },
  })),
  route('GET', /^\/instances\/(\d+)\/blood-moon$/, () => ok({
    gameTime: { day: 12, hour: 8, minute: 30 },
    bloodMoon: { active: false, daysUntil: 5 },
  })),

  // ---- Console ----
  route('POST', /^\/instances\/(\d+)\/console$/, (m, body) => ok({
    command: body?.command ?? '',
    output: `执行成功：${body?.command ?? ''}`,
    executedAt: Date.now(),
  })),
  route('GET', /^\/instances\/(\d+)\/console\/history$/, () => ok([
    { command: 'gettime', output: 'Day 12, 08:30', executedAt: 1711000300000 },
    { command: 'version', output: 'Alpha 21.2 (b37)', executedAt: 1711000250000 },
  ])),

  // ---- Players ----
  route('GET', /^\/instances\/(\d+)\/players$/, () => ok({ source: 'webapi', players })),
  route('POST', /^\/instances\/(\d+)\/players\/([^/]+)\/kick$/, (m) => ok({
    playerName: decodeURIComponent(m[2]), kicked: true,
  })),

  // ---- Connection config ----
  route('GET', /^\/instances\/(\d+)\/connection-config$/, (m) => {
    const saved = state.connectionConfig[m[1]] ?? {};
    return ok({
      hostId: 1,
      webPort: saved.webPort ?? 8081,
      authName: saved.authName ?? '',
      hasAuthToken: Boolean(saved.authToken),
      webDashboardUrl: saved.webDashboardUrl ?? '',
    });
  }),
  route('PUT', /^\/instances\/(\d+)\/connection-config$/, (m, body) => {
    state.connectionConfig[m[1]] = { ...state.connectionConfig[m[1]], ...body };
    return ok(null);
  }),

  // ---- Bans / whitelist ----
  route('GET', /^\/bans$/, () => ok(state.bans)),
  route('POST', /^\/instances\/(\d+)\/bans$/, (m, body) => {
    const rec = {
      id: `ban-${Date.now()}`, steamId: body?.steamId ?? '', playerName: body?.playerName ?? '',
      reason: body?.reason ?? '', bannedAt: Date.now(), active: true,
    };
    state.bans.push(rec);
    return ok(rec);
  }),
  route('POST', /^\/bans\/([^/]+)\/revoke$/, (m) => {
    const rec = state.bans.find((b) => b.id === decodeURIComponent(m[1]));
    if (!rec) return fail('封禁记录不存在', 404);
    rec.active = false;
    return ok({});
  }),
  route('GET', /^\/whitelist$/, () => ok(state.whitelist)),
  route('POST', /^\/whitelist$/, (m, body) => {
    const rec = {
      id: `wl-${Date.now()}`, steamId: body?.steamId ?? '', playerName: body?.playerName ?? '',
      addedAt: Date.now(),
    };
    state.whitelist.push(rec);
    return ok(rec);
  }),
  route('DELETE', /^\/whitelist$/, (m, body) => {
    state.whitelist = state.whitelist.filter((w) => w.steamId !== body?.steamId);
    return ok(null);
  }),

  // ---- Logs ----
  route('GET', /^\/instances\/(\d+)\/logs$/, () => ok([
    { level: 'INFO', message: 'Starting server', timestamp: 1711000000000 },
    { level: 'INFO', message: 'Game world loaded', timestamp: 1711000050000 },
  ])),

  // ---- Events ----
  route('GET', /^\/events\/chat$/, () => ok(events.chat)),
  route('GET', /^\/events\/join-leave$/, () => ok(events['join-leave'])),
  route('GET', /^\/events\/kill-death$/, () => ok(events['kill-death'])),
  route('POST', /^\/events\/ingest$/, (m, body) => {
    const type = body?.type ?? 'chat';
    const bucket = events[type === 'join' || type === 'leave' ? 'join-leave' : type] ?? events.chat;
    bucket.push({ id: `evt-${Date.now()}`, ...body });
    return ok({ received: true });
  }),

  // ---- Modlets ----
  route('GET', /^\/instances\/(\d+)\/mods$/, () => ok(state.mods)),
  route('GET', /^\/mods\/catalog$/, () => ok(catalog)),
  route('POST', /^\/instances\/(\d+)\/mods\/install-catalog$/, (m, body) => {
    const entry = catalog.find((c) => c.name === body?.name);
    if (!entry) return fail('目录中不存在该 modlet', 404);
    const rec = {
      dirName: entry.name.replace(/\s+/g, '_'), name: entry.name,
      version: entry.version, enabled: true, author: entry.author,
    };
    state.mods.push(rec);
    return ok(rec);
  }),
  route('POST', /^\/instances\/(\d+)\/mods\/([^/]+)\/enable$/, (m) => {
    const rec = state.mods.find((x) => x.dirName === decodeURIComponent(m[2]));
    if (!rec) return fail('modlet 不存在', 404);
    rec.enabled = true;
    return ok(null);
  }),
  route('POST', /^\/instances\/(\d+)\/mods\/([^/]+)\/disable$/, (m) => {
    const rec = state.mods.find((x) => x.dirName === decodeURIComponent(m[2]));
    if (!rec) return fail('modlet 不存在', 404);
    rec.enabled = false;
    return ok(null);
  }),
  route('DELETE', /^\/instances\/(\d+)\/mods\/([^/]+)$/, (m) => {
    const dir = decodeURIComponent(m[2]);
    state.mods = state.mods.filter((x) => x.dirName !== dir);
    return ok(null);
  }),
  route('GET', /^\/instances\/(\d+)\/mods\/([^/]+)\/info$/, (m) => {
    const rec = state.mods.find((x) => x.dirName === decodeURIComponent(m[2]));
    if (!rec) return fail('modlet 不存在', 404);
    return ok(rec);
  }),
];

// ---------- HTTP ----------

function send(res, status, payload, headers = {}) {
  // Buffer / 字符串按原样输出；其余对象走 JSON 信封
  let body;
  let contentType;
  if (Buffer.isBuffer(payload)) {
    body = payload;
    contentType = 'application/octet-stream';
  } else if (typeof payload === 'string') {
    body = payload;
    contentType = 'text/plain; charset=utf-8';
  } else {
    body = JSON.stringify(payload);
    contentType = 'application/json; charset=utf-8';
  }
  res.writeHead(status, {
    'Content-Type': contentType,
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': '*',
    'Access-Control-Allow-Methods': 'GET,POST,PUT,DELETE,OPTIONS',
    ...headers,
  });
  res.end(body);
}

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.woff2': 'font/woff2',
};

/** 静态资源目录：前端构建产物（可选，存在就提供，方便 UI 用例） */
const DIST = path.join(__dirname, '../frontend/dist');

async function serveStatic(res, pathname) {
  // 插件子应用在宿主里挂在 /plugin/sdtd/ui/ 下；index.html 用相对路径 ./assets/ 引用资源，
  // 因此这里把该前缀剥离后再查 dist，保证 /plugin/sdtd/ui/assets/x.js 能命中 dist/assets/x.js
  const stripped = pathname.replace(/^\/plugin\/[^/]+\/ui\/?/, '/');
  const rel = stripped.replace(/^\/+/, '') || 'index.html';
  const target = path.join(DIST, rel);
  // 防目录穿越
  if (!path.resolve(target).startsWith(path.resolve(DIST))) {
    return send(res, 403, 'Forbidden');
  }
  if (!existsSync(target)) {
    return send(res, 404, `Not found: ${pathname}`);
  }
  const buf = await readFile(target);
  const ext = path.extname(target).toLowerCase();
  return send(res, 200, buf, { 'Content-Type': MIME[ext] ?? 'application/octet-stream' });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);

  if (req.method === 'OPTIONS') return send(res, 204, '');

  if (url.pathname === '/health') {
    return send(res, 200, { status: 'ok', service: 'sdtd-mock', port: PORT });
  }

  // 插件 API
  if (url.pathname.startsWith(API)) {
    const rel = url.pathname.slice(API.length) || '/';
    const method = req.method === 'HEAD' ? 'GET' : req.method;

    let body = null;
    if (method === 'POST' || method === 'PUT' || method === 'DELETE') {
      const raw = await new Promise((resolve) => {
        const chunks = [];
        req.on('data', (c) => chunks.push(c));
        req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
      });
      if (raw) {
        try {
          body = JSON.parse(raw);
        } catch {
          body = null;
        }
      }
    }

    for (const r of routes) {
      if (r.method !== method) continue;
      const m = rel.match(r.pattern);
      if (!m) continue;
      try {
        return send(res, 200, r.handler(m, body, url, req));
      } catch (e) {
        return send(res, 500, fail(e.message));
      }
    }
    return send(res, 404, fail(`未匹配的端点: ${method} ${rel}`, 404));
  }

  // 前端静态资源（dist 不存在时给明确提示）
  if (!existsSync(DIST)) {
    return send(res, 404, `前端产物不存在：${DIST}。请先在 frontend/ 执行 npm run build。`);
  }
  const rel = url.pathname === '/' ? '/index.html' : url.pathname;
  if (existsSync(path.join(DIST, rel.replace(/^\/+/, '')))) {
    return serveStatic(res, rel);
  }
  // SPA fallback
  return serveStatic(res, '/index.html');
});

server.listen(PORT, () => {
  console.log(`[sdtd-mock] listening on http://127.0.0.1:${PORT}`);
  console.log(`[sdtd-mock] plugin API: ${API}/*`);
  console.log(`[sdtd-mock] static dir: ${DIST}`);
});

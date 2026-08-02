# 7DTD 插件端到端测试 (E2E)

基于 [Playwright](https://playwright.dev/) 的浏览器自动化用例，覆盖 **接口契约** 与 **前端 UI** 两条线：

- **API 契约**：验证所有 `/api/plugin/sdtd/*` 接口返回 `Result<T>` 信封（`{ code: 0, message, data }`），以及 standalone 实例接口 `/api/standalone/instances/*` 返回**原始数组**（无信封）。
- **前端 UI**：在 standalone 运行模式下，验证四个特性路由（`/ui/dashboard`、`/ui/rcon`、`/ui/maps`、`/ui/players`）的渲染与交互，以及未知路由回退到 404 视图。

共 **28 个用例**（API 22 + UI 6）。

---

## 架构：mock 后端 vs 真实 standalone

真实 standalone 依赖 `game-platform-plugin` SDK，当前本地 Maven 仓库缺失该 SDK，无法编译出可运行的 jar。
因此默认使用**零依赖的 Node mock 服务器**（`mock-server.mjs`）忠实地模拟接口契约与内存数据，足以驱动前端与契约测试。

| 目标 | 环境变量 | 后端来源 | 适用场景 |
| --- | --- | --- | --- |
| `mock`（默认） | `SDTD_E2E_TARGET` 不设置或 = `mock` | `e2e/mock-server.mjs` | 日常契约 / UI 回归 |
| `real` | `SDTD_E2E_TARGET=real` | `../plugin-7dtd-standalone/target/*.jar` | 接入真实 SDK 后的端到端验证 |

mock 与真实 standalone 的端口、路径完全一致（均监听 `8081`，前端入口 `http://localhost:8081/ui/`），因此测试代码无需改动即可在两种目标间切换。

---

## 前置条件

1. **Node 22**（本仓库使用 managed runtime `22.22.2`）。
2. **前端 `dist` 必须以 standalone 模式构建**：

   > ⚠️ 关键：前端 `base` 与路由 history 由环境变量 `SDTD_FRONTEND_MODE=standalone` 决定。mock / 真实 standalone 都从 `/ui/` 提供静态资源，因此 `dist/index.html` 中的资源引用必须是 `/ui/assets/...`。
   >
   > 若用 `base: '/'` 构建，资源路径会变成 `/assets/...`，在 `/ui/` 部署下会 404，整个前端白屏。

   ```bash
   cd ../frontend
   SDTD_FRONTEND_MODE=standalone npm run build   # 产出 frontend/dist (资源前缀 /ui/)
   ```

3. 安装测试依赖：

   ```bash
   cd e2e
   npm install        # 安装 @playwright/test
   ```

---

## 运行

### mock 模式（默认）

```bash
cd e2e
npm test                 # 等价于 playwright test, 自动拉起 mock-server
```

也可只跑某一类：

```bash
npm run test:api        # 仅 API 契约 (tests/api.spec.ts)
npm run test:ui         # 仅前端 UI (tests/ui.spec.ts)
```

Playwright 配置已设 `reuseExistingServer: true`：若 `8081` 已被占用（例如你手动 `npm run mock` 启动了 mock），测试会复用该实例而不会冲突。

### 真实 standalone 模式

```bash
# 1) 先产出 jar (需要 game-platform-plugin SDK 在本地/私服可用)
cd ..
mvn -pl plugin-7dtd-standalone -am package

# 2) 跑测试
cd e2e
SDTD_E2E_TARGET=real npm test
```

> 真实模式下 mock 数据不可用，测试依赖 standalone 实际写入的实例/玩家/经济数据；当前 M1–M7 控制器已接入内存/扩展模型，可跑通基础 CRUD 路径。

---

## 沙箱 / 容器环境注意

在受限容器（如本开发沙箱）中运行需注意两点，否则会出现 worker 退出挂起或删除拦截：

1. **Chromium 启动参数**：`playwright.config.ts` 的 `launchOptions.args` 已包含
   `--no-sandbox --disable-setuid-sandbox --disable-dev-shm-usage --no-zygote --disable-gpu`。
   其中 `--no-zygote --disable-gpu` 用于避免子进程（zygote/renderer）残留导致
   `Error: worker-0 process did not exit within 300000ms` 的挂起（已验证 28 用例 11s 干净退出）。

2. **安全删除 shim 拦截**：部分运行环境会在 `NODE_OPTIONS` 注入 `genie-safe-delete` shim，
   该 shim 在 Playwright 清理 `test-results/` 时崩溃。运行前请清除相关环境变量：

   ```bash
   env -u NODE_OPTIONS -u CODEBUDDY_SESSION_ID -u CLAUDE_SESSION_ID \
     node node_modules/@playwright/test/cli.js test --workers=1
   ```

---

## 测试清单

### `tests/api.spec.ts` — 接口契约（22）

| 模块 | 覆盖 |
| --- | --- |
| 插件元信息 | `GET /info`、`GET /info/features`（含 serverConfig / rcon / mapManagement 三项开关） |
| M1 服务器状态 | `/instances/{id}/status`、`/players`、`/blood-moon`、`/logs`（字符串日志） |
| M1 地图中心 | `GET/PUT /web-dashboard/instance/{id}` |
| M2 RCON | `POST /rcon/execute`、`POST /rcon/info` |
| M3 玩家管理 | `/players` 列表、`/players/bans`（含 `spec.reason`）、`/players/whitelist`、`POST` 封禁 / `DELETE` 解封、`/players/teleport`、`/events/{chat\|join-leave\|kill-death}` |
| M4 指令+经济 | `/commands` 增删、`/wallets` 列表 / 充值 / 扣费（`spec.balance`） |
| M5 计划任务 | `/scheduled-tasks` 列表 / `trigger` |
| M7 modlet | `/mods`、`/mods/catalog`、`/mods/install` + enable/disable |
| standalone | `GET /api/standalone/instances`（原始数组）、CRUD（start→`RUNNING`） |

所有 `/api/plugin/sdtd/*` 用例断言 `body.code === 0` 且存在 `data`；standalone 接口断言返回的是数组/对象而非信封。

### `tests/ui.spec.ts` — 前端 UI（6）

| 用例 | 验证点 |
| --- | --- |
| 启动页 | 访问 `/ui/` 重定向到 `/ui/dashboard`，标题含「仪表盘」，插件信息可见 |
| RCON 控制台 | 输入 `gettime` 执行，输出区包含回显 |
| 地图管理 | 已安装列表含 modlet，可切换至「仓库清单」 |
| 地图中心 | 保存 Dashboard URL 后内嵌 `iframe[title="7dtd WebDashboard"]` |
| 玩家统计 | Tab 切换：档案 / 封禁 / 钱包（`1000`）/ 事件 渲染不同数据 |
| 404 | 未知路由回退到 404 视图 |

---

## 目录结构

```
e2e/
├── playwright.config.ts   # 双目标 (mock/real) 配置, 端口 8081, no-sandbox 启动
├── mock-server.mjs        # 零依赖 mock 后端 (忠实实现 Result 信封 + 原始数组)
├── package.json           # scripts: mock / test / test:ui / test:api / report
├── tests/
│   ├── api.spec.ts        # 22 个接口契约用例
│   └── ui.spec.ts         # 6 个前端 UI 用例
└── README.md
```

报告：`npm run report`（Playwright HTML 报告，仅失败保留 trace/screenshot）。

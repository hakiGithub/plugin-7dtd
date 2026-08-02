---
name: gameplatform-plugin-dev
description: GamePlatform 游戏服务器管理平台的插件开发与排查技能。在为本平台（backend/plugin + PF4J + Wujie 微前端）开发新游戏插件、排查插件加载/菜单/持久化/任务问题、或更新 docs/PLUGIN_DEV_GUIDE.md 时使用。涵盖扩展点（GameEnhancementExtension/TaskHandlerExtension）、ExtensionClient 持久化、宿主服务面（HostQueryService/InstanceQueryService/InstanceFileService/FileAccessService）、菜单生成机制、前端三运行模式、standalone 模式、异常体系。权威来源为 backend/plugin/ 与 docs/PLUGIN_DEV_GUIDE.md。
agent_created: true
---

# GamePlatform 插件开发

## 概述

本技能为 GamePlatform 平台（PF4J + Spring 子容器 + Wujie 微前端）的插件开发与排查提供程序性知识。完整开发指南见 `docs/PLUGIN_DEV_GUIDE.md`（现行版本）；接口签名速查见 `references/sdk_reference.md`；非显而易见的陷阱见 `references/gotchas.md`。

## 何时使用

- 为本平台开发新游戏插件（plugin-{gameCode}）
- 排查插件加载失败、菜单不显示/白屏、持久化越权、任务卡死等问题
- 更新或校对 `docs/PLUGIN_DEV_GUIDE.md` 与代码一致性
- 实现/调试 TaskHandler、ExtensionClient、宿主服务调用

## 关键架构事实（必读）

1. **插件三形态**：纯后端 / 纯前端（当前无实现，预留）/ 双端。
2. **菜单由宿主生成，非插件声明**：`PluginFrameworkServiceImpl.buildDefaultMenus()` 据扩展点 `getManifest()` 的 `features` map（`rcon`/`mapManagement`/`playerManagement`）生成菜单；插件声明的 `frontend.menus` 被忽略。详见 `references/gotchas.md`。
3. **前端三运行模式**：`detectMode()` → wujie(hash 路由) / dev(`/`) / standalone(`/ui/`)。
4. **持久化唯一入口**：`ExtensionClient`，绑定 pluginId，自动 `group_name`+`kind` 身份过滤。`PluginContext`（v3.0+）仅持元数据，不持数据访问。
5. **双端配对链路**：features → 宿主 buildDefaultMenus → `/api/pf4j/plugin/{gameCode}/manifest` → 主应用侧边栏 → Wujie 加载子应用。子应用路由 path 必须与宿主菜单 path 对齐。

## 开发流程（分层）

### 第 1 层：最小后端插件

1. 建 Maven 模块 `plugin-{gameCode}`，依赖 `game-platform-plugin`（`provided` scope）。
2. 写 `plugin.properties`（必填 `plugin.id`/`plugin.class`/`plugin.version`，可选 `plugin.gameCode`/`plugin.basePackage`）。
3. 写 `{GameCode}Plugin extends Plugin`（PF4J 入口，仅生命周期日志）。
4. 写 `@Extension {GameCode}Extension implements GameEnhancementExtension`，实现 `getGameCode`/`getGameName`/`getVersion`/`getDescription`/`getBasePackage`。
5. 打包单 JAR 放入主应用 `plugins/`，启动后 `GET /api/pf4j/plugin/{gameCode}/manifest` 验证。

### 第 2 层：持久化与控制器

1. 定义业务 `Spec`（POJO）+ `{Resource} extends AbstractExtension<Spec>`，标 `@ExtensionModel(strategy=...)`。
2. 控制器路径必须以 `/api/plugin/{gameCode}/` 开头；注入 `ExtensionClient` 做 CRUD（方法全集见 `references/sdk_reference.md`）。
3. 需读主机/实例/文件时注入宿主服务面（§第 3 层）。

### 第 3 层：宿主服务面

- `HostQueryService`：主机详情 + 资源监控。
- `InstanceQueryService`：实例查询 + 启停重启 + 日志 + 控制台命令。
- `InstanceFileService`：实例感知文件 SPI，自动路由 SFTP/docker exec；`relativePath` 相对游戏数据根目录，禁止 `..`。
- `FileAccessService`：主机级 SFTP + `executeCommand`。

签名见 `references/sdk_reference.md` §宿主服务面。

### 第 4 层：异步任务

1. 写 `TaskHandler implements`，实现 `getType`/`execute`/`isRetryable`/`getMaxRetryCount`/`getDefaultTimeoutMs`/`onSubmit`。
2. 写 `@Component TaskHandlerExtension`，构造时缓存 `Map<taskType, TaskHandler>`。
3. 注入 `TaskService` 提交任务（`source` 自动填 gameCode 大写）。
4. `execute` 循环必须检查 `isCancelled()`/`isTimeout()`；进度用 `reportProgress`（已节流）。

### 第 5 层：前端子应用（双端插件）

1. 建 `plugin-{gameCode}/frontend`（Vue 3 + Vite），`utils/runtime.ts` 实现 `detectMode()`。
2. `router/index.ts` 路由 path 必须与宿主 `buildDefaultMenus` 生成的菜单 path 严格对齐。
3. Wujie 模式用 `createWebHashHistory()`；通过 `window.$wujie.props` 读初始数据，`window.$wujie.bus` 收发事件。
4. standalone 模式需 `plugin-{gameCode}-standalone` 子模块提供宿主服务独立实现（参考 plugin-l4d2-standalone）。

## 排查速查

| 症状 | 先查 |
|---|---|
| 插件加载失败 | `PluginLoadException`；依赖 gameCode 是否已加载；`plugin.properties` 必填项 |
| 菜单不显示 | `getManifest()` 的 `features` 是否声明；查宿主 `buildDefaultMenus` 逻辑 |
| 菜单点击白屏 | 子应用路由 path 与宿主菜单 path 是否对齐 |
| 持久化越权报错 | 是否用了未声明的 `@ExtensionModel` 类；`ExtensionClient` 绑定 pluginId |
| update 报版本冲突 | `OptimisticLockException`；重新 `get` 拿 version 再更新 |
| 任务卡死 | `execute` 是否漏检 `isCancelled`/`isTimeout` |
| 文件操作 IllegalArgumentException | `relativePath` 含 `..` 越界 |

## 参考实现

`backend/plugin-l4d2/` 是完整双端参考实现（core / standalone / frontend 三件套）。开发新插件时对照其 `L4D2Extension`、`L4D2Plugin`、`plugin.properties`、`extension/` 资源类、`frontend/src/router/index.ts`。

## 资源

- `references/sdk_reference.md` — 扩展点、ExtensionClient、宿主服务面、PluginManifestVO、PluginConstants 接口签名速查。
- `references/gotchas.md` — 菜单机制陷阱、路径对齐、异常层级、文件路径安全、任务约束等非显而易见要点。
- `docs/PLUGIN_DEV_GUIDE.md` — 完整开发指南（权威）。

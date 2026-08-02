# 插件开发陷阱与要点

## 1. 菜单机制（最易踩坑）

**菜单不是插件声明的，是宿主生成的。**

- 插件 `getManifest()` 里写的 `frontend.menus` 列表**被忽略**，仅作元数据透传。
- 实际菜单由 `backend/core/.../PluginFrameworkServiceImpl.buildDefaultMenus(gameCode, extension)` 生成，依据是 `getManifest()` 返回的 `features` map：
  - `rcon=true` → "RCON 控制台"(`/rcon`)
  - `mapManagement=true` → "地图管理"(`/maps`, requireInstance=true) + "地图中心"(`/map-center`, requireInstance=false)
  - `playerManagement=true` → "玩家统计"(`/player-stats`)
  - 另加固定菜单：仪表盘/系统监控/服务器信息/服务器配置/重启管理/备份还原/日志
- `MenuConfig.requireInstance` 由宿主设置，控制前端是否弹实例选择框（true=需 instanceId，false=纯资源页）。
- **要新增菜单必须改宿主 `buildDefaultMenus()`**，当前仅 L4D2 适用。

## 2. 前端路由 path 必须与宿主菜单 path 对齐

子应用 `frontend/src/router/index.ts` 的路由 path 必须与 `buildDefaultMenus` 生成的菜单 path **完全一致**，否则点击菜单白屏。例如菜单有 `/map-center`，路由表必须有对应 `/map-center`。

## 3. 前端三运行模式

`detectMode()`（`frontend/src/utils/runtime.ts`）：
- `wujie`：`window.__POWERED_BY_WUJIE__` 或 `props.mode==='wujie'` → `createWebHashHistory()`
- `dev`：`import.meta.env.DEV` → `createWebHistory('/')`
- `standalone`：其余 → `createWebHistory('/ui/')`

主应用可通过 Wujie `props.route` 指定子应用初始路由。

## 4. 前后端通信（Wujie）

- 初始数据：主应用经 Wujie `props` 下发（instanceId、token 等）。
- 运行时事件：`window.$wujie.bus.$on/$emit`。
- 旧 postMessage 通信仅兼容，新代码用 Wujie bus。

## 5. PluginContext 不再持数据访问

v3.0+ 起 `PluginContext` 仅持元数据（`getPluginId`/`getGameCode`/`getGameName`/`getVersion`/`getCustomProperties`）。持久化一律走子容器注入的 `ExtensionClient`。

## 6. ExtensionClient 身份隔离

- 绑定 pluginId，所有方法自动注入 `group_name = pluginId` 过滤。
- 只能访问本插件已声明的 `@ExtensionModel` 资源类。
- 插件 A 无法访问插件 B 数据，无例外。
- `update` 需带读到的 `version`（乐观锁）；并发改写抛 `OptimisticLockException`，需重新 `get`。

## 7. 文件路径安全（InstanceFileService）

- `relativePath` 相对实例"游戏数据根目录"，用正斜杠。
- Native/LinuxGSM：根目录 = `instance.installPath`
- Docker 类：根目录 = 容器内工作目录（`runtimeMetadata.containerWorkDir`）
- **禁止 `..`**，越界抛 `IllegalArgumentException`。

## 8. 异常层级

```
PluginException (基类, 持 pluginId)
├── PluginLoadException          加载失败（DDL/依赖）
├── PluginConfigException        配置缺失
└── PluginPathConflictException  控制器路径冲突（含 conflictPath + existingPluginId）

ExtensionStoreException (扩展资源存储基类)
├── DuplicateExtensionException  create 时 name 冲突
├── OptimisticLockException      update 时 version 不匹配
└── ExtensionNotFoundException   get/update/delete 目标缺失
```

> ⚠️ 文档历史曾误用 `PluginDataAccessException`，该类**不存在**于 backend。数据访问异常用 `ExtensionStoreException` 体系。

## 9. 任务 Handler 约束

- Handler 必须**无状态**，状态通过 `TaskContext` 传递。
- `TaskHandlerExtension` 标 `@Component`，`getTaskHandlers()` 返回的 Map 在构造时一次性创建缓存。
- `source` 由框架自动填 gameCode 大写，插件不要手动设。
- `execute` 循环必须定期检查 `isCancelled()`/`isTimeout()`，命中即 return `TaskResult.failure`。
- 不要在 `execute` 吞 `InterruptedException`（重设中断标志退出）。
- 不要在 `finally` 调 `reportProgress`（终态已强制刷盘）。
- payload 序列化上限 64KB；TaskResult 数据上限 256KB；日志每任务最多 500 条。
- `maxRetryCount`：幂等任务=3，有副作用任务=1。

## 10. 控制器路径冲突

两个插件注册相同 URL → `PluginPathConflictException` 阻止加载。规避：路径严格按 `/api/plugin/{gameCode}/` 前缀，`gameCode` 全局唯一。

## 11. standalone 模式

`plugin-{gameCode}-standalone` 提供独立 Spring Boot 应用 + 宿主服务独立实现（`StandaloneHostQueryService`/`StandaloneInstanceQueryService`/`StandaloneFileAccessService`/`StandaloneExtensionClient`），使插件脱离主应用运行。前端经 `/api/standalone/*` 取实例，实例信息存 localStorage。参考 `plugin-l4d2-standalone`。

## 12. 版本与维护

- `docs/PLUGIN_DEV_GUIDE.md` 始终最新版，顶部标版本号 + "对齐主应用版本/commit"。
- 主版本变更（破坏性 API 改动）→ 旧版归档为 `docs/PLUGIN_DEV_GUIDE_V{N}.md`。
- minor 变更只更 changelog。
- 接口签名以 `backend/plugin/` 源码为权威，新增即补登记。

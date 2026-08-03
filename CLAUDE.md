# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

GamePlatform 平台的七日杀 (7 Days to Die) 服务管理插件 (gameCode `sdtd`)。PF4J 插件 + Vue3 微前端 + standalone 三件套，移植自开源面板 CSMM 的 M1–M8 模块（跳过 M6 Discord）。权威开发指南见 `docs/PLUGIN_DEV_GUIDE.md`（对齐主应用 backend/），接口速查与陷阱见 `.workbuddy/skills/gameplatform-plugin-dev/`（`sdk_reference.md` / `gotchas.md`），设计决策见 `docs/adr/`。

## 常用命令

```bash
# 构建 (顺序强制: 先前端后 Maven, 缺 frontend/dist 会因拷贝失败)
cd frontend && npm install && npm run build     # vue-tsc 类型检查 + vite build
cd .. && mvn -DskipTests package                # prepare-package 自动把 dist 拷进 JAR 的 ui/

# 前端开发 (dev 模式, /api 代理到 http://localhost:8080, 可用 SDTD_DEV_BACKEND 覆盖)
cd frontend && npm run dev

# standalone 运行 (脱离主应用调试, 端口强制 8081)
java -jar plugin-7dtd-standalone/target/plugin-7dtd-standalone-1.0.0-SNAPSHOT.jar
# → http://localhost:8081/ui/

# E2E (Playwright, 28 用例: API 契约 22 + 前端 UI 6) — 无 Java 单元测试
cd e2e && npm install && npm test               # 默认 mock 目标
npm run test:api / npm run test:ui              # 分套件跑
SDTD_E2E_TARGET=real npm test                   # 真实 standalone jar (需先 mvn package)
npm run report                                  # Playwright HTML 报告
```

要点：
- **E2E 前端必须以 standalone 模式构建**：`SDTD_FRONTEND_MODE=standalone npm run build`，否则 `dist` 资源前缀是 `/assets/` 而非 `/ui/assets/`，在 `/ui/` 部署下 404 白屏。
- 宿主 SDK (`game-platform-plugin` / `game-platform-api` 1.0.0) 不在公网仓库，需本地仓库 `D:/program/ai/game_platform_manger/backend/.m2-repo`（core 为 provided scope，仅 standalone 需要 compile）。
- 沙箱环境跑 Playwright/构建需 `env -u NODE_OPTIONS ...` 清除安全删除 shim；Bash 工具对 playwright 非 0 退出会吞 stdout 杀进程树，判断成败以写入文件的日志为准。

## 架构

**双 Maven 模块**（父 `pom.xml`）：
- `plugin-7dtd-core` — PF4J 插件本体。`SdtdPlugin`（生命周期日志）+ `@Extension SdtdExtension implements GameEnhancementExtension`（宿主识别入口，`getManifest()` 的 `features` map 决定宿主生成哪些菜单）+ 18 个 `controller/` + `extension/` 持久化资源 + `service/` + `scheduler/`。`plugin.properties` 声明 plugin.id/class/version。
- `plugin-7dtd-standalone` — Spring Boot 应用，`@ComponentScan` 复用 core 的控制器，`standalone/service/impl/` 提供宿主服务面的内存占位实现（`StandaloneInstanceStore` 内存实例 + `StandaloneExtensionClient` 内存持久化），端口固定 8081，前端从 `classpath:/ui/` 服务。

**前端**（`frontend/`，Vue3 + Vite + Pinia + vue-router）：三运行模式由 `SDTD_FRONTEND_MODE` 环境变量 + `utils/runtime.ts` 的 `detectMode()` 决定 —— `wujie`（hash 路由，宿主嵌入）/ `dev`（base `/`）/ `standalone`（base `/ui/`）。`api/index.ts` 的 axios 拦截器统一解包宿主 `Result<T>` 信封（`code===0 || code===200` 视为成功）。

**数据流**：控制器只调注入的宿主服务面（`InstanceQueryService`/`InstanceFileService` 等，由宿主 Spring 子容器注入，`@Autowired` 即可）或 `ExtensionClient` 做持久化。业务数据以 `@ExtensionModel` 资源持久化：`Sdtd{Resource} extends AbstractExtension<Spec>`，`strategy=SHARED`（extensions 表，按 pluginId 逻辑隔离）用于业务资源，事件日志（Chat/JoinLeave/KillDeath）用 `MODEL_ISOLATED`（独立表）。**插件没有 JdbcTemplate/DataSource，禁止直接拼 SQL**。

**接口契约**：控制器统一返回 `com.gameplatform.common.result.Result<T>`（真实 SDK 成功 code=200），异常由 `SdtdExceptionHandler`（@RestControllerAdvice）兜底。E2E 的 `e2e/mock-server.mjs`（零依赖 Node）忠实模拟该信封 + standalone 原始数组，mock 与真实 standalone 端口/路径完全一致（8081、`/ui/`）。

## 关键约束（不可不知）

- 控制器路径必须以 `/api/plugin/sdtd/` 开头，否则 `PluginPathConflictException` 拒绝加载。
- `ExtensionClient` 绑定 pluginId，跨插件数据访问无例外；`update` 必须带读到的 `version`（乐观锁），冲突抛 `OptimisticLockException` 需重新 `get`。
- `InstanceFileService.relativePath` 禁止 `..`，越界抛 `IllegalArgumentException`。
- `TaskHandler.execute` 循环必须检查 `isCancelled()`/`isTimeout()`；Handler 必须无状态，`source` 由框架填 gameCode 大写。
- 前端路由 path 必须与宿主 `buildDefaultMenus()` 输出严格对齐（菜单由宿主生成，插件 `frontend.menus` 声明被忽略）；standalone 下重定向必须用命名路由 `{ name: 'dashboard' }`，绝对路径 `/dashboard` 会丢 `/ui/` 前缀。
- 7DTD 命令输出解析（`listplayers`/`gettime` 正则）依赖游戏版本，解析失败回退原始文本；`serverconfig.xml` 相对实例根目录的路径按 deployType 可能变化，当前假定 `"serverconfig.xml"` 待接入主应用后校准。
- 跨套件共享态污染：E2E API 套件会改写数据，测试须自清理（bans/钱包用独立 key），不要碰演示种子数据，否则 UI 套件断言失败。

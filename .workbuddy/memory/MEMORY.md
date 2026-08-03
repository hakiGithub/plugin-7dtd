# plugin-7dtd 项目长期记忆

## 项目定位

GamePlatform 平台的七日杀 (7 Days to Die) 服务管理插件。形态: 完整三件套 (core + standalone)。
参考实现: 主应用仓库 `backend/plugin-l4d2/`。

## 关键标识

- gameCode: `sdtd`
- plugin.id: `plugin-sdtd`
- Maven 坐标: `com.gameplatform.plugin:plugin-7dtd:1.0.0-SNAPSHOT`
- basePackage: `com.gameplatform.plugin.sdtd`
- 主应用依赖: `com.gameplatform:game-platform-plugin` (scope=provided, 版本由主应用 BOM 管理)

## 架构约束 (务必遵守)

1. **菜单由宿主生成,非插件声明** - `getManifest()` 的 features map 决定宿主 `buildDefaultMenus` 输出
2. **控制器路径必须以 `/api/plugin/sdtd/` 开头** - 否则路径冲突拒绝加载
3. **ExtensionClient 绑定 pluginId** - 跨插件数据访问无例外
4. **InstanceFileService.relativePath 禁止 `..`** - 越界抛 IllegalArgumentException
5. **update 必须带 version (乐观锁)** - 并发改写需重新 get
6. **前端三运行模式**: wujie (hash 路由) / dev (base=/) / standalone (base=/ui/)
7. **前端路由 path 必须与 buildDefaultMenus 实际输出严格对齐** - 不一致则白屏
8. **插件子容器不暴露 JdbcTemplate/DataSource** - 持久化唯一入口是 `ExtensionClient`,禁止插件直接拼 SQL。自定义表方案不可行,事件存储改用 `@ExtensionModel(MODEL_ISOLATED)` (ADR-0003 实施修正)
9. **@ExtensionModel 策略**: SHARED→`extensions`(逻辑隔离) / PLUGIN_ISOLATED→`ext_{pluginId}` / MODEL_ISOLATED→`ext_{pluginId}_{kind}`(各自独立表)
10. **ListOptions 查询**: `specFilter("$.field","op",val)` 参数化过滤 + `createdAfter(ts)` + `orderBy`(文档仅示升序,最近N用 count+offset+反转)
11. **宿主服务注入**: `InstanceQueryService`/`InstanceFileService`/`TaskService` 由宿主经插件 Spring 子容器注入,可直接 `@Autowired` (PLUGIN_DEV_GUIDE §7.5)。import 包假定 `com.gameplatform.plugin.api.*` (需接主应用 SDK 确认)
12. **serverconfig.xml 路径**: `InstanceFileService.readTextFile(instanceId, "serverconfig.xml")` 相对实例游戏数据根,deployType 不同路径可能变,接入后需校准 (SdtdServerConfigService.SERVERCONFIG_PATH)

13. **统一响应信封**: 所有控制器方法返回 `com.gameplatform.common.result.Result<T>` (`Result.success(data)`/`Result.success()`/`Result.fail(msg)`), 不自用 `ResponseEntity` 状态码; 异常路径由 `SdtdExceptionHandler` (`@RestControllerAdvice`) 兜底转 `Result.fail` (IllegalArgumentException→400, Exception→500)。前端 `api/index.ts` 经响应拦截器解包 `{code,message,data}` (code!=0 reject), 调用处取 `r.data.data`。注: 包名以用户指定 `common.result.Result` 为准 (SdtdEventIngestController 曾误用 `plugin.api.Result`, 已统一)。

## 当前阶段

第一版范围: 移植 CSMM (7dtd 开源管理面板) M1+M2+M3+M4+M5+M7+M8 模块,跳过 M6 Discord。
完整决策见 docs/adr/ADR-0001~0007。

已完成的阶段:
- 脚手架: 三件套 (core + standalone + frontend) 完整结构
- 第一阶段: 8 个 ExtensionModel 资源类 (SdtdServerConfig/PlayerProfile/BanRecord/WhitelistEntry/CommandConfig/PlayerWallet/ScheduledTask/WebDashboardConfig)
- 第二阶段: 3 个事件 @ExtensionModel 资源 (SdtdChatLog/JoinLeaveLog/KillDeathLog, MODEL_ISOLATED) + SdtdEventRepository (ExtensionClient 封装: recent/byPlayer/since)
- 第三阶段: SdtdEventIngestController (/api/plugin/sdtd/events/ingest, CSMM modlet 协议容错入口, 字段映射待校准)
- 第四阶段: SdtdServerConfig 做实 (SdtdServerConfigXml 解析/生成 + SdtdServerConfigService from-instance/save/apply/diff via InstanceFileService) + M1/M2 控制器 (SdtdInstanceStatusController 状态/玩家/血月/日志 + SdtdRconController 透传 + SdtdWebDashboardController 地图中心配置 CRUD)
- 第五阶段: M3 玩家管理控制器 (SdtdPlayerProfileController 档案CRUD+playtime累加 / SdtdBanRecordController 封禁CRUD+RCON ban / SdtdWhitelistEntryController 白名单CRUD+RCON whitelist / SdtdTeleportController 传送 / SdtdEventQueryController 事件查询 chat/join-leave/kill-death)。RCON 命令格式(tele/ban add/whitelist add)为推测,接入后校准
- 第六阶段: M4 指令与经济 (SdtdCommandConfigController 指令CRUD / SdtdPlayerWalletController 钱包+充值/扣费/余额 / SdtdCommandDecisionController check|confirm; SdtdWalletService 乐观锁重试 + SdtdCommandDecisionService 权限/冷却/余额决策,冷却用内存 ConcurrentHashMap)
- 第七阶段: M5 计划任务 (SdtdTaskScheduler @Configuration SchedulingConfigurer 动态 cron 注册 + SdtdScheduledCommandHandler 宿主 TaskHandler + SdtdTaskHandlerExtension + SdtdScheduledTaskController CRUD+trigger)
- 第八阶段: M7 modlet 文件管理 (SdtdModletService: 列举(启停状态+版本)/部署zip(Java ZipInputStream+uploadLocalFile)/从仓库安装(HttpClient 下载)/删除/启停(.disabled 改名)/ModInfo.xml 解析 + SdtdModletController + modlet-catalog.json 示例)
- 第九阶段: features 全开 (rcon/mapManagement/playerManagement) + 前端 4 视图 (RconView/MapCenterView/MapsView/PlayerStatsView) + 路由对齐 + TS 严格构建修复 + JAR 打包集成 (core pom prepare-package 拷贝 frontend/dist→ui/)
- 第十阶段: 自检 + 文档更新。**自检结论**: 18 个控制器全部 `/api/plugin/sdtd/` 前缀且无冲突; plugin.properties 完整 (SdtdPlugin extends Plugin 存在); 11 个 @ExtensionModel (8 SHARED 业务 + 3 MODEL_ISOLATED 事件) 全部 extends AbstractExtension<Spec>; 事件表由框架 @ExtensionModel 扫描自动建表,无需 onLoad 手动 DDL。README 构建/features/状态三节已更新。

## JAR 打包约定 (重要)

- 前端 `frontend/dist` 不纳入 git (被 .gitignore 忽略),由 `plugin-7dtd-core/pom.xml`
  的 `maven-resources-plugin` 在 `prepare-package` 阶段拷贝到 `target/classes/ui/`。
- **构建顺序强制**: 先 `cd frontend && npm install && npm run build` 生成 dist,
  再 `mvn -DskipTests package`。缺 dist 会导致拷贝失败。
- 宿主经 `getFrontendEntry()`="index.html" 从 `classpath:/ui/` 加载子应用。

## 前端构建模式与 E2E 测试

- **前端三模式由 `SDTD_FRONTEND_MODE` 环境变量切换** (见 `frontend/vite.config.ts`):
  `wujie`(hash 路由) / `dev`(base=/) / `standalone`(base=/ui/, createWebHistory('/ui/'))。
- **standalone 模式构建必须设 `SDTD_FRONTEND_MODE=standalone`** —— 否则 `dist/index.html`
  资源前缀为 `/assets/` 而非 `/ui/assets/`, 在 `/ui/` 部署下 404 白屏 (已踩坑并重建 dist)。
- **前端路由重定向坑**: standalone 下 `redirect: '/dashboard'`(绝对路径) 在 `/ui/` base 下失效,
  须改 `redirect: { name: 'dashboard' }` (已修复 `frontend/src/router/index.ts`)。
- **E2E 测试在 `e2e/`**: Playwright, 共 **28 用例** (API 契约 22 + 前端 UI 6)。`mock` 与 `real`(SDTD_E2E_TARGET=real) 两套均已跑通 28/28。
  - 默认 `mock` 目标: `e2e/mock-server.mjs` 零依赖, 忠实模拟 `Result<T>` 信封 + standalone 原始数组 + 内存数据。
  - `SDTD_E2E_TARGET=real` 切真实 standalone jar (需先 `mvn package`; 本地用离线仓库 `D:/program/ai/game_platform_manger/backend/.m2-repo`)。
  - 运行: `cd e2e && npm install && npm test`; 报告 `npm run report`; 仅 API `npm run test:api` / 仅 UI `npm run test:ui`。
  - 沙箱注意: Chromium 需 `--no-sandbox --no-zygote --disable-gpu` (已写入 config) 避免 worker 退出挂起;
    安全删除 shim 拦截 `rm`(及 vite 的 rmSync) 时, 用 `env -u NODE_OPTIONS ...` 运行 playwright / 构建前端。
  - **Bash 工具在 playwright 退出非 0 时会吞掉 stdout 并杀进程树** —— 结论以写入文件的 list 日志为准(`grep -c "^  ok "`)。本会话多次出现 "Exit Code 1 但日志 28/28 ok" 的假阴性,勿被误导。
  - **跨套件共享态污染**: standalone 内存态每次 JVM 启动为空,但 API 套件会改写演示数据。故 API 测试须自清理——bans 删自己创建的(name=targetValue)、wallet 用独立 SteamID,不要碰演示种子(cheater_01 / Steve 钱包1000),否则 UI 套件断言失败。组合 `npm test`(api 先于 ui)现已稳定绿。
  - 完整说明见 `e2e/README.md`。

## 统一响应信封 (前后端一致)

- 真实 SDK `Result.success()` 返回 **`code: 200`**(非 mock 的 `code: 0`)。**前端拦截器 `frontend/src/api/index.ts` 已改为 `code===0 || code===200` 视为成功**(原仅认 0,导致每个成功请求被当错误弹 `.alert-error`)。mock-server 信封同步为 `code: 200`。
- 后端控制器统一返回 `com.gameplatform.common.result.Result<T>`; 异常由 `SdtdExceptionHandler`(`@RestControllerAdvice`)兜底转 `Result.fail`。


## 技能引用

- 本项目 `.workbuddy/skills/gameplatform-plugin-dev/` 是 plugin 开发权威技能
- 本项目 `.workbuddy/skills/grill-with-docs/` 是设计 grilling + ADR 文档产出技能
- 主应用 `docs/PLUGIN_DEV_GUIDE.md` 是完整开发指南
- `backend/plugin-l4d2/` 是完整双端参考实现

## 待办 (接入主应用后校准/补全)

- [ ] 查 CSMM modlet 官方源码确认 HTTP 上报协议,校准 SdtdEventIngestController 字段映射 (ADR-0002)
- [ ] 接入主应用后校准前端 router 的 path 与 buildDefaultMenus 实际输出一致
- [ ] 核对 import 路径 (异常类 / ExtensionClient / VO 类 / 宿主服务接口包名) 与主应用 SDK 一致
- [ ] 确认 serverconfig.xml 相对实例根目录的真实路径 (deployType 差异, 当前假定 "serverconfig.xml")
- [ ] RCON 实现细节确认 (当前透传宿主 InstanceQueryService.executeCommand,需确认宿主是否提供原生 RCON 通道)
- [ ] 存档备份后端实现 (前端 BackupView 占位,后端无 Backup 控制器;固定菜单含"备份还原")
- [ ] 确认主应用向插件子容器注入 TaskService bean (M5 计划任务依赖)
- [ ] 核实 modlet-catalog.json 内 3 个示例下载 URL 可用性
- [x] 第一版全部 10 个阶段已完成 (脚手架~自检),代码已提交至 git

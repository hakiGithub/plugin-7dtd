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

后续阶段 (待做):
- 第六阶段: M4 指令与经济控制器 (指令配置/钱包/指令执行决策)
- 第七阶段: M5 计划任务调度 (@Scheduled + SchedulingConfigurer + TaskHandler)
- 第八阶段: M7 modlet 文件管理完整版 (仓库清单/解压/ModInfo 解析/一键安装)
- 第九阶段: features 开启 + 前端路由对齐
- 第十阶段: 自检 + 文档更新

## 技能引用

- 本项目 `.workbuddy/skills/gameplatform-plugin-dev/` 是 plugin 开发权威技能
- 本项目 `.workbuddy/skills/grill-with-docs/` 是设计 grilling + ADR 文档产出技能
- 主应用 `docs/PLUGIN_DEV_GUIDE.md` 是完整开发指南
- `backend/plugin-l4d2/` 是完整双端参考实现

## 待办

- [ ] 查 CSMM modlet 官方源码确认 HTTP 上报协议,校准 SdtdEventIngestController 字段映射 (ADR-0002)
- [ ] 接入主应用后校准前端 router 的 path 字符串
- [ ] 核对 import 路径 (异常类 / ExtensionClient / VO 类 / 宿主服务接口包名) 与主应用 SDK 一致
- [x] SdtdServerConfig 做实 (ServerConfig.xml 读写已落 Stage 4)
- [ ] 确认 serverconfig.xml 相对实例根目录的真实路径 (deployType 差异, 当前假定 "serverconfig.xml")
- [ ] RCON 透传已实现 (Stage 4), features.rcon=true 后可暴露菜单
- [ ] 存档备份功能 (features.mapManagement=true 后)
- [ ] 确认主应用向插件子容器注入 TaskService bean (M5 计划任务依赖)
- [x] M3 玩家管理控制器已实现 (Stage 5: 档案/封禁/白名单/传送/事件查询)

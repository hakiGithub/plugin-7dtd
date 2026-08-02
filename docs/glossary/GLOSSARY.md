# plugin-7dtd 术语表 (Glossary)

> 用于消除 7dtd / CSMM / GamePlatform 三套术语体系之间的歧义。新增概念时即补登记。

## 平台层

| 术语 | 全称 | 含义 |
|---|---|---|
| GamePlatform | — | 宿主游戏服务器管理平台，本插件所接入的母体 |
| 主应用 | Host Application | GamePlatform 后端 + 前端整体，提供账户/实例/主机/任务等基础能力 |
| 宿主服务面 | Host Service Facade | 主应用向插件暴露的 SPI 集合：HostQueryService / InstanceQueryService / InstanceFileService / FileAccessService |
| ExtensionClient | — | plugin 唯一持久化入口，绑定 pluginId，自动 group_name+kind 隔离 |
| @ExtensionModel | — | 标注继承 AbstractExtension<T> 的资源类，框架自动建表 |
| features map | — | `getManifest()` 返回的 features 字段，宿主 `buildDefaultMenus` 据此生成菜单 |
| Wujie | 无界 | 主应用前端微框架，子应用经 Wujie 加载，hash 路由，props 下发初始数据 |

## 7DTD 游戏层

| 术语 | 全称 | 含义 |
|---|---|---|
| 7DTD / 7dtd | 7 Days to Die | 七日杀游戏 |
| gameCode | — | `sdtd`（小写） |
| serverconfig.xml | — | 7dtd 服务端配置文件，位于游戏数据根目录 |
| Mods/ | — | 7dtd 服务端 modlet 加载目录，每个子目录是一个 modlet |
| modlet | — | 7dtd 服务端 mod（C# 程序），部署到 Mods/ 下，可拦截游戏事件、注册聊天指令 |
| WebDashboard | — | 7dtd 自带网页控制台（serverconfig 中 `WebDashboardEnabled=true` 启用），含实时地图 |
| Alloc's Server Fixes | — | 7dtd 第三方补丁，提供更详细的地图数据 |
| telnet | — | 7dtd 原生远程控制协议（默认端口 8081），CSMM 主要控制通道 |
| RCON | Remote CONsole | 通用远程控制台协议；7dtd 经 WebDashboard 提供 RCON API |
| EAC | Easy Anti-Cheat | 7dtd 反作弊；装 modlet/mod 需 `EACEnabled=false` |
| 血月 | Blood Moon | 7dtd 每 7 天一次的丧尸狂暴之夜（默认 Day 7/14/21/...） |
| SteamID / SteamID64 | — | Steam 账号唯一标识（17 位数字），用作玩家档案主键 |
| entityid | — | 7dtd 服务端为实体分配的短数字 ID（玩家进服时分配），不稳定，重启可能变 |
| SML | SDTD Mod Launcher | 7dtd mod 安装/更新执行器，CSMM M7 依赖 |

## CSMM

| 术语 | 全称 | 含义 |
|---|---|---|
| CSMM | 7DTD Server Manager & Monitor | 开源 7dtd 服务器管理面板（Node.js/Sails.js + Vue + MySQL + Redis） |
| CSMM modlet | — | CSMM 提供的 7dtd 服务端 mod，部署到 Mods/ 后向 CSMM 后端 HTTP 上报事件并执行自定义指令 |

## plugin-7dtd 资源模型

| 资源类 | 类型 | 用途 | 关联 ADR |
|---|---|---|---|
| SdtdServerConfig | ExtensionModel SHARED | serverconfig.xml 字段 | ADR-0007 |
| SdtdWebDashboardConfig | ExtensionModel SHARED | iframe 嵌入 WebDashboard 的 URL 配置 | ADR-0006 |
| SdtdPlayerProfile | ExtensionModel SHARED | 玩家档案（SteamID/总时长/上次上线） | ADR-0003 |
| SdtdBanRecord | ExtensionModel SHARED | 封禁记录 | ADR-0003 |
| SdtdWhitelistEntry | ExtensionModel SHARED | 白名单条目 | ADR-0003 |
| SdtdCommandConfig | ExtensionModel SHARED | M4 自定义指令配置（冷却/花费/权限） | ADR-0003 |
| SdtdPlayerWallet | ExtensionModel SHARED | M4 玩家钱包余额 | ADR-0003 |
| SdtdScheduledTask | ExtensionModel SHARED | M5 计划任务配置（cron/命令/启用） | ADR-0004 |

## plugin-7dtd 事件资源 (MODEL_ISOLATED, 各自独立物理表)

> 框架不暴露 JdbcTemplate,事件不走自定义表,改用 `@ExtensionModel(MODEL_ISOLATED)` (ADR-0003 实施修正)。
> 原 `sdtd_event_command` 表已移除 (RCON 不审计, ADR-0007)。

| 物理表 (ext_plugin-sdtd_{kind}) | 资源类 | 用途 | 关联 ADR |
|---|---|---|---|
| ext_plugin-sdtd_ChatLog | SdtdChatLog | 聊天日志 | ADR-0003 |
| ext_plugin-sdtd_JoinLeaveLog | SdtdJoinLeaveLog | 玩家进/出事件 | ADR-0003 |
| ext_plugin-sdtd_KillDeathLog | SdtdKillDeathLog | 击杀/死亡事件 | ADR-0003 |

## plugin-7dtd 控制器路径

| 路径 | 用途 | 关联 ADR |
|---|---|---|
| `/api/plugin/sdtd/info` | 插件信息 + features | 脚手架 |
| `/api/plugin/sdtd/server-configs` | serverconfig 通用 CRUD | ADR-0007 |
| `/api/plugin/sdtd/server-configs/instance/{instanceId}` | 读已存 Spec(GET) / 存草稿(PUT) | ADR-0007 ✅ |
| `/api/plugin/sdtd/server-configs/instance/{instanceId}/from-instance` | 读实例 serverconfig.xml 并持久化 | ADR-0007 ✅ |
| `/api/plugin/sdtd/server-configs/instance/{instanceId}/apply` | 合并写回实例 serverconfig.xml 并落盘 | ADR-0007 ✅ |
| `/api/plugin/sdtd/server-configs/instance/{instanceId}/diff` | 对比实例文件 vs 已存 Spec | ADR-0007 ✅ |
| `/api/plugin/sdtd/instances/{instanceId}/status` | 实例最新状态(透传 InstanceVO) | ADR-0001 ✅ |
| `/api/plugin/sdtd/instances/{instanceId}/players` | 在线玩家列表(解析 listplayers) | ADR-0001 ✅ |
| `/api/plugin/sdtd/instances/{instanceId}/blood-moon` | 血月信息(解析 gettime) | ADR-0001 ✅ |
| `/api/plugin/sdtd/instances/{instanceId}/logs` | 最近日志 | ADR-0001 ✅ |
| `/api/plugin/sdtd/rcon/execute` | 执行命令(透传宿主,不分级不审计) | ADR-0007 ✅ |
| `/api/plugin/sdtd/rcon/info` | RCON 透传元信息 | ADR-0007 ✅ |
| `/api/plugin/sdtd/web-dashboard/instance/{instanceId}` | M1 地图中心 WebDashboard 配置 CRUD | ADR-0006 ✅ |
| `/api/plugin/sdtd/players` | 玩家档案 CRUD(含 playtime 累加) | ADR-0009 ✅ |
| `/api/plugin/sdtd/players/bans` | 封禁记录 CRUD + RCON ban | ADR-0009 ✅ |
| `/api/plugin/sdtd/players/whitelist` | 白名单 CRUD + RCON whitelist | ADR-0009 ✅ |
| `/api/plugin/sdtd/players/teleport` | 管理员传送(POST 玩家名+坐标) | ADR-0009 ✅ |
| `/api/plugin/sdtd/events/chat` | 聊天日志查询(按玩家/时间窗/最近N) | ADR-0012 ✅ |
| `/api/plugin/sdtd/events/join-leave` | 进出日志查询 | ADR-0012 ✅ |
| `/api/plugin/sdtd/events/kill-death` | 击杀/死亡日志查询 | ADR-0012 ✅ |
| `/api/plugin/sdtd/scheduled-tasks` | M5 计划任务 CRUD + 手动触发 | ADR-0014 ✅ |
| `/api/plugin/sdtd/commands` | M4 指令配置 CRUD | ADR-0013 ✅ |
| `/api/plugin/sdtd/wallets` | M4 玩家钱包 CRUD + 充值/扣费/余额 | ADR-0013 ✅ |
| `/api/plugin/sdtd/command-decisions/check` | M4 指令执行决策(权限/冷却/余额) | ADR-0013 ✅ |
| `/api/plugin/sdtd/command-decisions/confirm` | M4 执行成功后扣费 + 刷新冷却 | ADR-0013 ✅ |
| `/api/plugin/sdtd/mods` | M7 modlet 文件管理(列举/上传/删除/启停/信息) | ADR-0005 ✅ |
| `/api/plugin/sdtd/mods/catalog` | M7 自维护仓库清单 | ADR-0005 ✅ |
| `/api/plugin/sdtd/mods/install` | M7 一键安装(从仓库清单下载部署) | ADR-0005 ✅ |
| `/api/plugin/sdtd/mods/{name}/info` | M7 解析 ModInfo.xml | ADR-0005 ✅ |
| `/api/plugin/sdtd/events/ingest` | CSMM modlet HTTP 事件上报入口 | ADR-0002 ✅ |

## 待补 ADR

- ADR-0008: M2 RCON 控制台 — 透传宿主（无独立决策，已实现）
- ADR-0009: M3 玩家管理细节（基础操作 + 行为追踪数据流）— ✅ 已实现
- ADR-0010 ~ ADR-0011: 占位
- ADR-0012: M3 事件查询（chat/join-leave/kill-death）— ✅ 已实现
- ADR-0013: M4 指令配置 + 钱包 + 执行决策 — ✅ 已实现
- ADR-0014: M5 计划任务调度（@Scheduled + SchedulingConfigurer + 宿主 TaskHandler）— ✅ 已实现
- ADR-0015: M7 modlet 文件管理（增删启停 + ModInfo 解析 + 仓库清单 + 一键安装）— ✅ 已实现（见 ADR-0005 实施修正）
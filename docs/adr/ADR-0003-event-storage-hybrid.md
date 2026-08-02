# ADR-0003: 事件存储 — 混合策略

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001 / ADR-0007 / ADR-0012

## 背景

CSMM modlet 通过 HTTP 上报玩家进/出/聊天/击杀/死亡等事件，这些事件高频（每秒可能多条）且需时序查询（按时间范围/玩家/事件类型过滤）。

plugin-7dtd 的持久化有两条路径：
1. **@ExtensionModel + ExtensionClient**：宿主提供，自动建表、自动 pluginId 隔离、乐观锁、参数化查询。但擅长业务实体 CRUD，不擅长高频时序写入。
2. **自定义表 + JdbcTemplate**：plugin 在 `onLoad` 时执行 DDL 自建表，自己管 SQL。需自己做 pluginId 隔离（在 WHERE 子句加 `plugin_id = ?`）。

## 决策

**混合策略：业务实体走 ExtensionClient；事件日志与业务实体物理隔离。**

原始决策（grilling 阶段）计划事件走"自定义表 + JdbcTemplate"。**实施阶段经核实框架约束，改为事件走 `@ExtensionModel(MODEL_ISOLATED)` 资源类**——见下方"实施修正"。业务/事件分离的核心意图保持不变。

### 走 ExtensionClient 的低频业务实体（SHARED / PLUGIN_ISOLATED）

| 资源类 | Spec 内容 | 用途 |
|---|---|---|
| `SdtdPlayerProfile` | SteamID, 名称, 总时长, 上次上线, 备注 | 玩家档案 |
| `SdtdBanRecord` | SteamID/玩家ID, 原因, 过期时间, 操作人 | 封禁记录 |
| `SdtdWhitelistEntry` | SteamID, 名称, 添加人, 添加时间 | 白名单 |
| `SdtdCommandConfig` | 指令名, 冷却秒, 花费, 所需权限, 启用 | M4 指令配置 |
| `SdtdPlayerWallet` | SteamID, 余额 | M4 玩家钱包 |
| `SdtdScheduledTask` | cron, 命令类型, 命令内容, 启用, 上次执行 | M5 计划任务配置 |
| `SdtdServerConfig` | (已有) serverconfig.xml 字段 | 服务器配置 |
| `SdtdWebDashboardConfig` | URL, 端口, 密码 | M1 iframe 配置 |

### 事件日志（MODEL_ISOLATED，各自独立物理表）

| 资源类 | 物理表 | Spec 字段 | 用途 |
|---|---|---|---|
| `SdtdChatLog` | `ext_plugin-sdtd_ChatLog` | instanceId, playerId, playerName, message, channel, gameTimestamp | 聊天日志 |
| `SdtdJoinLeaveLog` | `ext_plugin-sdtd_JoinLeaveLog` | instanceId, playerId, playerName, eventType(JOIN/LEAVE), reason, gameTimestamp | 进出事件 |
| `SdtdKillDeathLog` | `ext_plugin-sdtd_KillDeathLog` | instanceId, killerId, killerName, victimId, victimName, weapon, damageType, suicide, gameTimestamp | 击杀死亡 |

> 原 ADR 规划的 `sdtd_event_command`（自定义指令执行审计表）**已移除**：RCON 控制台按 ADR-0007 不做命令审计；M4/M5 指令执行日志后续如需，可新增独立 `@ExtensionModel` 资源，不阻塞当前阶段。

## 备选方案

1. **全部走 ExtensionClient（含事件）**：统一机制，零自定义 DDL。代价：事件与业务挤在同一 `extensions` 表（SHARED）时查询耦合；改用 MODEL_ISOLATED 已规避此问题，故采纳此路径的事件部分。
2. **全部走自定义表**：完全可控、可建 `(plugin_id, instance_id, ts)` 复合索引。但框架**不向插件子容器注入 JdbcTemplate/DataSource**（见 `gotchas.md` §5 与 `sdk_reference.md` §ExtensionClient），不可行。

## 实施修正 (2026-08-02 实施阶段)

**事实**：核实 `gotchas.md` §5、`sdk_reference.md` §ExtensionClient、`docs/PLUGIN_DEV_GUIDE.md` §6 一致确认——插件子容器**不暴露 JdbcTemplate / DataSource**，持久化唯一入口是 `ExtensionClient`，且"禁止插件直接拼 SQL"。原 ADR 假设的"自定义表 + JdbcTemplate"在当前框架**不可行**。

**修正落地**：
- 事件改用 `@ExtensionModel(strategy = MODEL_ISOLATED)`，每个事件类型一张物理表，与业务实体（SHARED 表）物理隔离。
- 时序查询经 `ExtensionClient.list(Class, ListOptions)` + `specFilter("$.instanceId","=",id)` + `createdAfter` + `orderBy`；"最近 N 条"用 `count + offset` 取窗口后内存反转（因 `orderBy` 文档仅示升序）。
- `onLoad` 不再需要手写 DDL——`@ExtensionModel` 由框架自动建表。
- 封装层：`com.gameplatform.plugin.sdtd.repository.SdtdEventRepository`（ExtensionClient 封装，提供 recent/byPlayer/since 查询）。
- 上报入口：`SdtdEventIngestController`（`/api/plugin/sdtd/events/ingest`），协议容错，字段映射待核对 CSMM modlet 源码后校准。

## 理由

- 业务实体（玩家档案/封禁/指令配置）本质是低频 CRUD，ExtensionClient 的乐观锁/隔离/参数化查询完全契合。
- 事件日志本质是 append-only 时序数据；MODEL_ISOLATED 使每个事件类型独立成表，物理隔离于业务数据，查询互不干扰。
- 遵守框架唯一持久化路径，避免"自管 DataSource"带来的越权/隔离/注入风险。

## 后果

- **无自定义 DDL**：`@ExtensionModel` 由框架自动建表，`onLoad` 无需执行 CREATE TABLE。
- **隔离由框架保障**：ExtensionClient 绑定 pluginId，所有查询自动注入 `group_name = plugin_id`，无需手写 `plugin_id` 过滤。
- **查询能力受 ListOptions 约束**：时间范围用 `createdAfter`，过滤用 `specFilter`（参数化，防注入）；不支持原始 SQL。高频聊天场景的复合索引优势弱于原生表，属已知权衡（v1 可接受，后续可评估 EventStore 外部方案）。
- **规模注意**：每个事件一次 `create` 插入；繁忙服务器聊天量大时写入压力高于批量导入，modlet 侧建议批量上报。

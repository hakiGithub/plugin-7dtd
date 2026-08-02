# ADR-0003: 事件存储 — 混合策略

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001 / ADR-0012

## 背景

CSMM modlet 通过 HTTP 上报玩家进/出/聊天/击杀/死亡等事件，这些事件高频（每秒可能多条）且需时序查询（按时间范围/玩家/事件类型过滤）。

plugin-7dtd 的持久化有两条路径：
1. **@ExtensionModel + ExtensionClient**：宿主提供，自动建表、自动 pluginId 隔离、乐观锁、参数化查询。但擅长业务实体 CRUD，不擅长高频时序写入。
2. **自定义表 + JdbcTemplate**：plugin 在 `onLoad` 时执行 DDL 自建表，自己管 SQL。需自己做 pluginId 隔离（在 WHERE 子句加 `plugin_id = ?`）。

## 决策

**混合策略：业务实体走 ExtensionClient；事件日志走自定义表。**

### 走 ExtensionClient 的低频业务实体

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

### 走自定义表的高频时序事件

| 表名 | 字段 | 用途 |
|---|---|---|
| `sdtd_event_chat` | id, plugin_id, instance_id, steam_id, player_name, message, channel, ts | 聊天日志 |
| `sdtd_event_join_leave` | id, plugin_id, instance_id, steam_id, player_name, event_type(JOIN/LEAVE), session_id, ts | 进出事件 |
| `sdtd_event_kill_death` | id, plugin_id, instance_id, killer_steam_id, killer_name, victim_steam_id, victim_name, weapon, distance, ts | 击杀死亡 |
| `sdtd_event_command` | id, plugin_id, instance_id, steam_id, player_name, command, args, cost_charged, ts | 自定义指令执行 |

每表必带 `plugin_id` 字段做隔离，所有查询自动注入 `plugin_id = 'sdtd'` 过滤。

## 备选方案

1. **全部走 ExtensionClient**：统一机制，但高频聊天可能撑爆 `extensions` 表，且 ExtensionClient 的 `listAll`/`list(opts)` 不擅长时序索引。
2. **全部走自定义表**：完全可控，但失去 @ExtensionModel 自动建表、乐观锁、pluginId 自动隔离等便利。

## 理由

- 业务实体（玩家档案/封禁/指令配置）本质是低频 CRUD，ExtensionClient 的乐观锁/隔离/参数化查询完全契合
- 事件日志本质是 append-only 时序数据，需要按时间范围/玩家/事件类型索引查询，InnoDB 配合 `(plugin_id, instance_id, ts)` 复合索引更合适
- 两套机制各取所长，避免单一机制的弱点放大

## 后果

- **DDL 责任**: plugin `onLoad` 时需执行 4 张事件表的 CREATE TABLE IF NOT EXISTS，`onUnload` 不删表（保留历史）
- **隔离责任**: 自定义表的所有查询必须手动注入 `plugin_id = 'sdtd'`，否则跨插件越权
- **DDL 失败处理**: 若 onLoad DDL 失败抛 `PluginLoadException`，宿主会拒绝加载插件
- **JdbcTemplate 注入**: 宿主需向子容器注入 `JdbcTemplate` bean（确认主应用是否提供）

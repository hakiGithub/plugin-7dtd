# ADR 索引

| 编号 | 标题 | 状态 |
|---|---|---|
| [ADR-0001](ADR-0001-plugin-sdtd-first-version-scope.md) | plugin-7dtd 第一版功能范围 — 移植 CSMM 模块边界 | Accepted |
| [ADR-0002](ADR-0002-modlet-source-csmm-protocol.md) | modlet 来源 — 复用 CSMM modlet 协议 | Accepted |
| [ADR-0003](ADR-0003-event-storage-hybrid.md) | 事件存储 — 混合策略 | Accepted |
| [ADR-0004](ADR-0004-m5-scheduled-task-design.md) | M5 计划任务 — @Scheduled 调度 + 宿主 TaskHandler 执行 | Accepted |
| [ADR-0005](ADR-0005-m7-modlet-file-management.md) | M7 modlet 文件管理 — 增删启停 + 混合解压 | Accepted |
| [ADR-0006](ADR-0006-m1-map-iframe-webdashboard.md) | M1 实时地图 — iframe 嵌入官方 WebDashboard | Accepted |
| [ADR-0007](ADR-0007-existing-scaffold-keep-and-serverconfig-implement.md) | 现有脚手架保留 + SdtdServerConfig 第一版做实 | Accepted |

## 待写 ADR

- ADR-0008: M2 RCON 控制台（透传宿主，决策简单）
- ADR-0009: M3 玩家管理细节
- ADR-0010: M1 服务器状态/玩家列表/血月信息
- ADR-0011: M2 RCON 透传与执行细节
- ADR-0012: M3 基础操作（踢/封/白/传）+ 行为追踪数据流
- ADR-0013: M4 指令配置与简单经济扣费
- ADR-0014: M5 任务源/调度器与 TaskHandler 集成细节
- ADR-0015: M7 modlet 状态展示与启停命名约定
- ADR-0016: M8 主应用账户体系对接（仅说明 plugin 不做）

> 这些细节 ADR 在实施阶段直接落地时补写，避免 grilling 阶段过度文档化。

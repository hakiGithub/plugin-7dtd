# 006 定时任务：走平台声明式计划，不自建调度器

P1 交付「定时任务」。旧实现自带 `SdtdTaskScheduler` + `SdtdScheduledTask` 扩展表 + 独立 Controller，在重建中被整体删除。新实现只做两件事：实现平台 `ScheduledTaskHandler` 执行契约，用 `ScheduledTaskDeclarationExtension` 声明默认计划。

## Considered Options

- 自建调度器（旧实现形态）：能完全掌控 cron/状态/重试，但平台 ADR-0011 已有定时任务体系（`schedule_record`/`schedule_run`、状态机、来源隔离、手动重跑），再建一套会让用户在两个地方管定时任务——未采纳。
- 编程式 `ScheduleService` 动态创建全部计划：灵活性最高，但计划形态随插件版本演进时无法自动升级——未采纳。
- **声明式 + 编程式组合**（采纳）：随插件分发的默认计划用 `ScheduleDeclaration` 描述（升级可演进、代码即文档），绑定具体实例的玩法由用户在定时任务页基于通用 Handler 创建。

## Consequences

- 插件不持有任何调度状态，全部落在平台 `schedule_*` 表；插件卸载重装不会丢计划。
- Handler 只标 `@Component`，**不标 `@Extension`**：平台通过 `childContext.getBeansOfType(ScheduledTaskHandler.class)` 从 Spring 子容器扫描，不走 PF4J 索引（`extensions.idx` 里看不到它们是正确行为）。
- 提供两个通用 Handler 而非为每个场景硬编码：
  - `commandExec`（payload：`instanceId` + `command`/`commands`）覆盖自动存档、定时广播、周期清理等绝大多数运维需求；
  - `restartNotice`（payload：`instanceId` + `noticeMinutes` + `message`）做重启倒计时广播。
- **重启不越界**：Handler 只广播不 kill 进程，实例生命周期归宿主（ADR-0002 范围隔离）。需要真重启时由用户配置一条 `commandExec` 的 `shutdown` 计划，或走主应用实例重启。
- 声明式默认计划 `enabled=false`：插件加载时不知道用户要管哪个实例，`instanceId` 需在计划详情页补齐后才能启用。

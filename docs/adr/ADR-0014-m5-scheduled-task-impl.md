# ADR-0014: M5 计划任务调度实现细节

- **状态**: 已实现（第七阶段）
- ** Supersedes / 关联**: ADR-0004（M5 调度策略决策）

## 上下文

CSMM 用 Cron 定时执行广播/重启/血月提醒。宿主提供 `TaskService`（一次性任务模型）与 `TaskHandlerExtension`，但无原生 Cron 周期调度。ADR-0004 已决定：插件内做周期调度，到点提交一次性宿主任务执行 RCON 命令。

## 决策

采用 **Spring `SchedulingConfigurer` 动态注册 CronTask + 宿主 `TaskHandler` 执行** 的两段式：

1. `SdtdTaskScheduler`（`@Configuration @EnableScheduling implements SchedulingConfigurer`）
   - `configureTasks` 中缓存 `ScheduledTaskRegistrar`，启动时调用 `refreshAll()`。
   - `refreshAll()`：取消旧注册 → 遍历 `ExtensionClient.listAll(SdtdScheduledTask)` → 仅注册 `enabled && cron 有效 && instanceId/commandContent 齐全` 的任务为 `CronTask`。
   - cron 触发 `Runnable` → `submitTask()` 提交一次性宿主任务。
2. `SdtdScheduledCommandHandler`（`@Component implements TaskHandler`，`getType()="sdtd-scheduled-command"`）
   - `execute()` 从 `TaskPayload` 取 `instanceId` / `command` → `InstanceQueryService.executeCommand()` 发 RCON 命令 → 返回 `TaskResult`。
3. `SdtdTaskHandlerExtension`（`@Component implements TaskHandlerExtension`）注册上述 Handler。
4. `SdtdScheduledTaskController`（`/scheduled-tasks`）：CRUD；create/update/delete 后调 `scheduler.refreshAll()` 重新注册；`POST /{name}/trigger` 手动立即触发（`triggerNowByName`）。

## 关键约束与假设

- `SdtdScheduledTask` 的 Spec 字段为 `cron` / `commandContent` / `taskType` / `instanceId`（与 ADR-0004 原 `command` 命名不同，以实际 Spec 为准）。
- 任务来源 `source` 由框架自动填为 `SDTD`；提交用 `scopeType("GLOBAL")`，`instanceId` 放在 payload，由 Handler 读取（避免依赖未经证实的 `scopeId` 字段）。
- `TaskPayload.getLong(key, def)` / `getString(key, def)` 按指南示例推断；`CommandResult` 字段不确定，执行结果以 `String.valueOf(result)` 透传。
- 调度状态（已注册任务）存内存，服务重启后由 `configureTasks` 从 ExtensionClient 重建 —— 天然幂等。

## 结果

- 复用宿主任务中心的历史/重试/超时/进度能力（ADR-0004 意图达成）。
- 配置持久化走 ExtensionClient，符合框架唯一持久化路径约束。
- 已知限制：cron 解析失败的任务在 `refreshAll` 时跳过并记 warn 日志，不会阻断其他任务。

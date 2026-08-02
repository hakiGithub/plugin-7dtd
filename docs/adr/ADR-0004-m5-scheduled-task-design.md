# ADR-0004: M5 计划任务 — @Scheduled 调度 + 宿主 TaskHandler 执行

- **状态**: Accepted
- **日期**: 2026-08-02
- **关联**: ADR-0001

## 背景

CSMM M5 提供 Cron 表达式定时任务（定时广播 / 定时重启 / 定时命令 / 血月提醒）。宿主的 `TaskHandler` 是"提交-执行-完成"一次性模型，不是天然 Cron 周期任务。

## 决策

**两层模型**：
1. **调度层**: plugin-7dtd 内实现 `SdtdTaskScheduler implements SchedulingConfigurer`，从 ExtensionClient 加载所有 `enabled=true` 的 `SdtdScheduledTask` 资源，用 Spring `TaskScheduler` 动态注册 CronTask。
2. **执行层**: CronTask 触发时，`taskService.submit(TaskSubmitRequest)` 提交一个一次性任务到宿主 `TaskHandler`，TaskType=`sdtd-scheduled-command`。TaskHandler 的 `execute` 内调 `InstanceQueryService.executeCommand(id, command)` 发 RCON 命令。

## 备选方案

1. **纯自实现调度**: Spring `@Scheduled` 到点直接调 `executeCommand`，不走宿主 TaskHandler。简单但失去任务历史/超时/重试/进度可见性。
2. **纯宿主 TaskHandler 递归**: execute 内计算下次执行时间并递归 submit。完全宿主内但 TaskHandler 是无状态的，递归 submit 模型不优雅，服务重启会丢调度状态。

## 理由

- 调度与执行分离：调度状态（CronTask 注册表）在 plugin 内可控；执行历史/超时/重试由宿主管
- 服务重启时，`SdtdTaskScheduler` 在 `onLoad` 重新加载所有 enabled 任务并重注册，无丢失
- 复用宿主 TaskHandler 的所有 ADR-009/010/014/025/026 约束（取消/超时/重试/进度节流/payload 上限）

## 实现要点

```java
@Component
public class SdtdTaskScheduler implements SchedulingConfigurer {
    private final ExtensionClient client;
    private final TaskService taskService;
    private final Map<String, ScheduledFuture<?>> scheduledFutures = new ConcurrentHashMap<>();

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        // 加载所有 enabled 的 SdtdScheduledTask
        // 为每个任务注册 CronTask
    }

    public void registerTask(SdtdScheduledTask task) {
        CronTrigger trigger = new CronTrigger(task.getCron());
        ScheduledFuture<?> future = taskScheduler.schedule(() -> {
            taskService.submit(TaskSubmitRequest.builder()
                .taskType("sdtd-scheduled-command")
                .scopeType("INSTANCE")
                .scopeKey(String.valueOf(task.getInstanceId()))
                .payload(Map.of("instanceId", task.getInstanceId(),
                                 "command", task.getCommand()))
                .build());
        }, trigger);
        scheduledFutures.put(task.getName(), future);
    }

    public void unregisterTask(String name) {
        ScheduledFuture<?> future = scheduledFutures.remove(name);
        if (future != null) future.cancel(false);
    }
}
```

## 后果

- **依赖**: 宿主需向子容器注入 `TaskService`（已确认 §8 提供）
- **Cron 表达式**: 用 Spring CronTrigger（6 字段：秒 分 时 日 月 周）
- **配置变更**: 当 SdtdScheduledTask 被 update/delete 时，控制器需调用 `scheduler.unregisterTask(name) + scheduler.registerTask(newTask)` 重新注册
- **任务源**: source 自动填 `SDTD`（gameCode 大写）
- **scopeType**: 用 INSTANCE（绑定具体实例）；scopeKey=instanceId 字符串

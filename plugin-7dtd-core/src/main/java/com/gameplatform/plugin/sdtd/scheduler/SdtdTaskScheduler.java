package com.gameplatform.plugin.sdtd.scheduler;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.TaskService;
import com.gameplatform.plugin.api.TaskSubmitRequest;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * M5 计划任务调度器 - 动态注册 cron。
 * <p>
 * 实现 SchedulingConfigurer,在容器刷新与 CRUD 变更时,把启用的 SdtdScheduledTask
 * 注册为 Spring CronTask。cron 到点后提交一次性宿主 TaskHandler(sdtd-scheduled-command)执行 RCON 命令。
 * 设计见 ADR-0004: 调度与执行解耦,利用宿主任务中心的历史/重试/超时能力。
 * </p>
 */
@Configuration
@EnableScheduling
public class SdtdTaskScheduler implements org.springframework.scheduling.annotation.SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(SdtdTaskScheduler.class);

    private final ExtensionClient client;
    private final TaskService taskService;

    private ScheduledTaskRegistrar registrar;
    private final Map<String, ScheduledTask> scheduledTasks = new ConcurrentHashMap<>();
    private volatile boolean initialized = false;

    @Autowired
    public SdtdTaskScheduler(ExtensionClient client, TaskService taskService) {
        this.client = client;
        this.taskService = taskService;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        this.registrar = registrar;
        refreshAll();
        initialized = true;
    }

    /**
     * 重新加载所有启用任务的 cron 注册。CRUD 变更后调用。
     */
    public synchronized void refreshAll() {
        if (registrar == null) {
            return;
        }
        // 取消旧注册
        scheduledTasks.values().forEach(task -> {
            try { task.cancel(); } catch (Exception ignored) {}
        });
        scheduledTasks.clear();

        List<SdtdScheduledTask> tasks = client.listAll(SdtdScheduledTask.class);
        for (SdtdScheduledTask task : tasks) {
            var spec = task.getSpec();
            if (spec.getEnabled() == null || !spec.getEnabled()) {
                continue;
            }
            if (spec.getCron() == null || spec.getCron().isBlank()) {
                log.warn("计划任务 {} 缺少 cron 表达式,跳过", task.getName());
                continue;
            }
            if (spec.getInstanceId() == null || spec.getCommandContent() == null) {
                log.warn("计划任务 {} 缺少 instanceId 或 commandContent,跳过", task.getName());
                continue;
            }
            String taskId = task.getId();
            Runnable runnable = () -> trigger(taskId, spec.getInstanceId(), spec.getCommandContent(),
                    spec.getDisplayName() == null ? task.getName() : spec.getDisplayName());
            try {
                CronTask cronTask = new CronTask(runnable, spec.getCron());
                ScheduledTask scheduled = registrar.scheduleCronTask(cronTask);
                if (scheduled != null) {
                    scheduledTasks.put(taskId, scheduled);
                }
            } catch (IllegalArgumentException e) {
                log.error("计划任务 {} 的 cron 表达式无效: {}", task.getName(), spec.getCron(), e);
            }
        }
        log.info("已注册 {} 个 7dtd 计划任务", scheduledTasks.size());
    }

    /** cron 触发: 提交一次性宿主任务执行 RCON 命令 */
    private void trigger(String taskId, Long instanceId, String command, String displayName) {
        try {
            taskService.submit(TaskSubmitRequest.builder()
                    .taskType("sdtd-scheduled-command")
                    .source("SDTD")
                    .scopeType("GLOBAL")
                    .payload(Map.of(
                            "instanceId", instanceId,
                            "command", command,
                            "taskName", displayName))
                    .build());
            log.info("计划任务 {} 已提交执行 (instance={})", displayName, instanceId);
        } catch (Exception e) {
            log.error("计划任务 {} 提交失败", displayName, e);
        }
    }

    public boolean isInitialized() {
        return initialized;
    }

    /** 手动立即触发某个计划任务(按 name 查,提交一次性宿主任务) */
    public String triggerNowByName(String name) {
        Optional<SdtdScheduledTask> opt = client.get(SdtdScheduledTask.class, name);
        if (opt.isEmpty()) {
            return null;
        }
        SdtdScheduledTaskSpec spec = opt.get().getSpec();
        if (spec.getInstanceId() == null || spec.getCommandContent() == null) {
            throw new IllegalArgumentException("任务缺少 instanceId 或 commandContent");
        }
        return submitTask(spec.getInstanceId(), spec.getCommandContent(),
                spec.getDisplayName() == null ? name : spec.getDisplayName());
    }

    /** 提交一次性宿主任务执行 RCON 命令,返回 taskId */
    public String submitTask(Long instanceId, String command, String displayName) {
        return taskService.submit(TaskSubmitRequest.builder()
                .taskType("sdtd-scheduled-command")
                .source("SDTD")
                .scopeType("GLOBAL")
                .payload(Map.of(
                        "instanceId", instanceId,
                        "command", command,
                        "taskName", displayName))
                .build());
    }
}

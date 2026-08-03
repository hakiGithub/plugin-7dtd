package com.gameplatform.plugin.sdtd.scheduler;

import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTask;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTaskSpec;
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
 * 注册为 Spring CronTask。cron 到点后由 {@link SdtdScheduledCommandHandler} 直接调宿主
 * executeCommand 执行 RCON 命令。
 * 设计见 ADR-0004 / ADR-0014: 计划与执行解耦。原设计为提交宿主一次性任务(依赖 TaskService /
 * TaskHandler,该模型在 SDK 1.0.0 中不存在),改为插件内直接执行。
 * </p>
 */
@Configuration
@EnableScheduling
public class SdtdTaskScheduler implements org.springframework.scheduling.annotation.SchedulingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(SdtdTaskScheduler.class);

    private final ExtensionClient client;
    private final SdtdScheduledCommandHandler commandHandler;

    private ScheduledTaskRegistrar registrar;
    private final Map<String, ScheduledTask> scheduledTasks = new ConcurrentHashMap<>();
    private volatile boolean initialized = false;

    @Autowired
    public SdtdTaskScheduler(ExtensionClient client, SdtdScheduledCommandHandler commandHandler) {
        this.client = client;
        this.commandHandler = commandHandler;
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
            SdtdScheduledTaskSpec spec = task.getSpec();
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

    /** cron 触发: 直接调命令执行器执行 RCON 命令 */
    private void trigger(String taskId, Long instanceId, String command, String displayName) {
        try {
            Map<String, Object> result = commandHandler.execute(instanceId, command, displayName);
            log.info("计划任务 {} 已执行 (instance={}): {}", displayName, instanceId, result.get("output"));
        } catch (Exception e) {
            log.error("计划任务 {} 执行失败", displayName, e);
        }
    }

    public boolean isInitialized() {
        return initialized;
    }

    /** 手动立即触发某个计划任务(按 name 查,直接执行) */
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

    /** 立即执行一条计划任务命令,返回执行摘要字符串 */
    public String submitTask(Long instanceId, String command, String displayName) {
        Map<String, Object> result = commandHandler.execute(instanceId, command, displayName);
        return "executed:" + instanceId + ":"
                + (result.get("output") == null ? "" : result.get("output"));
    }
}

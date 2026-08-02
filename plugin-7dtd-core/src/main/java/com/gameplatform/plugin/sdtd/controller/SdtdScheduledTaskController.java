package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTask;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTaskSpec;
import com.gameplatform.plugin.sdtd.scheduler.SdtdTaskScheduler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * M5 计划任务配置 CRUD 控制器。
 * <p>
 * name = 任务逻辑名。路径前缀 {@code /api/plugin/sdtd/scheduled-tasks}。
 * 任意变更后调用 {@link SdtdTaskScheduler#refreshAll()} 重新注册 cron。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/scheduled-tasks")
public class SdtdScheduledTaskController {

    private final ExtensionClient client;
    private final SdtdTaskScheduler scheduler;

    @Autowired
    public SdtdScheduledTaskController(ExtensionClient client, SdtdTaskScheduler scheduler) {
        this.client = client;
        this.scheduler = scheduler;
    }

    @GetMapping
    public Result<List<SdtdScheduledTask>> list() {
        return Result.success(client.listAll(SdtdScheduledTask.class));
    }

    @GetMapping("/{name}")
    public Result<SdtdScheduledTask> get(@PathVariable String name) {
        return client.get(SdtdScheduledTask.class, name)
                .map(Result::success)
                .orElseGet(() -> Result.fail("资源不存在"));
    }

    @PostMapping
    public Result<?> create(@RequestBody SdtdScheduledTaskSpec spec) {
        if (spec.getCron() == null || spec.getCron().isBlank()) {
            return Result.fail("cron 必填");
        }
        if (spec.getInstanceId() == null) {
            return Result.fail("instanceId 必填");
        }
        String name = spec.getDisplayName() == null
                ? ("task-" + System.currentTimeMillis()) : spec.getDisplayName();
        SdtdScheduledTask task = SdtdScheduledTask.builder()
                .name(name)
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            SdtdScheduledTask created = client.create(task);
            scheduler.refreshAll();
            return Result.success(created);
        } catch (DuplicateExtensionException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    @PutMapping("/{name}")
    public Result<?> update(@PathVariable String name,
                                    @RequestBody SdtdScheduledTaskSpec spec) {
        Optional<SdtdScheduledTask> opt = client.get(SdtdScheduledTask.class, name);
        if (opt.isEmpty()) {
            return Result.fail("资源不存在");
        }
        SdtdScheduledTask existing = opt.get();
        existing.setSpec(spec);
        try {
            SdtdScheduledTask updated = client.update(existing);
            scheduler.refreshAll();
            return Result.success(updated);
        } catch (OptimisticLockException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    @DeleteMapping("/{name}")
    public Result<Void> delete(@PathVariable String name) {
        try {
            client.delete(SdtdScheduledTask.class, name);
            scheduler.refreshAll();
            return Result.success();
        } catch (ExtensionNotFoundException e) {
            return Result.fail("资源不存在");
        }
    }

    /** 立即手动触发一次(提交一次性宿主任务,不走 cron) */
    @PostMapping("/{name}/trigger")
    public Result<?> triggerNow(@PathVariable String name) {
        try {
            String taskId = scheduler.triggerNowByName(name);
            if (taskId == null) {
                return Result.fail("资源不存在");
            }
            return Result.success(java.util.Map.of("accepted", true, "taskId", taskId));
        } catch (IllegalArgumentException e) {
            return Result.fail(e.getMessage() != null ? e.getMessage() : "参数错误");
        }
    }
}

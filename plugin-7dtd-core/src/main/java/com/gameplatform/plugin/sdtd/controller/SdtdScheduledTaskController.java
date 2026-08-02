package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTask;
import com.gameplatform.plugin.sdtd.extension.SdtdScheduledTaskSpec;
import com.gameplatform.plugin.sdtd.scheduler.SdtdTaskScheduler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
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
    public List<SdtdScheduledTask> list() {
        return client.listAll(SdtdScheduledTask.class);
    }

    @GetMapping("/{name}")
    public ResponseEntity<SdtdScheduledTask> get(@PathVariable String name) {
        return client.get(SdtdScheduledTask.class, name)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody SdtdScheduledTaskSpec spec) {
        if (spec.getCron() == null || spec.getCron().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "cron 必填"));
        }
        if (spec.getInstanceId() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "instanceId 必填"));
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
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (DuplicateExtensionException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "任务名已存在: " + name));
        }
    }

    @PutMapping("/{name}")
    public ResponseEntity<?> update(@PathVariable String name,
                                    @RequestBody SdtdScheduledTaskSpec spec) {
        Optional<SdtdScheduledTask> opt = client.get(SdtdScheduledTask.class, name);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SdtdScheduledTask existing = opt.get();
        existing.setSpec(spec);
        try {
            SdtdScheduledTask updated = client.update(existing);
            scheduler.refreshAll();
            return ResponseEntity.ok(updated);
        } catch (OptimisticLockException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "并发修改冲突,请重新获取后重试"));
        }
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<Void> delete(@PathVariable String name) {
        try {
            client.delete(SdtdScheduledTask.class, name);
            scheduler.refreshAll();
            return ResponseEntity.noContent().build();
        } catch (ExtensionNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** 立即手动触发一次(提交一次性宿主任务,不走 cron) */
    @PostMapping("/{name}/trigger")
    public ResponseEntity<?> triggerNow(@PathVariable String name) {
        try {
            String taskId = scheduler.triggerNowByName(name);
            if (taskId == null) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.accepted().body(Map.of("accepted", true, "taskId", taskId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}

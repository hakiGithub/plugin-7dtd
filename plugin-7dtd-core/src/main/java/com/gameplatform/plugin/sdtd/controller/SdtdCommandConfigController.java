package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfigSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * M4 自定义指令配置 CRUD 控制器。
 * <p>
 * name = commandName(如 "home")。路径前缀 {@code /api/plugin/sdtd/commands}。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/commands")
public class SdtdCommandConfigController {

    private final ExtensionClient client;

    @Autowired
    public SdtdCommandConfigController(ExtensionClient client) {
        this.client = client;
    }

    @GetMapping
    public Result<List<SdtdCommandConfig>> list() {
        return Result.success(client.listAll(SdtdCommandConfig.class));
    }

    @GetMapping("/{commandName}")
    public Result<SdtdCommandConfig> getByName(@PathVariable String commandName) {
        Optional<SdtdCommandConfig> opt = client.get(SdtdCommandConfig.class, commandName);
        return opt.map(Result::success)
                .orElseGet(() -> Result.fail("资源不存在"));
    }

    @PostMapping
    public Result<?> create(@RequestBody SdtdCommandConfigSpec spec) {
        if (spec.getCommandName() == null || spec.getCommandName().isBlank()) {
            return Result.fail("commandName 必填");
        }
        SdtdCommandConfig config = SdtdCommandConfig.builder()
                .name(spec.getCommandName())
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            SdtdCommandConfig created = client.create(config);
            return Result.success(created);
        } catch (DuplicateExtensionException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    @PutMapping("/{commandName}")
    public Result<?> update(@PathVariable String commandName,
                                    @RequestBody SdtdCommandConfigSpec spec) {
        Optional<SdtdCommandConfig> opt = client.get(SdtdCommandConfig.class, commandName);
        if (opt.isEmpty()) {
            return Result.fail("资源不存在");
        }
        SdtdCommandConfig existing = opt.get();
        existing.setSpec(spec);
        try {
            return Result.success(client.update(existing));
        } catch (OptimisticLockException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    @DeleteMapping("/{commandName}")
    public Result<Void> delete(@PathVariable String commandName) {
        try {
            client.delete(SdtdCommandConfig.class, commandName);
            return Result.success();
        } catch (ExtensionNotFoundException e) {
            return Result.fail("资源不存在");
        }
    }
}

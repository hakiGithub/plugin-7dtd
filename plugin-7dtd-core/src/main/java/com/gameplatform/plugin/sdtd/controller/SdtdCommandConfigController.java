package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdCommandConfigSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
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
    public List<SdtdCommandConfig> list() {
        return client.listAll(SdtdCommandConfig.class);
    }

    @GetMapping("/{commandName}")
    public ResponseEntity<SdtdCommandConfig> getByName(@PathVariable String commandName) {
        Optional<SdtdCommandConfig> opt = client.get(SdtdCommandConfig.class, commandName);
        return opt.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody SdtdCommandConfigSpec spec) {
        if (spec.getCommandName() == null || spec.getCommandName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "commandName 必填"));
        }
        SdtdCommandConfig config = SdtdCommandConfig.builder()
                .name(spec.getCommandName())
                .status("ACTIVE")
                .spec(spec)
                .build();
        try {
            SdtdCommandConfig created = client.create(config);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (DuplicateExtensionException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "指令已存在: " + spec.getCommandName()));
        }
    }

    @PutMapping("/{commandName}")
    public ResponseEntity<?> update(@PathVariable String commandName,
                                    @RequestBody SdtdCommandConfigSpec spec) {
        Optional<SdtdCommandConfig> opt = client.get(SdtdCommandConfig.class, commandName);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SdtdCommandConfig existing = opt.get();
        existing.setSpec(spec);
        try {
            return ResponseEntity.ok(client.update(existing));
        } catch (OptimisticLockException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "并发修改冲突,请重新获取后重试"));
        }
    }

    @DeleteMapping("/{commandName}")
    public ResponseEntity<Void> delete(@PathVariable String commandName) {
        try {
            client.delete(SdtdCommandConfig.class, commandName);
            return ResponseEntity.noContent().build();
        } catch (ExtensionNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }
}

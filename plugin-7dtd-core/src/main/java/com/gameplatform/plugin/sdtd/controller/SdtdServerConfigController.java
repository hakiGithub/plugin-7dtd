package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.ListOptions;
import com.gameplatform.plugin.api.exception.DuplicateExtensionException;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.api.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfigSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 七日杀服务器配置 CRUD 示例控制器。
 * <p>
 * 演示 {@link ExtensionClient} 用法 - 持久化唯一入口,绑定 pluginId 自动隔离。
 * 路径前缀 {@code /api/plugin/sdtd/server-configs}。
 * </p>
 * <p>
 * 异常体系(详见 gotchas.md §8):
 * <ul>
 *   <li>{@link DuplicateExtensionException} - create 时 name 冲突 → 409</li>
 *   <li>{@link OptimisticLockException} - update 时 version 不匹配 → 409,需重新 get</li>
 *   <li>{@link ExtensionNotFoundException} - get/update/delete 目标缺失 → 404</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/server-configs")
public class SdtdServerConfigController {

    private final ExtensionClient client;

    @Autowired
    public SdtdServerConfigController(ExtensionClient client) {
        this.client = client;
    }

    /** 列出全部配置(不分页) */
    @GetMapping
    public List<SdtdServerConfig> list() {
        return client.listAll(SdtdServerConfig.class);
    }

    /** 按 name 获取 */
    @GetMapping("/{name}")
    public ResponseEntity<SdtdServerConfig> get(@PathVariable String name) {
        Optional<SdtdServerConfig> opt = client.get(SdtdServerConfig.class, name);
        return opt.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** 新建配置 */
    @PostMapping
    public ResponseEntity<Object> create(@RequestBody CreateRequest req) {
        SdtdServerConfig cfg = SdtdServerConfig.builder()
                .name(req.getName())
                .status(req.getStatus() == null ? "ACTIVE" : req.getStatus())
                .spec(req.getSpec())
                .build();
        try {
            client.create(cfg);
            Map<String, Object> body = new HashMap<>();
            body.put("name", cfg.getName());
            body.put("status", cfg.getStatus());
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (DuplicateExtensionException e) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "DuplicateExtension");
            err.put("message", "Config name already exists: " + req.getName());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(err);
        }
    }

    /** 按 name 更新(必须带 version 做乐观锁) */
    @PutMapping("/{name}")
    public ResponseEntity<Object> update(@PathVariable String name,
                                         @RequestBody UpdateRequest req) {
        Optional<SdtdServerConfig> opt = client.get(SdtdServerConfig.class, name);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        SdtdServerConfig existing = opt.get();
        // 沿用读到的 version,乐观锁由存储层校验
        SdtdServerConfig toUpdate = SdtdServerConfig.builder()
                .id(existing.getId())
                .name(name)
                .status(req.getStatus() != null ? req.getStatus() : existing.getStatus())
                .version(req.getVersion() != null ? req.getVersion() : existing.getVersion())
                .spec(req.getSpec() != null ? req.getSpec() : existing.getSpec())
                .build();
        try {
            client.update(toUpdate);
            return ResponseEntity.ok(toUpdate);
        } catch (OptimisticLockException e) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "OptimisticLock");
            err.put("message", "Version mismatch, please re-fetch and retry");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(err);
        }
    }

    /** 按 name 删除 */
    @DeleteMapping("/{name}")
    public ResponseEntity<Void> delete(@PathVariable String name) {
        try {
            client.delete(SdtdServerConfig.class, name);
            return ResponseEntity.noContent().build();
        } catch (ExtensionNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // ============= 请求体 =============

    public static class CreateRequest {
        private String name;
        private String status;
        private SdtdServerConfigSpec spec;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public SdtdServerConfigSpec getSpec() { return spec; }
        public void setSpec(SdtdServerConfigSpec spec) { this.spec = spec; }
    }

    public static class UpdateRequest {
        private Long version;
        private String status;
        private SdtdServerConfigSpec spec;

        public Long getVersion() { return version; }
        public void setVersion(Long version) { this.version = version; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public SdtdServerConfigSpec getSpec() { return spec; }
        public void setSpec(SdtdServerConfigSpec spec) { this.spec = spec; }
    }
}

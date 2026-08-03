package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.exception.DuplicateExtensionException;
import com.gameplatform.plugin.extension.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.extension.exception.OptimisticLockException;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdServerConfigSpec;
import com.gameplatform.plugin.sdtd.service.SdtdServerConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 七日杀服务器配置控制器 - 真实读写实例 serverconfig.xml(M1 配置做实)。
 * <p>
 * 通用 CRUD 演示 {@link ExtensionClient}; 实例级端点经 {@link SdtdServerConfigService}
 * 调用 {@code InstanceFileService} 解析/落盘 serverconfig.xml。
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
    private final SdtdServerConfigService configService;

    @Autowired
    public SdtdServerConfigController(ExtensionClient client, SdtdServerConfigService configService) {
        this.client = client;
        this.configService = configService;
    }

    /** 列出全部配置(不分页) */
    @GetMapping
    public Result<List<SdtdServerConfig>> list() {
        return Result.success(client.listAll(SdtdServerConfig.class));
    }

    /** 按 name 获取 */
    @GetMapping("/{name}")
    public Result<SdtdServerConfig> get(@PathVariable String name) {
        Optional<SdtdServerConfig> opt = client.get(SdtdServerConfig.class, name);
        return opt.map(Result::success)
                .orElseGet(() -> Result.fail("资源不存在"));
    }

    /** 新建配置 */
    @PostMapping
    public Result<Object> create(@RequestBody CreateRequest req) {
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
            return Result.success(body);
        } catch (DuplicateExtensionException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    /** 按 name 更新(必须带 version 做乐观锁) */
    @PutMapping("/{name}")
    public Result<Object> update(@PathVariable String name,
                                         @RequestBody UpdateRequest req) {
        Optional<SdtdServerConfig> opt = client.get(SdtdServerConfig.class, name);
        if (opt.isEmpty()) {
            return Result.fail("资源不存在");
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
            return Result.success(toUpdate);
        } catch (OptimisticLockException e) {
            return Result.fail("资源冲突: 已存在");
        }
    }

    /** 按 name 删除 */
    @DeleteMapping("/{name}")
    public Result<Void> delete(@PathVariable String name) {
        try {
            client.delete(SdtdServerConfig.class, name);
            return Result.success();
        } catch (ExtensionNotFoundException e) {
            return Result.fail("资源不存在");
        }
    }

    // ============= 实例级端点(每实例一份配置,name=实例ID) =============

    /** 读取已存 Spec(不存在返回 404) */
    @GetMapping("/instance/{instanceId}")
    public Result<SdtdServerConfig> getByInstance(@PathVariable Long instanceId) {
        return configService.getStored(instanceId)
                .map(Result::success)
                .orElseGet(() -> Result.fail("资源不存在"));
    }

    /** 从实例 serverconfig.xml 读取并持久化 Spec(覆盖式) */
    @PostMapping("/instance/{instanceId}/from-instance")
    public Result<SdtdServerConfig> fromInstance(@PathVariable Long instanceId) {
        return Result.success(configService.fromInstance(instanceId));
    }

    /** 仅保存 Spec 草稿(不写实例文件) */
    @PutMapping("/instance/{instanceId}")
    public Result<SdtdServerConfig> saveByInstance(@PathVariable Long instanceId,
                                                           @RequestBody SdtdServerConfigSpec spec) {
        return Result.success(configService.save(instanceId, spec));
    }

    /** 将 Spec 合并回 serverconfig.xml 并落盘到实例 */
    @PostMapping("/instance/{instanceId}/apply")
    public Result<SdtdServerConfig> apply(@PathVariable Long instanceId,
                                                  @RequestBody SdtdServerConfigSpec spec) {
        return Result.success(configService.apply(instanceId, spec));
    }

    /** 对比实例当前 serverconfig.xml 与已存 Spec 的差异 */
    @GetMapping("/instance/{instanceId}/diff")
    public Result<Map<String, Object>> diff(@PathVariable Long instanceId) {
        return Result.success(configService.diff(instanceId));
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
        private Integer version;
        private String status;
        private SdtdServerConfigSpec spec;

        public Integer getVersion() { return version; }
        public void setVersion(Integer version) { this.version = version; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public SdtdServerConfigSpec getSpec() { return spec; }
        public void setSpec(SdtdServerConfigSpec spec) { this.spec = spec; }
    }
}

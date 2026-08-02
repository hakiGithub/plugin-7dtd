package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.api.ExtensionClient;
import com.gameplatform.plugin.api.exception.ExtensionNotFoundException;
import com.gameplatform.plugin.sdtd.extension.SdtdWebDashboardConfig;
import com.gameplatform.plugin.sdtd.extension.SdtdWebDashboardConfigSpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * M1 地图中心 - WebDashboard 配置 CRUD(iframe 嵌入官方 WebDashboard,ADR-0006)。
 * <p>
 * 用户在 serverconfig 开启 WebDashboardEnabled=true 并设置端口/密码后,
 * 在此保存访问 URL,前端 /map-center 页面据此拼 iframe src。
 * name=实例 ID 字符串(每实例一份配置)。
 * </p>
 */
@RestController
@RequestMapping("/api/plugin/sdtd/web-dashboard")
public class SdtdWebDashboardController {

    private final ExtensionClient client;

    @Autowired
    public SdtdWebDashboardController(ExtensionClient client) {
        this.client = client;
    }

    /** 读取某实例的 WebDashboard 配置 */
    @GetMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> get(@PathVariable Long instanceId) {
        return client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId))
                .map(Result::success)
                .orElseGet(() -> Result.fail("资源不存在"));
    }

    /** 新建/覆盖保存 */
    @PostMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> create(@PathVariable Long instanceId,
                                                         @RequestBody SdtdWebDashboardConfigSpec spec) {
        spec.setInstanceId(instanceId);
        SdtdWebDashboardConfig cfg = SdtdWebDashboardConfig.builder()
                .name(String.valueOf(instanceId))
                .status("ACTIVE")
                .spec(spec)
                .build();
        client.create(cfg);
        return Result.success(
                client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId)).orElse(cfg));
    }

    /** 更新(需带 version 乐观锁) */
    @PutMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> update(@PathVariable Long instanceId,
                                                         @RequestBody UpdateRequest req) {
        Optional<SdtdWebDashboardConfig> opt = client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId));
        if (opt.isEmpty()) {
            return Result.fail("资源不存在");
        }
        SdtdWebDashboardConfig existing = opt.get();
        req.getSpec().setInstanceId(instanceId);
        SdtdWebDashboardConfig toUpdate = SdtdWebDashboardConfig.builder()
                .id(existing.getId())
                .name(String.valueOf(instanceId))
                .status(existing.getStatus())
                .version(req.getVersion() != null ? req.getVersion() : existing.getVersion())
                .spec(req.getSpec())
                .build();
        client.update(toUpdate);
        return Result.success(
                client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId)).orElse(toUpdate));
    }

    /** 删除 */
    @DeleteMapping("/instance/{instanceId}")
    public Result<Void> delete(@PathVariable Long instanceId) {
        try {
            client.delete(SdtdWebDashboardConfig.class, String.valueOf(instanceId));
            return Result.success();
        } catch (ExtensionNotFoundException e) {
            return Result.fail("资源不存在");
        }
    }

    // ============= 请求体 =============

    public static class UpdateRequest {
        private Long version;
        private SdtdWebDashboardConfigSpec spec;

        public Long getVersion() { return version; }
        public void setVersion(Long version) { this.version = version; }
        public SdtdWebDashboardConfigSpec getSpec() { return spec; }
        public void setSpec(SdtdWebDashboardConfigSpec spec) { this.spec = spec; }
    }
}

package com.gameplatform.plugin.sdtd.controller;

import com.gameplatform.common.result.Result;
import com.gameplatform.plugin.extension.ExtensionClient;
import com.gameplatform.plugin.extension.exception.ExtensionNotFoundException;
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

    /** 读取某实例的 WebDashboard 配置(未配置时返回默认空配置,便于前端直接渲染) */
    @GetMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> get(@PathVariable Long instanceId) {
        return client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId))
                .map(Result::success)
                .orElseGet(() -> Result.success(SdtdWebDashboardConfig.builder()
                        .name(String.valueOf(instanceId))
                        .status("ACTIVE")
                        .spec(new SdtdWebDashboardConfigSpec())
                        .build()));
    }

    /** 新建/覆盖保存 - 请求体对齐前端: { name, spec: { dashboardUrl, enabled } } */
    @PostMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> create(@PathVariable Long instanceId,
                                                         @RequestBody SaveRequest req) {
        SdtdWebDashboardConfigSpec spec = req.getSpec();
        if (spec == null) spec = new SdtdWebDashboardConfigSpec();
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

    /**
     * 更新/保存 - 前端 saveWebDashboard 始终以 PUT 调用且不带 version,故此处采用 upsert 语义:
     * 资源已存在则按现有 version 更新(乐观锁),不存在则新建。
     * 请求体对齐前端: { name, spec: { dashboardUrl, enabled }, version? }
     */
    @PutMapping("/instance/{instanceId}")
    public Result<SdtdWebDashboardConfig> update(@PathVariable Long instanceId,
                                                         @RequestBody SaveRequest req) {
        Optional<SdtdWebDashboardConfig> opt = client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId));
        SdtdWebDashboardConfigSpec spec = req.getSpec();
        if (spec == null) spec = new SdtdWebDashboardConfigSpec();
        spec.setInstanceId(instanceId);
        SdtdWebDashboardConfig toSave = SdtdWebDashboardConfig.builder()
                .name(String.valueOf(instanceId))
                .status("ACTIVE")
                .spec(spec)
                .build();
        if (opt.isPresent()) {
            SdtdWebDashboardConfig existing = opt.get();
            toSave.setId(existing.getId());
            toSave.setVersion(req.getVersion() != null ? req.getVersion() : existing.getVersion());
            client.update(toSave);
        } else {
            client.create(toSave);
        }
        return Result.success(
                client.get(SdtdWebDashboardConfig.class, String.valueOf(instanceId)).orElse(toSave));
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

    /** 保存请求 - 对齐前端 MapCenterView: { name, spec: { dashboardUrl, enabled }, version? } */
    public static class SaveRequest {
        private String name;
        private SdtdWebDashboardConfigSpec spec;
        private Integer version;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public SdtdWebDashboardConfigSpec getSpec() { return spec; }
        public void setSpec(SdtdWebDashboardConfigSpec spec) { this.spec = spec; }
        public Integer getVersion() { return version; }
        public void setVersion(Integer version) { this.version = version; }
    }
}
